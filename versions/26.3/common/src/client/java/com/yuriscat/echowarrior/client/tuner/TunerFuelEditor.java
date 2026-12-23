package com.yuriscat.echowarrior.client.tuner;

import com.yuriscat.echowarrior.ModSounds.Tuner;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import static com.yuriscat.echowarrior.client.tuner.TunerCanvas.*;
import static com.yuriscat.echowarrior.config.TunerSchema.*;

/** Private working copy. The preview never holds or mutates an inventory stack. */
final class TunerFuelEditor {
	private static final int ROWS = 3, WARN = 0xffffbe56, FAINT = 0xff006916;
	private final EchoTunerScreen screen;
	private final TunerModel model;
	private final Map<String, Integer> initial;
	private final Map<String, Integer> working = new LinkedHashMap<>();
	private final Map<String, ItemStack> icons = new HashMap<>();
	private final EditBox search, number;
	private final List<String> inventory = new ArrayList<>();
	private record Entry(String id, String name) {}
	private List<Entry> registry;
	private List<String> ids, matches = List.of();
	private int first, pickFirst, points = 50;
	private boolean picking, bag, touched, selectionFits;
	private String selected, editing;
	private String hoverDetail;
	private boolean fits = true, missing;
	private int largest;
	private static final String PICK_POINTS = "";

	TunerFuelEditor(EchoTunerScreen screen) {
		this.screen = screen;
		model = screen.model();
		initial = TunerModel.fuels(screen.editable() ? model.draft() : model.baseline());
		load(initial);
		search = screen.fuelInput("fuel.search", MAX_ITEM_ID + 1, false);
		search.setX(164); search.setY(55); search.setWidth(171);
		search.setResponder(value -> {
			if (!value.isBlank()) bag = false;
			filter();
		});
		number = screen.fuelInput("fuel.perItem", 16, true);
		number.setWidth(30);
	}

	private void load(Map<String, Integer> fuels) {
		working.clear();
		for (String id : DEFAULT_FUELS.keySet())
			if (fuels.containsKey(id)) working.put(id, fuels.get(id));
		fuels.entrySet().stream().sorted(Map.Entry.comparingByKey()).forEach(e -> working.put(e.getKey(), e.getValue()));
		ids = List.copyOf(working.keySet());
		first = 0;
		measure();
	}

	private void measure() {
		largest = 0;
		missing = false;
		for (var entry : working.entrySet()) {
			largest = Math.max(largest, entry.getValue());
			if (icon(entry.getKey()).isEmpty()) missing = true;
		}
		fits = validFuelTable(working);
	}

	boolean searchHit(int x, int y) {
		return picking && search.isFocused() && within(x,164,171) && within(y,50,18);
	}
	// A server revision interrupts this dialog. Preserve valid edits as local changes
	// so the ordinary per-ID merge can keep unrelated edits by another administrator.
	void preserveDraft() {
		if (!picking && editing != null && validNumber()) set(editing, readNumber());
		if (!working.equals(initial) && validFuelTable(working)) model.setFuels(working);
	}
	void close() { screen.setFocused(null); }

	private void back() {
		screen.setFocused(null);
		editing = null;
		if (picking) picking = false;
		else screen.dialog.close();
	}

	private void picker() {
		picking = true;
		points = 50;
		touched = false;
		inventory.clear();
		var player = Minecraft.getInstance().player;
		if (player != null) {
			var seen = new LinkedHashSet<String>();
			var items = player.getInventory();
			for (int i = 0; i < items.getContainerSize(); i++) {
				ItemStack item = items.getItem(i);
				if (item.isEmpty()) continue;
				var key = BuiltInRegistries.ITEM.getKey(item.getItem());
				if (key != null && validItemId(key.toString())) seen.add(key.toString());
			}
			inventory.addAll(seen);
		}
		scope(true);
	}

	private void scope(boolean onlyBag) {
		screen.setFocused(null);
		bag = onlyBag;
		search.setValue("");
		filter();
	}

	private ItemStack icon(String id) { return icons.computeIfAbsent(id, TunerCanvas::fuelStack); }
	private String name(String id) {
		ItemStack item = icon(id);
		return item.isEmpty() ? tr("fuel.unloaded") : item.getHoverName().getString();
	}

	private void filter() {
		pickFirst = 0;
		selected = null;
		if (bag) { matches = inventory; return; }
		if (registry == null) {
			// Index on first use of All, never on screen open, each key, or each frame.
			registry = new ArrayList<>();
			for (var item : BuiltInRegistries.ITEM) {
				if (item == Items.AIR) continue;
				var key = BuiltInRegistries.ITEM.getKey(item);
				if (key == null || !validItemId(key.toString())) continue;
				String label = new ItemStack(item).getHoverName().getString();
				registry.add(new Entry(key.toString(), label.toLowerCase(Locale.ROOT)));
			}
		}
		String raw = search.getValue().strip(), q = raw.toLowerCase(Locale.ROOT);
		var found = new ArrayList<String>();
		// Registered items come before partial or unloaded IDs. Enter never substitutes
		// another item for an exact ID that is already enabled.
		boolean exact = false;
		for (Entry entry : registry) {
			if (entry.id.equals(raw)) { found.add(0,raw); exact = true; }
			else if (entry.id.contains(q) || entry.name.contains(q)) found.add(entry.id);
		}
		if (!exact && validItemId(raw)) found.add(raw);
		matches = found;
	}

	private boolean available(String id) { return validItemId(id) && !working.containsKey(id); }
	private boolean canRegister() {
		if (selected == null || !available(selected) || !validNumber()) return false;
		return selectionFits;
	}

	private void select(String id) {
		if (!available(id)) { screen.audio.play(Tuner.DENY); return; }
		selected = id;
		var next = new LinkedHashMap<>(working);
		next.put(id, points);
		selectionFits = validFuelTable(next);
		if (!touched) points = DEFAULT_FUELS.getOrDefault(id, 50);
		screen.setFocused(null);
	}

	private int readNumber() {
		String value = number.getValue();
		if (value.isEmpty() || value.length() > 4) return 0;
		int result = 0;
		for (int i = 0; i < value.length(); i++) {
			int digit = value.charAt(i) - '0';
			if (digit < 0 || digit > 9) return 0;
			result = result * 10 + digit;
		}
		return result;
	}
	private boolean validNumber() { return editing == null || (readNumber() > 0 && readNumber() <= 1000); }
	private int value(String id) { return id.isEmpty() ? points : working.get(id); }
	private void set(String id, int n) {
		if (id.isEmpty()) { points = n; touched = true; }
		else { working.put(id, n); measure(); }
	}
	private boolean commitInput() {
		if (editing == null) return true;
		if (!validNumber() || !screen.editable()) { screen.audio.play(Tuner.DENY); return false; }
		set(editing, readNumber());
		editing = null;
		screen.setFocused(null);
		return true;
	}
	private void step(String id, int delta) {
		set(id, Math.clamp(value(id) + delta, 1, 1000));
		screen.setFocused(null);
	}
	private void edit(String id, int x, int y) {
		editing = id;
		number.setX(x + 19); number.setY(y + 5);
		number.setValue(Integer.toString(value(id)));
		screen.selectFuelText(number);
	}

	boolean handleKey(boolean escape, boolean enter, int direction, boolean shift) {
		if (escape) {
			if (editing != null) { editing = null; screen.setFocused(null); }
			else back();
			return true;
		}
		if (!screen.editable()) {
			if (direction != 0) scroll(direction);
			return true;
		}
		if (editing != null) {
			if (enter) { commitInput(); return true; }
			if (direction != 0) {
				int n = Math.clamp(readNumber() + direction * (shift ? 10 : 1), 1, 1000);
				number.setValue(Integer.toString(n));
				screen.selectFuelText(number);
				return true;
			}
			return false;
		}
		if (enter && picking && search.isFocused()) {
			String raw = search.getValue().strip();
			if (raw.contains(":")) {
				if (!available(raw)) { screen.audio.play(Tuner.DENY); return true; }
				int index = matches.indexOf(raw);
				if (index >= 0) {
					pickFirst = Math.min(index, Math.max(0, matches.size() - ROWS));
					select(raw);
				}
				return true;
			}
			for (int i = 0; i < matches.size(); i++) {
				if (available(matches.get(i))) {
					pickFirst = Math.min(i, Math.max(0, matches.size()-ROWS));
					select(matches.get(i));
					break;
				}
			}
			return true;
		}
		if (direction != 0) { scroll(direction); return true; }
		return false;
	}

	void scroll(int steps) {
		if (!picking && !commitInput()) return;
		if (picking) pickFirst = Math.clamp(pickFirst - steps, 0, Math.max(0, matches.size() - ROWS));
		else first = Math.clamp(first - steps, 0, Math.max(0, ids.size() - ROWS));
	}

	private record Hit(String part, String id, int x, int y) {}
	private Hit numberHit(int mx, int my, String id, int x, int y) {
		if (mx < x || mx >= x + 68 || my < y || my >= y + 18) return null;
		return new Hit(mx < x + 16 ? "less" : mx >= x + 52 ? "more" : "number", id, x, y);
	}
	private static Hit button(String key) { return new Hit(key, "", 0, 0); }
	private static boolean within(int n, int start, int size) { return n >= start && n < start + size; }
	Object contactAt(int mx, int my) { return hit(mx, my); }
	private Hit hit(int mx, int my) {
		if (within(mx,333,17) && within(my,29,18)) return button("close");
		if (!picking) {
			if (within(my,181,18)) {
				if (!screen.editable()) return within(mx,302,48) ? button("close") : null;
				if (within(mx,67,58)) return button("picker");
				if (within(mx,130,48)) return button("defaults");
				if (within(mx,261,36)) return button("close");
				if (within(mx,302,48)) return button("draft");
			}
			if (!screen.editable()) return null;
			for (int i = first; i < Math.min(first + ROWS, ids.size()); i++) {
				int y = 72 + 31*(i-first);
				if (within(my,y,18) && within(mx,316,34)) return new Hit("remove", ids.get(i), 0, 0);
				Hit h = numberHit(mx,my,ids.get(i),244,y);
				if (h != null) return h;
			}
			return null;
		}
		if (within(my,50,18)) {
			if (within(mx,67,36)) return button("bag");
			if (within(mx,107,36)) return button("all");
			if (within(mx,147,203)) return button(mx >= 336 && !search.getValue().isEmpty() ? "clear" : "search");
		}
		for (int i = pickFirst; i < Math.min(pickFirst + ROWS,matches.size()); i++)
			if (within(mx,67,283) && within(my,73+28*(i-pickFirst),28)) return new Hit("select",matches.get(i),0,0);
		if (within(my,182,18)) {
			if (within(mx,273,36)) return button("back");
			if (within(mx,314,36)) return button("add");
		}
		return numberHit(mx,my,PICK_POINTS,89,182);
	}

	void press(int mx, int my) {
		Hit h = hit(mx,my);
		if (h == null) {
			if (!within(mx,55,307) || !within(my,21,190)) back();
			else if (commitInput()) screen.setFocused(null);
			return;
		}
		if (h.part.equals("close") || h.part.equals("back")) { back(); screen.audio.play(Tuner.PUSH); return; }
		if (!screen.editable()) return;
		if (!h.part.equals("defaults") && !(h.part.equals("remove") && h.id.equals(editing)) && !commitInput()) return;
		screen.setFocused(null);
		screen.effects.tap(mx, .6f);
		switch (h.part) {
			case "picker" -> {
				if (working.size() >= MAX_FUELS) { screen.audio.play(Tuner.DENY); return; }
				picker();
			}
			case "defaults" -> { editing = null; load(DEFAULT_FUELS); }
			case "remove" -> {
				editing = null;
				working.remove(h.id);
				ids = List.copyOf(working.keySet());
				measure();
				first = Math.min(first, Math.max(0, ids.size() - ROWS));
			}
			case "draft" -> {
				if (!validFuelTable(working) || working.equals(initial)) { screen.audio.play(Tuner.DENY); return; }
				model.setFuels(working);
				screen.dialog.close();
				screen.toast(tr("fuel.drafted"));
			}
			case "less", "more" -> step(h.id, h.part.equals("less") ? -1 : 1);
			case "number" -> edit(h.id,h.x,h.y);
			case "bag", "all" -> scope(h.part.equals("bag"));
			case "clear" -> { search.setValue(""); screen.setFocused(search); }
			case "search" -> screen.setFocused(search);
			case "select" -> select(h.id);
			case "add" -> {
				if (!canRegister()) { screen.audio.play(Tuner.DENY); return; }
				working.put(selected,points);
				ids = List.copyOf(working.keySet());
				measure();
				first = Math.max(0,ids.size()-ROWS);
				back();
			}
			default -> throw new IllegalStateException(h.part);
		}
		screen.audio.play(Tuner.PUSH);
	}

	private void button(TunerCanvas c, int x, int y, int width, String text, boolean enabled, boolean chosen) {
		boolean hot = enabled && c.over(x,y,width,18);
		int color = !enabled ? FAINT : hot ? LIGHT : GREEN;
		if (chosen) c.rect(x,y,width,18,GREEN);
		else c.g().outline(x,y,width,18,hot ? GREEN : enabled ? DARK : FAINT);
		c.center(text,x+2,y+9,width-4,chosen ? BLACK : color);
	}
	private void number(TunerCanvas c, String id, int x, int y) {
		if (!screen.editable()) { c.center(Integer.toString(value(id)),x,y+9,68,GREEN); return; }
		boolean active = id.equals(editing);
		int n = active ? readNumber() : value(id);
		c.stepButton("minus",x,y,n>1,c.over(x,y,15,18),false);
		c.stepButton("plus",x+53,y,n<1000,c.over(x+53,y,15,18),false);
		if (active) {
			c.g().outline(x+16,y,36,18,validNumber() ? LIGHT : WARN);
			screen.drawFuelNumber(c,number);
		} else {
			c.art("number",x+16,y,36,18);
			c.center(Integer.toString(n),x+17,y+9,34,c.over(x+16,y,36,18) ? LIGHT : GREEN);
		}
	}
	private void card(TunerCanvas c, String id, int x, int y, int width, boolean dim) {
		c.art("slot",x,y,24,22);
		ItemStack stack = icon(id);
		if (stack.isEmpty()) c.center("?",x+3,y+11,16,WARN);
		else c.fuelIcon(stack,x+3,y+3);
		String title = name(id);
		int max = width - 27;
		boolean longName = c.font().width(title) > max, longId = c.font().width(id) * .85f > max;
		c.label(longName ? c.font().plainSubstrByWidth(title,max-9) + "…" : title,x+27,y+6,max,dim ? DARK : GREEN);
		c.text(longId ? c.font().plainSubstrByWidth(id,(int)(max/.85f)-9) + "…" : id,x+27,y+17,max,dim ? FAINT : DARK,.85f,false);
		if ((longName || longId) && c.over(x,y,width,22)) hoverDetail = title + "\n" + id;
	}
	private void header(TunerCanvas c, String title, int offset, int size) {
		c.rect(0,0,W,H,0xaa010403);
		c.window(55,21,307,190);
		c.label(title,67,39,163,GREEN);
		if (size > ROWS) {
			c.center(tr("scroll",offset+1,offset+ROWS,size),231,39,99,DARK);
			int top = picking ? 73 : 65, height = picking ? 84 : 93;
			int thumb = Math.max(5, height * ROWS / size);
			c.rect(353,top,2,height,FAINT);
			c.rect(353,top+offset*(height-thumb)/(size-ROWS),2,thumb,GREEN);
		}
		c.art("icon_x",338,36,7,7,c.over(333,29,17,18) ? LIGHT : GREEN);
	}
	void draw(TunerCanvas c) {
		hoverDetail = null;
		if (picking) drawPicker(c); else drawList(c);
		if (hoverDetail != null) c.tip(hoverDetail);
	}
	private void note(TunerCanvas c, String text, boolean warning) {
		var body = TunerCanvas.paragraph(c.font(), text, 283, 18, 9);
		body.draw(c,67,169-body.height()/2,warning ? WARN : DARK);
	}

	private void drawList(TunerCanvas c) {
		header(c,tr("field.customFuels"),first,ids.size());
		c.label(tr("fuel.name"),67,56,170,DARK);
		c.center(tr("fuel.perItem"),244,56,68,DARK);
		if (screen.editable()) c.center(tr("fuel.action"),316,56,34,DARK);
		c.rect(67,64,283,1,DARK);
		if (ids.isEmpty()) c.center(tr("fuel.empty"),67,111,283,DARK);
		for (int i = first; i < Math.min(first + ROWS,ids.size()); i++) {
			String id = ids.get(i);
			int y = 70 + 31*(i-first);
			card(c,id,67,y,173,false);
			number(c,id,244,y+2);
			if (screen.editable()) {
				boolean hot = c.over(316,y+2,34,18);
				if (hot) c.g().outline(316,y+2,34,18,DARK);
				c.center(tr("fuel.remove"),317,y+11,32,hot ? LIGHT : GREEN);
			}
			c.rect(67,y+26,283,1,FAINT);
		}
		boolean changed = !working.equals(initial) || editing != null && validNumber() && value(editing) != readNumber();
		boolean editable = screen.editable();
		int cap = (int)key("capacity").read(editable ? model.draft() : model.baseline());
		String warning = !validNumber() ? "fuel.range" : ids.isEmpty() ? "fuel.emptyWarning"
				: !fits || working.size() >= MAX_FUELS ? "fuel.limit"
				: largest > cap || editing != null && readNumber() > cap ? "fuel.capacity"
				: missing ? "fuel.missing" : "";
		note(c,tr(warning.isEmpty() ? editable ? "fuel.help" : "readonly" : warning),!warning.isEmpty());
		if (!editable) { button(c,302,181,48,tr("fuel.back"),true,false); return; }
		button(c,67,181,58,"+ "+tr("fuel.addFuel"),validNumber() && working.size()<MAX_FUELS,false);
		button(c,130,181,48,tr("fuel.defaults"),editing != null || !DEFAULT_FUELS.equals(working),false);
		button(c,261,181,36,tr("cancel"),true,false);
		button(c,302,181,48,tr("fuel.draft"),changed && validNumber() && fits,false);
	}
	private void drawPicker(TunerCanvas c) {
		header(c,tr("fuel.addFuel"),pickFirst,matches.size());
		button(c,67,50,36,tr("fuel.bag"),true,bag);
		button(c,107,50,36,tr("fuel.all"),true,!bag);
		c.g().outline(147,50,203,18,search.isFocused() ? LIGHT : DARK);
		c.art("icon_search",152,54,9,9,DARK);
		if (!search.isFocused() && search.getValue().isEmpty()) c.label(tr("fuel.search"),164,59,171,DARK);
		else c.fuelInput(search);
		if (!search.getValue().isEmpty()) c.art("icon_x",339,55,7,7,DARK);
		c.rect(67,72,283,1,FAINT);
		if (matches.isEmpty()) c.center(tr(bag ? "fuel.emptyBag" : "fuel.noMatches"),67,114,283,DARK);
		for (int i = pickFirst; i < Math.min(pickFirst + ROWS,matches.size()); i++) {
			String id = matches.get(i);
			int y = 73 + 28*(i-pickFirst);
			boolean used = working.containsKey(id), chosen = id.equals(selected);
			if (chosen) c.rect(67,y,283,28,0xff073a12);
			if (!used && c.over(67,y,283,28)) c.g().outline(67,y,283,28,DARK);
			card(c,id,69,y+3,228,used);
			String action = used ? "fuel.used" : chosen ? "fuel.selected" : icon(id).isEmpty() ? "fuel.byId" : "fuel.pick";
			c.center(tr(action),298,y+14,51,used ? FAINT : chosen ? LIGHT : GREEN);
		}
		number(c,PICK_POINTS,89,182);
		c.label(tr("fuel.each"),67,191,21,GREEN);
		c.label(tr("unit.points"),162,191,35,GREEN);
		button(c,273,182,36,tr("fuel.back"),true,false);
		boolean ok = canRegister();
		button(c,314,182,36,tr("fuel.add"),ok,false);
		String q = search.getValue().strip();
		String warning = !validNumber() ? "fuel.range" : selected != null && !ok ? "fuel.limit"
				: (editing == null ? points : readNumber()) > key("capacity").read(model.draft()) ? "fuel.capacity"
				: selected != null && icon(selected).isEmpty() ? "fuel.missing"
				: selected == null && q.contains(":") && !validItemId(q) ? "fuel.invalidId" : "";
		String note = selected == null ? tr("fuel.pickHelp") : tr("fuel.selectedItem",name(selected));
		note(c,warning.isEmpty() ? note : tr(warning),!warning.isEmpty());
	}
}
