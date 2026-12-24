package com.yuriscat.echowarrior.compat.menu;

import com.yuriscat.echowarrior.compat.EchoHeroType1211;
import com.yuriscat.echowarrior.compat.ModContent1211;
import com.yuriscat.echowarrior.compat.item.EchoGear1211;
import com.yuriscat.echowarrior.item.EchoGearConfig;
import net.minecraft.world.entity.ai.attributes.Attributes;
import com.yuriscat.echowarrior.compat.binding.EchoBindingSavedData1211;
import com.yuriscat.echowarrior.compat.binding.EchoBindingSystem1211;
import com.yuriscat.echowarrior.compat.item.EchoRelicItem1211;
import com.yuriscat.echowarrior.compat.item.EchoAccessorySystem1211;
import com.yuriscat.echowarrior.compat.item.EchoSummonerAccessory1211;
import com.yuriscat.echowarrior.compat.item.EchoRelicProgress1211;
import com.yuriscat.echowarrior.compat.item.EchoRelicState1211;
import com.yuriscat.echowarrior.compat.item.EchoTalentSystem1211;
import com.yuriscat.echowarrior.compat.item.EchoSummonerItem1211;
import com.yuriscat.echowarrior.compat.item.SummonerFuel1211;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;

import java.util.UUID;

public final class SummonerMenu1211 extends AbstractContainerMenu {
    public static final int MODULE_SLOT_COUNT = 6;
    public static final int FUEL_SLOT = 6;
    public static final int RELIC_SLOT = 7;
    public static final int CUSTOM_SLOT_COUNT = EchoGear1211.END;
    public static final int BUTTON_LOOK = 51;
    private final DataSlot gearLook = DataSlot.standalone();
    private final WideDataSlot1211[] gearPercent = {new WideDataSlot1211(), new WideDataSlot1211(), new WideDataSlot1211()};
    public static final int BUTTON_SUMMON_OR_DISMISS = 0;
    public static final int BUTTON_ACTIVITY_START = 10;
    public static final int BUTTON_ALERT_START = 20;
    public static final int BUTTON_ASSIST_START = 40;
    public static final int BUTTON_SKILL_START = 30;
    public static final int ACTION_SUMMONED = 1;
    public static final int ACTION_DISMISSED = 2;
    public static final int ACTION_NO_RELIC = 3;
    public static final int ACTION_INVALID_SUMMONER = 4;
    public static final int ACTION_CREATE_FAILED = 5;
    public static final int ACTION_NOT_ENOUGH_FUEL = 6;
    public static final int ACTION_NO_SAFE_POSITION = 7;
    public static final int ACTION_MODE_CHANGED = 8;
    public static final int ACTION_SKILL_CHANGED = 9;
    public static final int ACTION_FUEL_ROTTEN_FLESH = 11;
    public static final int ACTION_FUEL_SOUL_SAND = 12;
    public static final int ACTION_LIMIT_REACHED = 13;
    public static final int ACTION_STALE_STATE = 14;
    public static final int ACTION_RESPAWN_WAIT = 15;
    private final WideDataSlot1211 respawnWait = new WideDataSlot1211();
    public int respawnWait() { return this.respawnWait.get(); }
    private static final int PLAYER_SLOT_START = CUSTOM_SLOT_COUNT;
    private static final int PLAYER_SLOT_END = PLAYER_SLOT_START + Inventory.INVENTORY_SIZE;
    // The authored GUI has a 28-pixel step between the third and fourth slots.
    private static final int[] MODULE_SLOT_X = {28, 57, 86, 114, 143, 172};

    private final Player owner;
    private final int sourceInventorySlot;
    private final UUID summonerId;
    private final SimpleContainer summonerContainer;
    private final WideDataSlot1211 fuelAmount = new WideDataSlot1211();
    private final DataSlot spiritPresent = DataSlot.standalone();
    private final DataSlot actionFeedback = DataSlot.standalone();
    private final LongDataSlot1211 spiritHealth = new LongDataSlot1211();
    private final LongDataSlot1211 spiritMaximumHealth = new LongDataSlot1211();
    private final DataSlot activityMode = DataSlot.standalone();
    private final DataSlot alertMode = DataSlot.standalone();
    private final DataSlot vikingRage = DataSlot.standalone();
    private final DataSlot vikingEnraged = DataSlot.standalone();
    private final DataSlot vikingHookRemaining = DataSlot.standalone();
    private final DataSlot vikingRushRemaining = DataSlot.standalone();
    private final DataSlot assistMode = DataSlot.standalone();
    private final WideDataSlot1211 skillAttackSnapshot = new WideDataSlot1211();
    private final DataSlot enabledSkills = DataSlot.standalone();
    private final DataSlot shieldCharges = DataSlot.standalone();
    private final DataSlot activeSkillMaximumCharges = DataSlot.standalone();
    private final DataSlot shieldChargeProgress = DataSlot.standalone();
    private final DataSlot legionCooldownTicks = DataSlot.standalone();
    private final DataSlot legionActive = DataSlot.standalone();
    private final DataSlot formationActive = DataSlot.standalone();
    private final WideDataSlot1211 relicLevel = new WideDataSlot1211();
    private final WideDataSlot1211 relicExperience = new WideDataSlot1211();
    private final WideDataSlot1211 relicExperienceNeeded = new WideDataSlot1211();
    private final LongDataSlot1211 spiritAttackDamage = new LongDataSlot1211();
    private final LongDataSlot1211 spiritArmor = new LongDataSlot1211();
    private final WideDataSlot1211 spiritMovement = new WideDataSlot1211();
    private final WideDataSlot1211 spiritAttackSpeed = new WideDataSlot1211();
    private final DataSlot summonCostPercent = DataSlot.standalone();
    private final DataSlot spiritAlertRange = DataSlot.standalone();
    private final DataSlot traitMaskLow = DataSlot.standalone();
    private final DataSlot traitMaskHigh = DataSlot.standalone();
    private final DataSlot biomeAffinity = DataSlot.standalone();
    private final DataSlot heroType = DataSlot.standalone();
    private final DataSlot skillCount = DataSlot.standalone();
    private final DataSlot egyptianArrowMode = DataSlot.standalone();
    private boolean loading;
    private int actionSequence;
    private long observedStateRevision = -1L;

    public SummonerMenu1211(int containerId, Inventory inventory) {
        this(containerId, inventory, -1, ItemStack.EMPTY);
    }

    public SummonerMenu1211(int containerId, Inventory inventory, int sourceInventorySlot, ItemStack summoner) {
        super(ModContent1211.SUMMONER_MENU, containerId);
        this.owner = inventory.player;
        this.sourceInventorySlot = sourceInventorySlot;
        this.summonerId = summoner.is(ModContent1211.ECHO_SUMMONER)
                ? EchoSummonerItem1211.getOrCreateSummonerId(summoner)
                : null;
        if (this.owner instanceof ServerPlayer player && this.summonerId != null) {
            this.observedStateRevision = EchoBindingSystem1211.synchronize(
                    (net.minecraft.server.level.ServerLevel)player.level(), summoner).stateRevision();
        }
        this.summonerContainer = new SimpleContainer(CUSTOM_SLOT_COUNT) {
            @Override
            public void setChanged() {
                super.setChanged();
                SummonerMenu1211.this.saveContents();
            }
        };
        this.loading = true;
        summoner.getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY)
                .copyInto(this.summonerContainer.getItems());
        this.loading = false;

        for (int index = 0; index < MODULE_SLOT_COUNT; index++) {
            int accessorySlot = index;
            this.addSlot(new Slot(this.summonerContainer, index, MODULE_SLOT_X[index], 94) {
                @Override public boolean mayPlace(ItemStack stack) {
                    return EchoSummonerAccessory1211.canInstall(
                            stack, SummonerMenu1211.this.sourceStack(), accessorySlot,
                            SummonerMenu1211.this.summonerContainer);
                }
                @Override public int getMaxStackSize() { return 1; }
            });
        }
        this.addSlot(new Slot(this.summonerContainer, FUEL_SLOT, 199, 172) {
            @Override public boolean mayPlace(ItemStack stack) { return SummonerFuel1211.isFuel(stack); }
        });
        this.addSlot(new Slot(this.summonerContainer, RELIC_SLOT, 237, 172) {
            @Override public boolean mayPlace(ItemStack stack) { return stack.getItem() instanceof EchoRelicItem1211; }
            @Override public int getMaxStackSize() { return 1; }
        });

        for (int i = 0; i < EchoGear1211.SLOTS.length; i++) {
            int index = EchoGear1211.START + i;
            this.addSlot(new Slot(this.summonerContainer, index, 6, EchoGear1211.SLOT_Y[i]) {
                @Override public boolean mayPlace(ItemStack stack) { return EchoGear1211.slot(stack) == index; }
                @Override public int getMaxStackSize() { return 1; }
            });
        }
        for (int row = 0; row < 3; row++) {
            for (int column = 0; column < 9; column++) {
                int inventorySlot = 9 + row * 9 + column;
                this.addSlot(playerSlot(inventory, inventorySlot, 28 + column * 18, 120 + row * 18));
            }
        }
        for (int column = 0; column < 9; column++) {
            this.addSlot(playerSlot(inventory, column, 28 + column * 18, 177));
        }

        this.fuelAmount.register(this::addDataSlot);
        this.addDataSlot(this.spiritPresent);
        this.addDataSlot(this.actionFeedback);
        this.spiritHealth.register(this::addDataSlot);
        this.spiritMaximumHealth.register(this::addDataSlot);
        this.addDataSlot(this.activityMode);
        this.addDataSlot(this.alertMode);
        this.addDataSlot(this.assistMode);
        this.addDataSlot(this.vikingRage);
        this.addDataSlot(this.vikingEnraged);
        this.addDataSlot(this.vikingHookRemaining);
        this.addDataSlot(this.vikingRushRemaining);
        this.skillAttackSnapshot.register(this::addDataSlot);
        this.addDataSlot(this.enabledSkills);
        this.addDataSlot(this.shieldCharges);
        this.addDataSlot(this.activeSkillMaximumCharges);
        this.addDataSlot(this.shieldChargeProgress);
        this.addDataSlot(this.legionCooldownTicks);
        this.addDataSlot(this.legionActive);
        this.addDataSlot(this.formationActive);
        this.relicLevel.register(this::addDataSlot);
        this.relicExperience.register(this::addDataSlot);
        this.relicExperienceNeeded.register(this::addDataSlot);
        this.spiritAttackDamage.register(this::addDataSlot);
        this.spiritArmor.register(this::addDataSlot);
        this.spiritMovement.register(this::addDataSlot);
        this.spiritAttackSpeed.register(this::addDataSlot);
        this.addDataSlot(this.summonCostPercent);
        this.respawnWait.register(this::addDataSlot);
        this.addDataSlot(this.spiritAlertRange);
        this.addDataSlot(this.traitMaskLow);
        this.addDataSlot(this.traitMaskHigh);
        this.addDataSlot(this.biomeAffinity);
        this.addDataSlot(this.heroType);
        this.addDataSlot(this.skillCount);
        this.addDataSlot(this.egyptianArrowMode);
        this.addDataSlot(gearLook);
        for (WideDataSlot1211 value : gearPercent) value.register(this::addDataSlot);
        refreshData();
    }

    private Slot playerSlot(Inventory inventory, int inventorySlot, int x, int y) {
        return inventorySlot == this.sourceInventorySlot
                ? new LockedSlot(inventory, inventorySlot, x, y)
                : new Slot(inventory, inventorySlot, x, y);
    }

    public boolean matches(ItemStack stack) {
        return this.summonerId != null && this.summonerId.equals(EchoSummonerItem1211.getSummonerId(stack));
    }

    public int fuelAmount() { return this.fuelAmount.get(); }
    public boolean spiritPresent() { return this.spiritPresent.get() != 0; }
    public int actionFeedbackValue() { return this.actionFeedback.get(); }
    public long spiritHealth() { return this.spiritHealth.get(); }
    public int vikingRage() { return vikingRage.get(); }
    public boolean vikingEnraged() { return vikingEnraged.get() != 0; }
    public float vikingCooldownProgress(int skill) {
        return com.yuriscat.echowarrior.compat.entity.VikingBerserkerEchoEntity1211.SkillStatus.cooldownProgress(skill,vikingHookRemaining.get(),vikingRushRemaining.get());
    }
    public long spiritMaximumHealth() { return this.spiritMaximumHealth.get(); }
    public int activityMode() { return this.activityMode.get(); }
    public int alertMode() { return this.alertMode.get(); }
    public int assistMode() { return this.assistMode.get(); }
    public double skillAttackDamage() { return Float.intBitsToFloat(this.skillAttackSnapshot.get()); }
    public int enabledSkills() { return this.enabledSkills.get(); }
    public int shieldCharges() { return this.shieldCharges.get(); }
    public int activeSkillMaximumCharges() { return this.activeSkillMaximumCharges.get(); }
    public int shieldChargeProgress() { return this.shieldChargeProgress.get(); }
    public int legionCooldownTicks() { return this.legionCooldownTicks.get(); }
    public boolean legionActive() { return this.legionActive.get() != 0; }
    public boolean formationActive() { return this.formationActive.get() != 0; }
    public int relicLevel() { return this.relicLevel.get(); }
    public int relicExperience() { return this.relicExperience.get(); }
    public int relicExperienceNeeded() { return this.relicExperienceNeeded.get(); }
    public static int experienceBarWidth(int level, int experience, int needed) {
        if (level >= EchoRelicProgress1211.maxLevel()) return 160;
        return needed <= 0 ? 0 : (int)Math.max(0, Math.min(160, Math.round(experience * 160.0 / needed)));
    }
    public long spiritAttackDamage() { return this.spiritAttackDamage.get(); }
    public long spiritArmor() { return this.spiritArmor.get(); }
    public int spiritMovement() { return this.spiritMovement.get(); }
    public int spiritAttackSpeed() { return this.spiritAttackSpeed.get(); }
    public int summonCostPercent() { return this.summonCostPercent.get(); }
    public int spiritAlertRange() { return this.spiritAlertRange.get(); }
    public double accessoryMaximumHealthChange() {
        return EchoAccessorySystem1211.maximumHealthBonus(this.summonerContainer, EchoRelicState1211.maximumHealth(this.summonerContainer.getItem(7)));
    }
    public double accessoryArmorChange() { return EchoAccessorySystem1211.armorBonus(this.summonerContainer); }
    public double accessoryMovementChange() {
        return EchoAccessorySystem1211.movementMultiplier(this.summonerContainer) - 1.0;
    }
    public double accessoryAlertRangeChange() { return this.spiritAlertRange() - 16.0; }
    public int traitMask() {
        return this.traitMaskLow.get() & 0xFFFF | (this.traitMaskHigh.get() & 0xFFFF) << 16;
    }
    public int biomeAffinity() { return this.biomeAffinity.get(); }
    public int heroType() { return this.heroType.get(); }
    public int skillCount() { return this.skillCount.get(); }
    public int gearLook() { return gearLook.get(); }
    public float gearPercent(int index) { return Float.intBitsToFloat(gearPercent[index].get()); }
    public ItemStack relicStackForProgress() { return this.summonerContainer.getItem(RELIC_SLOT); }
    public int egyptianArrowMode() { return this.egyptianArrowMode.get(); }

    @Override
    public void broadcastChanges() {
        if (this.owner instanceof ServerPlayer player) {
            reloadAuthoritativeStateIfChanged(player, false);
            if (this.owner.tickCount % 5 == 0) convertOneFuel(player);
        }
        refreshData();
        super.broadcastChanges();
    }

    private void convertOneFuel(ServerPlayer player) {
        ItemStack source = sourceStack();
        if (!source.is(ModContent1211.ECHO_SUMMONER) || !matches(source)) return;
        ItemStack fuel = this.summonerContainer.getItem(FUEL_SLOT);
        int value = SummonerFuel1211.value(fuel);
        var binding = EchoBindingSavedData1211.get(player.server).get(this.summonerId);
        if (binding == null || !SummonerFuel1211.fits(binding.fuel(), value)
                || !binding.claimFuelConversion(player.level().getGameTime())) return;
        boolean soul = SummonerFuel1211.soulParticles(fuel);
        fuel.shrink(1);
        EchoBindingSystem1211.addFuel((net.minecraft.server.level.ServerLevel)this.owner.level(), source, value);
        this.observedStateRevision = EchoBindingSystem1211.stateRevision(
                (net.minecraft.server.level.ServerLevel)this.owner.level(), this.summonerId);
        saveContents();
        reportAction(soul ? ACTION_FUEL_SOUL_SAND : ACTION_FUEL_ROTTEN_FLESH);
    }

    private void refreshData() {
        if (!(this.owner instanceof ServerPlayer player)) return;
        ItemStack source = sourceStack();
        if (!source.is(ModContent1211.ECHO_SUMMONER)) return;
        EchoBindingSavedData1211.Binding binding = EchoBindingSystem1211.synchronize(
                (net.minecraft.server.level.ServerLevel)player.level(), source);
        ItemStack loaded = binding.relic();
        if (loaded.getItem() instanceof EchoRelicItem1211 && EchoRelicState1211.relicId(loaded).isEmpty()) {
            EchoRelicState1211.ensureInitialized(loaded, player.getRandom(), player.level().getGameTime());
            EchoBindingSystem1211.persistRelic(player.serverLevel(), summonerId, loaded);
            EchoSummonerItem1211.setRelicStack(source, loaded);
        }
        this.observedStateRevision = binding.stateRevision();
        syncAuthoritativeRelic(binding);
        this.fuelAmount.set(SummonerFuel1211.amount(source));
        this.spiritPresent.set(binding.active() ? 1 : 0);
        var spirit = EchoBindingSystem1211.findLoaded(player.server, binding.spiritId());
        ItemStack relic = binding.relic();
        this.respawnWait.set(EchoBindingSystem1211.respawnWait(relic, player.level().getGameTime()));
        EchoHeroType1211 currentHero = EchoHeroType1211.fromRelic(relic);
        gearLook.set(binding.gearLook());
        var config = EchoGearConfig.get();
        gearPercent[0].set(Float.floatToIntBits((float)config.armorInheritance));
        gearPercent[1].set(Float.floatToIntBits((float)config.weaponDamageInheritance));
        gearPercent[2].set(Float.floatToIntBits((float)config.weaponSpeedInheritance));
        ItemStack weapon = this.summonerContainer.getItem(EchoGear1211.WEAPON);
        double gearDamage = relic.isEmpty() ? 0 : EchoGear1211.damage(weapon, EchoGear1211.archer(currentHero), EchoRelicState1211.attackDamage(relic))
                + EchoGear1211.armorBonus(this.summonerContainer, Attributes.ATTACK_DAMAGE, EchoRelicState1211.attackDamage(relic));
        this.spiritMaximumHealth.set(spirit == null ? Math.round(currentHero.maximumHealth())
                : Math.round((double)spirit.livingEntity().getMaxHealth()));
        long now = player.level().getGameTime();
        var viking = spirit instanceof com.yuriscat.echowarrior.compat.entity.VikingBerserkerEchoEntity1211 berserker ? berserker : null;
        var status = viking != null ? viking.skillStatus(now) : com.yuriscat.echowarrior.compat.entity.VikingBerserkerEchoEntity1211.SkillStatus.fromSnapshot(
                currentHero == EchoHeroType1211.VIKING_BERSERKER && binding.active() ? binding.migrationState() : new net.minecraft.nbt.CompoundTag(), now);
        this.vikingRage.set(status.rage());
        this.vikingEnraged.set(status.enraged() ? 1 : 0);
        this.vikingHookRemaining.set(status.hookRemaining());
        this.vikingRushRemaining.set(status.rushRemaining());
        this.activityMode.set(binding.activityMode());
        this.alertMode.set(binding.alertMode());
        this.assistMode.set(EchoRelicState1211.assistMode(relic).ordinal());
        this.skillAttackSnapshot.set(Float.floatToIntBits((float)(spirit != null ? spirit.skillTooltipAttackDamage()
                : Math.max(0.0, EchoRelicState1211.attackDamage(relic) + gearDamage + EchoAccessorySystem1211.attackBonus(this.summonerContainer, EchoRelicState1211.attackDamage(relic))))));
        this.enabledSkills.set(binding.enabledSkills());
        this.shieldCharges.set(EchoRelicState1211.activeSkillCharges(relic, now));
        this.activeSkillMaximumCharges.set(EchoRelicState1211.activeSkillMaximumCharges(relic));
        this.shieldChargeProgress.set(EchoRelicState1211.activeSkillChargeProgress(relic, now));
        long auxiliaryCooldown = currentHero == EchoHeroType1211.JAPANESE_SAMURAI
                ? EchoRelicState1211.samuraiStabCooldownEnd(relic) - now
                : EchoRelicState1211.legionCooldownEnd(relic) - now;
        this.legionCooldownTicks.set((int)Math.max(0L, Math.min(
                currentHero == EchoHeroType1211.JAPANESE_SAMURAI ? 200L : 400L, auxiliaryCooldown)));
        this.legionActive.set(spirit != null && spirit.isLegionEnduresActive() ? 1 : 0);
        this.formationActive.set(spirit != null && spirit.isFormationActive() ? 1 : 0);
        if (relic.getItem() instanceof EchoRelicItem1211 relicItem) {
            int levelValue = EchoRelicProgress1211.level(relic);
            this.relicLevel.set(levelValue);
            this.relicExperience.set(EchoRelicProgress1211.experience(relic));
            this.relicExperienceNeeded.set(EchoRelicProgress1211.experienceNeeded(levelValue));
            this.spiritMaximumHealth.set(Math.round(Math.max(1.0, EchoRelicState1211.maximumHealth(relic)
                    + EchoGear1211.armorBonus(this.summonerContainer, Attributes.MAX_HEALTH, EchoRelicState1211.maximumHealth(relic))
                    + EchoAccessorySystem1211.maximumHealthBonus(this.summonerContainer, EchoRelicState1211.maximumHealth(relic)))));
            this.spiritAttackDamage.set(Math.round(Math.max(0, EchoRelicState1211.attackDamage(relic) + gearDamage
                    + EchoAccessorySystem1211.attackBonus(this.summonerContainer, EchoRelicState1211.attackDamage(relic))) * 10.0));
            this.spiritArmor.set(Math.round(Math.max(0, EchoRelicState1211.armor(relic)
                    + EchoGear1211.armorBonus(this.summonerContainer, Attributes.ARMOR, EchoRelicState1211.armor(relic))
                    + EchoAccessorySystem1211.armorBonus(this.summonerContainer)) * 10.0));
            double movement = EchoRelicState1211.movementSpeed(relic);
            this.spiritMovement.set((int)Math.round(Math.max(0, movement + EchoGear1211.armorBonus(this.summonerContainer, Attributes.MOVEMENT_SPEED, movement))
                    / relicItem.heroType().movementSpeed()
                    * EchoAccessorySystem1211.movementMultiplier(this.summonerContainer) * 100.0));
            this.spiritAlertRange.set((int)Math.round(EchoAccessorySystem1211.proactiveRange(
                    this.summonerContainer, relicItem.heroType().baseSight(), EchoRelicState1211.activityMode(relic) == EchoRelicState1211.ActivityMode.WAIT)));
            // Display the cadence the mob can actually use, including animation and rage limits.
            int interval = spirit instanceof com.yuriscat.echowarrior.compat.entity.EgyptianArcherEchoEntity1211 ranged
                    ? ranged.rangedAttackInterval() : EchoTalentSystem1211.attackIntervalTicks(relic, EchoGear1211.speed(weapon),
                            spirit != null && spirit.livingEntity().getHealth() >= spirit.livingEntity().getMaxHealth());
            if (spirit == null && EchoGear1211.archer(currentHero) && config.equipmentEnchantments
                    && weapon.getItem() instanceof net.minecraft.world.item.CrossbowItem) {
                interval = com.yuriscat.echowarrior.compat.entity.EgyptianArcherEchoEntity1211.crossbowInterval(interval, weapon, player);
            }
            if (currentHero == EchoHeroType1211.VIKING_BERSERKER)
                interval = Math.max(8, Math.round(interval / (viking == null ? 1F : viking.attackSpeedMultiplier())));
            this.spiritAttackSpeed.set(Math.round(2000F / interval));
            this.summonCostPercent.set(SummonerFuel1211.costPercent(relic, binding.accessories()));
            int mask = EchoRelicState1211.traitMask(relic);
            this.traitMaskLow.set(mask & 0xFFFF);
            this.traitMaskHigh.set(mask >>> 16);
            this.biomeAffinity.set(EchoRelicState1211.biomeAffinity(relic).ordinal());
            this.heroType.set(relicItem.heroType().ordinal());
            this.skillCount.set(relicItem.heroType().skillCount());
            this.egyptianArrowMode.set(EchoRelicState1211.egyptianArrowMode(relic).ordinal());
        } else {
            this.relicLevel.set(0);
            this.relicExperience.set(0);
            this.relicExperienceNeeded.set(0);
            this.spiritAttackDamage.set(0);
            this.spiritArmor.set(0);
            this.spiritMovement.set(0);
            this.spiritAttackSpeed.set(0);
            this.summonCostPercent.set(100);
            this.spiritAlertRange.set(0);
            this.traitMaskLow.set(0);
            this.traitMaskHigh.set(0);
            this.biomeAffinity.set(0);
            this.heroType.set(0);
            this.skillCount.set(0);
            this.egyptianArrowMode.set(0);
            this.shieldCharges.set(0);
            this.activeSkillMaximumCharges.set(0);
            this.shieldChargeProgress.set(0);
            this.legionCooldownTicks.set(0);
        }
        long maximumHealth = Math.max(0L, this.spiritMaximumHealth.get());
        long currentHealth = spirit == null
                ? Math.round((double)binding.health())
                : Math.round((double)spirit.livingEntity().getHealth());
        if (spirit == null && currentHealth <= 0 && !relic.isEmpty()) currentHealth = maximumHealth;
        this.spiritHealth.set(Math.min(maximumHealth, Math.max(0L, currentHealth)));
    }

    public void editName(ServerPlayer player, String expectedId, boolean toggle, String name) {
        if (player.containerMenu != this || !stillValid(player)) return;
        if (!reloadAuthoritativeStateIfChanged(player, true)) {
            broadcastChanges();
            return;
        }
        var binding = EchoBindingSavedData1211.get(player.server).get(summonerId);
        if (binding == null) return;
        ItemStack relic = binding.relic();
        if (!EchoRelicState1211.editName(relic, expectedId, toggle, name)) return;
        EchoBindingSystem1211.persistRelic(player.serverLevel(), summonerId, relic);
        EchoSummonerItem1211.setRelicStack(sourceStack(), binding.relic());
        if (binding.active()) {
            var loaded = EchoBindingSystem1211.findLoaded(player.server, binding.spiritId());
            if (loaded != null) EchoRelicState1211.applyName(loaded.livingEntity(), binding.relic());
        }
        player.getInventory().setChanged();
        broadcastChanges();
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (!(player instanceof ServerPlayer serverPlayer) || !stillValid(player)) return false;
        if (!reloadAuthoritativeStateIfChanged(serverPlayer, true)) return true;
        ItemStack source = sourceStack();
        if (!source.is(ModContent1211.ECHO_SUMMONER)) {
            reportAction(ACTION_INVALID_SUMMONER);
            return true;
        }
        saveContents();
        net.minecraft.server.level.ServerLevel level = (net.minecraft.server.level.ServerLevel)serverPlayer.level();
        EchoBindingSavedData1211.Binding binding = EchoBindingSystem1211.synchronize(level, source);
        if (id == BUTTON_LOOK) {
            binding.cycleGearLook();
            EchoBindingSavedData1211.get(level.getServer()).setDirty();
            EchoSummonerItem1211.mirrorGear(source, binding.gear(), binding.gearLook());
            this.observedStateRevision = binding.stateRevision();
            player.getInventory().setChanged();
            var loaded = EchoBindingSystem1211.findLoaded(serverPlayer.server, binding.spiritId());
            if (loaded != null) loaded.refreshGear();
            broadcastChanges();
            return true;
        }
        ItemStack relic = this.summonerContainer.getItem(RELIC_SLOT);
        if (!(relic.getItem() instanceof EchoRelicItem1211)) {
            reportAction(ACTION_NO_RELIC);
            return true;
        }
        if (id >= BUTTON_ACTIVITY_START && id < BUTTON_ACTIVITY_START + 3) {
            if (id == BUTTON_ACTIVITY_START && binding.active()
                    && !serverPlayer.getUUID().equals(binding.controllerId())) {
                if (!EchoBindingSystem1211.canAddControllerEcho(
                        level.getServer(), serverPlayer.getUUID(), binding.summonerId())) {
                    reportAction(ACTION_LIMIT_REACHED);
                } else {
                    reportAction(EchoBindingSystem1211.transferToFollowing(serverPlayer, source, binding)
                            ? ACTION_MODE_CHANGED : ACTION_CREATE_FAILED);
                }
                refreshData();
                return true;
            }
            EchoBindingSystem1211.setActivityMode(level, binding, id - BUTTON_ACTIVITY_START);
            refreshData();
            reportAction(ACTION_MODE_CHANGED);
            return true;
        }
        if (id >= BUTTON_ASSIST_START && id < BUTTON_ASSIST_START + 3) {
            EchoBindingSystem1211.setAssistMode(level, binding, id - BUTTON_ASSIST_START);
            refreshData();
            reportAction(ACTION_MODE_CHANGED);
            return true;
        }
        if (id >= BUTTON_ALERT_START && id < BUTTON_ALERT_START + 3) {
            EchoBindingSystem1211.setAlertMode(level, binding, id - BUTTON_ALERT_START);
            refreshData();
            reportAction(ACTION_MODE_CHANGED);
            return true;
        }
        if (id >= BUTTON_SKILL_START && id < BUTTON_SKILL_START + binding.skillCount()) {
            EchoBindingSystem1211.toggleSkill(level, binding, id - BUTTON_SKILL_START);
            refreshData();
            reportAction(ACTION_SKILL_CHANGED);
            return true;
        }
        if (id != BUTTON_SUMMON_OR_DISMISS) return false;
        if (binding.active()) {
            reportAction(EchoBindingSystem1211.dismiss(level, source)
                    ? ACTION_DISMISSED : ACTION_INVALID_SUMMONER);
            refreshData();
            return true;
        }
        int summonCost = SummonerFuel1211.summonCost(relic, binding.accessories());
        if (binding.fuel() < summonCost) {
            reportAction(ACTION_NOT_ENOUGH_FUEL);
            return true;
        }
        if (!EchoBindingSystem1211.canAddControllerEcho(
                level.getServer(), serverPlayer.getUUID(), binding.summonerId())) {
            reportAction(ACTION_LIMIT_REACHED);
            return true;
        }
        EchoSummonerItem1211.SummonResult result = EchoSummonerItem1211.summonFromMenu(serverPlayer, source);
        reportAction(switch (result) {
            case SUMMONED -> ACTION_SUMMONED;
            case COOLDOWN -> ACTION_RESPAWN_WAIT;
            case NO_RELIC -> ACTION_NO_RELIC;
            case NOT_ENOUGH_FUEL -> ACTION_NOT_ENOUGH_FUEL;
            case NO_SAFE_POSITION -> ACTION_NO_SAFE_POSITION;
            case LIMIT_REACHED -> ACTION_LIMIT_REACHED;
            default -> ACTION_CREATE_FAILED;
        });
        refreshData();
        return true;
    }

    private void reportAction(int action) {
        this.actionSequence = (this.actionSequence + 1) & 0x07FFFFFF;
        this.actionFeedback.set((this.actionSequence << 8) | (action & 0xFF));
    }

    private boolean reloadAuthoritativeStateIfChanged(ServerPlayer player, boolean reportStale) {
        if (this.summonerId == null) return false;
        ItemStack source = sourceStack();
        if (!source.is(ModContent1211.ECHO_SUMMONER) || !matches(source)) return false;
        EchoBindingSavedData1211.Binding binding = EchoBindingSystem1211.synchronize(
                (net.minecraft.server.level.ServerLevel)player.level(), source);
        if (reportStale && binding.active()) {
            var active = EchoBindingSystem1211.findLoaded(player.server, binding.spiritId());
            if (active != null) {
                active.flushGear();
                EchoSummonerItem1211.mirrorGear(source, binding.gear(), binding.gearLook());
            }
        }
        long currentRevision = binding.stateRevision();
        if (currentRevision == this.observedStateRevision) return true;
        this.loading = true;
        for (int slot = 0; slot < this.summonerContainer.getContainerSize(); slot++) {
            this.summonerContainer.setItem(slot, ItemStack.EMPTY);
        }
        source.getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY)
                .copyInto(this.summonerContainer.getItems());
        this.loading = false;
        this.observedStateRevision = currentRevision;
        if (reportStale) reportAction(ACTION_STALE_STATE);
        return !reportStale;
    }

    @Override
    public void clicked(int slotId, int button, ClickType clickType, Player player) {
        if (!stillValid(player) || (clickType == ClickType.SWAP && button == this.sourceInventorySlot)) return;
        if (player instanceof ServerPlayer serverPlayer
                && !reloadAuthoritativeStateIfChanged(serverPlayer, true)) {
            broadcastChanges();
            return;
        }
        super.clicked(slotId, button, clickType, player);
    }

    private ItemStack sourceStack() {
        return this.sourceInventorySlot >= 0 && this.sourceInventorySlot < this.owner.getInventory().getContainerSize()
                ? this.owner.getInventory().getItem(this.sourceInventorySlot)
                : ItemStack.EMPTY;
    }

    private void saveContents() {
        if (this.loading || this.owner.level().isClientSide) return;
        ItemStack source = sourceStack();
        if (!source.is(ModContent1211.ECHO_SUMMONER)) return;
        ServerPlayer player = (ServerPlayer)this.owner;
        if (!reloadAuthoritativeStateIfChanged(player, true)) return;
        net.minecraft.server.level.ServerLevel level = (net.minecraft.server.level.ServerLevel)player.level();
        EchoBindingSavedData1211.Binding binding = EchoBindingSystem1211.synchronize(level, source);
        ItemStack menuRelic = this.summonerContainer.getItem(RELIC_SLOT);
        ItemStack reconciledRelic = EchoBindingSystem1211.reconcileMenuRelicForSave(menuRelic, binding.relic());
        if (!ItemStack.matches(menuRelic, reconciledRelic)) {
            this.loading = true;
            this.summonerContainer.setItem(RELIC_SLOT, reconciledRelic);
            this.loading = false;
        }
        source.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(this.summonerContainer.getItems()));
        EchoBindingSystem1211.commitMenuContents(level, source);
        this.observedStateRevision = EchoBindingSystem1211.stateRevision(level, this.summonerId);
    }

    private void syncAuthoritativeRelic(EchoBindingSavedData1211.Binding binding) {
        ItemStack authoritativeRelic = binding.relic();
        if (ItemStack.matches(this.summonerContainer.getItem(RELIC_SLOT), authoritativeRelic)) return;
        this.loading = true;
        this.summonerContainer.setItem(RELIC_SLOT, authoritativeRelic);
        this.loading = false;
    }

    public boolean allowsDirectInsertionIntoSource(Slot slot, Player player) {
        boolean lockedSource = player == this.owner
                && slot instanceof LockedSlot
                && slot.container == this.owner.getInventory()
                && slot.getContainerSlot() == this.sourceInventorySlot;
        if (!lockedSource) return false;
        return this.owner.level().isClientSide
                ? slot.getItem().is(ModContent1211.ECHO_SUMMONER)
                : this.matches(sourceStack());
    }

    public boolean insertIntoOpenSummoner(ItemStack carried) {
        if (carried.isEmpty() || (!this.owner.level().isClientSide && !this.matches(sourceStack()))) return false;
        boolean inserted = false;
        if (SummonerFuel1211.isFuel(carried)) {
            inserted = insertIntoMenuSlot(FUEL_SLOT, carried, carried.getCount());
        } else if (carried.getItem() instanceof EchoRelicItem1211) {
            inserted = insertIntoMenuSlot(RELIC_SLOT, carried, 1);
        } else if (EchoSummonerAccessory1211.isAccessory(carried)) {
            for (int slot = 0; slot < MODULE_SLOT_COUNT; slot++) {
                if (insertIntoMenuSlot(slot, carried, 1)) {
                    inserted = true;
                    break;
                }
            }
        } else if (EchoGear1211.slot(carried) >= 0) {
            inserted = insertIntoMenuSlot(EchoGear1211.slot(carried), carried, 1);
        }
        if (inserted && !this.owner.level().isClientSide) saveContents();
        return inserted;
    }

    public ItemStack directInsertionRelic() {
        return this.summonerContainer.getItem(RELIC_SLOT);
    }

    private boolean insertIntoMenuSlot(int slot, ItemStack carried, int maximumAmount) {
        int previousCount = carried.getCount();
        this.slots.get(slot).safeInsert(carried, maximumAmount);
        return carried.getCount() < previousCount;
    }

    @Override
    public void removed(Player player) {
        saveContents();
        super.removed(player);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int slotIndex) {
        if (slotIndex < 0 || slotIndex >= slots.size() || player != this.owner) return ItemStack.EMPTY;
        Slot slot = this.slots.get(slotIndex);
        if (!slot.hasItem() || !slot.mayPickup(player)) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem();
        ItemStack copy = stack.copy();
        if (slotIndex < CUSTOM_SLOT_COUNT) {
            if (!this.moveItemStackTo(stack, PLAYER_SLOT_START, PLAYER_SLOT_END, true)) return ItemStack.EMPTY;
        } else if (SummonerFuel1211.isFuel(stack)) {
            if (!this.moveItemStackTo(stack, FUEL_SLOT, FUEL_SLOT + 1, false)) return ItemStack.EMPTY;
        } else if (EchoSummonerAccessory1211.isAccessory(stack)) {
            if (!this.moveItemStackTo(stack, 0, MODULE_SLOT_COUNT, false)) return ItemStack.EMPTY;
        } else if (stack.getItem() instanceof EchoRelicItem1211) {
            if (!this.moveItemStackTo(stack, RELIC_SLOT, RELIC_SLOT + 1, false)) return ItemStack.EMPTY;
        } else if (EchoGear1211.slot(stack) >= 0) {
            int gear = EchoGear1211.slot(stack);
            // QUICK_MOVE can call us repeatedly. Old vanilla merges stackable skulls up to
            // the item's maximum even when a destination slot only accepts one.
            if (slots.get(gear).hasItem()) return ItemStack.EMPTY;
            if (!this.moveItemStackTo(stack, gear, gear + 1, false)) return ItemStack.EMPTY;
        } else {
            return ItemStack.EMPTY;
        }
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged();
        return copy;
    }

    @Override
    public boolean stillValid(Player player) {
        return player == this.owner && player.isAlive() && !player.isSpectator()
                && (this.sourceInventorySlot < 0 || this.matches(sourceStack()));
    }

    private static final class LockedSlot extends Slot {
        private LockedSlot(Inventory inventory, int slot, int x, int y) {
            super(inventory, slot, x, y);
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return false;
        }

        @Override
        public boolean mayPickup(Player player) {
            return false;
        }
    }
}
