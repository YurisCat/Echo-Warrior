package com.yuriscat.echowarrior.compat.progress;

import net.minecraft.world.entity.ai.attributes.Attributes;

import com.yuriscat.echowarrior.compat.binding.EchoBindingSavedData1211;

import com.yuriscat.echowarrior.config.TunerConfig;
import java.util.HashMap;
import net.minecraft.world.level.GameRules;

import com.yuriscat.echowarrior.compat.EchoHeroType1211;
import com.yuriscat.echowarrior.compat.ModContent1211;
import com.yuriscat.echowarrior.compat.binding.EchoBindingSystem1211;
import com.yuriscat.echowarrior.compat.entity.EchoWarriorEntity1211;
import com.yuriscat.echowarrior.compat.item.EchoRelicItem1211;
import com.yuriscat.echowarrior.compat.item.EchoAccessorySystem1211;
import com.yuriscat.echowarrior.compat.item.EchoRelicProgress1211;
import com.yuriscat.echowarrior.compat.item.EchoRelicState1211;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;

import java.util.Map;
import java.util.List;
import java.util.UUID;
import java.util.WeakHashMap;

public final class EchoExperienceSystem1211 {
    private static final long CREDIT_WINDOW_TICKS = 20L * 10L;
    private static final Map<LivingEntity, Participation> LAST_ECHO_CREDIT = new WeakHashMap<>();
    private static final Map<LivingEntity, Map<UUID, Participation>> ASSISTS = new WeakHashMap<>();

    private EchoExperienceSystem1211() {
    }

    // Called only after health or absorption actually decreased. Fatal hits are resolved
    // directly from the death source, even when a loader skips its after-damage event.
    public static void recordDamage(LivingEntity victim, DamageSource source) {
        if (!victim.isAlive()) return;
        EchoWarriorEntity1211 echo = resolveAttackingEcho(source);
        Participation hit = echo == null || victim == echo.livingEntity() ? null : participationFor(echo);
        if (hit == null) {
            if (!isEnvironmental(source)) LAST_ECHO_CREDIT.remove(victim);
            return;
        }
        LAST_ECHO_CREDIT.put(victim, hit);
        if (TunerConfig.enabled("assistXP")) {
            var hits = ASSISTS.computeIfAbsent(victim, unused -> new HashMap<>());
            hits.values().removeIf(p -> hit.lastParticipationTick() - p.lastParticipationTick() > CREDIT_WINDOW_TICKS);
            hits.put(hit.summonerUuid(), hit);
        }
    }

    private static boolean isEnvironmental(DamageSource source) {
        return source.getEntity() == null && source.getDirectEntity() == null;
    }

    // A previous summon may have hit the victim before its relic was replaced. Check
    // the server binding even for direct hits, without loading the old entity's chunk.
    private static boolean currentSummon(ServerLevel level, Participation hit) {
        var binding = EchoBindingSavedData1211.get(level.getServer()).get(hit.summonerUuid());
        return binding != null && binding.active() && binding.generation() == hit.generation()
                && hit.echoUuid().equals(binding.spiritId());
    }

    private static Participation killCredit(ServerLevel level, LivingEntity victim, DamageSource source) {
        Participation lastHit = LAST_ECHO_CREDIT.remove(victim);
        EchoWarriorEntity1211 direct = resolveAttackingEcho(source);
        Participation credit;
        if (direct != null) {
            credit = participationFor(direct);
        } else {
            if (!isEnvironmental(source) || lastHit == null
                    || level.getGameTime() - lastHit.lastParticipationTick() > CREDIT_WINDOW_TICKS) return null;
            credit = lastHit;
        }
        return credit != null && currentSummon(level, credit) ? credit : null;
    }

    public static void afterDeath(LivingEntity victim, DamageSource source, int droppedXp) {
        if (!(victim.level() instanceof ServerLevel level)) {
            return;
        }

        Participation credit = killCredit(level, victim, source);
        var assists = ASSISTS.remove(victim);
        if (credit == null && assists == null) return;
        boolean canDrop = !victim.wasExperienceConsumed() && victim.shouldDropExperience()
                && level.getGameRules().getBoolean(GameRules.RULE_DOMOBLOOT);
        if (assists != null) {
            if (!canDrop || !TunerConfig.enabled("assistXP") || victim instanceof ServerPlayer
                    || victim instanceof EchoWarriorEntity1211) {
                assists.clear();
            } else {
                assists.values().removeIf(hit -> !eligibleAssist(level, hit, credit));
            }
        }
        if (credit == null && (assists == null || assists.isEmpty())) return;
        EchoWarriorEntity1211 echo = credit == null ? null
                : EchoBindingSystem1211.findLoaded(level.getServer(), credit.echoUuid());
        // Some mobs roll a random reward or even mutate it on every read (baby zombies).
        // Reuse the actual world drop, including zero. Only roll when vanilla skipped it.
        int reward = droppedXp >= 0 ? droppedXp : victim.getExperienceReward(level,
                echo == null ? source.getEntity() : echo.livingEntity());
        if (reward > 0 && assists != null) {
            for (Participation hit : assists.values()) {
                awardGrowthExperience(level, hit, EchoAccessorySystem1211.growthExperienceReward(reward,
                        hasAccessory(level, hit.summonerUuid(), ModContent1211.TRAINING_NOTES_ACCESSORY)));
            }
        }
        if (credit == null) return;

        if (echo != null && EchoAccessorySystem1211.has(echo, ModContent1211.VICTORS_LAUREL_ACCESSORY)) {
            echo.livingEntity().heal(EchoAccessorySystem1211.victorHealAmount(echo.livingEntity().getMaxHealth()));
        }
        tryDropLegacy(level, victim, credit.summonerUuid());

        if (reward <= 0) return;
        if (canDrop) {
            int worldReward = EchoAccessorySystem1211.worldExperienceReward(reward,
                    hasAccessory(level, credit.summonerUuid(), ModContent1211.LIGHT_GATHERING_MAGNET_ACCESSORY));
            int extra = worldReward - Math.max(0, droppedXp);
            if (extra > 0) ExperienceOrb.award(level, victim.position(), extra);
        }
        int growthReward = EchoAccessorySystem1211.growthExperienceReward(reward,
                hasAccessory(level, credit.summonerUuid(), ModContent1211.TRAINING_NOTES_ACCESSORY));
        awardGrowthExperience(level, credit, growthReward);
    }

    private static boolean eligibleAssist(ServerLevel level, Participation hit, Participation killer) {
        if (killer != null && killer.summonerUuid().equals(hit.summonerUuid())) return false;
        if (level.getGameTime() - hit.lastParticipationTick() > CREDIT_WINDOW_TICKS || !currentSummon(level, hit)) return false;
        var echo = EchoBindingSystem1211.findLoaded(level.getServer(), hit.echoUuid());
        return echo != null && echo.getBindingGeneration() == hit.generation();
    }

    private static EchoWarriorEntity1211 resolveAttackingEcho(DamageSource source) {
        if (source.getEntity() instanceof EchoWarriorEntity1211 echo) return echo;
        if (source.getDirectEntity() instanceof EchoWarriorEntity1211 echo) return echo;
        return source.getDirectEntity() instanceof Projectile projectile
                && projectile.getOwner() instanceof EchoWarriorEntity1211 echo ? echo : null;
    }

    private static boolean hasAccessory(ServerLevel level, UUID summonerId, net.minecraft.world.item.Item item) {
        return EchoBindingSystem1211.accessories(level, summonerId).stream().anyMatch(stack -> stack.is(item));
    }

    private static void tryDropLegacy(ServerLevel level, LivingEntity victim, UUID summonerId) {
        if (!hasAccessory(level, summonerId, ModContent1211.MEMORY_RITUAL_KNIFE_ACCESSORY)
                || level.getRandom().nextFloat() >= 0.005F) return;
        List<net.minecraft.world.item.Item> legacies = List.of(
                ModContent1211.COURAGE_LEGACY,
                ModContent1211.FORTITUDE_LEGACY,
                ModContent1211.PURITY_LEGACY,
                ModContent1211.WISDOM_LEGACY,
                ModContent1211.CRAFT_LEGACY
        );
        ItemStack drop = new ItemStack(legacies.get(level.getRandom().nextInt(legacies.size())));
        ItemEntity entity = new ItemEntity(level, victim.getX(), victim.getY() + 0.35, victim.getZ(), drop);
        entity.setDefaultPickUpDelay();
        level.addFreshEntity(entity);
    }

    private static Participation participationFor(EchoWarriorEntity1211 echo) {
        if (!(echo.livingEntity().level() instanceof ServerLevel level) || echo.getOwnerUUID() == null
                || echo.getSummonerId() == null) return null;
        return new Participation(echo.livingEntity().getUUID(), echo.getBindingGeneration(), echo.getSummonerId(), level.getGameTime());
    }

    private static void awardGrowthExperience(ServerLevel level, Participation participation, int amount) {
        ItemStack relic = EchoBindingSystem1211.relic(level, participation.summonerUuid());
        if (!(relic.getItem() instanceof EchoRelicItem1211 relicItem)) return;
        amount = EchoRelicState1211.addWiseGrowthExperience(relic, amount);
        EchoWarriorEntity1211 echo = EchoBindingSystem1211.findLoaded(
                level.getServer(), participation.echoUuid());
        if (echo != null && echo.getBindingGeneration() == participation.generation() && echo.livingEntity().isAlive())
            amount = echo.echoEquipment().mendGear(amount);
        EchoRelicProgress1211.ProgressResult result = EchoRelicProgress1211.addExperience(relic, amount);
        EchoBindingSystem1211.persistRelic(level, participation.summonerUuid(), relic);
        if (result.levelsGained() <= 0) return;

        if (echo != null && echo.getBindingGeneration() == participation.generation()) {
            LivingEntity entity = echo.livingEntity();
            double oldBase = entity.getAttributeBaseValue(Attributes.MAX_HEALTH);
            // Levelling does not reset a WAIT anchor or interrupt the current attack.
            echo.applyRelicState(relic, false);
            EchoAccessorySystem1211.apply(echo);
            // Percentage-based gear must see the new base before the level-up heal is capped.
            echo.refreshGear();
            float gain = (float)Math.max(0.0, entity.getAttributeBaseValue(Attributes.MAX_HEALTH) - oldBase);
            entity.setHealth(Math.min(entity.getMaxHealth(), entity.getHealth() + gain));
        }
        UUID controllerId = EchoBindingSystem1211.controllerId(level, participation.summonerUuid());
        ServerPlayer owner = controllerId == null ? null
                : level.getServer().getPlayerList().getPlayer(controllerId);
        if (owner == null) return;
        EchoHeroType1211 heroType = relicItem.heroType();
        owner.sendSystemMessage(Component.translatable(
                "message.echo_warrior.relic.level_up",
                Component.translatable(heroType.translationKey()),
                result.newLevel()), true);
        level.playSound(null, owner.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS,
                0.65F, Math.min(1.8F, 0.95F + result.newLevel() * 0.02F));
    }

    private record Participation(UUID echoUuid, long generation, UUID summonerUuid,
                                 long lastParticipationTick) {
    }
}
