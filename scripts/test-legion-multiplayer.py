"""Exercise Legion Endures with two connected survival clients in an isolated FOXY acceptance world."""
import argparse
import hashlib
import math
from pathlib import Path
import re
import time
import traceback

from acceptance_263 import Acceptance, PLAYERS, player_uuid


class LegionCase(Acceptance):
    @staticmethod
    def equip_legion_summoner(slot):
        return (f"item replace entity EchoPetOwner hotbar.{slot} with echo_warrior:test_echo_summoner"
                "[minecraft:container=[{slot:7,item:{id:\"echo_warrior:roman_legionary_relic\",count:1,"
                "components:{\"minecraft:custom_data\":{EchoWarriorEnabledSkills:8,EchoWarriorSkillLayoutVersion:2}}}}],"
                "minecraft:custom_data={EchoWarriorFuel:1000}]")

    def sample(self, hero):
        sources = {
            "guesthp": "data get entity EchoPetGuest Health 100",
            "guestx": "data get entity EchoPetGuest Pos[0] 1000",
            "guesty": "data get entity EchoPetGuest Pos[1] 1000",
            "guestz": "data get entity EchoPetGuest Pos[2] 1000",
            "herohp": f"data get entity {hero} Health 100",
            "mobhp": "data get entity @e[tag=edge_control,limit=1] Health 100",
            "armor": f"attribute {hero} minecraft:armor modifier value get echo_warrior:legion_endures_armor 100",
        }
        commands = [f"execute store result score {key} ew_edge run {command}" for key, command in sources.items()]
        text = self.server(commands + [f"scoreboard players get {key} ew_edge" for key in sources])
        observed = {key: int(val) for key, val in re.findall(r"(\w+) has (-?\d+) \[ew_edge\]", text)}
        assert observed.keys() == sources.keys(), text
        return observed

    def wait_charge(self, hero, active):
        deadline = time.monotonic() + 17
        while time.monotonic() < deadline:
            state = self.sample(hero)
            if (state["armor"] > 0) == active:
                return state
            time.sleep(.1)
        raise AssertionError(f"Charge did not reach active={active}: {state}")

    def wave(self, mode):
        self.server([
            "tp EchoPetOwner 40.5 64 38.5", "tp EchoPetGuest 44.5 64 40.5",
            "effect give EchoPetGuest minecraft:instant_health 1 3 true",
            self.equip_legion_summoner(0),
        ])
        self.menu()
        self.press(0)
        self.close()
        hero = self.one_hero()["uuid"]
        self.wait(lambda s: any(h["uuid"] == hero for h in self.heroes(s)), "guest")
        self.server([
            f"tp {hero} 40.5 64 40.5", f"attribute {hero} minecraft:movement_speed base set 0",
            'summon minecraft:husk 37 64 40.5 {NoAI:1b,Silent:1b,Tags:["edge_mob","edge_trigger"]}',
            'summon minecraft:husk 40.5 64 44.5 {NoAI:1b,Silent:1b,Tags:["edge_mob","edge_control"]}',
            f"damage {hero} 2 minecraft:mob_attack by @e[tag=edge_trigger,limit=1]",
        ])
        start = self.wait_charge(hero, True)
        assert start["mobhp"] > 0 and start["guesthp"] > 0
        time.sleep(1.2)  # Separate the triggering hit from the next damage window at 10 TPS.
        if mode == "owner_only":
            self.server(["tp EchoPetGuest 42.5 64 38.5"])
            victim_before = self.player_health("EchoPetOwner")
            self.client("guest", {"action": "attack", "uuid": player_uuid("EchoPetOwner")})
            self.client_barrier("guest")
            assert self.player_health("EchoPetOwner") < victim_before
            assert self.sample(hero)["herohp"] == start["herohp"]
        elif mode != "bystander":
            self.server(["tp EchoPetGuest 42.5 64 40.5"])
            self.client("guest", {"action": "attack", "uuid": hero})
            self.client_barrier("guest")
            hit = self.sample(hero)
            assert hit["armor"] > 0 and hit["herohp"] < start["herohp"], (mode, start, hit)
            if mode == "joined":
                self.server(["team join ew_edge EchoPetOwner", "team join ew_edge EchoPetGuest"])
            elif mode == "left":
                self.server(["team leave EchoPetGuest"])
            elif mode in ("spectator", "creative"):
                self.server([f"gamemode {mode} EchoPetGuest"])
            elif mode == "back_inside":
                self.server(["tp EchoPetGuest 49.5 64 40.5"])
                outside = self.sample(hero)
                assert outside["guestx"] == 49500 and outside["armor"] > 0, outside
        release_x = 49.5 if mode == "outside" else 45.5
        self.server([f"tp EchoPetGuest {release_x} 64 40.5",
                     f"damage {hero} 8 minecraft:mob_attack by @e[tag=edge_trigger,limit=1]"])
        before = self.sample(hero)
        assert before["armor"] > 0 and before["mobhp"] > 0
        self.wait_charge(hero, False)
        time.sleep(.5)  # Let client movement packets reach the server after knockback.
        after = self.sample(hero)
        assert after["mobhp"] < before["mobhp"], ("monster control", before, after)
        coordinates = ("guestx", "guesty", "guestz")
        displacement = math.dist([before[k] for k in coordinates], [after[k] for k in coordinates]) / 1000
        self.record(mode, before=before, after=after, guest_displacement=displacement)
        if mode in ("attacker", "back_inside"):
            assert after["guesthp"] < before["guesthp"] and displacement > .05, (mode, before, after)
        else:
            assert after["guesthp"] == before["guesthp"] and displacement < .02, (mode, before, after)
        if mode in ("spectator", "creative"):
            self.server(["gamemode survival EchoPetGuest"])
        self.menu()
        self.press(0)
        self.close()
        self.wait(lambda s: not self.heroes(s))
        self.server(["kill @e[tag=edge_mob]"])

    def combat_state(self, hero):
        text = self.server([
            f"execute store result score herohp ew_edge run data get entity {hero} Health 100",
            "scoreboard players set targeting ew_edge 0",
            f"execute store success score targeting ew_edge as {hero} on target if entity @s[name=EchoPetGuest]",
            "scoreboard players get herohp ew_edge", "scoreboard players get targeting ew_edge",
        ])
        return {key: int(value) for key, value in re.findall(r"(herohp|targeting) has (-?\d+) \[ew_edge\]", text)}

    def player_health(self, name):
        text = self.server([f"execute store result score victimhp ew_edge run data get entity {name} Health 100",
                            "scoreboard players get victimhp ew_edge"])
        return int(re.search(r"victimhp has (\d+) \[ew_edge\]", text).group(1))

    def leave_after_friendly_hit(self):
        self.menu()
        self.press(0)
        self.close()
        hero = self.one_hero()["uuid"]
        self.wait(lambda s: any(h["uuid"] == hero for h in self.heroes(s)), "guest")
        self.server(["team modify ew_edge friendlyFire true", "team join ew_edge EchoPetGuest",
                     f"tp {hero} 40.5 64 40.5", f"attribute {hero} minecraft:movement_speed base set 0",
                     "tp EchoPetGuest 42.5 64 40.5"])
        initial = self.combat_state(hero)
        assert initial["targeting"] == 0
        self.client("guest", {"action": "attack", "uuid": hero})
        self.client_barrier("guest")
        friendly = self.combat_state(hero)
        assert friendly["herohp"] < initial["herohp"] and friendly["targeting"] == 0, (initial, friendly)
        # Entity data merge runs the vanilla save/load path before the player leaves the team.
        guest_id = player_uuid(PLAYERS["guest"])
        saved = self.server([f"data merge entity {hero} {{Silent:1b}}",
                             f"data get entity {hero} EchoWarriorCombatState.LastFriendlyAttacker",
                             f"execute if data entity {hero} last_hurt_by_mob run say EW_VANILLA_ATTACKER_SAVED"])
        assert guest_id in saved and "EW_VANILLA_ATTACKER_SAVED" in saved, saved
        self.server(["tp EchoPetGuest 44.5 64 40.5", "team leave EchoPetGuest"])
        time.sleep(.7)
        immediate = self.combat_state(hero)
        self.server(["team join ew_edge EchoPetGuest"])
        time.sleep(5)  # At 10 TPS this exceeds the modern 40-tick self-defense source window.
        regrouped = self.combat_state(hero)
        assert regrouped["targeting"] == 0
        self.server(["team leave EchoPetGuest"])
        time.sleep(.7)
        delayed = self.combat_state(hero)
        self.server([f"tp {hero} 40.5 64 40.5", "tp EchoPetGuest 42.5 64 40.5"])
        self.client("guest", {"action": "attack", "uuid": hero})
        self.client_barrier("guest")
        time.sleep(.7)
        hostile_hit = self.combat_state(hero)
        self.record("team departure after one friendly hit", initial=initial, friendly=friendly, immediate=immediate,
                    regrouped=regrouped, delayed=delayed, new_hostile_hit=hostile_hit, nbt_round_trip=True)
        assert immediate["targeting"] == delayed["targeting"] == 0, (immediate, delayed)
        assert hostile_hit["targeting"] == 1, hostile_hit
        self.server(["team join ew_edge EchoPetGuest"])
        time.sleep(.7)
        allied_again = self.combat_state(hero)
        assert allied_again["targeting"] == 0, allied_again
        self.server(["team leave EchoPetGuest"])
        time.sleep(.7)
        self.record("brief alliance after a hostile hit", allied=allied_again, left=self.combat_state(hero))
        return hero

    def owner_combat_after_departure(self, hero, attacking_role, victim_role):
        victim = PLAYERS[victim_role]
        self.server(["team join ew_edge EchoPetGuest", f"tp {hero} 40.5 64 40.5",
                     "tp EchoPetOwner 48.5 64 40.5", "tp EchoPetGuest 50.5 64 40.5",
                     f"effect give {victim} minecraft:instant_health 1 3 true"])
        time.sleep(5)  # Expire earlier hostile records before isolating this direction.
        assert self.combat_state(hero)["targeting"] == 0

        measurements = []
        for friendly in (True, False):
            before = self.player_health(victim)
            self.client(attacking_role, {"action": "attack", "uuid": player_uuid(victim)})
            self.client_barrier(attacking_role)
            after = self.player_health(victim)
            assert after < before, (attacking_role, before, after)
            if friendly:
                self.server(["team leave EchoPetGuest"])
            time.sleep(1.3)  # Allow an AI update and the next hit to clear vanilla invulnerability.
            targeting = self.combat_state(hero)["targeting"]
            measurements.append({"before": before, "after": after, "targeting": targeting})
            assert targeting == int(not friendly), (attacking_role, friendly, measurements)
        self.record("owner defense" if victim_role == "owner" else "owner assist", hits=measurements)

    def same_owner_shields(self):
        self.server(["tp EchoPetOwner 40.5 64 38.5", "tp EchoPetGuest 52.5 64 38.5"])
        heroes = []
        for slot in range(2):
            self.server([self.equip_legion_summoner(slot)])
            self.menu_slot(slot)
            self.press(0)
            self.close()
            summoned = self.hero_set(slot + 1)
            hero = next(h["uuid"] for h in summoned if h["uuid"] not in heroes)
            heroes.append(hero)
            self.server([f"tp {hero} {39.5 + 2 * slot} 64 40.5",
                         f"attribute {hero} minecraft:movement_speed base set 0",
                         f"data merge entity {hero} {{Health:12.0f}}"])
        self.server(['summon minecraft:husk 40.5 64 42.5 {NoAI:1b,Silent:1b}',
                     'summon minecraft:husk 40.5 64 43.5 {NoAI:1b,Silent:1b}'])
        commands = [f"execute store result score shield{i} ew_edge run attribute {hero} minecraft:armor "
                    "modifier value get echo_warrior:legion_endures_armor 100" for i, hero in enumerate(heroes)]
        commands += [f"scoreboard players get shield{i} ew_edge" for i in range(2)]
        seen = set()
        states = []
        deadline = time.monotonic() + 27
        while time.monotonic() < deadline:
            text = self.server(commands)
            armor = dict(re.findall(r"shield([01]) has (\d+) \[ew_edge\]", text))
            assert set(armor) == {"0", "1"}, text
            active = [i for i in range(2) if int(armor[str(i)]) > 0]
            if not states or states[-1] != active:
                states.append(active)
            seen.update(active)
            if len(seen) == 2:
                break
            time.sleep(.12)
        self.record("same owner natural shield starts", heroes=heroes, active_by_sample=states)
        assert len(seen) == 2 and all(len(active) <= 1 for active in states), states

    def run(self, formation_only=False):
        self.joined()
        assert f"Starting minecraft server version {self.target_minecraft}" in self.console.read_text(encoding="utf-8")
        self.server(["forceload add 16 16 64 64", "scoreboard objectives add ew_edge dummy",
                     "team add ew_edge", "tick rate 10"])
        self.server(["fill 24 63 24 56 63 56 minecraft:stone", "fill 24 64 24 56 78 56 minecraft:air",
                     "gamemode survival EchoPetOwner", "gamemode survival EchoPetGuest",
                     "clear EchoPetOwner", "clear EchoPetGuest",
                     "item replace entity EchoPetGuest hotbar.0 with minecraft:iron_sword"])
        self.client("guest", {"action": "select", "slot": 0})
        if formation_only:
            self.same_owner_shields()
        else:
            # "joined" leaves both players in the same team for the next wave's friendly hit.
            for mode in ("bystander", "outside", "back_inside", "spectator", "creative", "owner_only",
                         "attacker", "joined", "left"):
                self.wave(mode)
            hero = self.leave_after_friendly_hit()
            self.client("owner", {"action": "select", "slot": 1})
            self.owner_combat_after_departure(hero, "guest", "owner")
            self.owner_combat_after_departure(hero, "owner", "guest")
        self.server(["tick rate 20"])
        self.stop_all()


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--root", type=Path, required=True)
    parser.add_argument("--minecraft", dest="target_minecraft", choices=("26.1.2", "26.3"), default="26.3")
    parser.add_argument("--formation-only", action="store_true")
    parser.set_defaults(prefix="legion", phase="combat", attempt=1, loader="fabric",
                        legacy_minecraft=None, legacy_version=None)
    args = parser.parse_args()
    case = LegionCase(args)
    case.result["controller_sha256"] = hashlib.sha256(Path(__file__).read_bytes()).hexdigest()
    try:
        case.run(args.formation_only)
        case.result["state"] = "passed"
    except Exception:
        case.result.update(state="failed", error=traceback.format_exc())
        raise
    finally:
        case.save()
