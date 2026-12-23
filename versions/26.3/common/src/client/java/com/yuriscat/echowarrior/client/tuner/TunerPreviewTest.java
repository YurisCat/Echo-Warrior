package com.yuriscat.echowarrior.client.tuner;

import com.yuriscat.echowarrior.config.TunerSchema;
import com.yuriscat.echowarrior.config.TunerConfig;
import com.yuriscat.echowarrior.network.TunerPackets.Reply;
import com.yuriscat.echowarrior.network.TunerPackets.Result;
import com.yuriscat.echowarrior.item.EchoProgressionConfig;
import com.yuriscat.echowarrior.item.EchoHeroType;
import com.mojang.authlib.GameProfile;
import com.yuriscat.echowarrior.EchoWarrior;
import com.yuriscat.echowarrior.ModCreativeTabs;
import com.yuriscat.echowarrior.ModItems;
import com.yuriscat.echowarrior.ModSounds.Tuner;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.client.renderer.entity.state.ArmedEntityRenderState;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.sounds.SoundEventListener;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import com.mojang.blaze3d.platform.InputConstants;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.nio.file.Path;
import java.nio.file.Files;
import java.io.IOException;

/** Opt-in Quick Play shortcut and a separate screenshot test for disposable client fixtures. */
public final class TunerPreviewTest {
	private static final boolean OPEN = "1".equals(System.getenv("ECHO_WARRIOR_OPEN_TUNER"));
	private static final boolean CAPTURE = "1".equals(System.getenv("ECHO_WARRIOR_CAPTURE_TUNER"));
	private static final boolean NATIVE_FILES = "1".equals(System.getenv("ECHO_WARRIOR_TUNER_NATIVE_TEST"));
	private static final List<String> LOCALES = List.of("zh_cn","en_us","zh_tw","ja_jp","ru_ru","pt_br","es_es","es_mx");
	private static String originalLocale;
	private static Path preset;
	private static boolean done;
	private static EchoTunerScreen sliderScreen;

	// Only the automated fixture owns a virtual pointer across screenshot frames.
	static boolean holdsSlider(EchoTunerScreen screen) {
		return CAPTURE && sliderScreen == screen;
	}

	private static int ticks;
	private static volatile boolean reading;
	private static final List<Tuner> cues = new ArrayList<>();
	private static final SoundEventListener LISTENER = (sound, event, range) -> {
		for (Tuner cue : Tuner.values()) {
			if (!cue.event.location().equals(sound.getIdentifier())) continue;
			check(sound.isRelative() && sound.getSource() == SoundSource.UI);
			check(sound.getSound() != null && sound.getSound() != SoundManager.EMPTY_SOUND);
			check(sound.getVolume() > 0 && sound.getVolume() <= 1);
			cues.add(cue);
			break;
		}
	};

	private TunerPreviewTest() {}

	// Use a detached screen and synthetic replies so no timeout test ever sends a real edit.
	private static void checkLateSync() {
		var previous = new EchoTunerScreen().beginRequest(false);
		var screen = new EchoTunerScreen();
		var opening = screen.beginRequest(false);
		check(!screen.needsVerification(Long.MAX_VALUE) && !screen.waiting() && !screen.editable());
		screen.accept(new Reply(previous.request(), 5, Result.SYNC, true, Map.of()));
		check(!screen.editable() && screen.model().revision() == 0);
		screen.accept(new Reply(opening.request(), 6, Result.SYNC, true, Map.of("attack", 1.25)));
		check(screen.editable() && screen.model().revision() == 6);
		screen.accept(new Reply(opening.request(), 7, Result.SYNC, false, Map.of()));
		check(screen.editable() && screen.model().revision() == 6);

		var key = TunerSchema.key("attack");
		screen.model().set(key, 2, true);
		var write = screen.beginRequest(true);
		check(!write.edits().isEmpty() && screen.needsVerification(Long.MAX_VALUE));
		var verify = screen.beginRequest(false);
		check(verify.edits().isEmpty() && !screen.needsVerification(Long.MAX_VALUE));
		screen.accept(new Reply(write.request(), 7, Result.SAVED, true, Map.of("attack", 2.0)));
		check(!screen.editable() && screen.model().revision() == 6);
		screen.accept(new Reply(verify.request(), 8, Result.SYNC, false, Map.of("attack", 1.5)));
		check(!screen.editable() && key.read(screen.model().baseline()) == 1.5 && key.read(screen.model().draft()) == 2);

		var replaced = screen.beginRequest(false);
		check(!screen.needsVerification(Long.MAX_VALUE));
		screen.accept(new Reply(0, 10, Result.SYNC, false, Map.of()));
		screen.accept(new Reply(replaced.request(), 9, Result.SYNC, true, Map.of()));
		check(!screen.editable() && screen.model().revision() == 10 && key.read(screen.model().draft()) == 2);
	}

	private static void checkConcurrentEdit() {
		var fuels = new TunerModel();
		fuels.accept(1, Map.of(), true);
		fuels.setFuels(Map.of("knightlib:small_essence", 25));
		check(fuels.fuelsChanged() && !fuels.fuelsDefault() && fuels.edits().size() == 4);
		var after = com.yuriscat.echowarrior.network.TunerPackets.apply(Map.of(), fuels.edits());
		check(TunerSchema.fuels(after).equals(Map.of("knightlib:small_essence", 25)));
		fuels.accept(2, after, true);
		fuels.setFuels(Map.of());
		check(TunerModel.fuels(fuels.draft()).isEmpty());
		fuels.undo();
		check(!fuels.fuelsChanged());
		fuels.reset(List.of(TunerSchema.key("customFuels")));
		check(fuels.fuelsDefault() && fuels.fuelsChanged());
		var draft = new TunerModel();
		var attack = TunerSchema.key("attack");
		var pin = TunerSchema.key("roman_legionary.attack");
		draft.accept(1, Map.of("attack", 1.2), false);
		draft.reset(List.of(attack));
		draft.set(pin, 1, true);
		var latest = Map.of("attack", 1.4, "move", 1.25, "armorInheritance", 42.123456);
		draft.accept(2, latest, false);
		check(draft.revision() == 2 && !draft.canUndo() && draft.edits().size() == 2);
		check(attack.read(draft.draft()) == 1 && draft.draft().containsKey(pin));
		var merged = com.yuriscat.echowarrior.network.TunerPackets.apply(latest, draft.edits());
		check(merged.equals(Map.of(pin.name(), 1.0, "move", 1.25, "armorInheritance", 42.123456)));
		draft.accept(3, merged, true);
		check(draft.changes().isEmpty() && draft.baseline().equals(draft.draft()));
	}

	public static boolean tick(Minecraft client, boolean automated) {
		if (done || !(automated ? CAPTURE : OPEN) || client.level == null || client.player == null
				|| client.getSingleplayerServer() == null) return false;
		if (reading) return true;
		if (ticks < 0) {
			if (++ticks == -1) capture(client, "items");
			if (ticks == 0) client.gui.setScreen(null);
			return true;
		}
		if (ticks == 0) {
			if (client.gui.screen() != null || client.gui.overlay() != null || client.player.tickCount < 10) return true;
			if (automated && !itemsChecked) {
				checkItems(client);
				itemsChecked = true;
				ticks = -6;
				return true;
			}
			if (automated) client.getSoundManager().addListener(LISTENER);
			ModItems.ECHO_TUNER.use(client.level, client.player, InteractionHand.MAIN_HAND);
			if (!(client.gui.screen() instanceof EchoTunerScreen)) throw new IllegalStateException("Tuner did not open");
			EchoWarrior.LOGGER.info("Echo Tuner opened through item use, GUI {}x{}", client.gui.screen().width, client.gui.screen().height);
			if (!automated) { done = true; return true; }
			check(cues.equals(List.of(Tuner.BOOT)));
		}
		EchoTunerScreen screen = (EchoTunerScreen)client.gui.screen();
		if (ticks > 0 && (screen.waiting() || screen.dialog.busy())) return true;
		switch (++ticks) {
			case 1 -> {
				checkConcurrentEdit();
				checkLateSync();
				check(java.util.Arrays.stream(EchoHeroType.values()).map(EchoHeroType::id).toList().equals(TunerSchema.HERO_IDS));
				check(screen.effects.mode() == TunerEffects.Mode.BOTH);
				check(TunerEffects.travel(0) == 0 && TunerEffects.travel(35) == 1);
				check(TunerEffects.travel(112) < -.30f && TunerEffects.travel(186) == 0);
				for (int i = 0; i <= 200; i++) check(Math.abs(TunerEffects.travel(i)) <= 1);
			}
			case 5 -> capture(client, "glass-boot");
			case 9 -> {
				compare(screen, InputConstants.KEY_F6, TunerEffects.Mode.ORIGINAL);
				check(cues.equals(List.of(Tuner.BOOT)) && screen.model().draft().isEmpty());
			}
			case 12 -> capture(client, "home");
			case 13 -> {
				check(screen.editable() && screen.model().baseline().isEmpty());
				checkContacts(screen);
				checkNoticeShield(screen);
				var key = screen.currentKeys().getFirst();
				var box = screen.valueBox(key.field(), 1, 65);
				check(box.onText(368,76) && !box.onText(368,66));
				check(box.direction(box.textLeft()-1) == -1 && box.direction(box.textRight()) == 1);
				check(box.direction(368) == 0 && box.direction(331) == 0 && box.direction(332) == -1);
				press(screen,160,76);
				check(!screen.charTyped(new CharacterEvent('9')));
				press(screen,368,66);
				check(!screen.charTyped(new CharacterEvent('9')));
				screen.mouseClicked(event(screen,288,76),false);
				int before = cues.size();
				screen.mouseMoved(screen.screenX(395),screen.screenY(101));
				screen.mouseDragged(event(screen,309,76),21,0);
				check(cues.size() == before + 1 && cues.getLast() == Tuner.TICK);
				screen.mouseDragged(event(screen,288,76),-21,0);
				check(cues.getLast() == Tuner.SNAP);
				check(screen.model().draft().isEmpty() && screen.showChange(key) && screen.showReset(key));
				// Verify the sound and full motion above in one tick, then hold each pose for capture.
				sliderScreen = screen;
				screen.mouseDragged(event(screen,309,76),21,0);
				check(key.read(screen.model().draft()) > key.field().start());
			}
			case 16 -> capture(client,"drag-high");
			case 17 -> {
				screen.mouseDragged(event(screen,288,76),-21,0);
				var key = screen.currentKeys().getFirst();
				check(screen.model().draft().isEmpty() && screen.showChange(key) && screen.showReset(key));
			}
			case 20 -> capture(client,"drag-default");
			case 21 -> screen.mouseDragged(event(screen,267,76),-21,0);
			case 24 -> {
				var key = screen.currentKeys().getFirst();
				check(key.read(screen.model().draft()) < key.field().start());
				capture(client,"drag-low");
			}
			case 25 -> {
				screen.mouseDragged(event(screen,288,76),21,0);
				screen.mouseReleased(event(screen,288,76));
				sliderScreen = null;
				var key = screen.currentKeys().getFirst();
				check(!screen.showChange(key) && !screen.showReset(key));
				check(EchoTunerScreen.editorLeft(0) == 350 && EchoTunerScreen.editorLeft(60) == 323
						&& EchoTunerScreen.editorLeft(120) == 314);
				check(EchoTunerScreen.closingLeft(314,0) == 314 && EchoTunerScreen.closingLeft(314,60) == 341
						&& EchoTunerScreen.closingLeft(314,120) == 350 && EchoTunerScreen.closingLeft(329,0) == 329);
				check(TunerCanvas.Highlight.TAB.height == 17 && TunerCanvas.Highlight.FIELD.height == 22);
				check(EchoTunerScreen.tabMarkerVisible(0) && EchoTunerScreen.tabMarkerVisible(799)
						&& !EchoTunerScreen.tabMarkerVisible(800) && !EchoTunerScreen.tabMarkerVisible(1599)
						&& EchoTunerScreen.tabMarkerVisible(1600));
				for (int textWidth : new int[]{36,42,59}) {
					check(TunerCanvas.labelBounds(TunerCanvas.Highlight.TAB,38,66,textWidth)
							.equals(new TunerCanvas.Bounds(36,58,64,17)));
				}
				var label = TunerCanvas.labelBounds(TunerCanvas.Highlight.FIELD,145,76,27);
				check(label.contains(141,65) && label.contains(175,86) && !label.contains(140,76)
						&& !label.contains(176,76) && !label.contains(150,87));
				for (int x : new int[]{7, 42, 68, 150, 228, 295, 409}) {
					var tip = TunerCanvas.tipBounds(x,214,124,36);
					check(tip.x() >= 12 && tip.x() + tip.width() <= 405 && tip.y() + tip.height() == 196);
				}
				check(TunerSchema.FIELDS.stream().noneMatch(f -> f.id().equals("protectOthers") || f.id().equals("equipmentGrowth")));
				press(screen,368,76);
			}
			case 30 -> capture(client,"editor");
			case 31 -> {
				screen.charTyped(new CharacterEvent('2'));
				press(screen,395,101); // Another row's + must not consume the same click.
				check(screen.model().changes().size() == 1 && screen.currentKeys().getFirst().read(screen.model().draft()) == 2);
				check(!screen.charTyped(new CharacterEvent('9')));
			}
			case 35 -> {
				press(screen,368,76);
				press(screen,395,76); // Even the same row's step button is outside the input.
				check(screen.currentKeys().getFirst().read(screen.model().draft()) == 2);
				press(screen,368,76);
				press(screen,62,90);
				check(screen.currentKeys().getFirst().field().page() == 0);
				press(screen,368,76);
				screen.charTyped(new CharacterEvent('3'));
				screen.keyPressed(new KeyEvent(InputConstants.KEY_ESCAPE, 0, 0));
				check(screen.currentKeys().getFirst().read(screen.model().draft()) == 2);
				press(screen,237,76);
				check(screen.currentKeys().size() == 8 && screen.model().changes().isEmpty());
				press(screen,62,47); // The stripe is not a tab.
				press(screen,62,196);
				check(screen.currentKeys().getFirst().field().page() == 5);
				press(screen,62,55);
				var all = screen.currentKeys().getFirst();
				check(all.field().page() == 0);
				press(screen,383,76);
				check(all.read(screen.model().draft()) == 1.01);
				press(screen,352,76);
				check(screen.model().draft().isEmpty());
				press(screen,383,76);
				press(screen,237,76);
				check(screen.model().draft().isEmpty());
				press(screen,393,50);
				press(screen,319,50);
				press(screen,395,76);
				var key = screen.currentKeys().getFirst();
				check(key.hero() == 2 && key.read(screen.model().draft()) == 1.01);
				var thumb = event(screen,288,101);
				screen.mouseClicked(thumb,false);
				screen.mouseDragged(event(screen,309,101),21,0);
				screen.mouseReleased(event(screen,309,101));
				check(screen.model().changes().size() == 2);
			}
			case 42 -> capture(client,"hero");
			case 45 -> {
				press(screen,393,50);
				press(screen,62,90);
				press(screen,368,75);
				for (char digit : "1000000".toCharArray()) screen.charTyped(new CharacterEvent(digit));
				screen.keyPressed(new KeyEvent(InputConstants.KEY_RETURN, 0, 0));
				check(screen.currentKeys().getFirst().read(screen.model().draft()) == 1_000_000);
				press(screen,316,75);
				check(screen.currentKeys().getFirst().read(screen.model().draft()) == 999_999);
				press(screen,383,75);
				check(screen.currentKeys().getFirst().read(screen.model().draft()) == 1_000_000);
				press(screen,62,114);
				check(screen.currentKeys().size() == 9);
				press(screen,395,179); // Armor wear, fifth row. Keep the number editor closed.
				check(TunerSchema.key("armorWear").read(screen.model().draft()) == 51);
				screen.mouseScrolled(0,0,0,-8);
				press(screen,394,155);
				check(screen.model().changes().size() == 5);
			}
			case 52 -> capture(client,"gear");
			case 55 -> press(screen,367,130);
			case 62 -> capture(client,"modes");
			case 65 -> {
				screen.keyPressed(new KeyEvent(InputConstants.KEY_ESCAPE, 0, 0));
				press(screen,62,138);
				var key = screen.currentKeys().get(2);
				check(key.field().id().equals("pvpStyle") && key.read(screen.model().draft()) == 1);
				press(screen,394,126);
				check(key.read(screen.model().draft()) == 2);
				press(screen,394,126);
				check(key.read(screen.model().draft()) == 0);
				press(screen,237,126);
				check(key.read(screen.model().draft()) == 1 && screen.model().changes().size() == 5);
				press(screen,280,126);
			}
			case 72 -> capture(client,"pvp");
			case 75 -> {
				press(screen,200,128);
				var key = screen.currentKeys().get(2);
				check(key.read(screen.model().draft()) == 2);
				press(screen,228,214);
				check(key.read(screen.model().draft()) == 1 && screen.model().changes().size() == 5);
				press(screen,370,212);
				check(cues.getLast() == Tuner.PUSH && !cues.contains(Tuner.SAVE));
			}
			case 82 -> capture(client,"review");
			case 85 -> {
				press(screen,290,186);
				check(screen.waiting() && !cues.contains(Tuner.SAVE));
			}
			case 86 -> {
				check(cues.getLast() == Tuner.SAVE);
				check(screen.model().baseline().size() == 5);
				check(TunerConfig.server().overrides().equals(TunerModel.encode(screen.model().baseline())));
				check(EchoProgressionConfig.maxLevel() == 1_000_000);
				check(TunerPinyin.query("en_us","gongjili").isEmpty());
				check(TunerPinyin.query("zh_cn","gong ji li").equals("gongjili"));
				for (var f : TunerSchema.FIELDS) {
					check(TunerPinyin.matches(f, "yinglingshuxing") == (f.page() == 0));
					check(TunerPinyin.matches(f, "duanzanfanji") == f.id().equals("pvpStyle"));
					check(TunerPinyin.matches(f, "gongjili") == (f.id().equals("attack") || f.id().equals("weaponDamageInheritance")));
				}
				press(screen,282,25);
				check(!screen.charTyped(new CharacterEvent('g')));
				press(screen,300,25);
				for (char ch : "gongjili".toCharArray()) screen.charTyped(new CharacterEvent(ch));
				if (client.getLanguageManager().getSelected().equals("zh_cn")) {
					check(screen.currentKeys().size() == 2 && screen.currentKeys().getFirst().field().id().equals("attack"));
				} else check(screen.currentKeys().isEmpty());
			}
			case 90 -> capture(client,"pinyin");
			case 91 -> {
				press(screen,402,25);
				check(screen.currentKeys().size() == 6);
				for (char ch : "maxLevel".toCharArray()) screen.charTyped(new CharacterEvent(ch));
				check(screen.currentKeys().size() == 1);
				screen.keyPressed(new KeyEvent(InputConstants.KEY_ESCAPE, 0, 0));
				preset = client.gameDirectory.toPath().resolve("配置 验收 1.25.json").toAbsolutePath();
				check(Files.notExists(preset));
				if (!NATIVE_FILES) screen.dialog.picker = (save, title, filter) -> save
						? preset.resolveSibling("配置 验收 1.25") : preset;
				press(screen,66,214);
				press(screen,200,90);
			}
			case 92 -> {
				check(Files.isRegularFile(preset));
				press(screen,260,214);  // reset all
				press(screen,200,110);
				check(screen.model().draft().isEmpty());
				press(screen,40,214);
			}
			case 93 -> {
				check(screen.dialog.open() && screen.model().draft().isEmpty());
				press(screen,290,186);
				check(screen.model().changes().isEmpty());
				press(screen,228,214);
				check(screen.model().changes().size() == 5);
				screen.onFilesDrop(List.of(preset));
			}
			case 94 -> {
				check(screen.dialog.open() && screen.model().draft().isEmpty());
				press(screen,200,186); // cancel the import
				check(!screen.dialog.open() && screen.model().draft().isEmpty());
				screen.dialog.picker = (save, title, filter) -> null;
				press(screen,40,214);
			}
			case 95 -> {
				check(!screen.dialog.open() && screen.model().changes().size() == 5);
				screen.dialog.picker = (save, title, filter) -> preset;
				press(screen,66,214);
				press(screen,200,110); // export unsaved draft, asking before replacing the prior preset
			}
			case 96 -> {
				check(screen.dialog.open() && screen.model().changes().size() == 5);
				press(screen,290,186);
			}
			case 97 -> {
				try { check(TunerPresetFile.read(preset).isEmpty()); }
				catch (IOException failure) { throw new IllegalStateException(failure); }
				check(!TunerConfig.server().overrides().isEmpty());
				screen.dialog.picker = (save, title, filter) -> { throw new IOException("Test missing native chooser"); };
				press(screen,66,214);
				press(screen,200,90);
			}
			case 98 -> {
				press(screen,40,214);
			}
			case 99 -> {
				check(screen.dialog.open());
				press(screen,200,90);
			}
			case 100 -> {
				check(screen.dialog.open());
				press(screen,290,186);
				check(screen.model().changes().isEmpty());
				screen.dialog.picker = TunerPresets::choose;
				screen.model().discard();
				EchoWarrior.LOGGER.info("ECHO TUNER FILES PASSED native={} unicode=true cancel=true drop=true overwrite=true fallback=true", NATIVE_FILES);
			}
			case 101 -> {
				var before = screen.model().draft();
				screen.dialog.reset();
				screen.dialog.revisionChanged();
				press(screen,200,110); // the old reset-all action is inert
				check(screen.dialog.open() && screen.model().draft().equals(before));
				press(screen,290,186); // dismiss, never click the underlying slider
				check(!screen.dialog.open() && screen.model().draft().equals(before));
			}
			case 150 -> {
				press(screen, 62, 66);
				screen.mouseScrolled(0, 0, 0, 8);
			}
			case 155 -> capture(client, "fx-original");
			case 156 -> compare(screen, InputConstants.KEY_F7, TunerEffects.Mode.GLASS_ONLY);
			case 161 -> capture(client, "fx-glass");
			case 162 -> {
				compare(screen, InputConstants.KEY_F8, TunerEffects.Mode.MOTION_ONLY);
				press(screen, 62, 90);
				check(screen.currentKeys().getFirst().field().page() == 1);
			}
			case 163 -> capture(client, "fx-press");
			case 169 -> capture(client, "fx-rest");
			case 170 -> {
				compare(screen, InputConstants.KEY_F6, TunerEffects.Mode.ORIGINAL);
				compare(screen, InputConstants.KEY_F6, TunerEffects.Mode.BOTH);
				check(screen.model().changes().isEmpty());
				EchoWarrior.LOGGER.info("ECHO TUNER EFFECTS PASSED original=true glass=true motion=true combined=true");
				screen.model().resetAll();
				screen.submit(false);
			}
			case 171 -> {
				check(screen.model().baseline().isEmpty() && TunerConfig.server().overrides().isEmpty());
				check(EchoProgressionConfig.maxLevel() == 100);
				EchoWarrior.LOGGER.info("ECHO TUNER CONFIG PASSED authority=true commit=true restore=true json=true");
				originalLocale = client.getLanguageManager().getSelected();
			}
			case 252 -> {
				language(client, originalLocale);
				press(screen,62,186);
				screen.mouseScrolled(0,0,0,8);
				check(screen.currentKeys().get(0).equals(TunerSchema.key("customFuels")));
				press(screen,150,76); // The entire row opens the editor, including the label.
				check(screen.dialog.fuelEditor() != null && screen.model().changes().isEmpty());
			}
			case 256 -> capture(client, "fuels-list");
			case 257 -> {
				press(screen,276,81);
				typeFuel(screen,"1001");
				press(screen,325,190);
				check(screen.dialog.fuelEditor() != null && screen.getFocused() != null && screen.model().draft().isEmpty());
				screen.keyPressed(new KeyEvent(InputConstants.KEY_ESCAPE, 0, 0));
				check(screen.dialog.fuelEditor() != null && screen.getFocused() == null);
				press(screen,276,81);
				typeFuel(screen,"30");
				screen.keyPressed(new KeyEvent(InputConstants.KEY_RETURN, 0, 0));
				press(screen,331,112); // Remove soil without touching sand.
				press(screen,94,190);
				press(screen,125,59); // All registered items
				press(screen,204,59);
				typeFuel(screen,"minecraft:air");
				screen.keyPressed(new KeyEvent(InputConstants.KEY_RETURN, 0, 0));
				check(screen.getFocused() != null);
				press(screen,342,58);
				typeFuel(screen,"minecraft:soul_sand");
				screen.keyPressed(new KeyEvent(InputConstants.KEY_RETURN, 0, 0));
				check(screen.getFocused() != null);
				press(screen,342,58);
				typeFuel(screen,"minecraft:stone");
				screen.keyPressed(new KeyEvent(InputConstants.KEY_RETURN, 0, 0));
				check(screen.getFocused() == null);
				press(screen,124,190);
				typeFuel(screen,"60");
				screen.keyPressed(new KeyEvent(InputConstants.KEY_RETURN, 0, 0));
			}
			case 261 -> capture(client, "fuels-picker");
			case 262 -> {
				press(screen,332,190); // Add to working copy, still outside the tablet draft.
				check(screen.dialog.fuelEditor() != null && screen.model().changes().isEmpty());
				press(screen,326,190);
				var expected = Map.of("minecraft:rotten_flesh",20,"minecraft:soul_sand",30,"minecraft:stone",60);
				check(!screen.dialog.open() && screen.getFocused() == null && screen.model().changes().size() == 3);
				check(TunerModel.fuels(screen.model().draft()).equals(expected));
				check(screen.showChange(TunerSchema.key("customFuels")) && screen.showReset(TunerSchema.key("customFuels")));
				press(screen,370,212);
				check(screen.dialog.open() && screen.dialog.fuelEditor() == null);
			}
			case 266 -> capture(client, "fuels-review");
			case 267 -> {
				press(screen,200,186); // Cancel review, undo the entire batch.
				press(screen,228,214);
				check(screen.model().draft().isEmpty());
				press(screen,371,76);
				for (int i=0;i<3;i++) press(screen,332,81);
			}
			case 271 -> capture(client, "fuels-empty");
			case 272 -> {
				press(screen,326,190);
				check(TunerModel.fuels(screen.model().draft()).isEmpty());
				press(screen,371,76);
				press(screen,152,190);
				press(screen,326,190);
				check(screen.model().draft().isEmpty() && !screen.dialog.open());
				press(screen,371,76);
				press(screen,94,190);
				press(screen,204,59);
				typeFuel(screen,"unknown_echo_fixture:fuel");
				screen.keyPressed(new KeyEvent(InputConstants.KEY_RETURN, 0, 0));
				press(screen,332,190);
				press(screen,326,190);
				check(TunerModel.fuels(screen.model().draft()).getOrDefault("unknown_echo_fixture:fuel",0) == 50);
				press(screen,237,76); // Reset the complete list through its own row.
				check(screen.model().draft().isEmpty());
				var baseline = TunerModel.encode(screen.model().baseline());
				screen.accept(new Reply(0,screen.model().revision(),Result.SYNC,false,baseline));
				press(screen,371,76);
				check(!screen.editable() && screen.dialog.fuelEditor() != null);
				press(screen,332,81);
				press(screen,276,81);
				check(screen.getFocused() == null && screen.model().draft().isEmpty());
				press(screen,326,190);
				check(!screen.dialog.open());
				screen.accept(new Reply(0,screen.model().revision(),Result.SYNC,true,baseline));
				check(screen.editable() && TunerConfig.server().overrides().isEmpty());
				screen.model().discard();
				// Commit through the integrated server, including a zero-entry replacement.
				screen.model().setFuels(Map.of("minecraft:stone", 60));
				screen.submit(false);
			}
			case 273 -> {
				check(TunerConfig.fuels().equals(Map.of("minecraft:stone", 60)) && !screen.model().fuelsChanged());
				screen.model().setFuels(Map.of());
				screen.submit(false);
			}
			case 274 -> {
				check(TunerConfig.fuels().isEmpty() && TunerModel.fuels(screen.model().baseline()).isEmpty());
				screen.model().resetAll();
				screen.submit(false);
			}
			case 275 -> {
				check(TunerConfig.server().overrides().isEmpty() && TunerConfig.fuels().equals(TunerSchema.DEFAULT_FUELS));
				EchoWarrior.LOGGER.info("ECHO TUNER FUELS PASSED list=true search=true edit=true remove=true empty=true restore=true readonly=true commit=true");
				EchoWarrior.LOGGER.info("ECHO TUNER LANGUAGES PASSED locales={} headers=true export=true modes=true", LOCALES.size());
				screen.leave();
				client.getSoundManager().removeListener(LISTENER);
				check(cues.getLast() == Tuner.HALT && EnumSet.copyOf(cues).equals(EnumSet.allOf(Tuner.class)));
				EchoWarrior.LOGGER.info("ECHO TUNER AUDIO PASSED resolved={} ui=true footer-hover=false", Tuner.values().length);
				EchoWarrior.LOGGER.info("ECHO TUNER CLIENT SELFTEST PASSED item=true independent=true drag=true level=1000000 search=true changes=5 export=true import=true undo=true");
				done = true;
			}
			default -> {
				if (ticks >= 172 && ticks < 252) {
					String locale = LOCALES.get((ticks - 172) / 10);
					switch ((ticks - 172) % 10) {
						case 0 -> {
							language(client, locale);
							press(screen,62,114);
							screen.mouseScrolled(0,0,0,8);
							check(screen.currentKeys().size() == 9);
							check(!TunerCanvas.tr("export").startsWith("gui."));
							String detail = TunerCanvas.tr("aoe.1") + "\n" + TunerCanvas.tr("risk");
							var paragraph = TunerCanvas.paragraph(client.font, detail, 266, 55, 10);
							check(paragraph.height() <= 55 && paragraph.scale() >= .75f);
							for (var line : paragraph.lines()) check(client.font.width(line) * paragraph.scale() <= 266.01f);
						}
						case 2 -> capture(client,"lang-"+locale+"-gear");
						case 3 -> {
							var k = TunerSchema.key("weaponAreaEffectMode");
							screen.model().set(k,1,true);
							screen.dialog.choices(k);
						}
						case 5 -> capture(client,"lang-"+locale+"-mode");
						case 6 -> { screen.dialog.close(); press(screen,66,214); }
						case 8 -> capture(client,"lang-"+locale+"-export");
						case 9 -> { screen.dialog.close(); screen.model().discard(); }
					}
				}
				if (ticks >= 102 && ticks < 150) {
					// Include both scroll positions so all 42 icon placements can be checked.
					int page = (ticks - 102) / 8;
					switch ((ticks - 102) % 8) {
						case 0 -> {
							press(screen, 62, 66 + 24 * page);
							screen.mouseScrolled(0, 0, 0, 8);
						}
						case 3 -> capture(client, "icons-" + page + "-top");
						case 4 -> screen.mouseScrolled(0, 0, 0, -8);
						case 7 -> capture(client, "icons-" + page + "-bottom");
					}
				}
			}
		}
		return true;
	}

	private static void language(Minecraft client, String locale) {
		var languages = client.getLanguageManager();
		languages.setSelected(locale);
		languages.onResourceManagerReload(client.getResourceManager());
	}

	private static void compare(EchoTunerScreen screen, int key, TunerEffects.Mode mode) {
		check(screen.keyPressed(new KeyEvent(key, 0, InputConstants.MOD_NUM_LOCK | InputConstants.MOD_CAPS_LOCK))
				&& screen.effects.mode() == mode);
	}

	private static boolean itemsChecked;

	private static void checkItems(Minecraft client) {
		var player = client.player;
		CreativeModeTabs.tryRebuildTabContents(client.level.enabledFeatures(), player.canUseGameMasterBlocks(), client.level.registryAccess());
		var items = List.of(new ItemStack(ModItems.ECHO_TUNER), new ItemStack(ModItems.DEBUG_TOOL_A), new ItemStack(ModItems.DEBUG_TOOL_B));
		for (ItemStack item : items) {
			check(ModCreativeTabs.ECHO_WARRIOR.contains(item));
			check(!item.getHoverName().getString().startsWith("item.echo_warrior."));
		}
		var tablet = items.getFirst();
		List<Component> creativeLines;
		var previousMenu = player.containerMenu;
		try {
			var creative = new CreativeModeInventoryScreen(player, client.level.enabledFeatures(), false);
			creativeLines = creative.getTooltipFromContainerItem(tablet);
			String tab = ModCreativeTabs.ECHO_WARRIOR.getDisplayName().getString();
			check(creativeLines.stream().noneMatch(c -> c.getString().equals(tab)));
			check(creative.getTooltipFromContainerItem(items.get(1)).stream().anyMatch(c -> c.getString().equals(tab)));
			if (client.getLanguageManager().getSelected().equals("zh_cn")) check(tab.equals("英灵回响"));
		} finally {
			player.containerMenu = previousMenu;
		}
		var lines = creativeLines.stream().map(Component::getString).toList();
		var expected = Component.translatable("item.echo_warrior.echo_tuner.hint").getString().lines().toList();
		check(expected.size() == 3 && expected.stream().allMatch(line -> line.startsWith("+")));
		check(lines.subList(1,4).equals(expected));
		check(lines.equals(Screen.getTooltipFromItem(client, tablet).stream().map(Component::getString).toList()));
		check(lines.stream().noneMatch(s -> s.contains("\n") || s.contains("\r")));
		var original = tablet.copy();
		float x = player.xBob, xo = player.xBobO, y = player.yBob, yo = player.yBobO;
		try {
			// Move only the local view's lagging reference, never the player's rotation.
			player.xBob = player.xBobO = player.getXRot();
			player.yBob = player.yBobO = player.getYRot();
			checkSprite(client, tablet, ItemDisplayContext.GUI, "echo_tuner");
			player.yBob = player.yBobO = player.getYRot() - 8;
			checkSprite(client, tablet, ItemDisplayContext.GUI, "echo_tuner_right");
			checkSprite(client, tablet, ItemDisplayContext.FIRST_PERSON_RIGHT_HAND, "echo_tuner_right");
			checkSprite(client, tablet, ItemDisplayContext.THIRD_PERSON_RIGHT_HAND, "echo_tuner_right");
			checkSprite(client, tablet, ItemDisplayContext.GROUND, "echo_tuner");
			player.yBob = player.yBobO = player.getYRot() + 8;
			checkSprite(client, tablet, ItemDisplayContext.GUI, "echo_tuner_left");
			checkSprite(client, tablet, ItemDisplayContext.THIRD_PERSON_LEFT_HAND, "echo_tuner_left");
			checkRemoteHands(client, tablet);
			player.yBob = player.yBobO = player.getYRot();
			player.xBob = player.xBobO = player.getXRot() + 8;
			checkSprite(client, tablet, ItemDisplayContext.GUI, "echo_tuner_left");
			checkSprite(client, tablet, ItemDisplayContext.THIRD_PERSON_RIGHT_HAND, "echo_tuner_left");
			player.xBob = player.xBobO = player.getXRot() - 8;
			checkSprite(client, tablet, ItemDisplayContext.GUI, "echo_tuner_right");
			player.xBob = player.xBobO = player.getXRot() - .1f;
			checkSprite(client, tablet, ItemDisplayContext.GUI, "echo_tuner");
			checkSprite(client, tablet, ItemDisplayContext.THIRD_PERSON_LEFT_HAND, "echo_tuner");
			checkSprite(client, items.get(1), ItemDisplayContext.GUI, "debug_tool_a");
			checkSprite(client, items.get(2), ItemDisplayContext.GUI, "debug_tool_b");
			check(ItemStack.matches(original, tablet));
		} finally {
			player.xBob = x; player.xBobO = xo; player.yBob = y; player.yBobO = yo;
		}
		EchoWarrior.LOGGER.info("ECHO TUNER ITEMS PASSED creative=3 tooltip=3 tilt=left,right,neutral pitch=true thirdPerson=local,remote tabFiltered=true");
		client.gui.setScreen(new Screen(Component.empty()) {
			@Override public boolean isPauseScreen() { return false; }
			@Override public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
				int left = width / 2 - 119, top = height / 2 - 12;
				for (int i = 0; i < items.size(); i++) {
					int px = left + i * 18;
					g.fill(px, top, px + 18, top + 18, 0xff373737);
					g.fill(px + 1, top + 1, px + 18, top + 18, 0xffffffff);
					g.fill(px + 1, top + 1, px + 17, top + 17, 0xff8b8b8b);
					g.item(items.get(i), px + 1, top + 1);
				}
				g.setTooltipForNextFrame(font, creativeLines, tablet.getTooltipImage(), left + 50, top);
			}
		});
	}

	private static void checkRemoteHands(Minecraft client, ItemStack tablet) {
		// Use the same head interpolation and both hand render states as a tracked player.
		var remote = new RemotePlayer(client.level, new GameProfile(UUID.randomUUID(), "TunerFixture"));
		remote.setId(Integer.MIN_VALUE);
		remote.tickCount = 20;
		remote.setItemInHand(InteractionHand.MAIN_HAND, tablet.copy());
		remote.setItemInHand(InteractionHand.OFF_HAND, tablet.copy());
		remote.yHeadRot = remote.yHeadRotO = 174;
		remote.lerpHeadTo(-174, 3);
		remote.aiStep();
		checkHands(client, remote, "echo_tuner_right");
		remote.yHeadRotO = remote.yHeadRot;
		remote.lerpHeadTo(remote.yHeadRot - 12, 3);
		remote.aiStep();
		checkHands(client, remote, "echo_tuner_left");
		remote.yHeadRotO = remote.yHeadRot;
		remote.lerpHeadTo(remote.yHeadRot, 1);
		remote.moveOrInterpolateTo(0, 30);
		// 26.3 advances packet pitch in Entity.commonTick, before RemotePlayer.aiStep turns the head.
		remote.commonTick();
		remote.aiStep();
		check(remote.getXRot() > remote.xRotO);
		checkHands(client, remote, "echo_tuner_right");
		for (int i = 0; i < 12 && remote.getInterpolation().hasActiveInterpolation(); i++) remote.commonTick();
		check(!remote.getInterpolation().hasActiveInterpolation() && Math.abs(remote.getXRot() - 30) < .01f);
		remote.commonTick();
		checkHands(client, remote, "echo_tuner");
	}

	private static void checkHands(Minecraft client, RemotePlayer remote, String sprite) {
		var state = new ArmedEntityRenderState();
		ArmedEntityRenderState.extractArmedEntityRenderState(remote, state, client.getItemModelResolver(), 1);
		checkSprite(state.leftHandItemState, sprite);
		checkSprite(state.rightHandItemState, sprite);
	}

	private static void checkSprite(Minecraft client, ItemStack stack, ItemDisplayContext context, String sprite) {
		var state = new ItemStackRenderState();
		client.getItemModelResolver().updateForLiving(state, stack, context, client.player);
		checkSprite(state, sprite);
	}

	private static void checkSprite(ItemStackRenderState state, String sprite) {
		var material = state.pickParticleMaterial(RandomSource.create(1));
		var expected = EchoWarrior.id("item/" + sprite);
		var actual = material == null ? null : material.sprite().contents().name();
		if (!expected.equals(actual)) throw new IllegalStateException("Expected tuner sprite " + expected + ", got " + actual);
	}

	private static void checkContacts(EchoTunerScreen screen) {
		int start = cues.size();
		// Two moves per control, including the track and handle, must yield one tone.
		for (int x : new int[]{121, 150, 151, 250, 288, 340, 341, 368, 369, 395, 396})
			screen.mouseMoved(screen.screenX(x), screen.screenY(76));
		for (int x : new int[]{17, 42, 67, 110, 228, 266, 370})
			screen.mouseMoved(screen.screenX(x), screen.screenY(214));
		check(cues.subList(start, cues.size()).equals(java.util.Collections.nCopies(5, Tuner.HOVER)));
		press(screen,62,90);
		press(screen,390,126);
		check(cues.getLast() == Tuner.ON);
		press(screen,390,126);
		check(cues.getLast() == Tuner.OFF);
		press(screen,62,66);
		press(screen,368,76);
		screen.charTyped(new CharacterEvent('x'));
		screen.keyPressed(new KeyEvent(InputConstants.KEY_RETURN, 0, 0));
		check(cues.getLast() == Tuner.DENY);
		screen.keyPressed(new KeyEvent(InputConstants.KEY_ESCAPE, 0, 0));
		screen.model().discard();
	}

	private static void typeFuel(EchoTunerScreen screen, String value) {
		check(screen.dialog.fuelEditor() != null && screen.getFocused() instanceof net.minecraft.client.gui.components.EditBox);
		for (char ch : value.toCharArray()) check(screen.charTyped(new CharacterEvent(ch)));
		check(((net.minecraft.client.gui.components.EditBox)screen.getFocused()).getValue().equals(value));
	}

	private static void checkNoticeShield(EchoTunerScreen screen) {
		press(screen,395,76);
		press(screen,228,214); // Undo notice over the left end of the maximum-health slider.
		check(screen.model().changes().isEmpty());
		int sounds = cues.size();
		screen.mouseMoved(screen.screenX(249),screen.screenY(183));
		screen.mouseScrolled(screen.screenX(249),screen.screenY(183),0,-1);
		var start = event(screen,249,183);
		check(screen.mouseClicked(start,false));
		screen.clearHint(); // The mouse is still down after the notice goes away.
		check(screen.mouseDragged(event(screen,320,183),71,0));
		check(screen.mouseReleased(event(screen,320,183)));
		check(cues.size() == sounds && screen.model().changes().isEmpty());
		press(screen,395,76); // Visible first row must still be attack, and the gesture must be over.
		check(TunerSchema.key("attack").read(screen.model().draft()) == 1.01);
		press(screen,228,214);
		press(screen,62,186);
		screen.mouseScrolled(0,0,0,-1); // The fuel manager now occupies the first row.
		press(screen,395,76);
		press(screen,228,214); // Same notice over the nearby-loot switch.
		press(screen,205,183);
		press(screen,205,183);
		check(screen.model().changes().isEmpty() && !screen.model().canUndo());
		press(screen,395,183); // Unobscured part of that row remains clickable.
		check(TunerSchema.key("nearbyLoot").read(screen.model().draft()) == 1);
		screen.toast(TunerCanvas.tr("undone"));
		var right = new MouseButtonEvent(screen.screenX(205),screen.screenY(183),new MouseButtonInfo(InputConstants.MOUSE_BUTTON_RIGHT,0));
		check(screen.mouseClicked(right,false) && screen.mouseReleased(right));
		check(TunerSchema.key("nearbyLoot").read(screen.model().draft()) == 1);
		press(screen,228,214);
		screen.mouseScrolled(0,0,0,1);
		press(screen,62,66);
		check(screen.model().changes().isEmpty() && !screen.model().canUndo());
		EchoWarrior.LOGGER.info("ECHO TUNER NOTICE PASSED health=true loot=true drag=true wheel=true");
	}

	private static void check(boolean result) {
		if (!result) throw new IllegalStateException("Echo Tuner test failed at tick " + ticks);
	}

	private static MouseButtonEvent event(EchoTunerScreen screen, int x, int y) {
		return new MouseButtonEvent(screen.screenX(x), screen.screenY(y), new MouseButtonInfo(InputConstants.MOUSE_BUTTON_LEFT,0));
	}

	public static void recordSnapshot(EchoTunerScreen screen, com.google.gson.JsonObject result) {
		result.addProperty("tuner_revision", screen.model().revision());
		result.addProperty("tuner_editable", screen.editable());
		result.addProperty("tuner_pending", screen.waiting());
		result.addProperty("tuner_changes", screen.model().changes().size());
		for (String key : List.of("attack", "attackSpeed")) {
			result.addProperty("live_" + key, TunerConfig.value(key));
			result.addProperty("draft_" + key, TunerSchema.key(key).read(screen.model().draft()));
		}
	}

	public static void press(EchoTunerScreen screen, int x, int y) {
		var event = event(screen,x,y);
		screen.mouseClicked(event,false);
		screen.mouseReleased(event);
	}

	private static void capture(Minecraft client, String name) {
		reading = true;
		Screenshot.grab(client.gameDirectory, "tuner-" + name + ".png", client.gameRenderer.mainRenderTarget(), 1, message -> {
			EchoWarrior.LOGGER.info("Echo Tuner framebuffer {}: {}", name, message.getString());
			reading = false;
		});
	}
}
