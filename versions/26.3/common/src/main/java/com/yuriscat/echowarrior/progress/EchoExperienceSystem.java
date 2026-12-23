package com.yuriscat.echowarrior.progress;

import com.yuriscat.echowarrior.ModItems;
import com.yuriscat.echowarrior.binding.EchoBindingSystem;
import com.yuriscat.echowarrior.config.TunerConfig;
import com.yuriscat.echowarrior.entity.EchoWarriorEntity;
import com.yuriscat.echowarrior.item.EchoAccessorySystem;
import com.yuriscat.echowarrior.item.EchoHeroType;
import com.yuriscat.echowarrior.item.EchoRelicItem;
import com.yuriscat.echowarrior.item.EchoRelicProgress;
import com.yuriscat.echowarrior.item.EchoRelicState;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.gamerules.GameRules;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

public final class EchoExperienceSystem {
	private static final long CREDIT_WINDOW_TICKS = 20L * 10L;
	private static final Map<LivingEntity, Participation> LAST_ECHO_CREDIT = new WeakHashMap<>();
	private static final Map<LivingEntity, Map<UUID, Participation>> ASSISTS = new WeakHashMap<>();

	private EchoExperienceSystem() {
	}

	public static void initialize() {
	}

	// Called only after health or absorption actually decreased. Fatal hits are resolved
	// directly from the death source, even when a loader skips its after-damage event.
	public static void recordDamage(LivingEntity victim, DamageSource source) {
		if (!victim.isAlive()) return;
		EchoWarriorEntity echo = EchoAccessorySystem.resolveAttackingEcho(source);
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
		var binding = EchoBindingSystem.binding(level, hit.summonerUuid());
		return binding != null && binding.active() && binding.generation() == hit.generation()
				&& hit.echoUuid().equals(binding.entityId());
	}

	private static Participation killCredit(ServerLevel level, LivingEntity victim, DamageSource source) {
		Participation lastHit = LAST_ECHO_CREDIT.remove(victim);
		EchoWarriorEntity direct = EchoAccessorySystem.resolveAttackingEcho(source);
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
				&& level.getGameRules().get(GameRules.MOB_DROPS);
		if (assists != null) {
			if (!canDrop || !TunerConfig.enabled("assistXP") || victim instanceof ServerPlayer
					|| victim instanceof EchoWarriorEntity) {
				assists.clear();
			} else {
				assists.values().removeIf(hit -> !eligibleAssist(level, hit, credit));
			}
		}
		if (credit == null && (assists == null || assists.isEmpty())) return;
		EchoWarriorEntity echo = credit == null ? null
				: EchoBindingSystem.findLoadedSpirit(level.getServer(), credit.summonerUuid());
		// Some mobs roll a random reward or even mutate it on every read (baby zombies).
		// Reuse the actual world drop, including zero. Only roll when vanilla skipped it.
		int reward = droppedXp >= 0 ? droppedXp : victim.getExperienceReward(level,
				echo == null ? source.getEntity() : echo.livingEntity());
		if (reward > 0 && assists != null) {
			for (Participation hit : assists.values()) {
				awardExperience(level, hit, scaledReward(reward,
						hasAccessory(level, hit.summonerUuid(), ModItems.TRAINING_NOTES_ACCESSORY)));
			}
		}
		if (credit == null) return;

		if (echo != null && EchoAccessorySystem.has(echo, ModItems.VICTORS_LAUREL_ACCESSORY)) {
			echo.livingEntity().heal(echo.livingEntity().getMaxHealth() * 0.10F);
		}
		if (hasAccessory(level, credit.summonerUuid(), ModItems.MEMORY_RITUAL_KNIFE_ACCESSORY)
				&& victim.getRandom().nextFloat() < 0.005F) {
			ItemStack legacy = new ItemStack(switch (victim.getRandom().nextInt(5)) {
				case 0 -> ModItems.COURAGE_LEGACY;
				case 1 -> ModItems.FORTITUDE_LEGACY;
				case 2 -> ModItems.PURITY_LEGACY;
				case 3 -> ModItems.WISDOM_LEGACY;
				default -> ModItems.CRAFT_LEGACY;
			});
			level.addFreshEntity(new ItemEntity(level, victim.getX(), victim.getY() + 0.35, victim.getZ(), legacy));
		}

		if (reward <= 0) return;
		if (canDrop) {
			int worldReward = scaledReward(reward,
					hasAccessory(level, credit.summonerUuid(), ModItems.LIGHT_GATHERING_MAGNET_ACCESSORY));
			int extra = worldReward - Math.max(0, droppedXp);
			if (extra > 0) ExperienceOrb.award(level, victim.position(), extra);
		}
		int growthReward = scaledReward(reward,
				hasAccessory(level, credit.summonerUuid(), ModItems.TRAINING_NOTES_ACCESSORY));
		awardExperience(level, credit, growthReward);
	}

	private static boolean eligibleAssist(ServerLevel level, Participation hit, Participation killer) {
		if (killer != null && killer.summonerUuid().equals(hit.summonerUuid())) return false;
		if (level.getGameTime() - hit.lastParticipationTick() > CREDIT_WINDOW_TICKS || !currentSummon(level, hit)) return false;
		var echo = EchoBindingSystem.findLoadedSpirit(level.getServer(), hit.summonerUuid());
		return echo != null && echo.livingEntity().isAlive() && echo.livingEntity().getUUID().equals(hit.echoUuid());
	}

	private static int scaledReward(int base, boolean boosted) {
		return Math.max(1, boosted ? Math.round(base * 1.5F) : base);
	}

	private static boolean hasAccessory(ServerLevel level, UUID summonerUuid, net.minecraft.world.item.Item item) {
		return EchoBindingSystem.accessories(level, summonerUuid).stream().anyMatch(stack -> stack.is(item));
	}

	private static Participation participationFor(EchoWarriorEntity echo) {
		LivingEntity echoEntity = echo.livingEntity();
		if (!(echoEntity.level() instanceof ServerLevel level)) return null;
		UUID ownerUuid = echo.getOwnerUuid();
		UUID summonerUuid = echo.getSummonerUuid();
		return ownerUuid == null || summonerUuid == null ? null : new Participation(
				echoEntity.getUUID(), echo.getBindingGeneration(), summonerUuid, level.getGameTime());
	}

	private static void awardExperience(ServerLevel level, Participation participation, int amount) {
		ItemStack relic = EchoBindingSystem.relic(level, participation.summonerUuid());
		if (!(relic.getItem() instanceof EchoRelicItem)) {
			return;
		}
		amount = EchoRelicState.addWiseGrowthExperience(relic, amount);
		EchoWarriorEntity echo = EchoBindingSystem.findLoadedSpirit(level.getServer(), participation.summonerUuid());
		if (echo instanceof com.yuriscat.echowarrior.entity.EquippedEchoMob equipped
				&& echo.getBindingGeneration() == participation.generation() && equipped.isAlive()
				&& equipped.getUUID().equals(participation.echoUuid())) amount = equipped.mendGear(amount);

		EchoRelicProgress.ProgressResult result = EchoRelicProgress.addExperience(relic, amount);
		EchoBindingSystem.persistRelic(level, participation.summonerUuid(), relic);

		if (result.levelsGained() <= 0) {
			return;
		}
		if (echo != null && echo.livingEntity().isAlive()) {
			applyRelicProgress(echo, relic, true);
		}
		UUID controllerId = EchoBindingSystem.controllerId(level, participation.summonerUuid());
		ServerPlayer owner = controllerId == null ? null : level.getServer().getPlayerList().getPlayer(controllerId);
		if (owner == null) return;
		EchoHeroType heroType = EchoHeroType.fromRelic(relic);
		owner.sendOverlayMessage(Component.translatable(
				"message.echo_warrior.relic.level_up",
				Component.translatable(heroType.nameTranslationKey()),
				result.newLevel()
		));
		level.playSound(
				null,
				owner.blockPosition(),
				SoundEvents.PLAYER_LEVELUP,
				SoundSource.PLAYERS,
				0.65F,
				Math.min(1.8F, 0.95F + result.newLevel() * 0.02F)
		);
	}

	public static void applyRelicProgress(EchoWarriorEntity echo, ItemStack relic, boolean preserveHealthGain) {
		LivingEntity entity = echo.livingEntity();
		double newMaximumHealth = EchoRelicState.maximumHealth(relic);
		AttributeInstance maximumHealth = entity.getAttribute(Attributes.MAX_HEALTH);
		AttributeInstance attackDamage = entity.getAttribute(Attributes.ATTACK_DAMAGE);
		double oldBaseMaximumHealth = maximumHealth == null ? newMaximumHealth : maximumHealth.getBaseValue();
		if (maximumHealth != null) {
			maximumHealth.setBaseValue(newMaximumHealth);
		}
		if (attackDamage != null) {
			attackDamage.setBaseValue(EchoRelicState.attackDamage(relic));
		}
		echo.applyRelicState(relic, false);
		if (preserveHealthGain) {
			float gained = (float)Math.max(0.0, newMaximumHealth - oldBaseMaximumHealth);
			entity.setHealth(Math.min(entity.getMaxHealth(), entity.getHealth() + gained));
		} else {
			entity.setHealth(entity.getMaxHealth());
		}
	}

	private record Participation(
			UUID echoUuid,
			long generation,
			UUID summonerUuid,
			long lastParticipationTick
	) {
	}
}
