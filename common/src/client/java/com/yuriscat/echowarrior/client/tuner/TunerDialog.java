package com.yuriscat.echowarrior.client.tuner;

import com.yuriscat.echowarrior.ModSounds.Tuner;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static com.yuriscat.echowarrior.client.tuner.EchoTunerScreen.*;
import static com.yuriscat.echowarrior.client.tuner.TunerCanvas.*;
import static com.yuriscat.echowarrior.client.tuner.TunerModel.*;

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
	private List<Key> differences = List.of();
	private Map<Key, Double> before, after;
	private Key choice;
	private int offset;
	private boolean bonuses;

	TunerDialog(EchoTunerScreen screen) {
		this.screen = screen;
		this.model = screen.model();
	}
	boolean open() { return title != null; }
	void close() {
		title = null; choice = null; differences = List.of(); offset = 0; bonuses = false;
		buttons.clear();
	}
	private void show(String title, String note) {
		close();
		this.title = title;
		this.note = note;
		buttons.add(new Button(X + WIDTH - 26, Y + 6, 17, "×", this::dismiss, false));
	}
	private void dismiss() { close(); screen.audio.play(Tuner.PUSH); }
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
		action(2, "confirm", () -> {
			model.save(); close();
			if (leaving) screen.leave();
			else { screen.audio.play(Tuner.SAVE); screen.toast(tr("saved")); }
		});
	}
	void exportPreview() {
		show(tr("export"), tr("exportHint"));
		optionButton(0, tr("exportSaved"), () -> export(true), false);
		if (!model.changes().isEmpty()) optionButton(1, tr("exportDraft"), () -> export(false), false);
		action(2, "cancel", this::dismiss);
	}
	private void export(boolean saved) {
		model.exportPreview(saved); dismiss(); screen.toast(tr("exported"));
	}
	void importPreview() {
		if (model.exported() == null) { screen.toast(tr("noExport")); return; }
		var diff = TunerModel.diff(model.draft(), model.exported());
		if (diff.isEmpty()) { screen.toast(tr("same")); return; }
		show(tr("import"), tr("importHint"));
		before = model.draft(); after = model.exported(); differences = diff;
		action(1, "cancel", this::dismiss);
		action(2, "load", () -> { model.importPreview(); dismiss(); screen.toast(tr("loaded")); });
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
	void scroll(int steps) { offset = Math.clamp(offset - steps, 0, Math.max(0,differences.size() - VISIBLE_ROWS)); }
	Object contactAt(int mx, int my) {
		for (Button b : buttons) if (b.hit(mx, my)) return b;
		return null;
	}
	void press(int mx, int my) {
		if (mx < X || mx >= X+WIDTH || my < Y || my >= Y+HEIGHT) { close(); return; }
		for (Button b : buttons) {
			if (b.hit(mx,my)) {
				if (screen.editable() || b == buttons.getFirst() || bonuses) {
					screen.clearHint();
					screen.effects.tap(mx, .65f);
					b.action.run();
				} else screen.audio.play(Tuner.DENY);
				return;
			}
		}
	}
	private String display(Key k, Map<Key,Double> state) {
		return (k.hero() >= 0 ? tr(state.containsKey(k) ? "own" : "follow") + " " : "") + format(k.field(),k.read(state));
	}
	private void paragraph(TunerCanvas c, String text, int y) {
		for (var line : c.font().split(Component.literal(text), WIDTH - 26)) {
			c.g().text(c.font(), line, X + 13, y, GREEN, false);
			y += 10;
		}
	}
	void draw(TunerCanvas c) {
		c.rect(0,0,W,H,0xaa010403);
		c.window(X,Y,WIDTH,HEIGHT);
		boolean scrolling = differences.size() > VISIBLE_ROWS;
		c.label(title, X + 13, Y + 14, WIDTH - (scrolling ? 138 : 48), GREEN);
		if (scrolling) c.center(tr("scroll",offset+1,offset+VISIBLE_ROWS,differences.size()), X+WIDTH-121,Y+14,86,GREEN);
		if (!note.isEmpty()) paragraph(c,note,50);
		if (!differences.isEmpty()) {
			for (int i = offset; i < Math.min(offset + VISIBLE_ROWS, differences.size()); i++) {
				Key k = differences.get(i);
				int y = (note.isEmpty() ? 64 : 89) + (i - offset) * (note.isEmpty() ? 23 : 18);
				String label = (k.hero() == ALL ? "" : heroName(k.hero()) + " · ") + name(k.field());
				c.caption(label, X + 12, y, 131, false);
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
		if (choice != null) {
			String detail = optionDescription(choice.field(),selected);
			if (!detail.isEmpty()) paragraph(c,detail,143);
			if (choice.field().id().equals("weaponAreaEffectMode") && selected == 1) paragraph(c,tr("risk"),176);
		}
	}
}
