package com.yuriscat.echowarrior.compat.item;

import com.yuriscat.echowarrior.item.EchoGearConfig;

import com.yuriscat.echowarrior.compat.ModContent1201;
import com.yuriscat.echowarrior.compat.ModDamageTypes1201;
import com.yuriscat.echowarrior.compat.binding.EchoBindingSystem1201;
import com.yuriscat.echowarrior.compat.entity.EchoWarriorEntity1201;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.projectile.Projectile;

import java.util.List;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;

/** Accessory percentages share the current base attribute; armor remains additive. */
public final class EchoAccessorySystem1201 {
    private static final ResourceLocation ATTACK_ID = ModContent1201.id("accessory_attack");
    private static final ResourceLocation ARMOR_ID = ModContent1201.id("accessory_armor");
    private static final ResourceLocation HEALTH_ID = ModContent1201.id("accessory_health");
    private static final ResourceLocation SPEED_ID = ModContent1201.id("accessory_speed");
    private static final ResourceLocation WATER_SPEED_ID = ModContent1201.id("accessory_water_speed");
    private static final ResourceLocation KNOCKBACK_ID = ModContent1201.id("accessory_knockback_resistance");
    private static final int DAY_NIGHT_HEAL_INTERVAL_TICKS = 50;
    private static final Map<AttackWindow, Boolean> CRITICAL_WINDOWS = new HashMap<>();
    private static final Map<AttackWindow, Boolean> HEAL_WINDOWS = new HashMap<>();

    private static List<ItemStack> containerItems(SimpleContainer contents) {
        return java.util.stream.IntStream.range(0, contents.getContainerSize()).mapToObj(contents::getItem).toList();
    }

    private EchoAccessorySystem1201() {
    }

    public static void apply(EchoWarriorEntity1201 echo) {
        apply(echo, installedAccessories(echo));
    }

    public static void apply(EchoWarriorEntity1201 echo, List<ItemStack> accessories) {
        LivingEntity living = echo.livingEntity();
        float previousHealth = living.getHealth();
        applyModifier(living.getAttribute(Attributes.ATTACK_DAMAGE), ATTACK_ID, attackBonus(accessories, living.getAttributeBaseValue(Attributes.ATTACK_DAMAGE)),
                AttributeModifier.Operation.ADDITION);
        applyModifier(living.getAttribute(Attributes.ARMOR), ARMOR_ID, armorBonus(accessories),
                AttributeModifier.Operation.ADDITION);
        applyModifier(living.getAttribute(Attributes.MAX_HEALTH), HEALTH_ID, maximumHealthBonus(accessories, living.getAttributeBaseValue(Attributes.MAX_HEALTH)),
                AttributeModifier.Operation.ADDITION);
        applyModifier(living.getAttribute(Attributes.KNOCKBACK_RESISTANCE), KNOCKBACK_ID,
                contains(accessories, ModContent1201.VIKING_CLOAK_PIN_ACCESSORY) ? 0.30 * EchoGearConfig.get().accessories() : 0, AttributeModifier.Operation.ADDITION);
        applyModifier(living.getAttribute(Attributes.MOVEMENT_SPEED), SPEED_ID, movementMultiplier(accessories) - 1.0,
                AttributeModifier.Operation.MULTIPLY_BASE);
        living.setHealth(Math.min(previousHealth, living.getMaxHealth()));
    }

    private static float scaled(float bonus) { return (float)(bonus * EchoGearConfig.get().accessories()); }
    public static float periodicHealAmount(float maximumHealth) { return scaled(1.0F + maximumHealth * 0.01F); }

    public static float bloodPactHealAmount(float maximumHealth) { return scaled(2.0F + maximumHealth * 0.05F); }

    private static void applyModifier(AttributeInstance attribute, ResourceLocation id, double amount,
                                      AttributeModifier.Operation operation) {
        if (attribute == null) return;
        attribute.removeModifier(com.yuriscat.echowarrior.compat.LegacyAttributes1201.id(id));
        if (Math.abs(amount) > 1.0E-6) attribute.addTransientModifier(com.yuriscat.echowarrior.compat.LegacyAttributes1201.create(id, amount, operation));
    }

    public static void tickLevel(ServerLevel level) {
        long now = level.getGameTime();
        VikingAccessoryCombat1201.flushLightning(level);
        CRITICAL_WINDOWS.keySet().removeIf(key -> key.tick < now - 2L);
        HEAL_WINDOWS.keySet().removeIf(key -> key.tick < now - 2L);
        for (Entity entity : level.getAllEntities()) {
            if (!(entity instanceof EchoWarriorEntity1201 echo) || !echo.livingEntity().isAlive()) continue;
            LivingEntity living = echo.livingEntity();
            List<ItemStack> accessories = installedAccessories(echo);
            applyModifier(living.getAttribute(Attributes.MOVEMENT_SPEED), WATER_SPEED_ID,
                    contains(accessories, ModContent1201.TOMATO_FISH_ACCESSORY) && living.isInWater() ? 0.50 * EchoGearConfig.get().accessories() : 0.0,
                    AttributeModifier.Operation.MULTIPLY_BASE);
            tickPeriodicHealing(level, living, accessories, now, level.getDayTime());
        }
    }

    static void tickPeriodicHealing(ServerLevel level, LivingEntity living, List<ItemStack> accessories,
                                    long now, long dayTime) {
        if (!level.dimensionType().hasSkyLight()) return;
        boolean day = Math.floorMod(dayTime, 24000L) < 13000L;
        boolean active = day && contains(accessories, ModContent1201.SUNWHEEL_GARLAND_ACCESSORY)
                || !day && contains(accessories, ModContent1201.MOONDEW_BOTTLE_ACCESSORY);
        if (active) tryPeriodicHeal(level, living, now);
    }

    private static void tryPeriodicHeal(ServerLevel level, LivingEntity living, long now) {
        long phase = Math.floorMod(living.getUUID().getLeastSignificantBits(), (long)DAY_NIGHT_HEAL_INTERVAL_TICKS);
        if (Math.floorMod(now, (long)DAY_NIGHT_HEAL_INTERVAL_TICKS) != phase
                || living.getHealth() >= living.getMaxHealth()) return;
        float before = living.getHealth();
        living.heal(periodicHealAmount(living.getMaxHealth()));
        if (living.getHealth() > before) level.sendParticles(ParticleTypes.HEART,
                living.getX(), living.getY() + living.getBbHeight() * 0.75, living.getZ(),
                2, 0.22, 0.15, 0.22, 0.01);
    }

    public static List<ItemStack> installedAccessories(EchoWarriorEntity1201 echo) {
        LivingEntity living = echo.livingEntity();
        if (!(living.level() instanceof ServerLevel level) || echo.getSummonerId() == null) return List.of();
        return EchoBindingSystem1201.accessories(level, echo.getSummonerId());
    }

    public static boolean has(EchoWarriorEntity1201 echo, Item item) {
        return contains(installedAccessories(echo), item);
    }
    public static boolean has(List<ItemStack> accessories, Item item) { return contains(accessories, item); }

    /** Applies direct-attack critical damage before vanilla armor mitigation. */
    public static float modifyOutgoingDamage(LivingEntity victim, ServerLevel level, DamageSource source, float amount) {
        EchoWarriorEntity1201 echo = resolveAttackingEcho(source);
        if (echo != null && isDirectAttack(source, echo) && has(echo, ModContent1201.VIKING_OATH_ARM_RING_ACCESSORY)
                && VikingAccessoryCombat1201.isOathTarget(echo, victim)) amount *= 1.0F + scaled(0.30F);
        if (echo == null || amount <= 0.0F || !has(echo, ModContent1201.CRACK_RING_HAMMER_CHARM_ACCESSORY)
                || !isDirectAttack(source, echo)) return amount;
        AttackWindow window = attackWindow(echo, source, level.getGameTime());
        boolean critical = CRITICAL_WINDOWS.computeIfAbsent(window,
                ignored -> echo.livingEntity().getRandom().nextFloat() < 0.30F);
        if (!critical) return amount;
        if (window.feedback.compareAndSet(false, true)) {
            level.playSound(null, victim.blockPosition(), SoundEvents.PLAYER_ATTACK_CRIT,
                    SoundSource.PLAYERS, 0.9F, 0.95F + level.getRandom().nextFloat() * 0.12F);
            level.sendParticles(ParticleTypes.CRIT, victim.getX(), victim.getY() + victim.getBbHeight() * 0.55,
                    victim.getZ(), 12, 0.25, 0.35, 0.25, 0.2);
        }
        return amount * (1.0F + scaled(1.0F));
    }

    /** Cancels eligible hits when the substitute-doll dodge succeeds. */
    public static boolean allowDamage(LivingEntity victim, DamageSource source, float amount) {
        if (!(victim instanceof EchoWarriorEntity1201 echo) || amount <= 0.0F
                || !has(echo, ModContent1201.SUBSTITUTE_DOLL_ACCESSORY) || !isDodgeEligible(source)) return true;
        if (victim.getRandom().nextFloat() >= 0.10F) return true;
        echo.onAccessoryDodge(source);
        return false;
    }

    /** Heals an attacking echo once per attack window when the blood-fang proc succeeds. */
    public static void afterDamage(LivingEntity victim, DamageSource source, float damageTaken, boolean blocked) {
        if (blocked || damageTaken <= 0.0F) return;
        EchoWarriorEntity1201 echo = resolveAttackingEcho(source);
        if (echo == null || !has(echo, ModContent1201.BLOOD_PACT_FANG_ACCESSORY)
                || !isDirectAttack(source, echo)) return;
        AttackWindow window = attackWindow(echo, source, echo.livingEntity().level().getGameTime());
        if (HEAL_WINDOWS.putIfAbsent(window, Boolean.TRUE) != null) return;
        if (echo.livingEntity().getRandom().nextFloat() < 0.30F) echo.livingEntity().heal(bloodPactHealAmount(echo.livingEntity().getMaxHealth()));
    }

    public static boolean isDirectAttack(DamageSource source, EchoWarriorEntity1201 echo) {
        if (source.is(ModDamageTypes1201.VIKING_CHAIN_LIGHTNING) || source.is(ModDamageTypes1201.QUETZALCOATL_CURSE)
                || source.is(ModDamageTypes1201.SPIKED_ARMOR_REFLECTION)
                || source.is(ModDamageTypes1201.BLEEDING)
                || source.is(ModDamageTypes1201.OBSIDIAN_WOUND)
                || source.is(DamageTypeTags.IS_EXPLOSION)) return false;
        Entity direct = source.getDirectEntity();
        if (direct == echo.livingEntity()) return true;
        return direct instanceof Projectile projectile && projectile.getOwner() == echo.livingEntity();
    }

    private static boolean isDodgeEligible(DamageSource source) {
        return !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)
                && !source.is(DamageTypes.IN_FIRE)
                && !source.is(DamageTypes.ON_FIRE) && !source.is(DamageTypes.LAVA)
                && !source.is(DamageTypes.HOT_FLOOR) && !source.is(DamageTypes.IN_WALL)
                && !source.is(DamageTypes.CRAMMING) && !source.is(DamageTypes.DROWN)
                && !source.is(DamageTypes.STARVE) && !source.is(DamageTypes.FALL)
                && !source.is(DamageTypes.FLY_INTO_WALL) && !source.is(DamageTypes.FELL_OUT_OF_WORLD)
                && !source.is(DamageTypes.MAGIC) && !source.is(DamageTypes.WITHER)
                && !source.is(DamageTypes.DRY_OUT) && !source.is(DamageTypes.FREEZE)
                && !source.is(DamageTypes.OUTSIDE_BORDER) && !source.is(DamageTypes.GENERIC_KILL)
                && !source.is(ModDamageTypes1201.BLEEDING) && !source.is(ModDamageTypes1201.OBSIDIAN_WOUND);
    }

    public static EchoWarriorEntity1201 resolveAttackingEcho(DamageSource source) {
        if (source.getEntity() instanceof EchoWarriorEntity1201 echo) return echo;
        if (source.getDirectEntity() instanceof Projectile projectile
                && projectile.getOwner() instanceof EchoWarriorEntity1201 echo) return echo;
        return null;
    }

    private static AttackWindow attackWindow(EchoWarriorEntity1201 echo, DamageSource source, long tick) {
        Entity direct = source.getDirectEntity();
        UUID directUuid = direct == null ? echo.livingEntity().getUUID() : direct.getUUID();
        AttackWindow probe = new AttackWindow(echo.livingEntity().getUUID(), directUuid, tick);
        for (AttackWindow existing : CRITICAL_WINDOWS.keySet()) if (existing.equals(probe)) return existing;
        for (AttackWindow existing : HEAL_WINDOWS.keySet()) if (existing.equals(probe)) return existing;
        return probe;
    }

    public static boolean canReflectTo(EchoWarriorEntity1201 echo, DamageSource source, LivingEntity attacker) {
        return source.getDirectEntity() == attacker && source.getEntity() == attacker
                && !source.is(DamageTypes.THORNS) && attacker.isAlive() && attacker != echo.livingEntity()
                && !attacker.getUUID().equals(echo.getOwnerUuid()) && echo.livingEntity().canAttack(attacker);
    }

    public static void reflectMeleeDamage(EchoWarriorEntity1201 echo, ServerLevel level,
                                          DamageSource source, float previousHealth) {
        float actualHealthDamage = previousHealth - echo.livingEntity().getHealth();
        if (actualHealthDamage <= 0.0F || source.is(ModDamageTypes1201.VIKING_CHAIN_LIGHTNING) || source.is(ModDamageTypes1201.SPIKED_ARMOR_REFLECTION)
                || source.is(DamageTypeTags.IS_PROJECTILE) || source.is(DamageTypeTags.IS_EXPLOSION)
                || source.is(DamageTypes.MAGIC) || source.is(DamageTypeTags.BYPASSES_ARMOR)) return;
        Entity attacker = source.getEntity();
        if (!(attacker instanceof LivingEntity livingAttacker) || !canReflectTo(echo, source, livingAttacker)
                || !has(echo, ModContent1201.SPIKED_ARMOR_ACCESSORY)) return;
        LivingEntity direct = echo.livingEntity();
        LivingEntity owner = echo.ownerEntity();
        livingAttacker.hurt(ModDamageTypes1201.source(level, ModDamageTypes1201.SPIKED_ARMOR_REFLECTION,
                direct, owner == null ? direct : owner), scaled(actualHealthDamage));
    }

    public static double proactiveRange(EchoWarriorEntity1201 echo, double base, boolean waiting) {
        return proactiveRange(installedAccessories(echo), base, waiting);
    }
    public static double proactiveRange(SimpleContainer contents, double base, boolean waiting) {
        return proactiveRange(containerItems(contents), base, waiting);
    }
    public static double proactiveRange(List<ItemStack> accessories, double base, boolean waiting) {
        double adjusted = contains(accessories, ModContent1201.BATTLE_BLINDFOLD_ACCESSORY) ? base * 0.25
                : contains(accessories, ModContent1201.HAWKEYE_LENS_ACCESSORY) ? base * 1.50 : base;
        return Math.max(0, Math.min(base + (adjusted - base) * EchoGearConfig.get().accessories(), waiting ? 8.0 : 32.0));
    }

    public static double attackBonus(SimpleContainer contents, double baseValue) { return attackBonus(containerItems(contents), baseValue); }
    public static double attackBonus(ItemStack summoner, double baseValue) { return attackBonus(EchoSummonerItem1201.accessoryStacks(summoner), baseValue); }
    public static double attackBonus(List<ItemStack> accessories, double baseValue) {
        double value = 0.0;
        if (contains(accessories, ModContent1201.BATTLE_WORN_WHETSTONE_ACCESSORY)) value += 0.2;
        if (contains(accessories, ModContent1201.MOUNTAIN_BURDEN_BLADE_ACCESSORY)) value += 0.4;
        if (contains(accessories, ModContent1201.FRACTURED_CRYSTAL_BLADE_ACCESSORY)) value += 0.4;
        if (contains(accessories, ModContent1201.TWIN_OATH_BADGE_ACCESSORY)) value += 0.1;
        if (contains(accessories, ModContent1201.BATTLE_BLINDFOLD_ACCESSORY)) value += 0.3;
        if (contains(accessories, ModContent1201.MEMORY_RITUAL_KNIFE_ACCESSORY)) value += 0.2;
        if (contains(accessories, ModContent1201.PEACEMAKER_ACCESSORY)) value -= 0.4;
        return baseValue * value * EchoGearConfig.get().accessories();
    }

    public static double armorBonus(SimpleContainer contents) { return armorBonus(containerItems(contents)); }
    public static double armorBonus(ItemStack summoner) { return armorBonus(EchoSummonerItem1201.accessoryStacks(summoner)); }
    public static double armorBonus(List<ItemStack> accessories) {
        double value = 0.0;
        if (contains(accessories, ModContent1201.PLATE_ARMOR_ACCESSORY)) value += 2.0;
        if (contains(accessories, ModContent1201.CHAINMAIL_ARMOR_ACCESSORY)) value += 4.0;
        if (contains(accessories, ModContent1201.SPIKED_ARMOR_ACCESSORY)) value += 1.0;
        if (contains(accessories, ModContent1201.FRACTURED_CRYSTAL_BLADE_ACCESSORY)) value -= 6.0;
        if (contains(accessories, ModContent1201.TWIN_OATH_BADGE_ACCESSORY)) value += 2.0;
        return value * EchoGearConfig.get().accessories();
    }

    public static double maximumHealthBonus(SimpleContainer contents, double baseValue) { return maximumHealthBonus(containerItems(contents), baseValue); }
    public static double maximumHealthBonus(ItemStack summoner, double baseValue) { return maximumHealthBonus(EchoSummonerItem1201.accessoryStacks(summoner), baseValue); }
    public static double maximumHealthBonus(List<ItemStack> accessories, double baseValue) {
        double value = 0.0;
        if (contains(accessories, ModContent1201.HEART_SPROUT_AMBER_ACCESSORY)) value += 0.2;
        if (contains(accessories, ModContent1201.FEAST_HAM_ACCESSORY)) value += 0.35;
        if (contains(accessories, ModContent1201.PEACEMAKER_ACCESSORY)) value += 0.6;
        if (contains(accessories, ModContent1201.HOLLOW_BIRD_BONE_ACCESSORY)) value -= 0.25;
        return baseValue * value * EchoGearConfig.get().accessories();
    }

    public static double movementMultiplier(SimpleContainer contents) { return movementMultiplier(containerItems(contents)); }
    public static double movementMultiplier(ItemStack summoner) { return movementMultiplier(EchoSummonerItem1201.accessoryStacks(summoner)); }
    public static double movementMultiplier(List<ItemStack> accessories) {
        double value = 1.0;
        if (contains(accessories, ModContent1201.CHAINMAIL_ARMOR_ACCESSORY)) value -= 0.15;
        if (contains(accessories, ModContent1201.MOUNTAIN_BURDEN_BLADE_ACCESSORY)) value -= 0.20;
        if (contains(accessories, ModContent1201.FEAST_HAM_ACCESSORY)) value -= 0.15;
        if (contains(accessories, ModContent1201.WINDCHASER_FEATHER_ACCESSORY)) value += 0.10;
        if (contains(accessories, ModContent1201.HOLLOW_BIRD_BONE_ACCESSORY)) value += 0.20;
        return Math.max(0.25, 1 + (value - 1) * EchoGearConfig.get().accessories());
    }

    public static int worldExperienceReward(int base, boolean boosted) {
        if (base <= 0) return 0;
        return Math.max(1, boosted ? Math.round(base * 1.5F) : base);
    }
    public static int growthExperienceReward(int base, boolean boosted) {
        if (base <= 0) return 0;
        return Math.max(1, boosted ? Math.round(base * 1.5F) : base);
    }
    public static float victorHealAmount(float decoratedMaximumHealth) {
        return Math.max(0.0F, decoratedMaximumHealth * 0.10F);
    }

    static boolean contains(List<ItemStack> accessories, Item item) {
        return accessories.stream().anyMatch(stack -> stack.is(item));
    }

    private static final class AttackWindow {
        private final UUID echo;
        private final UUID direct;
        private final long tick;
        private final AtomicBoolean feedback = new AtomicBoolean();

        private AttackWindow(UUID echo, UUID direct, long tick) {
            this.echo = echo;
            this.direct = direct;
            this.tick = tick;
        }

        @Override public boolean equals(Object other) {
            return other instanceof AttackWindow window && tick == window.tick
                    && echo.equals(window.echo) && direct.equals(window.direct);
        }

        @Override public int hashCode() { return java.util.Objects.hash(echo, direct, tick); }
    }
}
