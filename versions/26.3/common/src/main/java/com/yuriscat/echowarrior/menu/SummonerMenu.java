package com.yuriscat.echowarrior.menu;

import com.yuriscat.echowarrior.item.EchoGear;
import com.yuriscat.echowarrior.item.EchoGearConfig;
import com.yuriscat.echowarrior.item.EchoIdentity;
import com.yuriscat.echowarrior.item.EchoTalentSystem;
import com.yuriscat.echowarrior.entity.EgyptianArcherEchoEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import com.yuriscat.echowarrior.ModMenus;
import com.yuriscat.echowarrior.binding.EchoBindingSavedData;
import com.yuriscat.echowarrior.binding.EchoBindingSystem;
import com.yuriscat.echowarrior.entity.VikingBerserkerEchoEntity;
import com.yuriscat.echowarrior.entity.VikingBerserkerEchoEntity.SkillStatus;
import com.yuriscat.echowarrior.item.EchoRelicItem;
import com.yuriscat.echowarrior.item.EchoRelicProgress;
import com.yuriscat.echowarrior.item.EchoRelicState;
import com.yuriscat.echowarrior.item.EchoHeroType;
import com.yuriscat.echowarrior.item.EchoSummonerAccessory;
import com.yuriscat.echowarrior.item.EchoAccessorySystem;
import com.yuriscat.echowarrior.item.SummonerFuel;
import com.yuriscat.echowarrior.item.TestEchoSummonerItem;
import com.yuriscat.echowarrior.layout.SummonerLayout;
import com.yuriscat.echowarrior.layout.SummonerLayout.Element;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.server.level.ServerPlayer;

import java.util.UUID;

public final class SummonerMenu extends AbstractContainerMenu {
	public static final int MODULE_SLOT_COUNT = 6;
	public static final int FUEL_SLOT = 6;
	public static final int RELIC_SLOT = 7;
	public static final int CUSTOM_SLOT_COUNT = EchoGear.END;
	public static final int BUTTON_NAME = 50, BUTTON_LOOK = 51;
	private final DataSlot gearLook = DataSlot.standalone();
	private final WideDataSlot[] gearPercent = {new WideDataSlot(), new WideDataSlot(), new WideDataSlot()};
	public static final int BUTTON_SUMMON_OR_DISMISS = 0;
	public static final int BUTTON_ACTIVITY_START = 10;
	public static final int BUTTON_ALERT_START = 20;
    public static final int BUTTON_ASSIST_START = 40;
	public static final int BUTTON_SKILL_START = 30;
	public static final int ACTION_NONE = 0;
	public static final int ACTION_SUMMONED = 1;
	public static final int ACTION_DISMISSED = 2;
	public static final int ACTION_NO_RELIC = 3;
	public static final int ACTION_INVALID_SUMMONER = 4;
	public static final int ACTION_CREATE_FAILED = 5;
	public static final int ACTION_NOT_ENOUGH_FUEL = 6;
	public static final int ACTION_NO_SAFE_POSITION = 7;
	public static final int ACTION_MODE_CHANGED = 8;
	public static final int ACTION_SKILL_CHANGED = 9;
	public static final int ACTION_RELIC_CHANGED = 10;
	public static final int ACTION_FUEL_ROTTEN_FLESH = 11;
	public static final int ACTION_FUEL_SOUL_SAND = 12;
	public static final int ACTION_LIMIT_REACHED = 13;
	public static final int ACTION_STALE_STATE = 14;
	public static final int ACTION_RESPAWN_WAIT = 15;
	private static final int PLAYER_SLOT_START = CUSTOM_SLOT_COUNT;
	private static final int PLAYER_SLOT_END = PLAYER_SLOT_START + Inventory.INVENTORY_SIZE;

	private static final int[] MODULE_SLOT_X = {8, 37, 66, 94, 123, 152};
	private static final int MODULE_SLOT_Y = 94;
	private static final int FUEL_SLOT_X = 179;
	private static final int RELIC_SLOT_X = 217;
	private static final int BOTTOM_SLOT_Y = 172;

	private final Player owner;
	private final int sourceInventorySlot;
	private final UUID summonerId;
	private final SimpleContainer summonerContainer;
	private final DataSlot spiritPresent = DataSlot.standalone();
	private final DataSlot actionFeedback = DataSlot.standalone();
	private final WideDataSlot relicLevel = new WideDataSlot();
	private final WideDataSlot relicExperience = new WideDataSlot();
	private final WideDataSlot relicExperienceNeeded = new WideDataSlot();
	private final LongDataSlot spiritHealth = new LongDataSlot();
	private final LongDataSlot spiritMaximumHealth = new LongDataSlot();
	private final LongDataSlot spiritAttackDamage = new LongDataSlot();
	private final DataSlot spiritAttackSpeed = DataSlot.standalone();
	private final WideDataSlot spiritArmor = new WideDataSlot();
	private final WideDataSlot spiritMovement = new WideDataSlot();
	private final DataSlot alertRange = DataSlot.standalone();
	private final DataSlot summonCostPercent = DataSlot.standalone();
	private final WideDataSlot fuelAmount = new WideDataSlot();
	private final WideDataSlot respawnWait = new WideDataSlot();
	private final DataSlot traitMaskLow = DataSlot.standalone();
	private final DataSlot traitMaskHigh = DataSlot.standalone();
	private final DataSlot biomeAffinity = DataSlot.standalone();
	private final DataSlot relicSyncToken = DataSlot.standalone();
	private final DataSlot activityMode = DataSlot.standalone();
	private final DataSlot alertMode = DataSlot.standalone();
    private final DataSlot assistMode = DataSlot.standalone();
    private final WideDataSlot skillAttackSnapshot = new WideDataSlot();
	private final DataSlot enabledSkills = DataSlot.standalone();
	private final DataSlot heroType = DataSlot.standalone();
	private final DataSlot skillCount = DataSlot.standalone();
	private final DataSlot egyptianArrowMode = DataSlot.standalone();
	private final DataSlot shieldCharges = DataSlot.standalone();
	private final DataSlot shieldChargeProgress = DataSlot.standalone();
	private final DataSlot legionCooldownTicks = DataSlot.standalone();
	private final DataSlot formationActive = DataSlot.standalone();
	private final DataSlot shieldBondActive = DataSlot.standalone();
	private final DataSlot vikingRage = DataSlot.standalone();
	private final DataSlot vikingEnraged = DataSlot.standalone();
	private final DataSlot vikingHookRemaining = DataSlot.standalone();
	private final DataSlot vikingRushRemaining = DataSlot.standalone();
	private final DataSlot legionActive = DataSlot.standalone();
	private boolean loadingContents;
	private String previousRelicId;
	private int actionSequence;
	private long observedStateRevision = -1L;

	public SummonerMenu(int containerId, Inventory playerInventory, Integer sourceInventorySlot) {
		this(containerId, playerInventory, sourceInventorySlot, stackAt(playerInventory, sourceInventorySlot));
	}

	public SummonerMenu(
			int containerId,
			Inventory playerInventory,
			int sourceInventorySlot,
			ItemStack summonerStack
	) {
		super(ModMenus.SUMMONER, containerId);
		this.owner = playerInventory.player;
		this.sourceInventorySlot = sourceInventorySlot;
		this.summonerId = TestEchoSummonerItem.getSummonerId(summonerStack).orElse(null);
		if (this.owner instanceof ServerPlayer serverPlayer && this.summonerId != null) {
			EchoBindingSavedData.Binding binding = EchoBindingSystem.registerOrSynchronize(serverPlayer.level(), summonerStack);
			this.observedStateRevision = binding.stateRevision();
			summonerStack = binding.summonerState();
		}
		this.summonerContainer = new SimpleContainer(CUSTOM_SLOT_COUNT) {
			@Override
			public void setChanged() {
				super.setChanged();
				SummonerMenu.this.saveContents();
			}
		};

		this.loadingContents = true;
		summonerStack.getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY)
				.copyInto(this.summonerContainer.getItems());
		this.loadingContents = false;
		if (this.owner instanceof ServerPlayer serverPlayer) {
			EchoRelicState.ensureInitialized(this.summonerContainer.getItem(RELIC_SLOT), serverPlayer.getRandom(), serverPlayer.level().getGameTime());
		}
		this.previousRelicId = relicIdentity(this.summonerContainer.getItem(RELIC_SLOT));
		this.addDataSlot(this.spiritPresent);
		this.addDataSlot(this.actionFeedback);
		this.relicLevel.register(this::addDataSlot);
		this.relicExperience.register(this::addDataSlot);
		this.relicExperienceNeeded.register(this::addDataSlot);
		this.spiritHealth.register(this::addDataSlot);
		this.spiritMaximumHealth.register(this::addDataSlot);
		this.spiritAttackDamage.register(this::addDataSlot);
		this.addDataSlot(this.spiritAttackSpeed);
		this.spiritArmor.register(this::addDataSlot);
		this.spiritMovement.register(this::addDataSlot);
		this.addDataSlot(this.summonCostPercent);
		this.fuelAmount.register(this::addDataSlot);
		this.respawnWait.register(this::addDataSlot);
		this.addDataSlot(this.traitMaskLow);
		this.addDataSlot(this.traitMaskHigh);
		this.addDataSlot(this.biomeAffinity);
		this.addDataSlot(this.relicSyncToken);
		this.addDataSlot(this.activityMode);
		this.addDataSlot(this.alertMode);
        this.addDataSlot(this.assistMode);
        this.skillAttackSnapshot.register(this::addDataSlot);
		this.addDataSlot(this.enabledSkills);
		this.addDataSlot(this.heroType);
		this.addDataSlot(this.skillCount);
		this.addDataSlot(this.egyptianArrowMode);
		this.addDataSlot(this.shieldCharges);
		this.addDataSlot(this.shieldChargeProgress);
		this.addDataSlot(this.legionCooldownTicks);
		this.addDataSlot(this.formationActive);
		this.addDataSlot(this.shieldBondActive);
		this.addDataSlot(this.legionActive);
		this.addDataSlot(this.vikingRage);
		this.addDataSlot(this.vikingEnraged);
		this.addDataSlot(this.vikingHookRemaining);
		this.addDataSlot(this.vikingRushRemaining);

		for (int index = 0; index < MODULE_SLOT_COUNT; index++) {
			this.addSlot(new ModuleSlot(
					this.summonerContainer,
					index,
					layoutX(Element.MODULES, MODULE_SLOT_X[index]),
					layoutY(Element.MODULES, MODULE_SLOT_Y)
			));
		}
		this.addSlot(new FuelSlot(
				this.summonerContainer,
				FUEL_SLOT,
				layoutX(Element.FUEL_SLOT, FUEL_SLOT_X),
				layoutY(Element.FUEL_SLOT, BOTTOM_SLOT_Y)
		));
		this.addSlot(new RelicSlot(
				this.summonerContainer,
				RELIC_SLOT,
				layoutX(Element.RELIC_SLOT, RELIC_SLOT_X),
				layoutY(Element.RELIC_SLOT, BOTTOM_SLOT_Y)
		));

		for (int i = 0; i < EchoGear.SLOTS.length; i++) {
			int index = EchoGear.START + i;
			addSlot(new Slot(summonerContainer, index, 6, EchoGear.SLOT_Y[i]) {
				@Override public boolean mayPlace(ItemStack item) { return EchoGear.slot(item) == index; }
				@Override public int getMaxStackSize() { return 1; }
			});
		}
		addDataSlot(gearLook);
		addDataSlot(alertRange);
		for (WideDataSlot value : gearPercent) value.register(this::addDataSlot);
		addPlayerInventorySlots(playerInventory);
		if (this.owner instanceof ServerPlayer serverPlayer) {
			refreshServerData(serverPlayer);
		}
	}

	private static ItemStack stackAt(Inventory inventory, int slot) {
		if (slot < 0 || slot >= inventory.getContainerSize()) {
			return ItemStack.EMPTY;
		}
		return inventory.getItem(slot);
	}

	private void addPlayerInventorySlots(Inventory inventory) {
		for (int row = 0; row < 3; row++) {
			for (int column = 0; column < 9; column++) {
				int inventorySlot = 9 + row * 9 + column;
				this.addSlot(playerSlot(
						inventory,
						inventorySlot,
						layoutX(Element.PLAYER_INVENTORY, 8 + column * 18),
						layoutY(Element.PLAYER_INVENTORY, 120 + row * 18)
				));
			}
		}

		for (int column = 0; column < 9; column++) {
			this.addSlot(playerSlot(
					inventory,
					column,
					layoutX(Element.PLAYER_INVENTORY, 8 + column * 18),
					layoutY(Element.PLAYER_INVENTORY, 177)
			));
		}
	}

	private static int layoutX(Element element, int baseX) {
		return SummonerLayout.get().x(element, baseX);
	}

	private static int layoutY(Element element, int baseY) {
		return SummonerLayout.get().y(element, baseY);
	}

	private Slot playerSlot(Inventory inventory, int inventorySlot, int x, int y) {
		if (inventorySlot == this.sourceInventorySlot) {
			return new LockedSlot(inventory, inventorySlot, x, y);
		}
		return new Slot(inventory, inventorySlot, x, y);
	}

	private void saveContents() {
		if (this.loadingContents || this.owner.level().isClientSide()) {
			return;
		}
		ItemStack currentSummoner = currentSummonerStack();
		if (currentSummoner.isEmpty()) {
			return;
		}
		ItemStack relic = this.summonerContainer.getItem(RELIC_SLOT);
		if (this.owner instanceof ServerPlayer serverPlayer) {
			EchoRelicState.ensureInitialized(relic, serverPlayer.getRandom(), serverPlayer.level().getGameTime());
		}
		String currentRelicId = relicIdentity(relic);
		boolean relicChanged = !this.previousRelicId.isEmpty() && !this.previousRelicId.equals(currentRelicId);
		if (relicChanged && this.owner instanceof ServerPlayer serverPlayer && this.summonerId != null) {
			// The menu UUID is the binding that owned the old relic. End it before
			// committing the replacement so an ItemStack mirror change can never leave
			// the old Echo alive under an orphaned binding.
			EchoBindingSystem.dismiss(serverPlayer.level().getServer(), this.summonerId, "relic_removed_or_replaced");
		}
		currentSummoner.set(
				DataComponents.CONTAINER,
				ItemContainerContents.fromItems(this.summonerContainer.getItems())
		);
		if (this.owner instanceof ServerPlayer serverPlayer) {
			EchoBindingSystem.commitPhysicalStack(serverPlayer.level(), currentSummoner);
			this.observedStateRevision = EchoBindingSystem.stateRevision(serverPlayer.level(), this.summonerId);
		}
		if (relicChanged) {
			reportAction(ACTION_RELIC_CHANGED);
		}
		this.previousRelicId = currentRelicId;
		if (this.owner instanceof ServerPlayer serverPlayer) {
			var spirit = TestEchoSummonerItem.findBoundSpirit(serverPlayer.level(), currentSummoner);
			if (spirit != null && relic.getItem() instanceof EchoRelicItem) {
				spirit.applyRelicState(relic, false);
			}
		}
	}

	@Override
	public void broadcastChanges() {
		if (this.owner instanceof ServerPlayer serverPlayer) {
			reloadAuthoritativeStateIfChanged(serverPlayer, false);
			tickFuelConversion(serverPlayer);
			refreshServerData(serverPlayer);
		}
		super.broadcastChanges();
	}

	private void refreshServerData(ServerPlayer serverPlayer) {
		reloadAuthoritativeStateIfChanged(serverPlayer, false);
		ItemStack summoner = currentSummonerStack();
		var config = EchoGearConfig.get();
		gearLook.set(EchoIdentity.look(summoner));
		gearPercent[0].set(Float.floatToIntBits((float)config.armorInheritance));
		gearPercent[1].set(Float.floatToIntBits((float)config.weaponDamageInheritance));
		gearPercent[2].set(Float.floatToIntBits((float)config.weaponSpeedInheritance));
		var spirit = summoner.isEmpty() ? null : TestEchoSummonerItem.findBoundSpirit(serverPlayer.level(), summoner);
		EchoBindingSavedData.Binding binding = this.summonerId == null ? null
				: EchoBindingSystem.binding(serverPlayer.level(), this.summonerId);
		this.spiritPresent.set(binding != null && binding.active() ? 1 : 0);
		ItemStack relic = this.summonerContainer.getItem(RELIC_SLOT);
		if (relic.getItem() instanceof EchoRelicItem) {
			EchoRelicState.ensureInitialized(relic, serverPlayer.getRandom(), serverPlayer.level().getGameTime());
			int level = EchoRelicProgress.level(relic);
			var weapon = summonerContainer.getItem(EchoGear.WEAPON);
			boolean archer = EchoGear.archer(EchoHeroType.fromRelic(relic));
			double gearDamage = EchoGear.damage(weapon, archer, EchoRelicState.attackDamage(relic))
					+ EchoGear.armorBonus(summonerContainer, Attributes.ATTACK_DAMAGE, EchoRelicState.attackDamage(relic));
			long maximumHealth = Math.round(Math.max(1.0, EchoRelicState.maximumHealth(relic)
					+ EchoGear.armorBonus(summonerContainer, Attributes.MAX_HEALTH, EchoRelicState.maximumHealth(relic))
					+ EchoAccessorySystem.maximumHealthBonus(this.summonerContainer, EchoRelicState.maximumHealth(relic))) * 10.0);
			this.relicLevel.set(level);
			this.relicExperience.set(EchoRelicProgress.experience(relic));
			this.relicExperienceNeeded.set(EchoRelicProgress.experienceNeeded(level));
			this.spiritMaximumHealth.set(maximumHealth);
			this.spiritAttackDamage.set(Math.round(Math.max(0.0, EchoRelicState.attackDamage(relic) + gearDamage
					+ EchoAccessorySystem.attackBonus(this.summonerContainer, EchoRelicState.attackDamage(relic))) * 10.0));
			this.spiritHealth.set(spirit != null ? Math.round(spirit.livingEntity().getHealth() * 10.0)
					: binding != null && binding.active() && binding.snapshot().health() > 0.0F
							? Math.round(Math.min(maximumHealth / 10.0, binding.snapshot().health()) * 10.0)
							: maximumHealth);
			EchoHeroType currentHero = EchoHeroType.fromRelic(relic);
			var viking = spirit instanceof VikingBerserkerEchoEntity v ? v : null;
			long now = serverPlayer.level().getGameTime();
			SkillStatus status = SkillStatus.IDLE;
			if (currentHero == EchoHeroType.VIKING_BERSERKER) {
				if (viking != null) status = viking.skillStatus(now);
				else if (binding != null && binding.active()) status = SkillStatus.fromSnapshot(binding.snapshot().migrationState(), now);
			}
			setVikingSkillStatus(status);
			int interval = spirit instanceof EgyptianArcherEchoEntity ranged ? ranged.rangedAttackInterval()
					: EchoTalentSystem.attackIntervalTicks(relic, EchoGear.speed(weapon),
							spirit != null && spirit.livingEntity().getHealth() >= spirit.livingEntity().getMaxHealth());
			if (currentHero == EchoHeroType.VIKING_BERSERKER)
				interval = Math.max(8, Math.round(interval / (viking == null ? 1F : viking.attackSpeedMultiplier())));
			this.spiritAttackSpeed.set(Math.round(2000F / interval));
			this.spiritArmor.set((int)Math.round(Math.max(0.0, EchoRelicState.armor(relic)
					+ EchoGear.armorBonus(summonerContainer, Attributes.ARMOR, EchoRelicState.armor(relic))
					+ EchoAccessorySystem.armorBonus(this.summonerContainer)) * 10.0));
			double movement = EchoRelicState.movementSpeed(relic);
			double extraMovement = EchoGear.armorBonus(summonerContainer, Attributes.MOVEMENT_SPEED, movement);
			this.spiritMovement.set((int)Math.round(EchoRelicState.movementPercentExact(relic)
					* (movement > 0 ? Math.max(0, 1 + extraMovement / movement) : 1)
					* EchoAccessorySystem.movementMultiplier(this.summonerContainer)));
			this.summonCostPercent.set(SummonerFuel.costPercent(relic, this.summonerContainer.getItems()));
			int mask = EchoRelicState.traitMask(relic);
			this.traitMaskLow.set(mask & 0xFFFF);
			this.traitMaskHigh.set(mask >>> 16);
			this.biomeAffinity.set(EchoRelicState.biomeAffinity(relic).ordinal());
			this.relicSyncToken.set(relicSyncToken(relic));
			this.activityMode.set(EchoRelicState.activityMode(relic).ordinal());
			this.alertMode.set(EchoRelicState.alertMode(relic).ordinal());
        this.assistMode.set(EchoRelicState.assistMode(relic).ordinal());
        this.skillAttackSnapshot.set(Float.floatToIntBits((float)(spirit != null ? spirit.skillTooltipAttackDamage()
                : Math.max(0.0, EchoRelicState.attackDamage(relic) + gearDamage + EchoAccessorySystem.attackBonus(this.summonerContainer, EchoRelicState.attackDamage(relic))))));
			this.enabledSkills.set(EchoRelicState.enabledSkills(relic));
			this.heroType.set(currentHero.ordinal());
			alertRange.set((int)Math.round(EchoAccessorySystem.proactiveRange(summonerContainer, currentHero.baseSight(), isWaiting())));
			this.skillCount.set(currentHero.skillCount());
			this.egyptianArrowMode.set(EchoRelicState.egyptianArrowMode(relic).ordinal());
			this.shieldCharges.set(EchoRelicState.activeSkillCharges(relic, serverPlayer.level().getGameTime()));
			this.shieldChargeProgress.set(EchoRelicState.activeSkillChargeProgress(relic, serverPlayer.level().getGameTime()));
			if (!summoner.isEmpty()) {
				summoner.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(this.summonerContainer.getItems()));
			}
			long auxiliaryCooldown = currentHero == EchoHeroType.JAPANESE_SAMURAI
					? EchoRelicState.samuraiStabCooldownEnd(relic) - serverPlayer.level().getGameTime()
					: EchoRelicState.legionCooldownEnd(relic) - serverPlayer.level().getGameTime();
			this.legionCooldownTicks.set((int)Math.clamp(auxiliaryCooldown, 0L,
					currentHero == EchoHeroType.JAPANESE_SAMURAI ? 200L : 400L));
			this.formationActive.set(spirit != null && spirit.isFormationActive() ? 1 : 0);
			this.shieldBondActive.set(spirit != null && spirit.isShieldBondActive() ? 1 : 0);
			this.legionActive.set(spirit != null && spirit.isLegionEnduresActive() ? 1 : 0);
		} else {
			this.relicLevel.set(0);
			this.relicExperience.set(0);
			this.relicExperienceNeeded.set(0);
			this.spiritHealth.set(0);
			this.spiritMaximumHealth.set(0);
			this.spiritAttackDamage.set(0);
			this.spiritAttackSpeed.set(0);
			this.spiritArmor.set(0);
			alertRange.set(0);
			this.spiritMovement.set(0);
			this.summonCostPercent.set(100);
			this.traitMaskLow.set(0);
			this.traitMaskHigh.set(0);
			this.biomeAffinity.set(0);
			this.relicSyncToken.set(0);
			this.activityMode.set(0);
			this.alertMode.set(1);
            this.assistMode.set(1);
            this.skillAttackSnapshot.set(0);
			this.enabledSkills.set(EchoRelicState.ALL_SKILLS_ENABLED);
			this.heroType.set(0);
			this.skillCount.set(0);
			this.egyptianArrowMode.set(0);
			this.shieldCharges.set(0);
			this.shieldChargeProgress.set(0);
			this.legionCooldownTicks.set(0);
			this.formationActive.set(0);
			this.shieldBondActive.set(0);
			this.legionActive.set(0);
			setVikingSkillStatus(SkillStatus.IDLE);
		}
		this.fuelAmount.set(summoner.isEmpty() ? 0 : SummonerFuel.amount(summoner));
		this.respawnWait.set(EchoBindingSystem.respawnWait(relic, serverPlayer.level().getGameTime()));
	}

	private void tickFuelConversion(ServerPlayer player) {
		if (player.tickCount % 5 != 0) {
			return;
		}
		ItemStack summoner = currentSummonerStack();
		ItemStack input = this.summonerContainer.getItem(FUEL_SLOT);
		int value = SummonerFuel.value(input);
		if (summoner.isEmpty() || value <= 0 || SummonerFuel.amount(summoner) + value > SummonerFuel.capacity()) {
			return;
		}
		boolean soulSand = input.is(net.minecraft.world.item.Items.SOUL_SAND)
				|| input.is(net.minecraft.world.item.Items.SOUL_SOIL);
		input.shrink(1);
		SummonerFuel.setAmount(summoner, SummonerFuel.amount(summoner) + value);
		this.summonerContainer.setChanged();
		reportAction(soulSand ? ACTION_FUEL_SOUL_SAND : ACTION_FUEL_ROTTEN_FLESH);
	}

	@Override
	public boolean clickMenuButton(Player player, int buttonId) {
		if (!(player instanceof ServerPlayer serverPlayer) || player != this.owner) {
			return false;
		}
		if (!reloadAuthoritativeStateIfChanged(serverPlayer, true)) return true;

		ItemStack summoner = currentSummonerStack();
		if (summoner.isEmpty()) {
			reportAction(ACTION_INVALID_SUMMONER);
			return true;
		}
		ItemStack relic = this.summonerContainer.getItem(RELIC_SLOT);
		if (!isRelic(relic)) {
			reportAction(ACTION_NO_RELIC);
			return true;
		}
		if (buttonId == BUTTON_LOOK || buttonId == BUTTON_NAME) {
			if (buttonId == BUTTON_LOOK) EchoIdentity.setLook(summoner, (EchoIdentity.look(summoner) + 1) % 3);
			else EchoIdentity.toggle(relic);
			this.summonerContainer.setChanged();
			broadcastChanges();
			return true;
		}
		if (buttonId >= BUTTON_ACTIVITY_START && buttonId < BUTTON_ACTIVITY_START + 3) {
			EchoRelicState.ActivityMode requested = EchoRelicState.ActivityMode.byOrdinal(buttonId - BUTTON_ACTIVITY_START);
			if (requested == EchoRelicState.ActivityMode.FOLLOW
					&& EchoBindingSystem.isActive(serverPlayer.level(), this.summonerId)) {
				UUID controllerId = EchoBindingSystem.controllerId(serverPlayer.level(), this.summonerId);
				if (!serverPlayer.getUUID().equals(controllerId)
						&& !EchoBindingSystem.canAddControllerEcho(serverPlayer.level().getServer(),
						serverPlayer.getUUID(), this.summonerId)) {
					reportAction(ACTION_LIMIT_REACHED);
					return true;
				}
			}
			EchoRelicState.setActivityMode(relic, requested);
			this.summonerContainer.setChanged();
			if (requested == EchoRelicState.ActivityMode.FOLLOW
					&& EchoBindingSystem.isActive(serverPlayer.level(), this.summonerId)
					&& !serverPlayer.getUUID().equals(EchoBindingSystem.controllerId(serverPlayer.level(), this.summonerId))) {
				EchoBindingSystem.transferToFollowing(serverPlayer, this.summonerId);
				this.observedStateRevision = EchoBindingSystem.stateRevision(serverPlayer.level(), this.summonerId);
			}
			var spirit = TestEchoSummonerItem.findBoundSpirit(serverPlayer.level(), summoner);
			if (spirit != null) spirit.applyRelicState(relic, true);
			reportAction(ACTION_MODE_CHANGED);
			return true;
		}
		if (buttonId >= BUTTON_ALERT_START && buttonId < BUTTON_ALERT_START + 3) {
			EchoRelicState.setAlertMode(relic, EchoRelicState.AlertMode.byOrdinal(buttonId - BUTTON_ALERT_START));
			var spirit = TestEchoSummonerItem.findBoundSpirit(serverPlayer.level(), summoner);
			if (spirit != null) spirit.applyRelicState(relic, false);
			this.summonerContainer.setChanged();
			reportAction(ACTION_MODE_CHANGED);
			return true;
		}
		if (buttonId >= BUTTON_ASSIST_START && buttonId < BUTTON_ASSIST_START + 3) {
			EchoRelicState.setAssistMode(relic, EchoRelicState.AssistMode.byOrdinal(buttonId - BUTTON_ASSIST_START));
			var spirit = TestEchoSummonerItem.findBoundSpirit(serverPlayer.level(), summoner);
			if (spirit != null) spirit.applyRelicState(relic, false);
			this.summonerContainer.setChanged();
			reportAction(ACTION_MODE_CHANGED);
			return true;
		}
		if (buttonId >= BUTTON_SKILL_START && buttonId < BUTTON_SKILL_START + EchoHeroType.fromRelic(relic).skillCount()) {
			int skill = buttonId - BUTTON_SKILL_START;
			if (EchoHeroType.fromRelic(relic) == EchoHeroType.EGYPTIAN_ARCHER && skill == 1) {
				if (!EchoRelicState.cycleEgyptianArrowMode(relic, serverPlayer.level().getGameTime())) return true;
			} else {
				EchoRelicState.toggleSkill(relic, skill);
			}
			var spirit = TestEchoSummonerItem.findBoundSpirit(serverPlayer.level(), summoner);
			if (spirit != null) spirit.applyRelicState(relic, false);
			this.summonerContainer.setChanged();
			reportAction(ACTION_SKILL_CHANGED);
			return true;
		}
		if (buttonId != BUTTON_SUMMON_OR_DISMISS) {
			return false;
		}

		if (TestEchoSummonerItem.hasBoundSpirit(serverPlayer.level(), summoner)) {
			if (TestEchoSummonerItem.dismissBoundSpirit(serverPlayer, summoner)) {
				this.spiritPresent.set(0);
				reportAction(ACTION_DISMISSED);
			} else {
				reportAction(ACTION_INVALID_SUMMONER);
			}
			return true;
		}

		TestEchoSummonerItem.SummonResult result = TestEchoSummonerItem.summonFromMenu(serverPlayer, summoner);
		switch (result) {
			case SUMMONED -> {
				this.spiritPresent.set(1);
				reportAction(ACTION_SUMMONED);
			}
			case ALREADY_PRESENT -> this.spiritPresent.set(1);
			case INVALID_SUMMONER -> reportAction(ACTION_INVALID_SUMMONER);
			case CREATE_FAILED -> reportAction(ACTION_CREATE_FAILED);
			case NO_RELIC -> reportAction(ACTION_NO_RELIC);
			case NOT_ENOUGH_FUEL -> reportAction(ACTION_NOT_ENOUGH_FUEL);
			case NO_SAFE_POSITION -> reportAction(ACTION_NO_SAFE_POSITION);
			case LIMIT_REACHED -> reportAction(ACTION_LIMIT_REACHED);
			case COOLDOWN -> reportAction(ACTION_RESPAWN_WAIT);
		}
		return true;
	}

	public int gearLook() { return gearLook.get(); }
	public float gearPercent(int index) { return Float.intBitsToFloat(gearPercent[index].get()); }

	public void rename(ServerPlayer player, String id, String text) {
		if (player != owner || !stillValid(player) || id.isEmpty() || !reloadAuthoritativeStateIfChanged(player, true)) return;
		ItemStack relic = summonerContainer.getItem(RELIC_SLOT);
		if (!id.equals(relicIdentity(relic)) || !EchoIdentity.rename(relic, text)) return;
		summonerContainer.setChanged();
		broadcastChanges();
	}

	private void reportAction(int action) {
		this.actionSequence = (this.actionSequence + 1) & 0x07FFFFFF;
		this.actionFeedback.set((this.actionSequence << 8) | (action & 0xFF));
	}

	private boolean isOriginalSummonerPresent() {
		return !currentSummonerStack().isEmpty();
	}

	private ItemStack currentSummonerStack() {
		if (this.summonerId == null) {
			return ItemStack.EMPTY;
		}
		ItemStack current = stackAt(this.owner.getInventory(), this.sourceInventorySlot);
		return TestEchoSummonerItem.hasSummoner(current, this.summonerId) ? current : ItemStack.EMPTY;
	}

	private boolean reloadAuthoritativeStateIfChanged(ServerPlayer player, boolean reportStale) {
		if (this.summonerId == null) return false;
		long currentRevision = EchoBindingSystem.stateRevision(player.level(), this.summonerId);
		if (currentRevision == this.observedStateRevision) return true;
		ItemStack authoritative = EchoBindingSystem.authoritativeSummoner(player.level(), this.summonerId);
		if (authoritative.isEmpty()) return false;
		this.loadingContents = true;
		for (int slot = 0; slot < this.summonerContainer.getContainerSize(); slot++) {
			this.summonerContainer.setItem(slot, ItemStack.EMPTY);
		}
		authoritative.getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY)
				.copyInto(this.summonerContainer.getItems());
		this.loadingContents = false;
		this.previousRelicId = relicIdentity(this.summonerContainer.getItem(RELIC_SLOT));
		this.observedStateRevision = currentRevision;
		if (reportStale) reportAction(ACTION_STALE_STATE);
		return !reportStale;
	}

	@Override
	public void clicked(int slotId, int button, ContainerInput clickType, Player player) {
		if (player instanceof ServerPlayer serverPlayer && !reloadAuthoritativeStateIfChanged(serverPlayer, true)) {
			broadcastChanges();
			return;
		}
		super.clicked(slotId, button, clickType, player);
	}

	@Override
	public ItemStack quickMoveStack(Player player, int index) {
		Slot slot = this.slots.get(index);
		if (!slot.hasItem() || !slot.mayPickup(player)) {
			return ItemStack.EMPTY;
		}

		ItemStack stack = slot.getItem();
		ItemStack original = stack.copy();
		if (index < CUSTOM_SLOT_COUNT) {
			if (!this.moveItemStackTo(stack, PLAYER_SLOT_START, PLAYER_SLOT_END, true)) {
				return ItemStack.EMPTY;
			}
		} else if (isFuel(stack)) {
			if (!this.moveItemStackTo(stack, FUEL_SLOT, FUEL_SLOT + 1, false)
					&& !this.moveItemStackTo(stack, 0, MODULE_SLOT_COUNT, false)) {
				return ItemStack.EMPTY;
			}
		} else if (isRelic(stack)) {
			if (!this.moveItemStackTo(stack, RELIC_SLOT, RELIC_SLOT + 1, false)) {
				return ItemStack.EMPTY;
			}
		} else if (EchoGear.slot(stack) >= 0) {
			int dest = EchoGear.slot(stack);
			if (slots.get(dest).hasItem() || !moveItemStackTo(stack, dest, dest + 1, false)) return ItemStack.EMPTY;
		} else if (!this.moveItemStackTo(stack, 0, MODULE_SLOT_COUNT, false)) {
			return ItemStack.EMPTY;
		}

		if (stack.isEmpty()) {
			slot.setByPlayer(ItemStack.EMPTY);
		} else {
			slot.setChanged();
		}
		if (stack.getCount() == original.getCount()) {
			return ItemStack.EMPTY;
		}
		slot.onTake(player, stack);
		return original;
	}

	@Override
	public boolean stillValid(Player player) {
		if (player.level().isClientSide()) {
			return stackAt(player.getInventory(), this.sourceInventorySlot).getItem() instanceof TestEchoSummonerItem;
		}
		return player == this.owner && isOriginalSummonerPresent();
	}

	@Override
	public void removed(Player player) {
		// Slot changes have already been committed synchronously. The entity may have used
		// durability since the last broadcast, so never push an old menu snapshot on close.
		if (player instanceof ServerPlayer serverPlayer) reloadAuthoritativeStateIfChanged(serverPlayer, false);
		super.removed(player);
	}

	public int sourceInventorySlot() {
		return this.sourceInventorySlot;
	}

	public SimpleContainer summonerContainer() {
		return this.summonerContainer;
	}

	public boolean allowsDirectInsertionIntoSource(Slot slot, Player player) {
		boolean lockedSource = player == this.owner
				&& slot instanceof LockedSlot
				&& slot.container == this.owner.getInventory()
				&& slot.getContainerSlot() == this.sourceInventorySlot;
		if (!lockedSource) {
			return false;
		}
		return this.owner.level().isClientSide()
				? slot.getItem().getItem() instanceof TestEchoSummonerItem
				: !currentSummonerStack().isEmpty();
	}

	public boolean insertIntoOpenSummoner(ItemStack carried) {
		if (carried.isEmpty()
				|| (!this.owner.level().isClientSide() && currentSummonerStack().isEmpty())) {
			return false;
		}
		if (isFuel(carried)) {
			return insertIntoMenuSlot(FUEL_SLOT, carried, carried.getCount());
		}
		if (isRelic(carried)) {
			return insertIntoMenuSlot(RELIC_SLOT, carried, 1);
		}
		int gear = EchoGear.slot(carried);
		if (gear >= 0) return insertIntoMenuSlot(gear, carried, 1);
		if (EchoSummonerAccessory.isAccessory(carried)) {
			for (int moduleSlot = 0; moduleSlot < MODULE_SLOT_COUNT; moduleSlot++) {
				if (insertIntoMenuSlot(moduleSlot, carried, 1)) {
					return true;
				}
			}
		}
		return false;
	}

	private boolean insertIntoMenuSlot(int menuSlot, ItemStack carried, int maximumAmount) {
		int previousCount = carried.getCount();
		this.slots.get(menuSlot).safeInsert(carried, maximumAmount);
		return carried.getCount() < previousCount;
	}

	public boolean matchesSummoner(UUID id) {
		return id != null && id.equals(this.summonerId);
	}

	public ItemStack relicStackForProgress() {
		return this.summonerContainer.getItem(RELIC_SLOT);
	}

	public void markRelicProgressChanged() {
		this.summonerContainer.setChanged();
	}

	public boolean isSpiritPresent() {
		return this.spiritPresent.get() != 0;
	}

	public int actionFeedbackValue() {
		return this.actionFeedback.get();
	}

	public int relicLevel() {
		return this.relicLevel.get();
	}

	public int relicExperience() {
		return this.relicExperience.get();
	}

	public int relicExperienceNeeded() {
		return this.relicExperienceNeeded.get();
	}

	public long spiritHealth() {
		return this.spiritHealth.get();
	}

	public long spiritMaximumHealth() {
		return this.spiritMaximumHealth.get();
	}

	public long spiritAttackDamage() {
		return this.spiritAttackDamage.get();
	}

	public int spiritAttackSpeed() { return this.spiritAttackSpeed.get(); }
	public int spiritArmor() { return this.spiritArmor.get(); }
	public int spiritMovement() { return this.spiritMovement.get(); }
	public int spiritAlertRange() { return alertRange.get(); }
	// Compare the displayed values with the unequipped relic. The client may have different local settings.
	public double maximumHealthChange() { return spiritMaximumHealth() - Math.round(EchoRelicState.maximumHealth(relicStackForProgress()) * 10); }
	public double attackDamageChange() { return spiritAttackDamage() - Math.round(EchoRelicState.attackDamage(relicStackForProgress()) * 10); }
	public double armorChange() { return spiritArmor() - Math.round(EchoRelicState.armor(relicStackForProgress()) * 10); }
	public double movementChange() { return spiritMovement() - EchoRelicState.movementPercent(relicStackForProgress()); }
	public double attackSpeedChange() { return spiritAttackSpeed() - Math.round(2000F / EchoRelicState.attackIntervalTicks(relicStackForProgress())); }
	public double accessoryAlertRangeChange() {
		double base = EchoHeroType.fromRelic(relicStackForProgress()).baseSight();
		return spiritAlertRange() - Math.round(Math.min(base, isWaiting() ? 8.0 : 32.0));
	}
	private boolean isWaiting() { return activityMode() == EchoRelicState.ActivityMode.WAIT.ordinal(); }
	public int summonCostPercent() { return this.summonCostPercent.get(); }
	public int fuelAmount() { return this.fuelAmount.get(); }
	public int respawnWait() { return this.respawnWait.get(); }
	public int traitMask() {
		return this.traitMaskLow.get() & 0xFFFF | (this.traitMaskHigh.get() & 0xFFFF) << 16;
	}
	public int biomeAffinity() { return this.biomeAffinity.get(); }
	public int relicSyncToken() { return this.relicSyncToken.get(); }
	public int activityMode() { return this.activityMode.get(); }
	public int alertMode() { return this.alertMode.get(); }
    public int assistMode() { return this.assistMode.get(); }
    public double skillAttackDamage() { return Float.intBitsToFloat(this.skillAttackSnapshot.get()); }
	public int enabledSkills() { return this.enabledSkills.get(); }
	public int heroType() { return this.heroType.get(); }
	public int skillCount() { return this.skillCount.get(); }
	public int egyptianArrowMode() { return this.egyptianArrowMode.get(); }
	public int shieldCharges() { return this.shieldCharges.get(); }
	public int shieldChargeProgress() { return this.shieldChargeProgress.get(); }
	public int vikingRage() { return vikingRage.get(); }
	public boolean vikingEnraged() { return vikingEnraged.get() != 0; }
	public float vikingCooldownProgress(int skill) {
		return SkillStatus.cooldownProgress(skill, vikingHookRemaining.get(), vikingRushRemaining.get());
	}

	private void setVikingSkillStatus(SkillStatus status) {
		vikingRage.set(status.rage());
		vikingEnraged.set(status.enraged() ? 1 : 0);
		vikingHookRemaining.set(status.hookRemaining());
		vikingRushRemaining.set(status.rushRemaining());
	}
	public int legionCooldownTicks() { return this.legionCooldownTicks.get(); }
	public boolean formationActive() { return this.formationActive.get() != 0; }
	public boolean shieldBondActive() { return this.shieldBondActive.get() != 0; }
	public boolean legionActive() { return this.legionActive.get() != 0; }

	private static boolean isFuel(ItemStack stack) {
		return SummonerFuel.isFuel(stack);
	}

	private static String relicIdentity(ItemStack stack) {
		return isRelic(stack) ? EchoRelicState.relicId(stack) : "";
	}

	public static int relicSyncToken(ItemStack stack) {
		String id = relicIdentity(stack);
		return id.isEmpty() ? 0 : (id.hashCode() & 0x7FFF) + 1;
	}

	private static boolean isRelic(ItemStack stack) {
		return stack.getItem() instanceof EchoRelicItem;
	}

	private final class ModuleSlot extends Slot {
		private final int moduleSlot;

		private ModuleSlot(SimpleContainer container, int slot, int x, int y) {
			super(container, slot, x, y);
			this.moduleSlot = slot;
		}

		@Override
		public boolean mayPlace(ItemStack stack) {
			return EchoSummonerAccessory.canInstall(stack, currentSummonerStack(), this.moduleSlot, summonerContainer);
		}
	}

	private static final class FuelSlot extends Slot {
		private FuelSlot(SimpleContainer container, int slot, int x, int y) {
			super(container, slot, x, y);
		}

		@Override
		public boolean mayPlace(ItemStack stack) {
			return isFuel(stack);
		}
	}

	private static final class RelicSlot extends Slot {
		private RelicSlot(SimpleContainer container, int slot, int x, int y) {
			super(container, slot, x, y);
		}

		@Override
		public boolean mayPlace(ItemStack stack) {
			return isRelic(stack);
		}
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
