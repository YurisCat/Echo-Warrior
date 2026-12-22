package com.yuriscat.echowarrior.client;

import net.minecraft.world.inventory.Slot;
import com.yuriscat.echowarrior.entity.EquippedEchoMob;
import com.yuriscat.echowarrior.item.EchoGear;
import com.yuriscat.echowarrior.item.EchoIdentity;
import com.yuriscat.echowarrior.item.EchoRelicState;
import com.yuriscat.echowarrior.network.RenameEchoPayload;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket;
import com.yuriscat.echowarrior.EchoWarrior;
import com.yuriscat.echowarrior.ModEntities;
import com.yuriscat.echowarrior.ModItems;
import com.yuriscat.echowarrior.item.EchoBiomeAffinity;
import com.yuriscat.echowarrior.item.EchoHeroType;
import com.yuriscat.echowarrior.item.EchoRelicItem;
import com.yuriscat.echowarrior.item.EchoTrait;
import com.yuriscat.echowarrior.layout.SummonerLayout;
import com.yuriscat.echowarrior.layout.SummonerLayout.Element;
import com.yuriscat.echowarrior.menu.SummonerMenu;
import com.yuriscat.echowarrior.item.SummonerFuel;
import com.yuriscat.echowarrior.config.TunerConfig;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import org.lwjgl.glfw.GLFW;

import java.util.List;
import java.util.Optional;

public final class SummonerPreviewScreen extends AbstractContainerScreen<SummonerMenu> {
	private static final int IMAGE_WIDTH = SummonerLayout.GUI_WIDTH;
	private static final int IMAGE_HEIGHT = SummonerLayout.GUI_HEIGHT;
	private static final int PRIMARY_TEXT_COLOR = 0xFFFFFFFF;
	private static final int HEADER_TEXT_COLOR = 0xFFE0E0E0;
	private static final int POSITIVE_TEXT_COLOR = 0xFF55FF55;
	private static final int NEGATIVE_TEXT_COLOR = 0xFFFF5555;
	private static final int SUMMON_BUTTON_WIDTH = 56;
	private static final int SUMMON_BUTTON_HEIGHT = 19;
	private static final int MAX_BUTTON_SOUL_PARTICLES = 72;
	private static final int[] MODULE_SLOT_X = {8, 37, 66, 94, 123, 152};
	private static final int[] ATTRIBUTE_ICON_X = {61, 134, 61, 116, 61, 116, 61, 116};
	private static final int[] ATTRIBUTE_ICON_Y = {19, 19, 32, 32, 45, 45, 58, 58};
	private static final String[] ACTIVITY_MODE_TRANSLATION_KEYS = {
			"gui.echo_warrior.summoner.activity.follow",
			"gui.echo_warrior.summoner.activity.wait",
			"gui.echo_warrior.summoner.activity.wander"
	};
	private static final String[] ASSIST_MODE_TRANSLATION_KEYS = {
            "gui.echo_warrior.summoner.assist.off", "gui.echo_warrior.summoner.assist.safe", "gui.echo_warrior.summoner.assist.all"
    };
    private static final Identifier[] ASSIST_ICONS = {icon("modes/assist/off.png"), icon("modes/assist/safe.png"), icon("modes/assist/all.png")};
    private static final String[] ALERT_MODE_TRANSLATION_KEYS = {
			"gui.echo_warrior.summoner.alert.aggressive",
			"gui.echo_warrior.summoner.alert.defensive",
			"gui.echo_warrior.summoner.alert.peaceful"
	};

	private static final Identifier BACKGROUND = EchoWarrior.id("textures/gui/summoner/gear/screen.png");
	private static final Identifier[] ATTRIBUTE_ICONS = {
			icon("attributes/health.png"),
			icon("attributes/level.png"),
			icon("attributes/attack_damage.png"),
			icon("attributes/attack_speed.png"),
			icon("attributes/armor.png"),
			icon("attributes/movement_speed.png"),
			icon("attributes/alert_range.png"),
			icon("attributes/summon_cost_ratio.png")
	};
	private static final String[] VIKING_SKILLS = {"coastal_raider", "hook_axe", "blood_rush", "ullrs_ship", "berserkers_rage"};
	private static final Identifier[] VIKING_ENRAGED_ICONS = vikingIcons("_enraged");
	private static Identifier[] vikingIcons(String suffix) {
		return java.util.Arrays.stream(VIKING_SKILLS).map(name -> icon("skills/viking_berserker/" + name + suffix + ".png")).toArray(Identifier[]::new);
	}
	private static final Identifier[][] SKILL_ICONS = {
			{
					icon("skills/roman_legionary/soldier_formation.png"),
					icon("skills/roman_legionary/legionary_bulwark.png"),
					icon("skills/roman_legionary/shield_charge.png"),
					icon("skills/roman_legionary/legion_endures.png")
			},
			{
					icon("skills/aztec_warrior/quetzalcoatls_curse.png"),
					icon("skills/aztec_warrior/huitzilopochtlis_blessing.png"),
					icon("skills/aztec_warrior/obsidian_wound.png"),
					icon("skills/aztec_warrior/pursuit.png"),
					icon("skills/aztec_warrior/macuahuitl_mastery.png")
			},
			{
					icon("skills/egyptian_archer/cat_god.png"),
					icon("skills/egyptian_archer/leaf_arrow.png"),
					icon("skills/egyptian_archer/chariot_volley.png"),
					icon("skills/egyptian_archer/backstep.png")
			},
			{
					icon("skills/guandao_warrior/armor_clad.png"),
					icon("skills/guandao_warrior/growing_valor.png"),
					icon("skills/guandao_warrior/crescent_blade.png"),
					icon("skills/guandao_warrior/guandao_combo.png")
			},
			{
					icon("skills/japanese_samurai/zanshin.png"),
					icon("skills/japanese_samurai/fumikomi.png"),
					icon("skills/japanese_samurai/zan.png"),
					icon("skills/japanese_samurai/stab.png")
			},
			vikingIcons("")
	};
	private static final Identifier EGYPTIAN_LEAF_ARROW_ICON = icon("skills/egyptian_archer/leaf_arrow.png");
	private static final Identifier EGYPTIAN_CONE_ARROW_ICON = icon("skills/egyptian_archer/cone_arrow.png");
	private static final String[] ROMAN_SKILL_TRANSLATION_KEYS = {
			"gui.echo_warrior.summoner.skill.roman.formation",
			"gui.echo_warrior.summoner.skill.roman.bulwark",
			"gui.echo_warrior.summoner.skill.roman.charge",
			"gui.echo_warrior.summoner.skill.roman.endures"
	};
	private static final int[] ROMAN_SKILL_DESCRIPTION_LINES = {2, 1, 2, 2};
	private static final String[] AZTEC_SKILL_TRANSLATION_KEYS = {
			"gui.echo_warrior.summoner.skill.aztec.quetzalcoatls_curse",
			"gui.echo_warrior.summoner.skill.aztec.huitzilopochtlis_blessing",
			"gui.echo_warrior.summoner.skill.aztec.obsidian_wound",
			"gui.echo_warrior.summoner.skill.aztec.pursuit",
			"gui.echo_warrior.summoner.skill.aztec.macuahuitl"
	};
	private static final int[] AZTEC_SKILL_DESCRIPTION_LINES = {1, 2, 1, 2, 2};
	private static final String[] EGYPTIAN_SKILL_TRANSLATION_KEYS = {
			"gui.echo_warrior.summoner.skill.egyptian.cat_god",
			"gui.echo_warrior.summoner.skill.egyptian.leaf_arrow",
			"gui.echo_warrior.summoner.skill.egyptian.chariot_volley",
			"gui.echo_warrior.summoner.skill.egyptian.backstep"
	};
	private static final int[] EGYPTIAN_SKILL_DESCRIPTION_LINES = {2, 2, 2, 2};
	private static final String[] GUANDAO_SKILL_TRANSLATION_KEYS = {
			"gui.echo_warrior.summoner.skill.guandao.armor_clad",
			"gui.echo_warrior.summoner.skill.guandao.growing_valor",
			"gui.echo_warrior.summoner.skill.guandao.crescent_blade",
			"gui.echo_warrior.summoner.skill.guandao.combo"
	};
	private static final int[] GUANDAO_SKILL_DESCRIPTION_LINES = {1, 2, 2, 3};
	private static final String[] SAMURAI_SKILL_TRANSLATION_KEYS = {
			"gui.echo_warrior.summoner.skill.samurai.zanshin",
			"gui.echo_warrior.summoner.skill.samurai.fumikomi",
			"gui.echo_warrior.summoner.skill.samurai.zan",
			"gui.echo_warrior.summoner.skill.samurai.stab"
	};
	private static final int[] SAMURAI_SKILL_DESCRIPTION_LINES = {3, 2, 2, 3};
	private static final Identifier[] TALENT_ICONS = {
			icon("traits/bad_temper.png"),
			icon("traits/lazy.png"),
			icon("traits/courage.png"),
			icon("traits/skinny.png"),
			icon("traits/sturdy.png"),
			icon("traits/undead_slayer.png"),
			icon("traits/arthropod_slayer.png"),
			icon("traits/raider_slayer.png"),
			icon("traits/giant_slayer.png"),
			icon("traits/nether_reaper.png"),
			icon("traits/end_reaper.png"),
			icon("traits/otherworld_reaper.png"),
			icon("traits/biome_affinity_woodland.png"),
			icon("traits/night_owl.png"),
			icon("traits/perfectionist.png"),
			icon("traits/last_stand.png"),
			icon("traits/unyielding.png"),
			icon("traits/eloquence.png"),
			icon("traits/wise.png"),
			icon("traits/mentor.png"),
			icon("traits/lucky.png"),
			icon("traits/fishing.png")
	};
	private static final Identifier[] BIOME_AFFINITY_ICONS = {
			icon("traits/biome_affinity_woodland.png"),
			icon("traits/biome_affinity_openland.png"),
			icon("traits/biome_affinity_wasteland.png"),
			icon("traits/biome_affinity_cold.png"),
			icon("traits/biome_affinity_waters.png"),
			icon("traits/biome_affinity_underground.png")
	};
	private static final Identifier[] ACTIVITY_ICONS = {
			icon("modes/activity/follow.png"),
			icon("modes/activity/wait.png"),
			icon("modes/activity/wander.png")
	};
	private static final Identifier[] ALERT_ICONS = {
			icon("modes/alert/aggressive.png"),
			icon("modes/alert/defensive.png"),
			icon("modes/alert/peaceful.png")
	};
	private static final Identifier FUEL_HINT = icon("slot_hints/fuel_slot_hint.png");
	private static final Identifier RELIC_HINT = icon("slot_hints/relic_slot_hint.png");
	private static final Identifier MODE_DEFAULT = icon("widgets/mode_default.png");
	private static final Identifier MODE_HOVER = icon("widgets/mode_hover.png");
	private static final Identifier MODE_PRESSED = icon("widgets/mode_pressed.png");
	private static final Identifier SKILL_OCCUPIED = icon("widgets/skill_occupied.png");
	private static final Identifier SKILL_EMPTY = icon("widgets/skill_empty.png");
	private static final Identifier SUMMON_DEFAULT = icon("widgets/summon_default.png");
	private static final Identifier SUMMON_HOVER = icon("widgets/summon_hover.png");
	private static final Identifier SUMMON_PRESSED = icon("widgets/summon_pressed.png");
	private static final Identifier EXPERIENCE_BACKGROUND = icon("bars/experience_background.png");
	private static final Identifier EXPERIENCE_FILL = icon("bars/experience_fill.png");
	private static final Identifier FUEL_FILL = icon("bars/fuel_fill.png");

	private final SummonerLayout layout = SummonerLayout.get();
	private LivingEntity previewEntity;
	private int previewHeroType = -1;
	private boolean summonButtonHeld;
	private int feedbackTicks;
	private int lastFeedbackValue;
	private int feedbackCode;
	private final List<FuelTransferParticle> fuelTransferParticles = new java.util.ArrayList<>();
	private final List<ButtonSoulParticle> buttonSoulParticles = new java.util.ArrayList<>();

	public SummonerPreviewScreen(SummonerMenu menu, Inventory inventory, Component title) {
		super(menu, inventory, title, IMAGE_WIDTH, IMAGE_HEIGHT);
		this.titleLabelX = -1000;
		this.titleLabelY = -1000;
		this.inventoryLabelX = -1000;
		this.inventoryLabelY = -1000;
	}

	private static Identifier icon(String path) {
		return EchoWarrior.id("textures/gui/summoner/" + path);
	}

	@Override
	protected void init() {
		super.init();
		refreshPreviewEntity();
		previousWeapon = menu.getSlot(EchoGear.WEAPON).getItem();
		previousRelic = hasRelicLoaded() ? EchoRelicState.relicId(menu.relicStackForProgress()) : "";
		nameEditor = addRenderableWidget(new EditBox(font, 0, 0, 80, 11, gearText("edit")));
		nameEditor.setBordered(false);
		nameEditor.setMaxLength(EchoIdentity.MAX_CHARS * 2);
		nameEditor.setResponder(text -> {
			if (text.codePointCount(0, text.length()) > EchoIdentity.MAX_CHARS)
				nameEditor.setValue(text.substring(0, text.offsetByCodePoints(0, EchoIdentity.MAX_CHARS)));
		});
		nameEditor.setTextColor(0xFFFFFFFF);
		nameEditor.setVisible(false);
		editingId = "";
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
		refreshPreviewEntity();
		this.extractTransparentBackground(graphics);
		graphics.blit(
				RenderPipelines.GUI_TEXTURED,
				BACKGROUND,
				this.leftPos,
				this.topPos,
				0.0F,
				0.0F,
				IMAGE_WIDTH,
				IMAGE_HEIGHT,
				IMAGE_WIDTH,
				IMAGE_HEIGHT
		);

		boolean relicLoaded = hasRelicLoaded();
		if (relicLoaded && this.previewEntity != null) {
			if (previewEntity instanceof EquippedEchoMob preview) {
				preview.previewLook(menu.gearLook());
				for (int i = 0; i < EchoGear.SLOTS.length; i++) {
					ItemStack item = menu.getSlot(EchoGear.START + i).getItem();
					if (i == 4 && EchoGear.ranged(item) && !rangedHero()) item = ItemStack.EMPTY;
					if (!ItemStack.matches(preview.getItemBySlot(EchoGear.SLOTS[i]), item))
						preview.setItemSlot(EchoGear.SLOTS[i], item.copy());
				}
			}
			if (previewEntity instanceof com.yuriscat.echowarrior.entity.VikingBerserkerEchoEntity viking) viking.setPreviewEnraged(menu.vikingEnraged());
			InventoryScreen.extractEntityInInventoryFollowsMouse(
					graphics,
					x(Element.MODEL, 8),
					y(Element.MODEL, 20),
					x(Element.MODEL, 57),
					y(Element.MODEL, 90),
					25,
					0.0F,
					mouseX,
					mouseY,
					this.previewEntity
			);
		}

		renderAttributeIcons(graphics, relicLoaded);
		renderSkillIcons(graphics, relicLoaded);
		renderTalentIcons(graphics, relicLoaded);
		renderModeButtons(graphics, relicLoaded, mouseX, mouseY);
		renderSummonButton(graphics, relicLoaded, mouseX, mouseY);
		renderProgressFills(graphics, relicLoaded);
		renderFuelTransferParticles(graphics);
		renderButtonSoulParticles(graphics, partialTick);
		renderEmptySlotHints(graphics);
		renderGear(graphics, mouseX, mouseY);
	}

	@Override
	protected void extractLabels(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
		boolean relicLoaded = hasRelicLoaded();
		if (editingId.isEmpty()) {
			Component heroName = relicLoaded ? EchoIdentity.title(menu.relicStackForProgress()) : Component.translatable("gui.echo_warrior.summoner.hero.none");
			int available = relicLoaded ? nameWidth() : 115;
			int x = rx(Element.TITLE, 8), y = ry(Element.TITLE, 7);
			if (font.width(heroName) > available) {
				graphics.text(font, font.plainSubstrByWidth(heroName.getString(), available - font.width("…")) + "…", x, y, PRIMARY_TEXT_COLOR, true);
				if (isInside(mouseX, mouseY, leftPos + x, topPos + y, available, 10)) graphics.setTooltipForNextFrame(font, heroName, mouseX, mouseY);
			} else drawFittedText(graphics, heroName, x, y, available, PRIMARY_TEXT_COLOR, true);
		}
		if (relicLoaded) {
			drawFittedText(graphics, Component.literal(decimal(menu.spiritHealth()) + "/" + decimal(menu.spiritMaximumHealth())),
					rx(Element.BASIC_INFO, 72), ry(Element.BASIC_INFO, 21), 60, attributeColor(menu.maximumHealthChange()), true);
			drawFittedText(graphics, Component.literal(Integer.toString(menu.relicLevel())), rx(Element.BASIC_INFO, 145),
					ry(Element.BASIC_INFO, 21), 24, PRIMARY_TEXT_COLOR, true);
			drawFittedText(graphics, Component.literal(decimal(menu.spiritAttackDamage())), rx(Element.BASIC_INFO, 72),
					ry(Element.BASIC_INFO, 34), 42, attributeColor(menu.attackDamageChange()), true);
			graphics.text(this.font, this.menu.spiritAttackSpeed() + "%", rx(Element.BASIC_INFO, 127), ry(Element.BASIC_INFO, 34), attributeColor(menu.attackSpeedChange()), true);
			drawFittedText(graphics, Component.literal(decimal(menu.spiritArmor())), rx(Element.BASIC_INFO, 72),
					ry(Element.BASIC_INFO, 47), 42, attributeColor(menu.armorChange()), true);
			drawFittedText(graphics, Component.literal(menu.spiritMovement() + "%"), rx(Element.BASIC_INFO, 127),
					ry(Element.BASIC_INFO, 47), 42, attributeColor(menu.movementChange()), true);
			graphics.text(this.font, Integer.toString(this.menu.spiritAlertRange()),
					rx(Element.BASIC_INFO, 72), ry(Element.BASIC_INFO, 60),
					attributeColor(this.menu.accessoryAlertRangeChange()), true);
			graphics.text(this.font, this.menu.summonCostPercent() + "%", rx(Element.BASIC_INFO, 127), ry(Element.BASIC_INFO, 60), PRIMARY_TEXT_COLOR, true);
		}

		drawFittedText(graphics, Component.translatable("gui.echo_warrior.summoner.section.assist"),
                rx(Element.ASSIST, 179), ry(Element.ASSIST, 45), 55, PRIMARY_TEXT_COLOR, true);
        drawFittedText(graphics, Component.translatable("gui.echo_warrior.summoner.section.activity"),
				rx(Element.ACTIVITY, 179), ry(Element.ACTIVITY, 78), 55, PRIMARY_TEXT_COLOR, true);
		drawFittedText(graphics, Component.translatable("gui.echo_warrior.summoner.section.alert"),
				rx(Element.ALERT, 179), ry(Element.ALERT, 111), 55, PRIMARY_TEXT_COLOR, true);
		drawCenteredFittedText(graphics, summonButtonText(relicLoaded),
				rx(Element.SUMMON_BUTTON, 206), ry(Element.SUMMON_BUTTON, 148), SUMMON_BUTTON_WIDTH - 8, HEADER_TEXT_COLOR);
		renderAttributeTooltips(graphics, mouseX, mouseY, relicLoaded);
		renderInteractiveTooltips(graphics, mouseX, mouseY, relicLoaded);
		renderFeedbackToast(graphics);
	}

	private void renderFeedbackToast(GuiGraphicsExtractor graphics) {
		Component message = feedbackText();
		if (message == null) return;
		int left = 178 + SummonerLayout.SHIFT;
		int top = 4;
		int width = 63;
		boolean error = this.feedbackCode == SummonerMenu.ACTION_NO_RELIC
				|| this.feedbackCode == SummonerMenu.ACTION_INVALID_SUMMONER
				|| this.feedbackCode == SummonerMenu.ACTION_CREATE_FAILED
				|| this.feedbackCode == SummonerMenu.ACTION_NOT_ENOUGH_FUEL
				|| this.feedbackCode == SummonerMenu.ACTION_RESPAWN_WAIT
				|| this.feedbackCode == SummonerMenu.ACTION_NO_SAFE_POSITION;
		List<FormattedCharSequence> lines = this.font.split(message, width - 12);
		int visibleLines = Math.min(lines.size(), 6);
		int height = 8 + visibleLines * 10;
		graphics.fill(left, top, left + width, top + height, error ? 0xDD3B2025 : 0xDD26382D);
		graphics.fill(left, top, left + 2, top + height, error ? 0xFFE47777 : 0xFF7DCE91);
		for (int index = 0; index < visibleLines; index++) {
			graphics.text(this.font, lines.get(index), left + 7, top + 5 + index * 10, 0xFFF4F0E8, false);
		}
	}

	private boolean hasRelicLoaded() {
		ItemStack relic = this.menu.summonerContainer().getItem(SummonerMenu.RELIC_SLOT);
		return relic.getItem() instanceof EchoRelicItem
				&& this.menu.relicSyncToken() != 0
				&& this.menu.relicSyncToken() == SummonerMenu.relicSyncToken(relic);
	}

	private void refreshPreviewEntity() {
		if (this.minecraft == null || this.minecraft.level == null || !hasRelicLoaded()) return;
		int hero = this.menu.heroType();
		if (this.previewEntity != null && this.previewHeroType == hero) return;
		this.previewHeroType = hero;
		this.previewEntity = switch (EchoHeroType.values()[Math.clamp(hero, 0, EchoHeroType.values().length - 1)]) {
			case ROMAN_LEGIONARY -> ModEntities.ROMAN_LEGIONARY_ECHO.create(this.minecraft.level, EntitySpawnReason.LOAD);
			case AZTEC_WARRIOR -> ModEntities.AZTEC_WARRIOR_ECHO.create(this.minecraft.level, EntitySpawnReason.LOAD);
			case EGYPTIAN_ARCHER -> ModEntities.EGYPTIAN_ARCHER_ECHO.create(this.minecraft.level, EntitySpawnReason.LOAD);
			case GUANDAO_WARRIOR -> ModEntities.GUANDAO_WARRIOR_ECHO.create(this.minecraft.level, EntitySpawnReason.LOAD);
			case JAPANESE_SAMURAI -> ModEntities.JAPANESE_SAMURAI_ECHO.create(this.minecraft.level, EntitySpawnReason.LOAD);
			case VIKING_BERSERKER -> ModEntities.VIKING_BERSERKER_ECHO.create(this.minecraft.level, EntitySpawnReason.LOAD);
		};
	}

	private void renderAttributeIcons(GuiGraphicsExtractor graphics, boolean active) {
		if (!active) {
			return;
		}
		for (int index = 0; index < ATTRIBUTE_ICONS.length; index++) {
			blitSized(
					graphics,
					ATTRIBUTE_ICONS[index],
					x(Element.BASIC_INFO, ATTRIBUTE_ICON_X[index]),
					y(Element.BASIC_INFO, ATTRIBUTE_ICON_Y[index]),
					11,
					11
			);
		}
	}

	private void renderSkillIcons(GuiGraphicsExtractor graphics, boolean active) {
		Identifier[] icons = SKILL_ICONS[Math.clamp(this.menu.heroType(), 0, SKILL_ICONS.length - 1)].clone();
		if (this.menu.heroType() == EchoHeroType.EGYPTIAN_ARCHER.ordinal() && icons.length > 1) {
			icons[1] = this.menu.egyptianArrowMode() == 2 ? EGYPTIAN_CONE_ARROW_ICON : EGYPTIAN_LEAF_ARROW_ICON;
		}
		if (this.menu.vikingEnraged() && this.menu.heroType() == EchoHeroType.VIKING_BERSERKER.ordinal()) icons = VIKING_ENRAGED_ICONS;
		int count = active ? Math.min(this.menu.skillCount(), icons.length) : 0;
		for (int index = 0; index < 5; index++) {
			Identifier frame = active && index < count ? SKILL_OCCUPIED : SKILL_EMPTY;
			blitSized(graphics, frame, x(Element.SKILLS, 61 + index * 22), y(Element.SKILLS, 71), 20, 20);
		}
		if (!active) {
			return;
		}
		for (int index = 0; index < count; index++) {
			int iconX = x(Element.SKILLS, 63 + index * 22);
			int iconY = y(Element.SKILLS, 73);
			blit16(graphics, icons[index], iconX, iconY);
			EchoHeroType heroType = EchoHeroType.values()[Math.clamp(
					this.menu.heroType(), 0, EchoHeroType.values().length - 1)];
			boolean activeChargeSkill = switch (heroType) {
				case ROMAN_LEGIONARY -> index == 2;
				case AZTEC_WARRIOR, EGYPTIAN_ARCHER -> index == 3;
				case GUANDAO_WARRIOR, VIKING_BERSERKER -> false;
				case JAPANESE_SAMURAI -> index == 1;
			};
			boolean activeCooldownSkill = heroType == EchoHeroType.GUANDAO_WARRIOR && index == 3;
			int maximumCharges = switch (heroType) {
				case ROMAN_LEGIONARY -> 3;
				case AZTEC_WARRIOR, EGYPTIAN_ARCHER -> 2;
				case GUANDAO_WARRIOR, VIKING_BERSERKER -> 0;
				case JAPANESE_SAMURAI -> 3;
			};
			if ((activeChargeSkill && this.menu.shieldCharges() < maximumCharges)
					|| (activeCooldownSkill && this.menu.shieldChargeProgress() < 1000)) {
				renderRadialCooldown(graphics, iconX, iconY, this.menu.shieldChargeProgress() / 1000.0F);
			}
			if (heroType == EchoHeroType.ROMAN_LEGIONARY && index == 3 && this.menu.legionCooldownTicks() > 0) {
				renderRadialCooldown(graphics, iconX, iconY, 1.0F - this.menu.legionCooldownTicks() / 400.0F);
			}
			if (heroType == EchoHeroType.JAPANESE_SAMURAI && index == 3 && this.menu.legionCooldownTicks() > 0) {
				renderRadialCooldown(graphics, iconX, iconY, 1.0F - this.menu.legionCooldownTicks() / 200.0F);
			}
			if (heroType == EchoHeroType.VIKING_BERSERKER) {
				float progress = this.menu.vikingCooldownProgress(index);
				if (progress < 1F) renderRadialCooldown(graphics, iconX, iconY, progress);
			}
			if ((this.menu.enabledSkills() & 1 << index) == 0) {
				graphics.fill(iconX, iconY, iconX + 16, iconY + 16, 0x99000000);
				for (int pixel = 1; pixel < 15; pixel++) {
					graphics.fill(iconX + pixel, iconY + pixel, iconX + pixel + 1, iconY + pixel + 1, 0xFFE05050);
				}
			}
			if (heroType == EchoHeroType.ROMAN_LEGIONARY && index == 3 && this.menu.legionActive()) {
				drawBorder(graphics, iconX - 1, iconY - 1, iconX + 17, iconY + 17, 0xFFD8B55A);
			}
			if (activeChargeSkill) {
				renderSkillNumber(graphics, this.font, iconX, iconY, this.menu.shieldCharges(), 0xFFFFFFFF);
			}
			if (heroType == EchoHeroType.VIKING_BERSERKER && index == 4) {
				renderVikingRage(graphics, this.font, iconX, iconY, this.menu.vikingRage(), this.menu.vikingEnraged());
			}
		}
	}

	static void renderVikingRage(GuiGraphicsExtractor graphics, Font font, int iconX, int iconY, int rage, boolean enraged) {
		if (rage > 0) renderSkillNumber(graphics, font, iconX, iconY, rage, enraged ? 0xFFFF5050 : 0xFFFFAA33);
	}

	private static void renderSkillNumber(GuiGraphicsExtractor graphics, Font font, int iconX, int iconY, int number, int color) {
		String label = Integer.toString(number);
		graphics.text(font, label, iconX + 16 - font.width(label), iconY + 8, color, true);
	}

	private static void renderRadialCooldown(GuiGraphicsExtractor graphics, int left, int top, float progress) {
		float reveal = Math.clamp(progress, 0.0F, 1.0F) * (float)(Math.PI * 2.0);
		for (int py = 0; py < 16; py++) {
			for (int px = 0; px < 16; px++) {
				double angle = Math.atan2(px - 7.5, 7.5 - py);
				if (angle < 0.0) angle += Math.PI * 2.0;
				if (angle > reveal) graphics.fill(left + px, top + py, left + px + 1, top + py + 1, 0xA8000000);
			}
		}
	}

	private void renderTalentIcons(GuiGraphicsExtractor graphics, boolean active) {
		if (!active) {
			return;
		}
		int count = Integer.bitCount(this.menu.traitMask());
		int displayed = 0;
		for (int talentIndex = 0; talentIndex < TALENT_ICONS.length; talentIndex++) {
			if ((this.menu.traitMask() & 1 << talentIndex) == 0) continue;
			int slotX = 157 - (count - 1 - displayed) * 11;
			blitSized(
					graphics,
					talentIcon(talentIndex),
					x(Element.TALENTS, slotX),
					y(Element.TALENTS, 6),
					11,
					11
			);
			displayed++;
		}
	}

	private Identifier talentIcon(int talentIndex) {
		if (talentIndex == EchoTrait.BIOME_AFFINITY.ordinal()) {
			return BIOME_AFFINITY_ICONS[EchoBiomeAffinity.byOrdinal(this.menu.biomeAffinity()).ordinal()];
		}
		return TALENT_ICONS[talentIndex];
	}

	private void renderModeButtons(GuiGraphicsExtractor graphics, boolean active, int mouseX, int mouseY) {
		for (int index = 0; index < 3; index++) {
			int assistX = x(Element.ASSIST, 178 + index * 19);
            int assistY = y(Element.ASSIST, 57);
            blitSized(graphics, modeFrame(active, index == this.menu.assistMode(), mouseX, mouseY, assistX, assistY), assistX, assistY, 18, 18);
            if (active) blit16(graphics, ASSIST_ICONS[index], assistX + 1, assistY + 1);
            int activityX = x(Element.ACTIVITY, 178 + index * 19);
			int activityY = y(Element.ACTIVITY, 90);
			int alertX = x(Element.ALERT, 178 + index * 19);
			int alertY = y(Element.ALERT, 123);
			Identifier activityFrame = modeFrame(active, index == this.menu.activityMode(), mouseX, mouseY, activityX, activityY);
			Identifier alertFrame = modeFrame(active, index == this.menu.alertMode(), mouseX, mouseY, alertX, alertY);
			blitSized(graphics, activityFrame, activityX, activityY, 18, 18);
			blitSized(graphics, alertFrame, alertX, alertY, 18, 18);
			if (active) {
				blit16(graphics, ACTIVITY_ICONS[index], activityX + 1, activityY + 1);
				blit16(graphics, ALERT_ICONS[index], alertX + 1, alertY + 1);
			}
		}
	}

	private Identifier modeFrame(boolean active, boolean selected, int mouseX, int mouseY, int x, int y) {
		if (active && selected) {
			return MODE_PRESSED;
		}
		if (active && isInside(mouseX, mouseY, x, y, 18, 18)) {
			return MODE_HOVER;
		}
		return MODE_DEFAULT;
	}

	private void renderSummonButton(GuiGraphicsExtractor graphics, boolean active, int mouseX, int mouseY) {
		int buttonX = x(Element.SUMMON_BUTTON, 178);
		int buttonY = y(Element.SUMMON_BUTTON, 143);
		Identifier texture = SUMMON_DEFAULT;
		if (active && this.summonButtonHeld) {
			texture = SUMMON_PRESSED;
		} else if (active && isInside(mouseX, mouseY, buttonX, buttonY, 56, 19)) {
			texture = SUMMON_HOVER;
		}
		blitSized(graphics, texture, buttonX, buttonY, 56, 19);
	}

	private void renderProgressFills(GuiGraphicsExtractor graphics, boolean active) {
		blitSized(
				graphics,
				EXPERIENCE_BACKGROUND,
				x(Element.EXPERIENCE, 8),
				y(Element.EXPERIENCE, 114),
				160,
				2
		);
		if (active) {
			int needed = this.menu.relicExperienceNeeded();
			int experienceWidth = this.menu.relicLevel() >= com.yuriscat.echowarrior.item.EchoRelicProgress.maxLevel()
					? 160
					: needed <= 0 ? 0 : Math.clamp(Math.round(this.menu.relicExperience() * 160.0F / needed), 0, 160);
			if (experienceWidth > 0) {
				blitRegion(graphics, EXPERIENCE_FILL, x(Element.EXPERIENCE, 8), y(Element.EXPERIENCE, 114), experienceWidth, 2, 160, 2);
			}
		}
		int fuelX = x(Element.FUEL_BAR, 179);
		int fuelY = y(Element.FUEL_BAR, 165);
		int fuelWidth = Math.clamp(Math.round(this.menu.fuelAmount() * 54.0F / SummonerFuel.capacity()), 0, 54);
		if (fuelWidth > 0) {
			blitRegion(graphics, FUEL_FILL, fuelX, fuelY, fuelWidth, 3, 54, 3);
			renderFuelParticles(graphics, fuelX, fuelY, fuelWidth);
		}
	}

	private void renderFuelParticles(GuiGraphicsExtractor graphics, int left, int top, int fillWidth) {
		long time = this.minecraft.level == null ? 0L : this.minecraft.level.getGameTime();
		int[] seeds = {1, 5, 9, 14, 19, 23, 29, 34, 41, 48};
		for (int index = 0; index < seeds.length; index++) {
			int particleX = Math.floorMod(seeds[index] + (int)(time / (3 + index % 3)), 54);
			if (particleX >= fillWidth) {
				continue;
			}
			int particleY = index % 3;
			int color = index % 2 == 0 ? 0xFF91FFFF : 0xFF57CBCD;
			graphics.fill(left + particleX, top + particleY, left + particleX + 1, top + particleY + 1, color);
		}
	}

	private void renderFuelTransferParticles(GuiGraphicsExtractor graphics) {
		for (FuelTransferParticle particle : this.fuelTransferParticles) {
			float progress = particle.age / (float)particle.lifetime;
			double eased = progress * progress * (3.0 - 2.0 * progress);
			double x = particle.startX + (particle.endX - particle.startX) * eased;
			double y = particle.startY + (particle.endY - particle.startY) * eased - Math.sin(progress * Math.PI) * particle.arc;
			graphics.fill((int)Math.round(x), (int)Math.round(y), (int)Math.round(x) + 1, (int)Math.round(y) + 1, particle.color);
		}
	}

	private void spawnFuelTransferParticles(boolean soulSand) {
		int count = 3 + this.minecraft.level.getRandom().nextInt(4);
		for (int index = 0; index < count && this.fuelTransferParticles.size() < 24; index++) {
			int startX = x(Element.FUEL_SLOT, 187) + this.minecraft.level.getRandom().nextInt(7) - 3;
			int startY = y(Element.FUEL_SLOT, 180) + this.minecraft.level.getRandom().nextInt(7) - 3;
			int endX = x(Element.FUEL_BAR, 179) + Math.clamp(Math.round(this.menu.fuelAmount() * 53.0F / SummonerFuel.capacity()), 1, 53);
			int endY = y(Element.FUEL_BAR, 166);
			int lifetime = 8 + this.minecraft.level.getRandom().nextInt(5);
			int color = soulSand ? (index % 2 == 0 ? 0xFF77D6CE : 0xFFB7F4E9) : (index % 2 == 0 ? 0xFF8B4A42 : 0xFFB66A55);
			this.fuelTransferParticles.add(new FuelTransferParticle(startX, startY, endX, endY, 3 + this.minecraft.level.getRandom().nextInt(5), lifetime, color));
		}
	}

	private void renderButtonSoulParticles(GuiGraphicsExtractor graphics, float partialTick) {
		for (ButtonSoulParticle particle : this.buttonSoulParticles) {
			double activeAge = particle.age + partialTick - particle.delay;
			if (activeAge < 0.0) continue;
			double progress = clamp01(activeAge / particle.lifetime);
			double eased = particle.inward ? easeInBack(progress) : easeOutBack(progress);
			double deltaX = particle.endX - particle.startX;
			double deltaY = particle.endY - particle.startY;
			double distance = Math.max(0.001, Math.sqrt(deltaX * deltaX + deltaY * deltaY));
			double waveEnvelope = Math.pow(Math.max(0.0, Math.sin(progress * Math.PI)), 0.72);
			double wobble = Math.sin(particle.phase + progress * Math.PI * 2.0 * particle.waves)
					* particle.sway * waveEnvelope;
			double x = particle.startX + deltaX * eased - deltaY / distance * wobble;
			double y = particle.startY + deltaY * eased + deltaX / distance * wobble;
			double fadeStart = particle.inward ? 0.82 : 0.58;
			double fade = 1.0 - smoothstep(fadeStart, 1.0, progress);
			double brightness = particle.inward
					? 0.62 + 0.38 * smoothstep(0.0, 0.72, progress)
					: 1.0;
			int alpha = Math.clamp((int)Math.round(255.0 * fade * brightness), 0, 255);
			if (alpha <= 0) continue;
			int color = alpha << 24 | particle.color & 0xFFFFFF;
			int glow = Math.max(1, alpha / 4) << 24 | particle.color & 0xFFFFFF;
			int size = particle.inward
					? (progress > 0.68 ? 2 : 1)
					: (progress < 0.28 ? 2 : 1);
			int px = (int)Math.round(x);
			int py = (int)Math.round(y);
			graphics.fill(px - 1, py, px + size + 1, py + 1, glow);
			graphics.fill(px, py - 1, px + 1, py + size + 1, glow);
			graphics.fill(px, py, px + size, py + size, color);
		}
	}

	private void spawnButtonSoulParticles(boolean dismissing) {
		if (this.minecraft.level == null) return;
		RandomSource random = this.minecraft.level.getRandom();
		int buttonLeft = x(Element.SUMMON_BUTTON, 178);
		int buttonTop = y(Element.SUMMON_BUTTON, 143);
		int count = dismissing ? 27 : 24;
		for (int index = 0; index < count && this.buttonSoulParticles.size() < MAX_BUTTON_SOUL_PARTICLES; index++) {
			double[] inside = randomPointInsideButton(random, buttonLeft, buttonTop);
			double[] around = randomPointAroundButton(random, buttonLeft, buttonTop);
			double startX = dismissing ? around[0] : inside[0];
			double startY = dismissing ? around[1] : inside[1];
			double endX = dismissing ? inside[0] : around[0];
			double endY = dismissing ? inside[1] : around[1];
			int color = index % 3 == 0 ? 0x61F4EB : index % 3 == 1 ? 0x50BFE6 : 0x477DE1;
			int delay = random.nextInt(5);
			int lifetime = 14 + random.nextInt(9);
			double sway = 2.0 + random.nextDouble() * 4.5;
			double phase = random.nextDouble() * Math.PI * 2.0;
			double waves = 0.8 + random.nextDouble() * 1.45;
			this.buttonSoulParticles.add(new ButtonSoulParticle(
					startX,
					startY,
					endX,
					endY,
					sway,
					phase,
					waves,
					delay,
					lifetime,
					color,
					dismissing
			));
		}
	}

	private static double[] randomPointInsideButton(RandomSource random, int left, int top) {
		return new double[] {
				left + 4.0 + random.nextDouble() * (SUMMON_BUTTON_WIDTH - 8.0),
				top + 3.0 + random.nextDouble() * (SUMMON_BUTTON_HEIGHT - 6.0)
		};
	}

	private static double[] randomPointAroundButton(RandomSource random, int left, int top) {
		double margin = 4.0 + random.nextDouble() * 11.0;
		return switch (random.nextInt(4)) {
			case 0 -> new double[] {left + random.nextDouble() * SUMMON_BUTTON_WIDTH, top - margin};
			case 1 -> new double[] {left + SUMMON_BUTTON_WIDTH + margin, top + random.nextDouble() * SUMMON_BUTTON_HEIGHT};
			case 2 -> new double[] {left + random.nextDouble() * SUMMON_BUTTON_WIDTH, top + SUMMON_BUTTON_HEIGHT + margin};
			default -> new double[] {left - margin, top + random.nextDouble() * SUMMON_BUTTON_HEIGHT};
		};
	}

	private static double easeOutBack(double progress) {
		double shifted = progress - 1.0;
		double strength = 1.45;
		return 1.0 + (strength + 1.0) * shifted * shifted * shifted
				+ strength * shifted * shifted;
	}

	private static double easeInBack(double progress) {
		double strength = 1.2;
		return (strength + 1.0) * progress * progress * progress
				- strength * progress * progress;
	}

	private static double smoothstep(double edge0, double edge1, double value) {
		double progress = clamp01((value - edge0) / (edge1 - edge0));
		return progress * progress * (3.0 - 2.0 * progress);
	}

	private static double clamp01(double value) {
		return Math.max(0.0, Math.min(1.0, value));
	}

	private void renderEmptySlotHints(GuiGraphicsExtractor graphics) {
		if (this.menu.summonerContainer().getItem(SummonerMenu.FUEL_SLOT).isEmpty()) {
			blit16(graphics, FUEL_HINT, x(Element.FUEL_SLOT, 179), y(Element.FUEL_SLOT, 172));
		}
		if (this.menu.summonerContainer().getItem(SummonerMenu.RELIC_SLOT).isEmpty()) {
			blit16(graphics, RELIC_HINT, x(Element.RELIC_SLOT, 217), y(Element.RELIC_SLOT, 172));
		}
	}

	private void renderAttributeTooltips(GuiGraphicsExtractor graphics, int mouseX, int mouseY, boolean active) {
		if (!active) {
			return;
		}
		int[][] boxes = {
				{61, 19, 71, 11}, {134, 19, 35, 11},
				{61, 32, 53, 11}, {116, 32, 53, 11},
				{61, 45, 53, 11}, {116, 45, 53, 11},
				{61, 58, 53, 11}, {116, 58, 53, 11}
		};
		Component[] descriptions = {
				Component.translatable(this.menu.isSpiritPresent()
						? "gui.echo_warrior.summoner.attribute.health"
						: "gui.echo_warrior.summoner.attribute.health_absent",
						decimal(this.menu.spiritHealth()), decimal(this.menu.spiritMaximumHealth())),
				Component.translatable("gui.echo_warrior.summoner.attribute.level", this.menu.relicLevel(), com.yuriscat.echowarrior.item.EchoRelicProgress.maxLevel()),
				Component.translatable("gui.echo_warrior.summoner.attribute.attack", decimal(this.menu.spiritAttackDamage())),
				Component.translatable("gui.echo_warrior.summoner.attribute.attack_speed", this.menu.spiritAttackSpeed() + "%"),
				Component.translatable("gui.echo_warrior.summoner.attribute.armor", decimal(this.menu.spiritArmor())),
				Component.translatable("gui.echo_warrior.summoner.attribute.movement", this.menu.spiritMovement() + "%"),
				Component.translatable("gui.echo_warrior.summoner.attribute.alert_range", this.menu.spiritAlertRange()),
				Component.translatable("gui.echo_warrior.summoner.attribute.fuel_cost", this.menu.summonCostPercent() + "%")
		};
		for (int index = 0; index < boxes.length; index++) {
			int[] box = boxes[index];
			if (isInside(mouseX, mouseY, x(Element.BASIC_INFO, box[0]), y(Element.BASIC_INFO, box[1]), box[2], box[3])) {
				graphics.setTooltipForNextFrame(this.font, descriptions[index], mouseX, mouseY);
				return;
			}
		}
	}

	private void renderInteractiveTooltips(GuiGraphicsExtractor graphics, int mouseX, int mouseY, boolean active) {
		if (active) {
			int traitCount = Integer.bitCount(this.menu.traitMask());
			int displayed = 0;
			for (int talentIndex = 0; talentIndex < TALENT_ICONS.length; talentIndex++) {
				if ((this.menu.traitMask() & 1 << talentIndex) == 0) continue;
				int slotX = 157 - (traitCount - 1 - displayed) * 11;
				if (isInside(mouseX, mouseY, x(Element.TALENTS, slotX), y(Element.TALENTS, 6), 11, 11)) {
					EchoTrait trait = EchoTrait.values()[talentIndex];
					Component name = Component.translatable(trait.nameTranslationKey());
					Component effect = Component.translatable(trait.descriptionTranslationKey());
					if (trait == EchoTrait.BIOME_AFFINITY) {
						EchoBiomeAffinity affinity = EchoBiomeAffinity.byOrdinal(this.menu.biomeAffinity());
						name = Component.translatable(affinity.nameTranslationKey());
					}
					showTooltip(graphics, mouseX, mouseY, name, effect);
					return;
				}
				displayed++;
			}

			boolean roman = this.menu.heroType() == EchoHeroType.ROMAN_LEGIONARY.ordinal();
			boolean aztec = this.menu.heroType() == EchoHeroType.AZTEC_WARRIOR.ordinal();
			boolean egyptian = this.menu.heroType() == EchoHeroType.EGYPTIAN_ARCHER.ordinal();
			boolean guandao = this.menu.heroType() == EchoHeroType.GUANDAO_WARRIOR.ordinal();
			boolean samurai = this.menu.heroType() == EchoHeroType.JAPANESE_SAMURAI.ordinal();
			if (roman) {
				for (int index = 0; index < Math.min(this.menu.skillCount(), ROMAN_SKILL_TRANSLATION_KEYS.length); index++) {
					if (isInside(mouseX, mouseY, x(Element.SKILLS, 61 + index * 22), y(Element.SKILLS, 71), 20, 20)) {
						showRomanSkillTooltip(graphics, mouseX, mouseY, index,
								(this.menu.enabledSkills() & 1 << index) != 0);
						return;
					}
				}
			} else if (aztec) {
				for (int index = 0; index < Math.min(this.menu.skillCount(), AZTEC_SKILL_TRANSLATION_KEYS.length); index++) {
					if (isInside(mouseX, mouseY, x(Element.SKILLS, 61 + index * 22), y(Element.SKILLS, 71), 20, 20)) {
						showAztecSkillTooltip(graphics, mouseX, mouseY, index, (this.menu.enabledSkills() & 1 << index) != 0);
						return;
					}
				}
			} else if (egyptian) {
				for (int index = 0; index < Math.min(this.menu.skillCount(), EGYPTIAN_SKILL_TRANSLATION_KEYS.length); index++) {
					if (isInside(mouseX, mouseY, x(Element.SKILLS, 61 + index * 22), y(Element.SKILLS, 71), 20, 20)) {
						showEgyptianSkillTooltip(graphics, mouseX, mouseY, index,
								(this.menu.enabledSkills() & 1 << index) != 0);
						return;
					}
				}
			} else if (guandao) {
				for (int index = 0; index < Math.min(this.menu.skillCount(), GUANDAO_SKILL_TRANSLATION_KEYS.length); index++) {
					if (isInside(mouseX, mouseY, x(Element.SKILLS, 61 + index * 22), y(Element.SKILLS, 71), 20, 20)) {
						showGuandaoSkillTooltip(graphics, mouseX, mouseY, index,
								(this.menu.enabledSkills() & 1 << index) != 0);
						return;
					}
				}
			} else if (this.menu.heroType() == EchoHeroType.VIKING_BERSERKER.ordinal()) {
				for (int index = 0; index < VIKING_SKILLS.length; index++) {
					if (!isInside(mouseX, mouseY, x(Element.SKILLS, 61 + index * 22), y(Element.SKILLS, 71), 20, 20)) continue;
					String key = "gui.echo_warrior.summoner.skill.viking." + VIKING_SKILLS[index];
					List<Component> lines = new java.util.ArrayList<>();
					lines.add(Component.translatable(key + ".name").withStyle(index == 4 ? ChatFormatting.DARK_RED : ChatFormatting.GOLD));
					EchoSkillTooltips.append(lines, key, menu.relicLevel(), menu.skillAttackDamage(), menu.spiritMaximumHealth() / 10.0);
					if (index == 4) lines.add(Component.translatable("gui.echo_warrior.summoner.viking_rage", menu.vikingRage()).withStyle(ChatFormatting.DARK_RED));
					boolean enabled = (menu.enabledSkills() & 1 << index) != 0;
					lines.add(Component.translatable(enabled ? "gui.echo_warrior.summoner.skill.enabled" : "gui.echo_warrior.summoner.skill.disabled").withStyle(ChatFormatting.GRAY));
					graphics.setTooltipForNextFrame(this.font, EchoSkillTooltips.wrap(this.font, lines, this.width), mouseX, mouseY);
					return;
				}
			} else if (samurai) {
				for (int index = 0; index < Math.min(this.menu.skillCount(), SAMURAI_SKILL_TRANSLATION_KEYS.length); index++) {
					if (isInside(mouseX, mouseY, x(Element.SKILLS, 61 + index * 22), y(Element.SKILLS, 71), 20, 20)) {
						showSamuraiSkillTooltip(graphics, mouseX, mouseY, index,
								(this.menu.enabledSkills() & 1 << index) != 0);
						return;
					}
				}
			}
		}

		for (int index = 0; index < 3; index++) {
			if (isInside(mouseX, mouseY, x(Element.ASSIST, 178 + index * 19), y(Element.ASSIST, 57), 18, 18)) {
                String key = ASSIST_MODE_TRANSLATION_KEYS[index];
                showTooltip(graphics, mouseX, mouseY, Component.translatable(key + ".name"),
                        Component.translatable(key + ".description"), modeStateText(active, index == this.menu.assistMode()));
                return;
            }
            if (isInside(mouseX, mouseY, x(Element.ACTIVITY, 178 + index * 19), y(Element.ACTIVITY, 90), 18, 18)) {
				String key = ACTIVITY_MODE_TRANSLATION_KEYS[index];
				showTooltip(graphics, mouseX, mouseY,
						Component.translatable(key + ".name"),
						Component.translatable(key + ".description"),
						modeStateText(active, index == this.menu.activityMode()));
				return;
			}
			if (isInside(mouseX, mouseY, x(Element.ALERT, 178 + index * 19), y(Element.ALERT, 123), 18, 18)) {
				String key = ALERT_MODE_TRANSLATION_KEYS[index];
				showTooltip(graphics, mouseX, mouseY,
						Component.translatable(key + ".name"),
						Component.translatable(key + ".description"),
						modeStateText(active, index == this.menu.alertMode()));
				return;
			}
		}

		if (isInside(mouseX, mouseY, x(Element.EXPERIENCE, 7), y(Element.EXPERIENCE, 113), 162, 4)) {
			if (!active) {
				showTooltip(graphics, mouseX, mouseY,
						Component.translatable("gui.echo_warrior.summoner.experience.title"),
						Component.translatable("gui.echo_warrior.summoner.experience.no_relic"));
			} else if (this.menu.relicLevel() >= com.yuriscat.echowarrior.item.EchoRelicProgress.maxLevel()) {
				showTooltip(graphics, mouseX, mouseY,
						Component.translatable("gui.echo_warrior.summoner.experience.title"),
						Component.translatable("gui.echo_warrior.summoner.experience.max", this.menu.relicLevel()));
			} else {
				showTooltip(
						graphics,
						mouseX,
						mouseY,
						Component.translatable("gui.echo_warrior.summoner.experience.title"),
						Component.translatable("gui.echo_warrior.summoner.experience.progress",
								this.menu.relicLevel(), this.menu.relicExperience(), this.menu.relicExperienceNeeded())
				);
			}
			return;
		}

		if (isInside(mouseX, mouseY, x(Element.SUMMON_BUTTON, 178), y(Element.SUMMON_BUTTON, 143), 56, 19)) {
			showTooltip(graphics, mouseX, mouseY, summonButtonTooltip(active));
			return;
		}
		if (isInside(mouseX, mouseY, x(Element.FUEL_BAR, 179), y(Element.FUEL_BAR, 165), 54, 3)) {
			int summonCost = SummonerFuel.summonCost(this.menu.summonCostPercent());
			double healCost = SummonerFuel.healCost(this.menu.summonCostPercent());
			showTooltip(graphics, mouseX, mouseY,
					Component.translatable("gui.echo_warrior.summoner.fuel.title"),
					Component.literal(this.menu.fuelAmount() + "/" + SummonerFuel.capacity()),
					Component.translatable("gui.echo_warrior.summoner.fuel.summon_cost", summonCost),
					Component.translatable("gui.echo_warrior.summoner.fuel.heal_cost",
							java.math.BigDecimal.valueOf(healCost).setScale(6, java.math.RoundingMode.HALF_UP).stripTrailingZeros().toPlainString()),
					Component.translatable("gui.echo_warrior.summoner.fuel.summons", summonCost == 0 ? "∞" : this.menu.fuelAmount() / summonCost));
			return;
		}
		if (this.menu.summonerContainer().getItem(SummonerMenu.FUEL_SLOT).isEmpty()
				&& isInside(mouseX, mouseY, x(Element.FUEL_SLOT, 179), y(Element.FUEL_SLOT, 172), 16, 16)) {
			showTooltip(graphics, mouseX, mouseY,
					Component.translatable("gui.echo_warrior.summoner.fuel_input.title"),
					Component.translatable("gui.echo_warrior.summoner.fuel_input.rotten_flesh_value", TunerConfig.integer("fleshFuel")),
					Component.translatable("gui.echo_warrior.summoner.fuel_input.soul_value", TunerConfig.integer("soulFuel")),
					Component.translatable("gui.echo_warrior.summoner.fuel_input.full"));
			return;
		}
		for (int index = 0; index < SummonerMenu.MODULE_SLOT_COUNT; index++) {
			if (this.menu.summonerContainer().getItem(index).isEmpty()
					&& isInside(mouseX, mouseY, x(Element.MODULES, MODULE_SLOT_X[index]), y(Element.MODULES, 94), 16, 16)) {
				showTooltip(graphics, mouseX, mouseY,
						Component.translatable("gui.echo_warrior.summoner.accessory.title"),
						Component.translatable("gui.echo_warrior.summoner.accessory.install"),
						Component.translatable("gui.echo_warrior.summoner.accessory.unique"));
				return;
			}
		}
	}

	private static String decimal(long tenths) {
		return tenths % 10 == 0
				? Long.toString(tenths / 10)
				: String.format(java.util.Locale.ROOT, "%.1f", tenths / 10.0);
	}

	private static int attributeColor(double accessoryChange) {
		if (accessoryChange > 1.0E-6) return POSITIVE_TEXT_COLOR;
		if (accessoryChange < -1.0E-6) return NEGATIVE_TEXT_COLOR;
		return PRIMARY_TEXT_COLOR;
	}

	private void showTooltip(GuiGraphicsExtractor graphics, int mouseX, int mouseY,
			Component title, Component... descriptions) {
		List<Component> lines = new java.util.ArrayList<>();
		lines.add(title.copy().withStyle(ChatFormatting.GOLD));
		for (Component description : descriptions) {
			lines.add(description.copy().withStyle(ChatFormatting.GRAY));
		}
		graphics.setTooltipForNextFrame(this.font, EchoSkillTooltips.wrap(this.font, lines, this.width), mouseX, mouseY);
	}

	private void showAztecSkillTooltip(GuiGraphicsExtractor graphics, int mouseX, int mouseY, int skill, boolean enabled) {
		String key = AZTEC_SKILL_TRANSLATION_KEYS[skill];
		List<Component> lines = new java.util.ArrayList<>();
		lines.add(Component.translatable(key + ".name").withStyle(ChatFormatting.GOLD));
		if (!EchoSkillTooltips.append(lines, key, this.menu.relicLevel(), this.menu.skillAttackDamage())) {
		    for (int line = 1; line <= AZTEC_SKILL_DESCRIPTION_LINES[skill]; line++) {
		        lines.add(Component.translatable(key + ".description." + line).withStyle(ChatFormatting.WHITE));
		    }
		}
		lines.add(Component.translatable(enabled
				? "gui.echo_warrior.summoner.skill.enabled"
				: "gui.echo_warrior.summoner.skill.disabled").withStyle(ChatFormatting.GRAY));
		graphics.setTooltipForNextFrame(this.font, EchoSkillTooltips.wrap(this.font, lines, this.width), mouseX, mouseY);
	}

	private void showRomanSkillTooltip(GuiGraphicsExtractor graphics, int mouseX, int mouseY, int skill, boolean enabled) {
		String key = ROMAN_SKILL_TRANSLATION_KEYS[skill];
		List<Component> lines = new java.util.ArrayList<>();
		lines.add(Component.translatable(key + ".name").withStyle(ChatFormatting.GOLD));
		if (!EchoSkillTooltips.append(lines, key, this.menu.relicLevel(), this.menu.skillAttackDamage())) {
		    for (int line = 1; line <= ROMAN_SKILL_DESCRIPTION_LINES[skill]; line++) {
		        lines.add(Component.translatable(key + ".description." + line).withStyle(ChatFormatting.WHITE));
		    }
		}
		lines.add(Component.translatable(enabled
				? "gui.echo_warrior.summoner.skill.enabled"
				: "gui.echo_warrior.summoner.skill.disabled").withStyle(ChatFormatting.GRAY));
		graphics.setTooltipForNextFrame(this.font, EchoSkillTooltips.wrap(this.font, lines, this.width), mouseX, mouseY);
	}

	private void showEgyptianSkillTooltip(GuiGraphicsExtractor graphics, int mouseX, int mouseY, int skill, boolean enabled) {
		String key = skill == 1
				? switch (this.menu.egyptianArrowMode()) {
					case 1 -> "gui.echo_warrior.summoner.skill.egyptian.leaf_arrow";
					case 2 -> "gui.echo_warrior.summoner.skill.egyptian.cone_arrow";
					default -> "gui.echo_warrior.summoner.skill.egyptian.normal_arrow";
				}
				: EGYPTIAN_SKILL_TRANSLATION_KEYS[skill];
		List<Component> lines = new java.util.ArrayList<>();
		lines.add(Component.translatable(key + ".name").withStyle(ChatFormatting.GOLD));
		if (!EchoSkillTooltips.append(lines, key, this.menu.relicLevel(), this.menu.skillAttackDamage())) {
		    for (int line = 1; line <= EGYPTIAN_SKILL_DESCRIPTION_LINES[skill]; line++) {
		        lines.add(Component.translatable(key + ".description." + line).withStyle(ChatFormatting.WHITE));
		    }
		}
		if (skill != 1) {
			lines.add(Component.translatable(enabled
					? "gui.echo_warrior.summoner.skill.enabled"
					: "gui.echo_warrior.summoner.skill.disabled").withStyle(ChatFormatting.GRAY));
		}
		graphics.setTooltipForNextFrame(this.font, EchoSkillTooltips.wrap(this.font, lines, this.width), mouseX, mouseY);
	}

	private void showGuandaoSkillTooltip(GuiGraphicsExtractor graphics, int mouseX, int mouseY, int skill, boolean enabled) {
		String key = GUANDAO_SKILL_TRANSLATION_KEYS[skill];
		List<Component> lines = new java.util.ArrayList<>();
		lines.add(Component.translatable(key + ".name").withStyle(ChatFormatting.GOLD));
		if (!EchoSkillTooltips.append(lines, key, this.menu.relicLevel(), this.menu.skillAttackDamage())) {
		    for (int line = 1; line <= GUANDAO_SKILL_DESCRIPTION_LINES[skill]; line++) {
		        lines.add(Component.translatable(key + ".description." + line).withStyle(ChatFormatting.WHITE));
		    }
		}
		lines.add(Component.translatable(enabled
				? "gui.echo_warrior.summoner.skill.enabled"
				: "gui.echo_warrior.summoner.skill.disabled").withStyle(ChatFormatting.GRAY));
		graphics.setTooltipForNextFrame(this.font, EchoSkillTooltips.wrap(this.font, lines, this.width), mouseX, mouseY);
	}

	private void showSamuraiSkillTooltip(GuiGraphicsExtractor graphics, int mouseX, int mouseY, int skill, boolean enabled) {
		String key = SAMURAI_SKILL_TRANSLATION_KEYS[skill];
		List<Component> lines = new java.util.ArrayList<>();
		lines.add(Component.translatable(key + ".name").withStyle(ChatFormatting.GOLD));
		if (!EchoSkillTooltips.append(lines, key, this.menu.relicLevel(), this.menu.skillAttackDamage())) {
		    for (int line = 1; line <= SAMURAI_SKILL_DESCRIPTION_LINES[skill]; line++) {
		        lines.add(Component.translatable(key + ".description." + line).withStyle(ChatFormatting.WHITE));
		    }
		}
		lines.add(Component.translatable(enabled
				? "gui.echo_warrior.summoner.skill.enabled"
				: "gui.echo_warrior.summoner.skill.disabled").withStyle(ChatFormatting.GRAY));
		graphics.setTooltipForNextFrame(this.font, EchoSkillTooltips.wrap(this.font, lines, this.width), mouseX, mouseY);
	}

	private void showTooltip(GuiGraphicsExtractor graphics, int mouseX, int mouseY, Component[] tooltip) {
		if (tooltip.length == 0) {
			return;
		}
		List<Component> lines = new java.util.ArrayList<>();
		lines.add(tooltip[0].copy().withStyle(ChatFormatting.GOLD));
		for (int index = 1; index < tooltip.length; index++) {
			lines.add(tooltip[index].copy().withStyle(ChatFormatting.GRAY));
		}
		graphics.setTooltipForNextFrame(this.font, EchoSkillTooltips.wrap(this.font, lines, this.width), mouseX, mouseY);
	}

	private Component summonButtonText(boolean relicLoaded) {
		if (!relicLoaded) {
			return Component.translatable("gui.echo_warrior.summoner.button.no_relic");
		}
		if (this.menu.isSpiritPresent()) {
			return Component.translatable("gui.echo_warrior.summoner.button.dismiss");
		}
		return Component.translatable("gui.echo_warrior.summoner.button.summon");
	}

	private Component[] summonButtonTooltip(boolean relicLoaded) {
		if (relicLoaded && !this.menu.isSpiritPresent() && this.menu.respawnWait() > 0) {
			return new Component[] {Component.translatable("gui.echo_warrior.summoner.button.summon"),
					Component.translatable("message.echo_warrior.tuner.respawn_wait", this.menu.respawnWait())};
		}
		Component feedback = feedbackText();
		if (!relicLoaded) {
			return feedback == null
					? new Component[] {Component.translatable("gui.echo_warrior.summoner.button.summon"), Component.translatable("gui.echo_warrior.summoner.button.summon.tooltip.missing")}
					: new Component[] {Component.translatable("gui.echo_warrior.summoner.button.summon"), Component.translatable("gui.echo_warrior.summoner.button.summon.tooltip.missing"), feedback};
		}
		if (this.menu.isSpiritPresent()) {
			return feedback == null
					? new Component[] {Component.translatable("gui.echo_warrior.summoner.button.dismiss"), Component.translatable("gui.echo_warrior.summoner.button.dismiss.tooltip")}
					: new Component[] {Component.translatable("gui.echo_warrior.summoner.button.dismiss"), Component.translatable("gui.echo_warrior.summoner.button.dismiss.tooltip"), feedback};
		}
		return feedback == null
				? new Component[] {Component.translatable("gui.echo_warrior.summoner.button.summon"), Component.translatable("gui.echo_warrior.summoner.button.summon.tooltip")}
				: new Component[] {Component.translatable("gui.echo_warrior.summoner.button.summon"), Component.translatable("gui.echo_warrior.summoner.button.summon.tooltip"), feedback};
	}

	private Component feedbackText() {
		if (this.feedbackTicks <= 0) {
			return null;
		}
		return switch (this.feedbackCode) {
			case SummonerMenu.ACTION_SUMMONED -> Component.translatable("gui.echo_warrior.summoner.feedback.summoned");
			case SummonerMenu.ACTION_DISMISSED -> Component.translatable("gui.echo_warrior.summoner.feedback.dismissed");
			case SummonerMenu.ACTION_NO_RELIC -> Component.translatable("gui.echo_warrior.summoner.feedback.no_relic");
			case SummonerMenu.ACTION_INVALID_SUMMONER -> Component.translatable("gui.echo_warrior.summoner.feedback.invalid_summoner");
			case SummonerMenu.ACTION_CREATE_FAILED -> Component.translatable("gui.echo_warrior.summoner.feedback.create_failed");
			case SummonerMenu.ACTION_NOT_ENOUGH_FUEL -> Component.translatable("gui.echo_warrior.summoner.feedback.not_enough_fuel");
			case SummonerMenu.ACTION_NO_SAFE_POSITION -> Component.translatable("gui.echo_warrior.summoner.feedback.no_safe_position");
			case SummonerMenu.ACTION_MODE_CHANGED -> Component.translatable("gui.echo_warrior.summoner.feedback.mode_changed");
			case SummonerMenu.ACTION_SKILL_CHANGED -> Component.translatable("gui.echo_warrior.summoner.feedback.skill_changed");
			case SummonerMenu.ACTION_LIMIT_REACHED -> Component.translatable("gui.echo_warrior.summoner.feedback.limit_reached");
			case SummonerMenu.ACTION_RESPAWN_WAIT -> this.menu.respawnWait() <= 0 ? null
					: Component.translatable("message.echo_warrior.tuner.respawn_wait", this.menu.respawnWait());
			case SummonerMenu.ACTION_STALE_STATE -> Component.translatable("gui.echo_warrior.summoner.feedback.stale_state");
			default -> null;
		};
	}

	@Override
	protected void containerTick() {
		super.containerTick();
		if (this.feedbackTicks > 0) {
			this.feedbackTicks--;
		}
		this.fuelTransferParticles.removeIf(particle -> ++particle.age > particle.lifetime);
		this.buttonSoulParticles.removeIf(particle -> ++particle.age > particle.delay + particle.lifetime);

		int feedbackValue = this.menu.actionFeedbackValue();
		if (feedbackValue != 0 && feedbackValue != this.lastFeedbackValue) {
			this.lastFeedbackValue = feedbackValue;
			this.feedbackCode = feedbackValue & 0xFF;
			if (this.feedbackCode == SummonerMenu.ACTION_FUEL_ROTTEN_FLESH || this.feedbackCode == SummonerMenu.ACTION_FUEL_SOUL_SAND) {
				if (this.minecraft.level != null) spawnFuelTransferParticles(this.feedbackCode == SummonerMenu.ACTION_FUEL_SOUL_SAND);
				this.feedbackTicks = 0;
			} else {
				if (this.feedbackCode == SummonerMenu.ACTION_SUMMONED) spawnButtonSoulParticles(false);
				else if (this.feedbackCode == SummonerMenu.ACTION_DISMISSED) spawnButtonSoulParticles(true);
				this.feedbackTicks = 60;
			}
		}
	}

	private static final class FuelTransferParticle {
		private final int startX;
		private final int startY;
		private final int endX;
		private final int endY;
		private final int arc;
		private final int lifetime;
		private final int color;
		private int age;

		private FuelTransferParticle(int startX, int startY, int endX, int endY, int arc, int lifetime, int color) {
			this.startX = startX;
			this.startY = startY;
			this.endX = endX;
			this.endY = endY;
			this.arc = arc;
			this.lifetime = lifetime;
			this.color = color;
		}
	}

	private static final class ButtonSoulParticle {
		private final double startX;
		private final double startY;
		private final double endX;
		private final double endY;
		private final double sway;
		private final double phase;
		private final double waves;
		private final int delay;
		private final int lifetime;
		private final int color;
		private final boolean inward;
		private int age;

		private ButtonSoulParticle(double startX, double startY, double endX, double endY,
				double sway, double phase, double waves, int delay, int lifetime, int color, boolean inward) {
			this.startX = startX;
			this.startY = startY;
			this.endX = endX;
			this.endY = endY;
			this.sway = sway;
			this.phase = phase;
			this.waves = waves;
			this.delay = delay;
			this.lifetime = lifetime;
			this.color = color;
			this.inward = inward;
		}
	}

	private Component modeStateText(boolean active, boolean selected) {
		if (!active) {
			return Component.translatable("gui.echo_warrior.summoner.state.no_relic");
		}
		return Component.translatable(selected
				? "gui.echo_warrior.summoner.state.selected"
				: "gui.echo_warrior.summoner.state.switch");
	}

	private void drawFittedText(GuiGraphicsExtractor graphics, Component text, int x, int y,
			int maximumWidth, int color, boolean shadow) {
		FormattedCharSequence sequence = text.getVisualOrderText();
		int width = this.font.width(sequence);
		if (width <= maximumWidth) {
			graphics.text(this.font, sequence, x, y, color, shadow);
			return;
		}
		float scale = maximumWidth / (float)width;
		graphics.pose().pushMatrix();
		graphics.pose().translate(x, y + (9.0F - 9.0F * scale) / 2.0F);
		graphics.pose().scale(scale, scale);
		graphics.text(this.font, sequence, 0, 0, color, shadow);
		graphics.pose().popMatrix();
	}

	private void drawCenteredFittedText(GuiGraphicsExtractor graphics, Component text, int centerX, int y,
			int maximumWidth, int color) {
		FormattedCharSequence sequence = text.getVisualOrderText();
		int textWidth = this.font.width(sequence);
		float scale = Math.min(1.0F, maximumWidth / (float)Math.max(1, textWidth));
		float drawnWidth = textWidth * scale;
		graphics.pose().pushMatrix();
		graphics.pose().translate(centerX - drawnWidth / 2.0F, y + (9.0F - 9.0F * scale) / 2.0F);
		graphics.pose().scale(scale, scale);
		graphics.text(this.font, sequence, 0, 0, color, false);
		graphics.pose().popMatrix();
	}

	private static void drawBorder(GuiGraphicsExtractor graphics, int left, int top, int right, int bottom, int color) {
		graphics.fill(left, top, right, top + 1, color);
		graphics.fill(left, bottom - 1, right, bottom, color);
		graphics.fill(left, top, left + 1, bottom, color);
		graphics.fill(right - 1, top, right, bottom, color);
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (event.button() == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
			if (hasRelicLoaded()) {
				if (isInside(event.x(), event.y(), lookX(), lookY(), 9, 8)) {
					sendMenuButton(SummonerMenu.BUTTON_LOOK);
					return true;
				}
				for (int i = 0; i < 2; i++) {
					if (isInside(event.x(), event.y(), nameX() + 11 * i, y(Element.TITLE, 7), 9, 9)) {
						nameHeld = i;
						return true;
					}
				}
				if (!editingId.isEmpty() && nameEditor.isMouseOver(event.x(), event.y())) {
					setFocused(nameEditor);
					return nameEditor.mouseClicked(event, doubleClick);
				}
				for (int index = 0; index < 3; index++) {
					if (isInside(event.x(), event.y(), x(Element.ASSIST, 178 + index * 19), y(Element.ASSIST, 57), 18, 18)) {
                        sendMenuButton(SummonerMenu.BUTTON_ASSIST_START + index);
                        return true;
                    }
                    if (isInside(event.x(), event.y(), x(Element.ACTIVITY, 178 + index * 19), y(Element.ACTIVITY, 90), 18, 18)) {
						sendMenuButton(SummonerMenu.BUTTON_ACTIVITY_START + index);
						return true;
					}
					if (isInside(event.x(), event.y(), x(Element.ALERT, 178 + index * 19), y(Element.ALERT, 123), 18, 18)) {
						sendMenuButton(SummonerMenu.BUTTON_ALERT_START + index);
						return true;
					}
				}
				for (int index = 0; index < this.menu.skillCount(); index++) {
					if (isInside(event.x(), event.y(), x(Element.SKILLS, 61 + index * 22), y(Element.SKILLS, 71), 20, 20)) {
						sendMenuButton(SummonerMenu.BUTTON_SKILL_START + index);
						return true;
					}
				}
			}
			if (isInside(event.x(), event.y(), x(Element.SUMMON_BUTTON, 178), y(Element.SUMMON_BUTTON, 143), 56, 19)) {
				this.summonButtonHeld = true;
				sendSummonAction();
				return true;
			}
		}
		return super.mouseClicked(event, doubleClick);
	}

	private void sendSummonAction() {
		sendMenuButton(SummonerMenu.BUTTON_SUMMON_OR_DISMISS);
	}

	private void sendMenuButton(int button) {
		if (this.minecraft.gameMode != null) {
			this.minecraft.gameMode.handleInventoryButtonClick(
					this.menu.containerId,
					button
			);
		}
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		this.summonButtonHeld = false;
		if (nameHeld >= 0 && event.button() == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
			int i = nameHeld;
			nameHeld = -1;
			if (hasRelicLoaded() && isInside(event.x(), event.y(), nameX() + 11 * i, y(Element.TITLE, 7), 9, 9)) {
				if (!editingId.isEmpty()) finishName(i == 1);
				else if (i == 0) sendMenuButton(SummonerMenu.BUTTON_NAME);
				else startName();
			}
			return true;
		}
		return super.mouseReleased(event);
	}

	private EditBox nameEditor;
	private String editingId = "", previousRelic = "";
	private int nameHeld = -1;
	private ItemStack previousWeapon = ItemStack.EMPTY;
	private boolean wasOverWeapon;
	private long warningUntil;
	private float warningOpacity;

	private static String percent(float value) {
		return new java.math.BigDecimal(Float.toString(value)).stripTrailingZeros().toPlainString();
	}

	private static Component gearText(String key, Object... args) {
		return Component.translatable("gui.echo_warrior.gear." + key, args);
	}

	private boolean rangedHero() { return hasRelicLoaded() && menu.heroType() == EchoHeroType.EGYPTIAN_ARCHER.ordinal(); }
	private int lookX() { return x(Element.MODEL, 10); }
	private int lookY() { return y(Element.MODEL, 22); }
	private int nameX() { return x(Element.TALENTS, 168 - Integer.bitCount(menu.traitMask()) * 11) - 4 - 20; }
	private int nameWidth() { return Math.max(12, nameX() - x(Element.TITLE, 8) - 4); }

	private void startName() {
		var relic = menu.relicStackForProgress();
		editingId = EchoRelicState.relicId(relic);
		if (editingId.isEmpty()) return;
		nameEditor.setPosition(x(Element.TITLE, 8), y(Element.TITLE, 7));
		nameEditor.setWidth(nameWidth());
		nameEditor.setVisible(true);
		nameEditor.setValue(EchoIdentity.name(relic));
		nameEditor.setHint(EchoIdentity.title(relic));
		nameEditor.setHighlightPos(0);
		setFocused(nameEditor);
		nameEditor.setFocused(true);
	}

	private void finishName(boolean commit) {
		String text = nameEditor.getValue().strip();
		if (commit && text.codePointCount(0, text.length()) > EchoIdentity.MAX_CHARS) return;
		if (commit && minecraft.getConnection() != null && editingId.equals(EchoRelicState.relicId(menu.relicStackForProgress()))) {
			minecraft.getConnection().send(new ServerboundCustomPayloadPacket(new RenameEchoPayload(menu.containerId, editingId, text)));
		}
		editingId = "";
		nameEditor.setVisible(false);
		nameEditor.setFocused(false);
		setFocused(null);
	}

	@Override public boolean keyPressed(KeyEvent event) {
		if (editingId.isEmpty()) return super.keyPressed(event);
		if (event.key() == GLFW.GLFW_KEY_ESCAPE) finishName(false);
		else if (event.key() == GLFW.GLFW_KEY_ENTER || event.key() == GLFW.GLFW_KEY_KP_ENTER) finishName(true);
		else nameEditor.keyPressed(event);
		return true;
	}

	@Override public boolean charTyped(CharacterEvent event) {
		return editingId.isEmpty() ? super.charTyped(event) : nameEditor.charTyped(event);
	}

	private static void gearIcon(GuiGraphicsExtractor g, String id, int x, int y, int width, int height, float alpha) {
		if (alpha <= 0) return;
		int tint = Math.round(Math.min(1, alpha) * 255) << 24 | 0xFFFFFF;
		g.blit(RenderPipelines.GUI_TEXTURED, icon("gear/" + id + ".png"), x, y, 0F, 0F, width, height, width, height, tint);
	}

	private static final String[] HINTS = {"head", "chest", "legs", "feet", "sword"};
	private void renderGear(GuiGraphicsExtractor g, int mx, int my) {
		long now = System.nanoTime() / 1_000_000;
		boolean loaded = hasRelicLoaded();
		var relic = menu.relicStackForProgress();
		String id = loaded ? EchoRelicState.relicId(relic) : "";
		if (!editingId.isEmpty() && !id.equals(editingId)) finishName(false);
		int count = 0;
		for (int i = 0; i < HINTS.length; i++) {
			Slot slot = menu.getSlot(EchoGear.START + i);
			if (slot.hasItem()) { count++; continue; }
			float bow = 0;
			if (i == 4 && rangedHero()) {
				long phase = now % 4000;
				bow = Math.clamp(Math.min(phase - 1500, 4000 - phase) / 500F, 0F, 1F);
			}
			gearIcon(g, HINTS[i], leftPos + slot.x, topPos + slot.y, 16, 16, 1 - bow);
			if (bow > 0) gearIcon(g, "bow", leftPos + slot.x, topPos + slot.y, 16, 16, bow);
		}
		boolean info = isInside(mx, my, leftPos + 5, topPos + 112, 18, 6);
		gearIcon(g, info ? "info_hover" : "info", leftPos + 5, topPos + 112, 18, 6, 1);
		if (info) showTooltip(g, mx, my, gearText("info"), gearText("armor", percent(menu.gearPercent(0))),
				gearText("damage", percent(menu.gearPercent(1))), gearText("speed", percent(menu.gearPercent(2))), gearText("config"));
		if (loaded) {
			boolean hover = isInside(mx, my, lookX(), lookY(), 9, 8);
			gearIcon(g, "look_" + menu.gearLook() + (hover ? "_hover" : ""), lookX(), lookY(), 9, 8, hover ? 1 : count * 0.2F);
			if (hover) showTooltip(g, mx, my, gearText("look_" + menu.gearLook()), gearText("cycle"));
			for (int i = 0; i < 2; i++) {
				String icon = editingId.isEmpty() ? (i == 0 ? (EchoIdentity.visible(relic) ? "show" : "hide") : "edit") : (i == 0 ? "cancel" : "ok");
				int bx = nameX() + 11 * i, by = y(Element.TITLE, 7);
				boolean over = isInside(mx, my, bx, by, 9, 9);
				gearIcon(g, icon + (nameHeld == i && over ? "_down" : ""), bx, by, 9, 9, over ? 1F : .5F);
				if (over) g.setTooltipForNextFrame(font, gearText(icon), mx, my);
			}
		}
		Slot weapon = menu.getSlot(EchoGear.WEAPON);
		boolean over = isInside(mx, my, leftPos + weapon.x - 1, topPos + weapon.y - 1, 18, 18);
		boolean mismatch = loaded && weapon.hasItem() && rangedHero() != EchoGear.ranged(weapon.getItem());
		boolean changed = !previousRelic.equals(id) || !ItemStack.matchesIgnoringComponents(previousWeapon, weapon.getItem(),
				type -> type == net.minecraft.core.component.DataComponents.DAMAGE);
		if (!mismatch) warningUntil = 0;
		else if (changed || over && !wasOverWeapon) warningUntil = now + 5000;
		if (mismatch && warningUntil > now - 1000 && overWarning(mx, my)) warningUntil = Math.max(warningUntil, now);
		warningOpacity = mismatch ? Math.clamp((warningUntil + 1000 - now) / 1000F, 0F, 1F) : 0;
		wasOverWeapon = over;
		previousRelic = id;
		previousWeapon = weapon.getItem();
	}

	private boolean overWarning(int mx, int my) { return isInside(mx, my, leftPos + 16, topPos + 93, 6, 8); }

	@Override public void extractContents(GuiGraphicsExtractor graphics, int mx, int my, float partialTick) {
		super.extractContents(graphics, mx, my, partialTick);
		if (warningOpacity > 0) {
			graphics.nextStratum();
			gearIcon(graphics, "warning", leftPos + 16, topPos + 93, 6, 8, warningOpacity);
		}
	}

	@Override protected void extractTooltip(GuiGraphicsExtractor graphics, int mx, int my) {
		if (warningOpacity > 0 && overWarning(mx, my)) {
			String key = rangedHero() ? "melee_only" : "unsupported";
			showTooltip(graphics, mx, my, gearText(key), gearText(key + ".hint"));
		} else super.extractTooltip(graphics, mx, my);
	}

	private int x(Element element, int baseX) {
		return this.leftPos + this.layout.x(element, baseX);
	}

	private int y(Element element, int baseY) {
		return this.topPos + this.layout.y(element, baseY);
	}

	private int rx(Element element, int baseX) {
		return this.layout.x(element, baseX);
	}

	private int ry(Element element, int baseY) {
		return this.layout.y(element, baseY);
	}

	private static void blit16(GuiGraphicsExtractor graphics, Identifier texture, int x, int y) {
		blitSized(graphics, texture, x, y, 16, 16);
	}

	private static void blitSized(GuiGraphicsExtractor graphics, Identifier texture, int x, int y, int width, int height) {
		graphics.blit(RenderPipelines.GUI_TEXTURED, texture, x, y, 0.0F, 0.0F, width, height, width, height);
	}

	private static void blitRegion(
			GuiGraphicsExtractor graphics,
			Identifier texture,
			int x,
			int y,
			int width,
			int height,
			int textureWidth,
			int textureHeight
	) {
		graphics.blit(RenderPipelines.GUI_TEXTURED, texture, x, y, 0.0F, 0.0F, width, height, textureWidth, textureHeight);
	}

	private static boolean isInside(double mouseX, double mouseY, int x, int y, int width, int height) {
		return mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height;
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	@Override
	public boolean isInGameUi() {
		return true;
	}

}
