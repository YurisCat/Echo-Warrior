package com.yuriscat.echowarrior.client.tuner;

import com.yuriscat.echowarrior.config.TunerSchema;
import com.yuriscat.echowarrior.config.TunerConfig;
import com.yuriscat.echowarrior.network.TunerPackets.Reply;
import com.yuriscat.echowarrior.network.TunerPackets.Result;
import com.yuriscat.echowarrior.TunerVersion;
import com.yuriscat.echowarrior.ModSounds.Tuner;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.sounds.SoundEventListener;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.ItemStack;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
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
	private static final org.slf4j.Logger LOGGER = org.slf4j.LoggerFactory.getLogger("echo_warrior");
    private static final SoundEventListener LISTENER = LegacyTunerScreen.listener(TunerPreviewTest::heard);
    private static void heard(net.minecraft.client.resources.sounds.SoundInstance sound) {
		for (Tuner cue : Tuner.values()) {
			if (!cue.id().equals(sound.getLocation())) continue;
			check(sound.isRelative());
			check(sound.getSound() != null && sound.getSound() != SoundManager.EMPTY_SOUND);
			check(sound.getVolume() > 0 && sound.getVolume() <= 1);
			cues.add(cue);
			break;
		}
	}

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

		if (ticks == 0) {
			if (client.screen != null || client.getOverlay() != null || client.player.tickCount < 10) return true;
			if (automated && !itemsChecked) {
				checkItems(client);
				itemsChecked = true;
				ticks = 0;
				return true;
			}
			if (automated) client.getSoundManager().addListener(LISTENER);
			TunerVersion.tablet().use(client.level, client.player, InteractionHand.MAIN_HAND);
			if (!(client.screen instanceof EchoTunerScreen)) throw new IllegalStateException("Tuner did not open");
			LOGGER.info("Echo Tuner opened through item use, GUI {}x{}", client.screen.width, client.screen.height);
			if (!automated) { done = true; return true; }
			check(cues.equals(List.of(Tuner.BOOT)));
		}
		EchoTunerScreen screen = (EchoTunerScreen)client.screen;
		if (ticks > 0 && (screen.waiting() || screen.dialog.busy())) return true;
		switch (++ticks) {
			case 1 -> {
				checkConcurrentEdit();
				checkLateSync();
				check(TunerSchema.HERO_IDS.size() == 6);
				check(screen.effects.mode() == TunerEffects.Mode.BOTH);
				check(TunerEffects.travel(0) == 0 && TunerEffects.travel(35) == 1);
				check(TunerEffects.travel(112) < -.30f && TunerEffects.travel(186) == 0);
				for (int i = 0; i <= 200; i++) check(Math.abs(TunerEffects.travel(i)) <= 1);
			}
			case 5 -> capture(client, "glass-boot");
			case 9 -> {
				compare(screen, GLFW.GLFW_KEY_F6, TunerEffects.Mode.ORIGINAL);
				check(cues.equals(List.of(Tuner.BOOT)) && screen.model().draft().isEmpty());
			}
			case 12 -> capture(client, "home");
			case 13 -> {
				check(screen.editable() && screen.model().baseline().isEmpty());
				checkContacts(screen);
				checkNoticeShield(screen);
				var key = screen.currentKeys().get(0);
				var box = screen.valueBox(key.field(), 1, 65);
				check(box.onText(368,76) && !box.onText(368,66));
				check(box.direction(box.textLeft()-1) == -1 && box.direction(box.textRight()) == 1);
				check(box.direction(368) == 0 && box.direction(331) == 0 && box.direction(332) == -1);
				press(screen,160,76);
				check(!screen.charTyped('9', 0));
				press(screen,368,66);
				check(!screen.charTyped('9', 0));
				screen.mouseClicked(screen.screenX(288),screen.screenY(76),0);
				int before = cues.size();
				screen.mouseMoved(screen.screenX(395),screen.screenY(101));
				screen.mouseDragged(screen.screenX(309),screen.screenY(76),0,21,0);
				check(cues.size() == before + 1 && cues.get(cues.size() - 1) == Tuner.TICK);
				screen.mouseDragged(screen.screenX(288),screen.screenY(76),0,-21,0);
				check(cues.get(cues.size() - 1) == Tuner.SNAP);
				check(screen.model().draft().isEmpty() && screen.showChange(key) && screen.showReset(key));
				// Verify the sound and full motion above in one tick, then hold each pose for capture.
				sliderScreen = screen;
				screen.mouseDragged(screen.screenX(309),screen.screenY(76),0,21,0);
				check(key.read(screen.model().draft()) > key.field().start());
			}
			case 16 -> capture(client,"drag-high");
			case 17 -> {
				screen.mouseDragged(screen.screenX(288),screen.screenY(76),0,-21,0);
				var key = screen.currentKeys().get(0);
				check(screen.model().draft().isEmpty() && screen.showChange(key) && screen.showReset(key));
			}
			case 20 -> capture(client,"drag-default");
			case 21 -> screen.mouseDragged(screen.screenX(267),screen.screenY(76),0,-21,0);
			case 24 -> {
				var key = screen.currentKeys().get(0);
				check(key.read(screen.model().draft()) < key.field().start());
				capture(client,"drag-low");
			}
			case 25 -> {
				screen.mouseDragged(screen.screenX(288),screen.screenY(76),0,21,0);
				screen.mouseReleased(screen.screenX(288),screen.screenY(76),0);
				sliderScreen = null;
				var key = screen.currentKeys().get(0);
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
				screen.charTyped('2', 0);
				press(screen,395,101); // Another row's + must not consume the same click.
				check(screen.model().changes().size() == 1 && screen.currentKeys().get(0).read(screen.model().draft()) == 2);
				check(!screen.charTyped('9', 0));
			}
			case 35 -> {
				press(screen,368,76);
				press(screen,395,76); // Even the same row's step button is outside the input.
				check(screen.currentKeys().get(0).read(screen.model().draft()) == 2);
				press(screen,368,76);
				press(screen,62,90);
				check(screen.currentKeys().get(0).field().page() == 0);
				press(screen,368,76);
				screen.charTyped('3', 0);
				screen.keyPressed(GLFW.GLFW_KEY_ESCAPE, 0, 0);
				check(screen.currentKeys().get(0).read(screen.model().draft()) == 2);
				press(screen,237,76);
				check(screen.currentKeys().size() == 8 && screen.model().changes().isEmpty());
				press(screen,62,47); // The stripe is not a tab.
				press(screen,62,196);
				check(screen.currentKeys().get(0).field().page() == 5);
				press(screen,62,55);
				var all = screen.currentKeys().get(0);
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
				var key = screen.currentKeys().get(0);
				check(key.hero() == 2 && key.read(screen.model().draft()) == 1.01);
				screen.mouseClicked(screen.screenX(288),screen.screenY(101),0);
				screen.mouseDragged(screen.screenX(309),screen.screenY(101),0,21,0);
				screen.mouseReleased(screen.screenX(309),screen.screenY(101),0);
				check(screen.model().changes().size() == 2);
			}
			case 42 -> capture(client,"hero");
			case 45 -> {
				press(screen,393,50);
				press(screen,62,90);
				press(screen,368,75);
				for (char digit : "1000000".toCharArray()) screen.charTyped(digit, 0);
				screen.keyPressed(GLFW.GLFW_KEY_ENTER, 0, 0);
				check(screen.currentKeys().get(0).read(screen.model().draft()) == 1_000_000);
				press(screen,316,75);
				check(screen.currentKeys().get(0).read(screen.model().draft()) == 999_999);
				press(screen,383,75);
				check(screen.currentKeys().get(0).read(screen.model().draft()) == 1_000_000);
				press(screen,62,114);
				check(screen.currentKeys().size() == 9);
				press(screen,395,179); // Armor wear, fifth row. Keep the number editor closed.
				check(TunerSchema.key("armorWear").read(screen.model().draft()) == 51);
				screen.scroll(0, 0, -8);
				press(screen,394,155);
				check(screen.model().changes().size() == 5);
			}
			case 52 -> capture(client,"gear");
			case 55 -> press(screen,367,130);
			case 62 -> capture(client,"modes");
			case 65 -> {
				screen.keyPressed(GLFW.GLFW_KEY_ESCAPE, 0, 0);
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
				check(cues.get(cues.size() - 1) == Tuner.PUSH && !cues.contains(Tuner.SAVE));
			}
			case 82 -> capture(client,"review");
			case 85 -> {
				press(screen,290,186);
				check(screen.waiting() && !cues.contains(Tuner.SAVE));
			}
			case 86 -> {
				check(cues.get(cues.size() - 1) == Tuner.SAVE);
				check(screen.model().baseline().size() == 5);
				check(TunerConfig.server().overrides().equals(TunerModel.encode(screen.model().baseline())));
				check(TunerConfig.integer("maxLevel") == 1_000_000);
				check(TunerPinyin.query("en_us","gongjili").isEmpty());
				check(TunerPinyin.query("zh_cn","gong ji li").equals("gongjili"));
				for (var f : TunerSchema.FIELDS) {
					check(TunerPinyin.matches(f, "yinglingshuxing") == (f.page() == 0));
					check(TunerPinyin.matches(f, "duanzanfanji") == f.id().equals("pvpStyle"));
					check(TunerPinyin.matches(f, "gongjili") == (f.id().equals("attack") || f.id().equals("weaponDamageInheritance")));
				}
				press(screen,282,25);
				check(!screen.charTyped('g', 0));
				press(screen,300,25);
				for (char ch : "gongjili".toCharArray()) screen.charTyped(ch, 0);
				if (client.getLanguageManager().getSelected().equals("zh_cn")) {
					check(screen.currentKeys().size() == 2 && screen.currentKeys().get(0).field().id().equals("attack"));
				} else check(screen.currentKeys().isEmpty());
			}
			case 90 -> capture(client,"pinyin");
			case 91 -> {
				press(screen,402,25);
				check(screen.currentKeys().size() == 6);
				for (char ch : "maxLevel".toCharArray()) screen.charTyped(ch, 0);
				check(screen.currentKeys().size() == 1);
				screen.keyPressed(GLFW.GLFW_KEY_ESCAPE, 0, 0);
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
				LOGGER.info("ECHO TUNER FILES PASSED native={} unicode=true cancel=true drop=true overwrite=true fallback=true", NATIVE_FILES);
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
				screen.scroll(0, 0, 8);
			}
			case 155 -> capture(client, "fx-original");
			case 156 -> compare(screen, GLFW.GLFW_KEY_F7, TunerEffects.Mode.GLASS_ONLY);
			case 161 -> capture(client, "fx-glass");
			case 162 -> {
				compare(screen, GLFW.GLFW_KEY_F8, TunerEffects.Mode.MOTION_ONLY);
				press(screen, 62, 90);
				check(screen.currentKeys().get(0).field().page() == 1);
			}
			case 163 -> capture(client, "fx-press");
			case 169 -> capture(client, "fx-rest");
			case 170 -> {
				compare(screen, GLFW.GLFW_KEY_F6, TunerEffects.Mode.ORIGINAL);
				compare(screen, GLFW.GLFW_KEY_F6, TunerEffects.Mode.BOTH);
				check(screen.model().changes().isEmpty());
				LOGGER.info("ECHO TUNER EFFECTS PASSED original=true glass=true motion=true combined=true");
				screen.model().resetAll();
				screen.submit(false);
			}
			case 171 -> {
				check(screen.model().baseline().isEmpty() && TunerConfig.server().overrides().isEmpty());
				check(TunerConfig.integer("maxLevel") == 100);
				LOGGER.info("ECHO TUNER CONFIG PASSED authority=true commit=true restore=true json=true");
				originalLocale = client.getLanguageManager().getSelected();
			}
			case 252 -> {
				language(client, originalLocale);
				press(screen,62,186);
				screen.scroll(0, 0, 8);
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
				screen.keyPressed(GLFW.GLFW_KEY_ESCAPE, 0, 0);
				check(screen.dialog.fuelEditor() != null && screen.getFocused() == null);
				press(screen,276,81);
				typeFuel(screen,"30");
				screen.keyPressed(GLFW.GLFW_KEY_ENTER, 0, 0);
				press(screen,331,112); // Remove soil without touching sand.
				press(screen,94,190);
				press(screen,125,59); // All registered items
				press(screen,204,59);
				typeFuel(screen,"minecraft:air");
				screen.keyPressed(GLFW.GLFW_KEY_ENTER, 0, 0);
				check(screen.getFocused() != null);
				press(screen,342,58);
				typeFuel(screen,"minecraft:soul_sand");
				screen.keyPressed(GLFW.GLFW_KEY_ENTER, 0, 0);
				check(screen.getFocused() != null);
				press(screen,342,58);
				typeFuel(screen,"minecraft:stone");
				screen.keyPressed(GLFW.GLFW_KEY_ENTER, 0, 0);
				check(screen.getFocused() == null);
				press(screen,124,190);
				typeFuel(screen,"60");
				screen.keyPressed(GLFW.GLFW_KEY_ENTER, 0, 0);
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
				screen.keyPressed(GLFW.GLFW_KEY_ENTER, 0, 0);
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
				LOGGER.info("ECHO TUNER FUELS PASSED list=true search=true edit=true remove=true empty=true restore=true readonly=true commit=true");
				LOGGER.info("ECHO TUNER LANGUAGES PASSED locales={} headers=true export=true modes=true", LOCALES.size());
				screen.leave();
				client.getSoundManager().removeListener(LISTENER);
				check(cues.get(cues.size() - 1) == Tuner.HALT && EnumSet.copyOf(cues).equals(EnumSet.allOf(Tuner.class)));
				LOGGER.info("ECHO TUNER AUDIO PASSED resolved={} ui=true footer-hover=false", Tuner.values().length);
				LOGGER.info("ECHO TUNER CLIENT SELFTEST PASSED item=true independent=true drag=true level=1000000 search=true changes=5 export=true import=true undo=true");
				done = true;
			}
			default -> {
				if (ticks >= 172 && ticks < 252) {
					String locale = LOCALES.get((ticks - 172) / 10);
					switch ((ticks - 172) % 10) {
						case 0 -> {
							language(client, locale);
							press(screen,62,114);
							screen.scroll(0, 0, 8);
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
							screen.scroll(0, 0, 8);
						}
						case 3 -> capture(client, "icons-" + page + "-top");
						case 4 -> screen.scroll(0, 0, -8);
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
		check(screen.keyPressed(key, 0, 0) && screen.effects.mode() == mode);
	}

	private static boolean itemsChecked;

    private static void checkItems(Minecraft client) {
        var player = client.player;
        CreativeModeTabs.tryRebuildTabContents(client.level.enabledFeatures(), player.canUseGameMasterBlocks(), client.level.registryAccess());
        var items = java.util.List.of("echo_tuner", "debug_tool_a", "debug_tool_b");
        var tab = net.minecraft.core.registries.BuiltInRegistries.CREATIVE_MODE_TAB.get(TunerVersion.id("echo_warrior"));
        for (var name : items) {
            var item = new ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.get(TunerVersion.id(name)));
            check(tab != null && tab.contains(item));
            check(!item.getHoverName().getString().startsWith("item.echo_warrior."));
            check(client.getItemRenderer().getModel(item, client.level, player, 0) != client.getModelManager().getMissingModel());
        }
        var previous = player.containerMenu;
        var mode = client.gameMode.getPlayerMode();
        var previousMode = client.gameMode.getPreviousPlayerMode();
        try {
            // On 1.x the creative tooltip reads Screen.minecraft.options, populated by init.
            client.gameMode.setLocalMode(net.minecraft.world.level.GameType.CREATIVE);
            var creative = new CreativeModeInventoryScreen(player, client.level.enabledFeatures(), false);
            client.setScreen(creative);
            check(client.screen == creative);
            var lines = creative.getTooltipFromContainerItem(new ItemStack(TunerVersion.tablet())).stream().map(Component::getString).toList();
            var expected = Component.translatable("item.echo_warrior.echo_tuner.hint").getString().lines().toList();
            check(expected.size() == 3 && lines.subList(1,4).equals(expected));
            check(!lines.contains(tab.getDisplayName().getString()));
        } finally {
            client.setScreen(null);
            player.containerMenu = previous;
            client.gameMode.setLocalMode(mode, previousMode);
        }
        LOGGER.info("ECHO TUNER ITEMS PASSED creative=3 tooltip=3 models=true");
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
		check(cues.get(cues.size() - 1) == Tuner.ON);
		press(screen,390,126);
		check(cues.get(cues.size() - 1) == Tuner.OFF);
		press(screen,62,66);
		press(screen,368,76);
		screen.charTyped('x', 0);
		screen.keyPressed(GLFW.GLFW_KEY_ENTER, 0, 0);
		check(cues.get(cues.size() - 1) == Tuner.DENY);
		screen.keyPressed(GLFW.GLFW_KEY_ESCAPE, 0, 0);
		screen.model().discard();
	}

	private static void typeFuel(EchoTunerScreen screen, String value) {
		check(screen.dialog.fuelEditor() != null && screen.getFocused() instanceof net.minecraft.client.gui.components.EditBox);
		for (char ch : value.toCharArray()) check(screen.charTyped(ch, 0));
		check(((net.minecraft.client.gui.components.EditBox)screen.getFocused()).getValue().equals(value));
	}

	private static void checkNoticeShield(EchoTunerScreen screen) {
		press(screen,395,76);
		press(screen,228,214); // Undo notice over the left end of the maximum-health slider.
		check(screen.model().changes().isEmpty());
		int sounds = cues.size();
		screen.mouseMoved(screen.screenX(249),screen.screenY(183));
		screen.scroll(screen.screenX(249),screen.screenY(183),-1);
		check(screen.mouseClicked(screen.screenX(249),screen.screenY(183),0));
		screen.clearHint(); // The mouse is still down after the notice goes away.
		check(screen.mouseDragged(screen.screenX(320),screen.screenY(183),0,71,0));
		check(screen.mouseReleased(screen.screenX(320),screen.screenY(183),0));
		check(cues.size() == sounds && screen.model().changes().isEmpty());
		press(screen,395,76); // Visible first row must still be attack, and the gesture must be over.
		check(TunerSchema.key("attack").read(screen.model().draft()) == 1.01);
		press(screen,228,214);
		press(screen,62,186);
		screen.scroll(0, 0, -1); // The fuel manager now occupies the first row.
		press(screen,395,76);
		press(screen,228,214); // Same notice over the nearby-loot switch.
		press(screen,205,183);
		press(screen,205,183);
		check(screen.model().changes().isEmpty() && !screen.model().canUndo());
		press(screen,395,183); // Unobscured part of that row remains clickable.
		check(TunerSchema.key("nearbyLoot").read(screen.model().draft()) == 1);
		screen.toast(TunerCanvas.tr("undone"));

		check(screen.mouseClicked(screen.screenX(205),screen.screenY(183),1) && screen.mouseReleased(screen.screenX(205),screen.screenY(183),1));
		check(TunerSchema.key("nearbyLoot").read(screen.model().draft()) == 1);
		press(screen,228,214);
		screen.scroll(0, 0, 1);
		press(screen,62,66);
		check(screen.model().changes().isEmpty() && !screen.model().canUndo());
		LOGGER.info("ECHO TUNER NOTICE PASSED health=true loot=true drag=true wheel=true");
	}

	private static void check(boolean result) {
		if (!result) throw new IllegalStateException("Echo Tuner test failed at tick " + ticks);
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
		screen.mouseClicked(screen.screenX(x),screen.screenY(y),0);
		screen.mouseReleased(screen.screenX(x),screen.screenY(y),0);
	}

	private static void capture(Minecraft client, String name) {
		reading = true;
		Screenshot.grab(client.gameDirectory, "tuner-" + name + ".png", client.getMainRenderTarget(), message -> {
			LOGGER.info("Echo Tuner framebuffer {}: {}", name, message.getString());
			reading = false;
		});
	}
}
