package com.yuriscat.echowarrior.client.tuner;

import com.yuriscat.echowarrior.ModSounds.Tuner;
import com.yuriscat.echowarrior.EchoWarrior;
import net.minecraft.client.Minecraft;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.function.Consumer;

import static com.yuriscat.echowarrior.client.tuner.EchoTunerScreen.*;
import static com.yuriscat.echowarrior.client.tuner.TunerCanvas.*;
import static com.yuriscat.echowarrior.config.TunerSchema.*;

/** Modal actions share the artist's nine-slice and use text with a single hover outline. */
final class TunerDialog {
	private static final int X = 62, Y = 26, WIDTH = 292, HEIGHT = 180, VISIBLE_ROWS = 5;
	private final EchoTunerScreen screen;
	private final TunerModel model;
	private record Button(int x, int y, int width, String text, Runnable action, boolean selected) {
		boolean hit(int mx, int my) { return mx >= x && mx < x + width && my >= y && my < y + 17; }
	}
	private final List<Button> buttons = new ArrayList<>();
	private String title, note;
	private TunerFuelEditor fuelEditor;
	TunerFuelEditor fuelEditor() { return fuelEditor; }
	void fuels() {
		show(tr("field.customFuels"), "");
		fuelEditor = new TunerFuelEditor(screen);
	}
	private List<Key> differences = List.of();
	private List<Path> presets = List.of();
	private Map<Key, Double> before, after;
	private Key choice;
	private int offset;
	private boolean bonuses, busy, expired;
	private static final Executor FILES = task -> Thread.ofPlatform().daemon().name("Echo Tuner files").start(task);
	TunerPresets.Picker picker = TunerPresets::choose;

	TunerDialog(EchoTunerScreen screen) {
		this.screen = screen;
		this.model = screen.model();
	}
	boolean open() { return title != null; }
	boolean busy() { return busy; }
	void close() {
		if (fuelEditor != null) { fuelEditor.close(); fuelEditor = null; }
		title = null; choice = null; differences = List.of(); presets = List.of(); offset = 0; bonuses = false;
		expired = false;
		buttons.clear();
	}
	private void show(String title, String note) {
		close();
		this.title = title;
		this.note = note;
		buttons.add(new Button(X + WIDTH - 26, Y + 6, 17, "×", this::dismiss, false));
	}
	private void dismiss() { close(); screen.audio.play(Tuner.PUSH); }
	// Keep an input shield over the tablet if a server update invalidates the pending action.
	void revisionChanged() {
		if (!open()) return;
		if (fuelEditor != null && screen.editable()) fuelEditor.preserveDraft();
		show(title, tr(screen.editable() ? "stale" : "denied"));
		expired = true;
		action(2, "dismiss", this::dismiss);
	}
	private void action(int i, String key, Runnable task) {
		buttons.add(new Button(X + 10 + i * 92, 179, 88, tr(key), task, false));
	}
	private void optionButton(int i, String text, Runnable task, boolean selected) {
		buttons.add(new Button(X + 12, 83 + i * 19, WIDTH - 24, text, task, selected));
	}
	void review(boolean leaving) {
		show(tr("review", model.changes().size()), "");
		before = model.baseline(); after = model.draft(); differences = model.changes();
		if (leaving) action(0, "discard", () -> { model.discard(); screen.leave(); });
		action(1, "cancel", this::dismiss);
		action(2, "confirm", () -> { close(); screen.submit(leaving); });
	}
	void exportSettings() {
		show(tr("export"), tr("exportHint"));
		optionButton(0, tr("exportSaved"), () -> chooseFile(model.baseline()), false);
		if (!model.changes().isEmpty()) optionButton(1, tr("exportDraft"), () -> chooseFile(model.draft()), false);
		action(2, "cancel", this::dismiss);
	}

	@FunctionalInterface private interface FileTask<T> { T run() throws IOException; }

	private <T> void fileTask(FileTask<T> task, Consumer<T> complete, String errorKey, boolean requireSameRevision) {
		if (busy) return;
		busy = true;
		long revision = model.revision();
		var client = Minecraft.getInstance();
		close();
		screen.clearHint();
		CompletableFuture.supplyAsync(() -> {
			try { return task.run(); }
			catch (IOException e) { throw new UncheckedIOException(e); }
		}, FILES).whenCompleteAsync((value, failure) -> {
			busy = false;
			if (client.gui.screen() != screen) return;
			if (failure != null) {
				Throwable cause = failure.getCause() instanceof UncheckedIOException io ? io.getCause() : failure.getCause();
				screen.audio.play(Tuner.DENY);
				screen.toast(tr(cause instanceof TunerPresetFile.Changed ? "fileChangedLocal"
						: cause instanceof TunerPresetFile.Protected && errorKey.equals("exportError") ? "fileProtected" : errorKey));
			} else if (requireSameRevision && (!screen.editable() || revision != model.revision())) {
				screen.toast(tr(screen.editable() ? "stale" : "denied"));
			} else complete.accept(value);
		}, client);
	}

	void importSettings() { chooseFile(null); }

	private record Selection(Path path, boolean fallback, List<Path> files) {}
	private void chooseFile(Map<Key, Double> export) {
		boolean save = export != null;
		String title = tr(save ? "export" : "import"), filter = tr("jsonFilter");
		fileTask(() -> {
			try { return new Selection(picker.choose(save, title, filter), false, List.of()); }
			catch (IOException | RuntimeException | LinkageError unavailable) {
				EchoWarrior.LOGGER.warn("Using the local Echo Tuner preset directory", unavailable);
				return save ? new Selection(TunerPresets.fallbackExport(), true, List.of())
						: new Selection(null, true, TunerPresets.files());
			}
		}, selection -> {
			if (selection.fallback && !save) {
				show(tr("import"), tr("fileFallback") + "\n" + tr(selection.files.isEmpty() ? "noExport" : "pickPreset"));
				presets = selection.files;
				fileButtons();
				return;
			}
			if (selection.path == null) return;
			if (!save) readPreset(selection.path);
			else fileTask(() -> TunerPresetFile.select(selection.path), file -> {
				if (file.replacing()) {
					show(tr("overwriteTitle"), file.path().toString());
					action(1, "cancel", this::dismiss);
					action(2, "overwrite", () -> write(file, export, false));
				} else write(file, export, selection.fallback);
			}, "exportError", true);
		}, save ? "exportError" : "badPreset", true);
	}

	private void write(TunerPresetFile file, Map<Key, Double> values, boolean fallback) {
		fileTask(() -> {
			file.write(TunerModel.encode(values));
			return file.path();
		}, written -> {
			screen.audio.play(Tuner.PUSH);
			screen.toast((fallback ? tr("fileFallback") + " " : "") + tr("exported", written.getFileName().toString()));
		// An unrelated server edit cannot undo a local export that already reached disk.
		}, "exportError", false);
	}
	private void fileButtons() {
		buttons.subList(1, buttons.size()).clear();
		for (int i = offset; i < Math.min(offset + VISIBLE_ROWS, presets.size()); i++) {
			Path path = presets.get(i);
			optionButton(i - offset, path.getFileName().toString(), () -> readPreset(path), false);
		}
		action(2, "cancel", this::dismiss);
	}
	void readPreset(Path file) {
		fileTask(() -> TunerModel.decode(TunerPresetFile.read(file)), this::preview, "badPreset", true);
	}
	private void preview(Map<Key, Double> imported) {
		var diff = TunerModel.diff(model.draft(), imported);
		if (diff.isEmpty()) { screen.toast(tr("same")); return; }
		show(tr("import"), tr("importHint"));
		before = model.draft(); after = imported; differences = diff;
		action(1, "cancel", this::dismiss);
		action(2, "load", () -> { model.loadDraft(imported); dismiss(); screen.toast(tr("loaded")); });
	}
	void reset() {
		show(tr("reset"), tr("resetHint"));
		var keys = screen.currentKeys();
		if (!keys.isEmpty()) optionButton(0, tr("resetVisible", keys.size()), () -> {
			model.reset(keys); resetDone();
		}, false);
		optionButton(1, tr("resetAll"), () -> { model.resetAll(); resetDone(); }, false);
		action(2, "cancel", this::dismiss);
	}
	private void resetDone() {
		close(); screen.audio.play(Tuner.UNDO); screen.toast(tr("resetDone"));
	}
	void choices(Key k) {
		Field f = k.field();
		show(name(f), description(f));
		choice = k;
		for (int i = 0; i < 3; i++) {
			int value = i;
			optionButton(i, (f.page() == 2 ? "ABC".substring(i,i+1) : Integer.toString(i+1)) + "    " + option(f,i),
					() -> {
						var before = model.draft();
						model.set(k, value, true);
						if (before != model.draft()) screen.audio.play(Tuner.TAB);
						close();
					}, k.read(model.draft()) == i);
		}
	}
	void bonuses() {
		show(tr("bonuses"), tr("bonusHint"));
		bonuses = true;
		action(2, "dismiss", this::dismiss);
	}
	private int count() { return presets.isEmpty() ? differences.size() : presets.size(); }
	void scroll(int steps) {
		if (fuelEditor != null) { fuelEditor.scroll(steps); return; }
		offset = Math.clamp(offset - steps, 0, Math.max(0, count() - VISIBLE_ROWS));
		if (!presets.isEmpty()) fileButtons();
	}
	Object contactAt(int mx, int my) {
		if (fuelEditor != null) return fuelEditor.contactAt(mx,my);
		for (Button b : buttons) if (b.hit(mx, my)) return b;
		return null;
	}
	void press(int mx, int my) {
		if (fuelEditor != null) { fuelEditor.press(mx,my); return; }
		if (mx < X || mx >= X+WIDTH || my < Y || my >= Y+HEIGHT) { close(); return; }
		for (Button b : buttons) {
			if (b.hit(mx,my)) {
				if (screen.editable() || b == buttons.getFirst() || bonuses || expired) {
					screen.clearHint();
					screen.effects.tap(mx, .65f);
					b.action.run();
				} else screen.audio.play(Tuner.DENY);
				return;
			}
		}
	}
	private String display(Key k, Map<Key,Double> state) {
		if (isFuel(k) && k.read(state) == 0) return tr("fuel.absent");
		return (k.hero() >= 0 ? tr(state.containsKey(k) ? "own" : "follow") + " " : "") + format(k.field(),k.read(state));
	}
	private void paragraph(TunerCanvas c, String text, int y, int height) {
		TunerCanvas.paragraph(c.font(), text, WIDTH - 26, height, 10).draw(c, X + 13, y);
	}
	void draw(TunerCanvas c) {
		if (fuelEditor != null) { fuelEditor.draw(c); return; }
		c.rect(0,0,W,H,0xaa010403);
		c.window(X,Y,WIDTH,HEIGHT);
		boolean scrolling = count() > VISIBLE_ROWS;
		c.label(title, X + 13, Y + 14, WIDTH - (scrolling ? 138 : 48), GREEN);
		if (scrolling) c.center(tr("scroll",offset+1,offset+VISIBLE_ROWS,count()), X+WIDTH-121,Y+14,86,GREEN);
		if (!note.isEmpty()) paragraph(c,note,50,
				!bonuses && differences.isEmpty() && buttons.stream().noneMatch(b -> b.y == 83) ? 123 : 30);
		String fuelDetail = null;
		if (!differences.isEmpty()) {
			for (int i = offset; i < Math.min(offset + VISIBLE_ROWS, differences.size()); i++) {
				Key k = differences.get(i);
				int y = (note.isEmpty() ? 64 : 89) + (i - offset) * (note.isEmpty() ? 23 : 18);
				if (isFuel(k)) {
					String id = fuelId(k);
					var stack = TunerCanvas.fuelStack(id);
					if (stack.isEmpty()) c.center("?",X+12,y,16,DARK);
					else c.fuelIcon(stack,X+12,y-8);
					String label = stack.isEmpty() ? id : stack.getHoverName().getString();
					if (c.over(X+12,y-8,131,16)) fuelDetail = stack.isEmpty() ? id : label + "\n" + id;
					if (c.font().width(label) > 112) label = c.font().plainSubstrByWidth(label,103) + "…";
					c.label(label,X+31,y,112,GREEN);
				} else {
					String label = (k.hero() == ALL ? "" : heroName(k.hero()) + " · ") + name(k.field());
					c.caption(label, X + 12, y, 131, false);
				}
				c.caption(display(k,before) + " → " + display(k,after), X + 145, y, 134, true);
				c.rect(X+12,y+8,WIDTH-24,1,0xff1d4624);
			}
		}
		if (bonuses) {
			int y = 94;
			for (Field f : FIELDS) {
				if (f.page()!=2 || !f.id().endsWith("Inheritance")) continue;
				Key k = new Key(f,ALL);
				c.fieldIcon(f,X+13,y-8);
				c.caption(name(f),X+34,y,142,false);
				c.caption(display(k,model.baseline())+" → "+display(k,model.draft()),X+180,y,98,true);
				y += 26;
			}
		}
		int selected = choice == null ? -1 : (int)choice.read(model.draft());
		for (Button b : buttons) {
			boolean hot = b.hit(c.mouseX(),c.mouseY());
			if (hot) {
				c.g().outline(b.x,b.y,b.width,17,GREEN);
				if (choice != null && b != buttons.getFirst()) selected = (b.y - 83) / 19;
			}
			if (b.selected) c.art("icon_check",b.x+6,b.y+5,9,6,GREEN);
			c.center(b.text,b.x+3,b.y+9,b.width-6,GREEN);
		}
		if (fuelDetail != null) c.tip(fuelDetail);
		if (choice != null) {
			String detail = optionDescription(choice.field(),selected);
			if (choice.field().id().equals("weaponAreaEffectMode") && selected == 1) detail += "\n" + tr("risk");
			if (!detail.isEmpty()) paragraph(c,detail,143,55);
		}
	}
}
