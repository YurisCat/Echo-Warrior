"""Opt-in FOXY 26.1.2 and 26.3 playtests using the isolated two-client acceptance launcher."""

import json
import math
import re
import time
import uuid

from acceptance_nbt import read_nbt


SAMURAI = "japanese_samurai"
ROMAN = "roman_legionary"


def echo(hero):
    return f"@e[type=echo_warrior:{hero}_echo,limit=1]"


class TunerRegression:
    def __init__(self, case, owner_uuid, stable_summoner):
        if case.target_minecraft not in ("26.1.2", "26.3") or not __debug__:
            raise ValueError("Requires a 26.1.2 or 26.3 client fixture with Python assertions enabled")
        self.case = case
        self.owner_file = case.world / "players/data" / (owner_uuid + ".dat")
        self.summoner = stable_summoner
        self.errors = []
        case.joined()
        case.server([
            "time set midnight", "weather clear",
            "fill 24 63 24 56 63 56 minecraft:stone", "fill 24 64 24 56 78 56 minecraft:air",
            "tp EchoPetOwner 40.5 64 40.5 0 0", "tp EchoPetGuest 43.5 64 40.5 0 0",
            "item replace entity EchoPetOwner hotbar.0 with echo_warrior:echo_tuner",
        ])

    def observe(self, label, passed, **details):
        self.case.record(label, passed=passed, **details)
        if not passed:
            self.errors.append(label)

    def check_observations(self):
        if self.errors:
            raise AssertionError("Failed observations: " + ", ".join(self.errors))

    def summon(self, hero, slot, *, aggressive=False, mentor=False):
        # Fixed traits, no skills or gear. Disable owner assist to keep the damage sources controlled.
        data = (f'EchoWarriorTraitsInitialized:1b,EchoWarriorRelicId:"{uuid.uuid4()}",'
                f'EchoWarriorLevel:1,EchoWarriorExperience:0,EchoWarriorTraitMask:{1 << 19 if mentor else 0},'
                f'EchoWarriorActivityMode:0,EchoWarriorAlertMode:{0 if aggressive else 2},'
                'EchoWarriorAssistMode:0,EchoWarriorSkillLayoutVersion:2,EchoWarriorEnabledSkills:0')
        self.case.server([
            f'item replace entity EchoPetOwner hotbar.{slot} with echo_warrior:test_echo_summoner'
            '[minecraft:custom_data={EchoWarriorFuel:1000},minecraft:container=['
            f'{{slot:7,item:{{id:"echo_warrior:{hero}_relic",count:1,components:'
            '{"minecraft:custom_data":{' + data + '}}}}]]'
        ])
        self.case.menu_slot(slot)
        self.case.press(0)
        self.case.wait(lambda s: len(self.case.heroes(s, hero)) == 1)
        self.case.close()

    def open_tablet(self):
        self.case.client("owner", {"action": "select", "slot": 0})
        self.case.client("owner", {"action": "use"})
        self.ready(0)

    def ready(self, changes):
        return self.case.wait(lambda s: s.get("tuner_editable") and not s["tuner_pending"]
                              and s["tuner_changes"] == changes)

    def click(self, x, y):
        return self.case.client("owner", {"action": "tuner_click", "x": x, "y": y})

    def save(self, field, expected):
        self.ready(1)
        self.click(370, 212)
        self.click(290, 186)
        self.ready(0)
        saved = json.loads((self.case.server_root / "config/echo_warrior-tuner.json").read_text("utf-8"))
        assert saved[field] == expected, (field, expected, saved[field])

    def experience_totals(self):
        self.case.server(["save-all flush"])
        totals = {}
        for stack in read_nbt(self.owner_file)["Inventory"]:
            if stack["id"] == "echo_warrior:test_echo_summoner":
                state = self.summoner(stack)
                relic = state["relic"]
                level = relic["EchoWarriorLevel"]
                # Sum 15 + 2L for all completed levels in this default-cost fixture.
                totals[state["relic_id"]] = (level - 1) * (15 + level) + relic["EchoWarriorExperience"]
        return totals

    def finish_target(self, target, damage):
        # Query in the same command batch, before nearby clients can collect any orbs.
        log = self.case.server([f"data get entity {target} Health", f"damage {target} {damage}",
                                "execute as @e[type=minecraft:experience_orb] run data get entity @s"])
        assert f"Applied {float(damage.split()[0])} damage" in log, log
        return sum(int(re.search(r"Count: (\d+)", line)[1]) * int(re.search(r"Value: (\d+)", line)[1])
                   for line in log.splitlines() if "Experience Orb has the following entity data" in line)

    def notice(self, label, x, y):
        self.click(395, 101)
        self.ready(1)
        undo = self.click(228, 214)
        probe = self.click(x, y)
        elapsed = probe["time_ms"] - undo["time_ms"]
        assert 0 <= elapsed < 1500, "Probe missed the transient notice"
        changes = self.case.snapshot()["tuner_changes"]
        self.observe(label, changes == 0, elapsed_ms=elapsed, unexpected_edits=changes)
        if changes:
            self.click(228, 214)
        self.ready(0)

    def reach(self):
        self.summon(SAMURAI, 1, aggressive=True)
        self.open_tablet()
        self.notice("undo over maximum health", 249, 183)
        self.click(62, 186)
        self.notice("undo over battlefield duration", 205, 183)
        self.click(62, 66)
        self.click(270, 126)
        self.save("reach", .5)
        self.attack("lock only", 6, frozen=True)
        self.attack("half reach, stationary", 2)
        self.attack("half reach, approach", 6)
        self.click(261, 126)
        self.save("reach", .26)
        self.attack("short reach, stationary", 2)
        self.attack("short reach, diagonal", 3, 3)
        self.click(237, 126)
        self.save("reach", 1)
        self.attack("default reach", 2)
        self.click(252, 126)
        self.save("reach", .01)
        self.attack("contact reach", 2)
        for slot, hero in enumerate((ROMAN, "aztec_warrior", "guandao_warrior", "viking_berserker"), 2):
            self.case.menu_slot(slot - 1)
            self.case.press(0)
            self.case.wait(lambda s: not self.case.heroes(s))
            self.case.close()
            self.summon(hero, slot, aggressive=True)
            self.attack(f"contact reach, {hero}", 2, kind=hero)
        self.check_observations()

    def attack(self, label, dx, dz=0, frozen=False, kind=SAMURAI):
        target = "@e[type=minecraft:husk,tag=ew_qa,limit=1]"
        hero = echo(kind)
        self.case.server(["kill @e[type=minecraft:experience_orb]"])
        before = self.experience_totals()
        self.case.server([
            f"tp {hero} 45.5 64 40.5 -90 0",
            f"effect give {hero} minecraft:slowness 12 255 true" if frozen else f"effect clear {hero} minecraft:slowness",
            f"summon minecraft:husk {45.5+dx} 64 {40.5+dz} "
            '{Tags:["ew_qa"],NoAI:1b,Silent:1b,PersistenceRequired:1b,IsBaby:0b}',
        ])
        observations = []
        deadline = time.monotonic() + 6
        while time.monotonic() < deadline:
            entities = {e["type"]: e for e in self.case.snapshot()["entities"]}
            if "minecraft:husk" in entities:
                actor, mob = entities[f"echo_warrior:{kind}_echo"], entities["minecraft:husk"]
                gap = math.hypot(actor["x"] - mob["x"], actor["z"] - mob["z"])
                observations.append([round(gap, 3), mob["health"]])
                if mob["health"] < 20:
                    break
            time.sleep(.25)
        assert observations, "The controlled target never reached the observing client"
        orbs = self.finish_target(target, "100 minecraft:fall")
        time.sleep(1.5)
        after = self.experience_totals()
        key = f"echo_warrior:{kind}_relic"
        earned = after[key] - before[key]
        hit = min(health for _, health in observations) < 20
        expected = 0 if frozen else 5
        self.observe(label, hit != frozen and earned == orbs == expected,
                     distance_and_health=observations, growth=earned, ground_xp=orbs)

    def experience(self):
        self.summon(ROMAN, 1, mentor=True)
        self.summon(SAMURAI, 2)
        self.open_tablet()
        # Only the owner has Mentor. All main comparisons use the other player.
        self.kill("adult player alone", (), (0, 0), 5, baby=False)
        self.kill("adult player finishes, assists off", (ROMAN,), (0, 0), 5, baby=False)
        self.kill("baby player alone", (), (0, 0), 12)
        self.kill("baby player finishes, assists off", (ROMAN,), (0, 0), 12)
        self.kill("environment after actual hit", (ROMAN,), (12, 0), 12, killer="fall")
        self.kill("player hit breaks environmental credit", (ROMAN, "EchoPetGuest"), (0, 0), 12, killer="fall")
        self.kill("Echo finishes after player hit", ("EchoPetGuest",), (12, 0), 12, killer=ROMAN)
        self.kill("environment after player then Echo", ("EchoPetGuest", ROMAN), (12, 0), 12, killer="fall")
        self.click(62, 90)
        self.click(395, 126)
        self.save("assistXP", True)
        self.kill("adult two assists", (ROMAN, SAMURAI), (5, 5), 5, baby=False)
        self.kill("baby zero assists", (), (0, 0), 12)
        self.kill("baby one assist", (ROMAN,), (12, 0), 12)
        self.kill("baby two assists", (ROMAN, SAMURAI), (12, 12), 12)
        self.kill("baby reversed assists", (SAMURAI, ROMAN), (12, 12), 12)
        self.kill("baby repeated hits", (ROMAN, ROMAN), (12, 0), 12)
        self.kill("baby direct Echo kill", (), (12, 0), 12, killer=ROMAN)
        self.kill("baby Echo killer also participated", (ROMAN, SAMURAI), (12, 12), 12, killer=SAMURAI)
        self.kill("baby Mentor and assists", (ROMAN, SAMURAI), (12, 12), 18, killer="EchoPetOwner")
        self.kill("expired environmental credit", (ROMAN,), (0, 0), 0, killer="fall", expire=True)
        self.case.server(["gamerule minecraft:mob_drops false"])
        self.kill("no world drops, player kill", (), (0, 0), 0, baby=False)
        self.kill("no world drops, assisted player kill", (ROMAN,), (0, 0), 0, baby=False)
        self.kill("no world drops, Echo kill", (), (5, 0), 0, baby=False, killer=ROMAN)
        self.case.server(["gamerule minecraft:mob_drops true"])
        self.click(15, 213)
        self.check_observations()

    def kill(self, label, hits, expected, world_xp, *, baby=True, killer="EchoPetGuest", expire=False):
        target = "@e[type=minecraft:zombie,tag=ew_reward,limit=1]"
        before = self.experience_totals()
        self.case.server([
            "kill @e[type=minecraft:experience_orb]",
            'summon minecraft:zombie 54.5 64 40.5 {Tags:["ew_reward"],NoAI:1b,Silent:1b,IsBaby:'
            + ("1b}" if baby else "0b}"),
            f"data get entity {target} IsBaby",
        ])
        for hero in hits:
            attack = (f"minecraft:mob_attack by {echo(hero)}" if hero in (ROMAN, SAMURAI)
                      else f"minecraft:player_attack by {hero}")
            result = self.case.server([f"damage {target} 1 {attack}"])
            assert "Applied 1.0 damage" in result, result
            time.sleep(.7)
        if expire:
            time.sleep(11)
        if killer == "fall":
            source = "minecraft:fall"
        elif killer in (ROMAN, SAMURAI):
            source = f"minecraft:mob_attack by {echo(killer)}"
        else:
            source = f"minecraft:player_attack by {killer}"
        actual_xp = self.finish_target(target, f"200 {source}")
        time.sleep(1.5)
        after = self.experience_totals()
        actual = tuple(after[k] - before[k] for k in
                       ("echo_warrior:roman_legionary_relic", "echo_warrior:japanese_samurai_relic"))
        self.observe(label, actual == expected and actual_xp == world_xp,
                     growth=actual, expected_growth=expected, ground_xp=actual_xp, expected_ground=world_xp)
