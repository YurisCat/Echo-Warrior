package com.yuriscat.echowarrior.client.tuner;

import com.yuriscat.echowarrior.ModSounds.Tuner;
import com.yuriscat.echowarrior.config.TunerConfig;
import com.yuriscat.echowarrior.item.EchoHeroType;
import com.yuriscat.echowarrior.network.TunerPackets.Reply;
import com.yuriscat.echowarrior.network.TunerPackets.Request;
import com.yuriscat.echowarrior.network.TunerPackets.Result;
import com.yuriscat.echowarrior.platform.ClientPlatformServices;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.PreeditEvent;
import net.minecraft.network.chat.Component;
import com.mojang.blaze3d.platform.InputConstants;

import java.nio.file.Path;
import java.util.List;
import java.util.Locale;

import static com.yuriscat.echowarrior.client.tuner.TunerCanvas.*;
import static com.yuriscat.echowarrior.config.TunerSchema.*;

/** All edits remain in a private draft until the logical server acknowledges a revision. */
public final class EchoTunerScreen extends Screen {
	private static final EchoHeroType[] HERO = EchoHeroType.values();
	private static final int TAB_Y = 55, TAB_PITCH = 24, TAB_HEIGHT = 22;
	private static final int SEARCH_X = 283, SEARCH_Y = 17, SEARCH_W = 120, SEARCH_H = 17;
	private static final int SEARCH_TEXT = SEARCH_X + 14, SEARCH_CLEAR = SEARCH_X + 106;
	private static final Bounds PERMISSION = new Bounds(264, 20, 17, 14);
	private static final String[] PAGE_ICONS = {"category_0", "category_1", "category_2", "category_3", "category_4", "category_5"};
	private static long sequence;
	private final TunerModel model = new TunerModel();
	private boolean ready, authorized, saving, leaveAfterSave;
	private long pending, deadline, lateRead;
	private final int[] offsets = new int[PAGES];
	private int page, first, hero = ALL, lastHero;
	private int pulsingTab = -1;
	private long tabEntered;
	private List<Field> rows = List.of();
	private java.util.Map<Key,Double> fuelCountSource;
	private int fuelCount;
	private EditBox search;
	private NumberInput input;
	private Key editing, closing;
	private String editOriginal;
	private long editStarted, closeStarted;
	private int editLeft, closeFrom;
	private boolean skipSlash;
	private float scale = 1, left, top;
	private int userZoom, maxZoom;
	private int initialMouseX, initialMouseY;
	private boolean firstFrame = true, pointerActive;
	private String hover = "", notice = "";
	private long hoverTime, noticeUntil;
	private int noticeButtons;
	private double wheel;
	private enum Drag { SLIDER, NUMBER, PLUS, MINUS, SCROLL }
	private Drag drag;
	private Key dragged;
	private double originX, lastX, grab, remainder;
	private boolean altered, moved, wasFine;
	private long repeatAt;
	final TunerAudio audio = new TunerAudio(minecraft.getSoundManager());
	final TunerEffects effects = new TunerEffects();
	final TunerDialog dialog = new TunerDialog(this);

	public EchoTunerScreen() {
		super(Component.translatable("item.echo_warrior.echo_tuner"));
	}

	@Override public void added() {
		super.added();
		audio.play(Tuner.BOOT);
		request(false);
	}
	@Override public boolean isInGameUi() { return true; }
	@Override public boolean isPauseScreen() { return false; }

	boolean editable() { return ready && authorized; }
	boolean waiting() { return pending != 0; }

	Request beginRequest(boolean commit) {
		lateRead = 0;
		pending = ++sequence;
		saving = commit;
		deadline = System.nanoTime() + 10_000_000_000L;
		return new Request(pending, model.revision(), commit ? model.edits() : List.of());
	}

	private void request(boolean commit) {
		if (!ClientPlatformServices.sendToServer(beginRequest(commit))) {
			pending = 0;
			saving = false;
			ready = false;
			toast(tr("unavailable"));
		}
	}

	void submit(boolean leaving) {
		if (!editable() || waiting() || model.changes().isEmpty()) return;
		leaveAfterSave = leaving;
		request(true);
	}

	public static void receive(Reply reply) {
		Minecraft client = Minecraft.getInstance();
		if (client.player == null) return;
		if (client.getSingleplayerServer() == null) TunerConfig.receiveRemote(reply.revision(), reply.values());
		if (client.gui.screen() instanceof EchoTunerScreen screen) screen.accept(reply);
	}

	void accept(Reply reply) {
		if (reply.request() != 0 && reply.request() != pending
				&& !(reply.request() == lateRead && reply.result() == Result.SYNC)) return;
		if (reply.request() == 0 && waiting()) return; // Our own reply follows in server order.
		if (lateRead != 0) clearHint();
		lateRead = 0;
		boolean changed = ready && reply.revision() != model.revision();
		boolean reviewing = changed && (!model.changes().isEmpty() || editing != null || drag != null);
		boolean saved = saving && reply.result() == Result.SAVED;
		ready = true;
		boolean permissionsChanged = authorized != reply.editable();
		authorized = reply.editable();
		saving = false;
		pending = 0;
		if (changed || permissionsChanged && dialog.fuelEditor() != null) {
			if (drag != null) endDrag(false);
			dialog.revisionChanged();
			clearHint();
		}
		if (changed || saved || model.revision() != reply.revision()) model.accept(reply.revision(), reply.values(), saved);
		if (saved) {
			if (leaveAfterSave) leave();
			else { audio.play(Tuner.SAVE); toast(tr("saved")); }
			return;
		}
		if (reply.result() == Result.SYNC) {
			if (reviewing && !dialog.open() && !dialog.busy()) toast(tr("stale"));
			return;
		}
		audio.play(Tuner.DENY);
		toast(tr(switch (reply.result()) {
			case DENIED -> "denied";
			case STALE -> "stale";
			case FILE_CHANGED -> "fileChanged";
			case FILE_INVALID -> "fileInvalid";
			case IO_ERROR -> "writeError";
			default -> "invalidSettings";
		}));
	}

	TunerModel model() { return model; }
	static String heroName(int i) { return Component.translatable(HERO[i].nameTranslationKey()).getString(); }
	static String name(Field f) { return tr("field." + f.id()); }
	static String option(Field f, int index) { return tr("option." + f.id() + "." + index); }
	static String optionDescription(Field f, int index) {
		return switch (f.id()) {
			case "weaponAreaEffectMode" -> tr("aoe." + index);
			case "pvpStyle" -> tr("pvp." + index);
			default -> "";
		};
	}
	static String description(Field f) { return tr("hint." + f.id()); }
	static String format(Field f, double n) {
		return switch (f.kind()) {
			case LIST -> name(f);
			case SWITCH -> tr(n == 1 ? "on" : "off");
			case CHOICE -> option(f, (int)n);
			case NUMBER -> (n == 0 && f.unit().equals("count")) ? tr("unlimited")
					: f.digits(n) + (f.multiplier() || f.unit().equals("%") ? f.unit() : tr("unit." + f.unit()));
		};
	}

	@Override protected void init() {
		fit();
		if (search == null) {
			search = new EditBox(font, SEARCH_TEXT, 22, 91, 10, Component.literal(tr("search")));
			styleEditor(search, 48);
			search.setResponder(value -> refreshRows(0));
			input = new NumberInput();
			refreshRows(0);
		}
	}

	private static void styleEditor(EditBox box, int length) {
		box.setBordered(false);
		box.setTextShadow(false);
		box.setTextColor(GREEN);
		box.setMaxLength(length);
	}

	EditBox fuelInput(String label, int length, boolean number) {
		EditBox editor = number ? new NumberInput() : new EditBox(font, 0, 0, 171, 10, Component.literal(tr(label)));
		styleEditor(editor, length);
		return editor;
	}

	void selectFuelText(EditBox editor) {
		editor.moveCursorToEnd(false);
		editor.setHighlightPos(0);
		setFocused(editor);
	}

	void drawFuelNumber(TunerCanvas c, EditBox editor) {
		((NumberInput)editor).draw(c,0);
	}

	private final class NumberInput extends EditBox {
		private int anchor;

		NumberInput() {
			super(EchoTunerScreen.this.font, 317, 0, 66, 10, Component.literal(tr("input")));
			styleEditor(this, 16);
			setCentered(true);
		}

		@Override public void setHighlightPos(int pos) {
			super.setHighlightPos(pos);
			anchor = Math.clamp(pos, 0, getValue().length());
		}

		void draw(TunerCanvas c, float partialTick) {
			// Native selection inverts the framebuffer, turning green digits magenta.
			String value = getValue();
			int cursor = getCursorPosition(), width = c.font().width(value);
			if (cursor == anchor || width > getWidth() + 4) {
				extractRenderState(c.g(), c.mouseX(), c.mouseY(), partialTick);
				return;
			}
			int x = getX() + (getWidth() - width) / 2;
			String before = value.substring(0, Math.min(cursor,anchor));
			String after = value.substring(Math.max(cursor,anchor));
			int start = x + c.font().width(before), end = start + c.font().width(getHighlighted());
			c.rect(start, getY() - 1, end - start, 10, GREEN);
			c.g().text(c.font(), before, x, getY(), GREEN, false);
			c.g().text(c.font(), getHighlighted(), start, getY(), BLACK, false);
			c.g().text(c.font(), after, end, getY(), GREEN, false);
		}
	}

	private void fit() {
		int gui = minecraft.getWindow().getGuiScale();
		double available = Math.min((width - 4.0) * gui / W, (height - 4.0) * gui / H);
		maxZoom = Math.max(1, (int)available);
		int zoom = Math.min(userZoom == 0 ? gui : userZoom, maxZoom);
		scale = (float)Math.min(zoom, available) / gui;
		left = Math.round((width - W * scale) * gui / 2) / (float)gui;
		top = Math.round((height - H * scale) * gui / 2) / (float)gui;
	}
	private double x(double screen) { return (screen - left) / scale; }
	private double y(double screen) { return (screen - top) / scale; }
	double screenX(int pixel) { return left + pixel * scale; }
	double screenY(int pixel) { return top + pixel * scale; }
	private MouseButtonEvent local(MouseButtonEvent e) { return new MouseButtonEvent(x(e.x()), y(e.y()), e.buttonInfo()); }

	private String query() { return search.getValue().strip().toLowerCase(Locale.ROOT); }
	private boolean searching() { return !query().isEmpty(); }
	private boolean party() { return rows.stream().anyMatch(f -> f.page() == 0); }
	private int maxFirst() { return Math.max(0, rows.size() - VISIBLE); }
	private int railHeight() { return maxFirst() == 0 ? 157 : Math.max(12, Math.round(157f * VISIBLE / rows.size())); }
	private int railY() { return 41 + (maxFirst() == 0 ? 0 : Math.round(first * (157f - railHeight()) / maxFirst())); }
	private int rowY(int i) { return 65 + (i - first) * 25 + (rows.get(i).section() == rows.get(first).section() ? 0 : 4); }
	private int end() { return Math.min(rows.size(), first + VISIBLE); }
	private boolean matches(Field f, String q) {
		if (q.isEmpty()) return f.page() == page;
		String modes = f.kind() == Kind.CHOICE ? option(f, 0) + option(f, 1) + option(f, 2) : "";
		return (tr("page." + f.page()) + name(f) + description(f) + f.id() + modes).toLowerCase(Locale.ROOT).contains(q);
	}
	private void refreshRows(int offset) {
		String q = query();
		String pinyin = TunerPinyin.query(minecraft.getLanguageManager().getSelected(), q);
		rows = FIELDS.stream().filter(f -> matches(f, q) || TunerPinyin.matches(f, pinyin)).toList();
		first = Math.clamp(offset, 0, maxFirst());
		hover = "";
	}
	private void selectPage(int i) {
		if (i != page || searching()) {
			audio.play(Tuner.TAB);
			effects.tap(60, .72f);
		}
		if (!searching()) offsets[page] = first;
		page = i;
		if (i != 0) hero = ALL;
		search.setValue("");
		refreshRows(offsets[page]);
	}
	List<Key> currentKeys() {
		return rows.stream().map(f -> new Key(f, hero)).toList();
	}

	@Override public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
		// Releasing the game cursor places it over the middle row. Leave the page clear until it moves.
		if (firstFrame) {
			initialMouseX = mouseX; initialMouseY = mouseY; firstFrame = false;
		}
		if (mouseX != initialMouseX || mouseY != initialMouseY) pointerActive = true;
		Bounds banner = noticeBounds();
		boolean trackPointer = pointerActive && !dialog.open() && !dialog.busy() && drag == null && noticeButtons == 0;
		int mx = trackPointer ? (int)Math.floor(x(mouseX)) : -100;
		int my = trackPointer ? (int)Math.floor(y(mouseY)) : -100;
		if (banner != null && banner.contains(mx, my)) mx = my = -100;
		TunerCanvas c = new TunerCanvas(g, font, mx, my);
		long frameTime = TunerEffects.now();
		float strength = minecraft.options.screenEffectScale().get().floatValue();
		g.pose().pushMatrix();
		g.pose().translate(left, top);
		effects.move(g, frameTime, minecraft.getWindow().getGuiScale(), scale, strength);
		g.pose().scale(scale, scale);
		c.art("plate", 0, 0, W, H);
		g.nextStratum();
		String tip = header(c, partialTick);
		drawTabs(c);
		String headingTip = drawHeading(c);
		if (!headingTip.isEmpty()) tip = headingTip;
		Field hovered = null;
		for (int i = first; i < end(); i++) {
			Field f = rows.get(i);
			int y = rowY(i);
			if (i > first && f.section() != rows.get(i - 1).section()) c.art("divider", 116, y - 2, 286, 1);
			boolean hot = c.over(116, y, 286, 22);
			Key key = new Key(f, hero);
			boolean onLabel = drawRow(c, key, y, hot, partialTick);
			if (onLabel || hot && showReset(key) && resetAt(key,mx)) hovered = f;
		}
		if (rows.isEmpty()) c.center(tr("empty"), 116, 121, 286, GREEN);
		c.rect(405, 41, 2, 157, 0xff082110);
		c.rail(railY(), railHeight());
		if (c.over(402, 41, 7, 157) && maxFirst() != 0) c.rect(405, railY(), 2, railHeight(), LIGHT);
		String footer = drawFooter(c);
		if (!footer.isEmpty()) tip = footer;
		effects.glass(g, strength);
		if (dialog.busy()) {
			g.nextStratum();
			c.rect(0, 0, W, H, 0x88010403);
			c.window(72, 98, 272, 32);
			c.center(tr("fileWaiting"), 80, 114, 256, GREEN);
		} else if (dialog.open()) {
			g.nextStratum();
			dialog.draw(new TunerCanvas(g, font, (int)x(mouseX), (int)y(mouseY)));
		} else if (editing == null && drag == null) {
			drawTip(c, hovered, tip);
		}
		if (banner != null) {
			g.nextStratum();
			c.window(banner.x(), banner.y(), banner.width(), banner.height());
			c.center(notice, banner.x() + 8, banner.y() + 13, banner.width() - 16, GREEN);
		}
		g.pose().popMatrix();
	}

	static String titleArt(String language) {
		if (language.startsWith("es_")) return "title_es";
		return switch (language) {
			case "zh_cn", "zh_sg" -> "title_zh_cn";
			case "zh_tw", "zh_hk", "zh_mo" -> "title_zh_tw";
			case "ja_jp" -> "title_ja";
			case "ru_ru" -> "title_ru";
			default -> "title_en";
		};
	}

	private String header(TunerCanvas c, float partialTick) {
		String language = minecraft.getLanguageManager().getSelected();
		// The six hand-lettered headers have no Brazilian Portuguese counterpart yet.
		if (language.equals("pt_br")) c.text(getTitle().getString().toUpperCase(Locale.ROOT), 11, 26, 240, GREEN, 2, false);
		else c.art(titleArt(language), 11, 13, 193, 25, GREEN);
		boolean allowed = editable();
		boolean overRole = PERMISSION.contains(c.mouseX(), c.mouseY());
		String role = allowed ? (overRole ? "role_admin" : "role_admin_dim")
				: (overRole ? "role_denied" : "role_denied_dim");
		c.art(role, PERMISSION.x(), PERMISSION.y(), PERMISSION.width(), PERMISSION.height());
		c.art("search_frame", SEARCH_X, SEARCH_Y, SEARCH_W, SEARCH_H);
		if (search.isFocused() || c.over(SEARCH_X, SEARCH_Y, SEARCH_W, SEARCH_H))
			c.g().outline(SEARCH_X, SEARCH_Y, SEARCH_W, SEARCH_H, GREEN);
		c.art("icon_search", SEARCH_X + 4, 21, 9, 9, GREEN);
		if (search.getValue().isEmpty() && !search.isFocused()) c.label(tr("search"), SEARCH_TEXT + 2, 26, 87, GREEN);
		else search.extractRenderState(c.g(), c.mouseX(), c.mouseY(), partialTick);
		if (!search.getValue().isEmpty()) c.art("icon_x", SEARCH_CLEAR + 3, 22, 7, 7, GREEN);
		else c.center("/", SEARCH_CLEAR, 26, 12, GREEN);
		if (!overRole) return "";
		return allowed ? "roleAdmin" : "roleDenied";
	}

	static boolean tabMarkerVisible(long elapsedMillis) {
		return elapsedMillis % 1600 < 800;
	}

	private void drawTabs(TunerCanvas c) {
		c.art("stripe", 11, 41, 97, 12);
		boolean filtering = searching();
		int nextPulse = -1;
		for (int i = 0; i < PAGES; i++) {
			int y = TAB_Y + i * TAB_PITCH, index = i;
			boolean current = page == i && !filtering;
			boolean hot = c.over(11, y, 97, TAB_HEIGHT);
			c.art(current ? "selected" : "tab", 11, y, 97, TAB_HEIGHT);
			if (hot && !current) {
				nextPulse = i;
				long now = System.nanoTime() / 1_000_000L;
				if (pulsingTab != i) tabEntered = now;
				if (tabMarkerVisible(now - tabEntered)) c.art("tab_marker", 101, y + 3, 5, 17);
			}
			c.art(PAGE_ICONS[i], 14, y + 3, 17, 16);
			boolean changed = model.changes().stream().anyMatch(k -> k.field().page() == index)
					|| draggingChange() && dragged.field().page() == index;
			c.caption(tr("page." + i), 38, y + 11, filtering ? 52 : 59, false, changed, Highlight.TAB, hot);
			if (filtering) c.center(String.valueOf(rows.stream().filter(f -> f.page() == index).count()), 92, y + 11, 6, hot ? BLACK : GREEN);
		}
		pulsingTab = nextPulse;
	}

	private String drawHeading(TunerCanvas c) {
		c.art("line", 116, 61, 286, 2);
		String heading = searching() ? tr("results") : hero >= 0 && page == 0 ? heroName(hero) : tr("page." + page);
		c.caption(heading, 117, 51, party() ? 153 : 184, false);
		if (party()) {
			if (hero >= 0) {
				for (int i = 0; i < HEROES; i++) {
					int px = 275 + i * 18, id = i;
					if (i == hero) c.rect(px + 1, 42, 16, 16, 0xff0b2b13);
					c.relic(HERO[i].id(), px + 1, 42);
					if (i == hero || c.over(px, 41, 18, 18)) c.art("hover", px, 41, 18, 18);
					if (model.draft().keySet().stream().anyMatch(k -> k.hero() == id)) c.rect(px + 15, 42, 2, 2, LIGHT);
				}
			}
			if (hero < 0) c.art("everyone", 385, 44, 16, 13);
			else c.art("one", 390, 44, 6, 13);
			if (c.over(384, 41, 18, 18)) {
				c.art("hover", 384, 41, 18, 18);
				return hero < 0 ? "toIndividual" : "toShared";
			}
			if (hero >= 0 && c.over(275, 41, 108, 18)) return HERO[(c.mouseX() - 275) / 18].id();
		} else if (page == 2 && !searching()) {
			boolean hot = c.over(307, 41, 95, 18);
			if (hot) c.g().outline(307, 41, 95, 18, DARK);
			c.caption(tr("bonuses"), 307, 50, 95, true);
			if (hot) return "bonusHint";
		}
		return "";
	}

	private static int resetX(Field f) { return f.kind() == Kind.SWITCH ? 338 : 233; }
	private static int nameWidth(Key k) {
		return k.hero() >= 0 ? 55 : k.field().kind() == Kind.SWITCH ? 161 : 83;
	}
	private boolean resetAt(Key key, double x) {
		int left = resetX(key.field()) - 1;
		return (key.field().kind() == Kind.LIST ? !model.fuelsDefault() : model.draft().containsKey(key))
				&& x >= left && x < left + 11;
	}

	// Crossing the default while holding a drag must not blink the label or the reset arrow.
	private boolean draggingChange() {
		return altered && (drag == Drag.SLIDER || drag == Drag.NUMBER);
	}
	boolean showReset(Key k) {
		if (k.field().kind() == Kind.LIST) return editable() && !model.fuelsDefault();
		return editable() && (model.draft().containsKey(k) || k.equals(dragged) && draggingChange());
	}
	boolean showChange(Key k) {
		if (k.field().kind() == Kind.LIST) return model.fuelsChanged();
		return model.changes().contains(k) || k.equals(dragged) && draggingChange();
	}

	// Hit testing uses the same shortened, scaled and centered string as the display.
	record ValueBox(int left, String value, int textLeft, int textRight, int top, int bottom) {
		boolean onText(double x, double y) {
			return x >= textLeft && x < textRight && y >= top && y < bottom;
		}
		int direction(double x) {
			if (x >= textRight && x < 402) return 1;
			return x >= left - 18 && x < textLeft ? -1 : 0;
		}
	}

	ValueBox valueBox(Field f, double n, int y) {
		return valueBox(f,n,y,350);
	}

	private ValueBox valueBox(Field f, double n, int y, int left) {
		boolean choice = f.kind() == Kind.CHOICE;
		int width = !choice && n > f.trackMax() ? 72 : 386 - left;
		String value = choice ? (f.page() == 2 ? String.valueOf("ABC".charAt((int)n)) : String.valueOf((int)n + 1)) : format(f,n);
		if (!choice && font.width(value) > (n > f.trackMax() ? 69 : 33)) value = f.digits(n);
		int natural = font.width(value), drawn = Math.min(natural, width - 2);
		float shrink = (float)drawn / Math.max(1,natural);
		int x = 386 - width + Math.round((width - drawn) * .5f);
		int top = y + 11 - Math.round(4 * shrink);
		return new ValueBox(386 - width, value, x, x + drawn, top, top + Math.round(font.lineHeight * shrink));
	}

	static int editorLeft(long elapsedMillis) {
		double remaining = 1 - Math.clamp(elapsedMillis / 120.0, 0, 1);
		return 314 + (int)Math.round(36 * remaining * remaining);
	}

	static int closingLeft(int from, long elapsedMillis) {
		double remaining = 1 - Math.clamp(elapsedMillis / 120.0, 0, 1);
		return 350 - (int)Math.round((350 - from) * remaining * remaining);
	}

	private ValueBox displayedBox(Key k, double n, int y) {
		if (!k.equals(closing)) return valueBox(k.field(), n, y);
		int left = closingLeft(closeFrom, System.currentTimeMillis() - closeStarted);
		if (left == 350) closing = null;
		return valueBox(k.field(), n, y, left);
	}

	private boolean drawRow(TunerCanvas c, Key k, int y, boolean hot, float partialTick) {
		Field f = k.field();
		double n = k.read(model.draft());
		boolean pinned = model.draft().containsKey(k);
		boolean toggle = f.kind() == Kind.SWITCH;
		c.art("slot", 116, y, 24, 22);
		c.fieldIcon(f, 119, y + 3);
		boolean scoped = k.hero() >= 0;
		boolean overName = c.caption(name(f), 145, y + 11, nameWidth(k), false, showChange(k), Highlight.FIELD, hot);
		if (scoped) c.caption(tr(pinned ? "own" : "follow"), 202, y + 11, 28, true);
		int py = y + 2;
		if (showReset(k)) {
			c.art("resetone", resetX(f), py, 9, 18, hot && resetAt(k,c.mouseX()) ? -1 : 0x80ffffff);
		}
		if (f.kind() == Kind.LIST) {
			var values = editable() ? model.draft() : model.baseline();
			if (fuelCountSource != values) {
				fuelCountSource = values;
				fuelCount = TunerModel.fuels(values).size();
			}
			int size = fuelCount;
			c.center(size == 0 ? tr("fuel.none") : tr("fuel.count", size), 246, y+11, 84, size == 0 ? 0xffffbe56 : GREEN);
			c.g().outline(334, py, 68, 18, hot ? GREEN : DARK);
			c.center(tr(editable() ? "fuel.manage" : "fuel.view"), 336, y+11, 53, hot ? LIGHT : GREEN);
			c.center(">", 389, y+11, 11, hot ? LIGHT : GREEN);
			return overName;
		}
		if (toggle) {
			c.caption(format(f, n), 349, y + 11, 30, true);
			c.art("box", 383, py, 19, 18);
			if (n == 1) c.art("check", 386, y + 7, 13, 10);
			return overName;
		}
		boolean choice = f.kind() == Kind.CHOICE;
		boolean edit = k.equals(editing);
		ValueBox box = displayedBox(k,n,y);
		if (edit) editLeft = Math.min(editLeft, editorLeft(System.currentTimeMillis() - editStarted));
		int nx = edit ? editLeft : box.left;
		int width = 386 - nx;
		if (choice) {
			c.caption(format(f, n), 244, y + 11, 88, true);
		} else if (!edit && !k.equals(closing)) {
			if (n > f.trackMax()) c.caption(tr("custom"), 244, y + 11, 52, true);
			else c.slider(py, (int)Math.round(f.position(n) * TRAVEL), c.over(244, py, 88, 18) || k.equals(dragged) && drag == Drag.SLIDER);
		} else if (nx > 314) {
			// Reveal the same rail in whole pixels in either direction.
			c.g().enableScissor(244, py, 244 + (nx - 314) * 88 / 36, py + 18);
			c.slider(py, (int)Math.round(f.position(n) * TRAVEL), false);
			c.g().disableScissor();
		}
		int dir = hot && editing == null ? box.direction(c.mouseX()) : 0;
		c.stepButton(choice ? "prev" : "minus", nx - 16, py, editable() && (choice || edit || n > f.min()),
				dir < 0, k.equals(dragged) && drag == Drag.MINUS);
		c.stepButton(choice ? "next" : "plus", 387, py, editable() && (choice || edit || n < f.max()),
				dir > 0, k.equals(dragged) && drag == Drag.PLUS);
		if (width == 36 && !edit) c.art("number", nx, py, 36, 18);
		else c.g().outline(nx, py, width, 18, GREEN);
		if (edit) {
			input.setX(nx + 3);
			input.setWidth(width - 6);
			input.setY(y + 7);
			input.draw(c, partialTick);
		} else {
			boolean overValue = editing == null && editable() && box.onText(c.mouseX(),c.mouseY());
			c.center(box.value, nx + 1, y + 11, width - 2, controlColor(overValue,k.equals(dragged) && drag == Drag.NUMBER));
		}
		return overName;
	}

	private enum Action {
		CLOSE(7,21,"close","x"), IMPORT(31,22,"import","import"), EXPORT(56,22,"export","export"),
		STATUS(85,124,"status",""), UNDO(217,22,"undo","undo"), RESET(243,82,"reset",""), SAVE(328,82,"save","save");
		final int x, width;
		final String key, glyph;
		Action(int x, int width, String key, String glyph) {
			this.x=x; this.width=width; this.key=key; this.glyph=glyph;
		}
	}

	private boolean enabled(Action a) {
		if (a == Action.CLOSE) return true;
		if (!editable()) return false;
		return a == Action.UNDO ? model.canUndo() : a != Action.STATUS || !model.changes().isEmpty();
	}

	private String drawFooter(TunerCanvas c) {
		String hint = "";
		for (Action a : Action.values()) {
			boolean hot = c.over(a.x,203,a.width,21) && enabled(a);
			if (hot) hint = a.key;
			if (a == Action.STATUS) {
				String status = saving ? tr("saving") : !ready ? tr(waiting() ? "loading" : "unavailable")
						: !editable() ? tr("readonly") : model.changes().isEmpty() ? tr("clean") : tr("pending", model.changes().size());
				c.label(status, 89, 214, 118, 0xff182049);
				if (hot) c.g().outline(a.x, 205, a.width, 17, 0xff3b54bb);
				continue;
			}
			c.art(a.key, a.x, 203, a.width, 21);
			if (hot) c.rect(a.x + 1, 204, a.width - 2, 18, 0x33ffffff);
			int color = enabled(a) ? 0xffffffff : 0xffb5bad0;
			if (a.width > 30) {
				int labelX = a.x + (a == Action.SAVE ? 17 : 3);
				c.center(tr(a.key), labelX, 213, a.x + a.width - 3 - labelX, color);
			}
			if (!a.glyph.isEmpty()) {
				int size = a == Action.CLOSE ? 7 : 9;
				c.art("icon_" + a.glyph, a.x + (a == Action.SAVE ? 6 : (a.width - size) / 2), 213 - size / 2, size, size, color);
			}
		}
		return hint;
	}

	private void drawTip(TunerCanvas c, Field f, String hint) {
		Key k = f == null ? null : new Key(f, hero);
		boolean reset = k != null && editable() && resetAt(k, c.mouseX());
		String id = f == null ? hint : f.id() + reset;
		long now = System.currentTimeMillis();
		if (!hover.equals(id)) { hover = id; hoverTime = now; }
		if (id.isEmpty() || now - hoverTime < 320 || drag != null) return;
		if (f == null) {
			for (int i = 0; i < HEROES; i++) if (HERO[i].id().equals(hint)) {
				c.tip(heroName(i) + "\n" + tr("heroHint")); return;
			}
			c.tip(tr(hint));
			return;
		}
		if (reset) {
			c.tip(tr(k.hero() < 0 ? "resetOne" : "inherit"));
			return;
		}
		double n = k.read(model.draft());
		String body = description(f);
		if (f.kind() == Kind.CHOICE) {
			String detail = optionDescription(f, (int)n);
			if (!detail.isEmpty()) body = body.stripTrailing() + "\n" + detail;
			if (f.id().equals("weaponAreaEffectMode") && n == 1) body += "\n" + tr("risk");
		}
		if (f.id().equals("weaponSpeedInheritance")) body += "\n" + tr("speedExample", f.digits(n / 2));
		c.tip(body, rowY(rows.indexOf(f)));
	}

	void toast(String message) { notice = message; noticeUntil = System.currentTimeMillis() + 1650; }
	private Bounds noticeBounds() {
		if (dialog.open() || dialog.busy() || System.currentTimeMillis() >= noticeUntil) return null;
		int width = Math.min(376, font.width(notice) + 20);
		return new Bounds((W - width) / 2, 171, width, 25);
	}
	private boolean overNotice(int mx, int my) {
		Bounds banner = noticeBounds();
		return banner != null && banner.contains(mx, my);
	}
	void clearHint() {
		hover = ""; noticeUntil = 0;
	}
	void leave() {
		audio.play(Tuner.HALT);
		super.onClose();
	}
	@Override public void onClose() {
		if (saving || dialog.busy()) return;
		if (dialog.fuelEditor() != null) { dialog.close(); return; }
		if (!model.changes().isEmpty() && editable()) {
			audio.footer();
			dialog.review(true);
		} else leave();
	}
	@Override public void removed() {
		pending = lateRead = 0;
		ready = saving = false;
		dialog.close();
		setFocused(null);
		model.discard();
		super.removed();
	}

	private void action(Action a) {
		if (!enabled(a)) return;
		clearHint();
		effects.tap(a.x + a.width / 2, 1);
		if (a != Action.CLOSE && a != Action.UNDO) audio.footer();
		switch (a) {
			case CLOSE -> onClose();
			case STATUS, SAVE -> {
				if (model.changes().isEmpty()) toast(tr("clean")); else dialog.review(false);
			}
			case EXPORT -> dialog.exportSettings();
			case IMPORT -> dialog.importSettings();
			case RESET -> dialog.reset();
			case UNDO -> { model.undo(); audio.play(Tuner.UNDO); toast(tr("undone")); }
		}
	}

	private record RowContact(Field field, String part) {}

	private Object contactAt(int mx, int my) {
		if (dialog.open()) return dialog.contactAt(mx, my);
		if (noticeButtons != 0 || overNotice(mx, my)) return null;
		// The physical buttons have visual hints but no touch tone.
		if (my >= 198 || my < 0) return null;
		if (PERMISSION.contains(mx, my)) return PERMISSION;
		if (mx >= SEARCH_X && mx < SEARCH_X + SEARCH_W && my >= SEARCH_Y && my < SEARCH_Y + SEARCH_H)
			return mx >= SEARCH_CLEAR && !search.getValue().isEmpty() ? "clear" : "search";
		int tabY = my - TAB_Y;
		if (mx >= 11 && mx < 108 && tabY >= 0 && tabY < PAGES * TAB_PITCH && tabY % TAB_PITCH < TAB_HEIGHT)
			return PAGE_ICONS[tabY / TAB_PITCH];
		if (mx >= 402 && mx < 409 && my >= 41 && maxFirst() > 0) return "rail";
		if (mx < 116 || mx >= 402) return null;
		if (my >= 41 && my < 59) {
			if (party()) {
				if (mx >= 384) return "scope";
				if (hero >= 0 && mx >= 275 && mx < 383) return HERO[(mx - 275) / 18];
			} else if (page == 2 && !searching() && mx >= 307) return "bonuses";
		}
		for (int i = first; i < end(); i++) {
			int y = rowY(i);
			if (my < y || my >= y + 22) continue;
			Field f = rows.get(i);
			Key k = new Key(f, hero);
			if (mx < resetX(f) && labelBounds(Highlight.FIELD, 145, y + 11,
					captionWidth(font, name(f), nameWidth(k), showChange(k))).contains(mx, my)) return f;
			if (showReset(k) && resetAt(k, mx)) return new RowContact(f, "reset");
			if (f.kind() == Kind.LIST) return new RowContact(f, "manage");
			if (!editable() && f.kind() != Kind.CHOICE) return null;
			if (f.kind() == Kind.SWITCH) return mx >= 349 ? new RowContact(f, "toggle") : null;
			if (mx < 244) return null;
			if (k.equals(editing)) return mx >= editLeft && mx < 386 ? new RowContact(f, "value") : null;
			double n = k.read(model.draft());
			ValueBox box = displayedBox(k, n, y);
			int dir = box.direction(mx);
			if (dir != 0) {
				if (!editable() || f.kind() != Kind.CHOICE && (dir < 0 ? n <= f.min() : n >= f.max())) return null;
				return new RowContact(f, dir < 0 ? "less" : "more");
			}
			if (box.onText(mx, my)) return new RowContact(f, "value");
			if (mx < box.left - 18 && my >= y + 2 && my < y + 20) return new RowContact(f, "track");
		}
		return null;
	}

	@Override public void mouseMoved(double sx, double sy) {
		super.mouseMoved(sx, sy);
		// Never trigger from a redraw, tooltip, automatic cursor centering, or drag.
		if (firstFrame || drag != null || dialog.busy()) return;
		audio.hover(contactAt((int)Math.floor(x(sx)), (int)Math.floor(y(sy))));
	}

	@Override public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		noticeButtons &= ~(1 << event.button());
		if (saving || dialog.busy()) return true;
		pointerActive = true;
		MouseButtonEvent e = local(event);
		int mx = (int)Math.floor(e.x()), my = (int)Math.floor(e.y());
		if (dialog.open()) {
			if (e.button() == InputConstants.MOUSE_BUTTON_LEFT) {
				dialog.press(mx,my);
				var fuel = dialog.fuelEditor();
				if (fuel != null && fuel.searchHit(mx,my) && getFocused() instanceof EditBox editor)
					editor.onClick(e,doubleClick);
			}
			return true;
		}
		if (drag != null) return true;
		// Capture the entire gesture, even if the notice expires before the button is released.
		if (overNotice(mx, my)) {
			noticeButtons |= 1 << event.button();
			return true;
		}
		if (editing != null) {
			// An outside click belongs exclusively to the editor, even above a stepper or reset.
			if (mx >= editLeft && mx < 386 && my >= input.getY()-5 && my < input.getY()+13) {
				if (e.button() == InputConstants.MOUSE_BUTTON_LEFT) input.onClick(e, doubleClick);
			} else finishEdit(true);
			return true;
		}
		if (mx >= SEARCH_X && mx < SEARCH_X + SEARCH_W && my >= SEARCH_Y && my < SEARCH_Y + SEARCH_H) {
			effects.steady();
			if (!search.isFocused() || !search.getValue().isEmpty() && (mx >= SEARCH_CLEAR || e.button() == InputConstants.MOUSE_BUTTON_RIGHT))
				audio.play(Tuner.PUSH);
			if (mx >= SEARCH_CLEAR || e.button() == InputConstants.MOUSE_BUTTON_RIGHT) { search.setValue(""); refreshRows(offsets[page]); }
			if (!search.isFocused()) { if (!searching()) offsets[page] = first; setFocused(search); }
			if (mx >= SEARCH_TEXT && mx < SEARCH_CLEAR) search.onClick(e, doubleClick);
			return true;
		}
		setFocused(null);
		if (e.button() == InputConstants.MOUSE_BUTTON_LEFT) {
			if (my >= 203 && my < 224) {
				for (Action a : Action.values()) if (mx >= a.x && mx < a.x + a.width) action(a);
				return true;
			}
			int tabY = my - TAB_Y;
			if (mx >= 11 && mx < 108 && tabY >= 0 && tabY < PAGES * TAB_PITCH && tabY % TAB_PITCH < TAB_HEIGHT) {
				clearHint(); selectPage(tabY / TAB_PITCH); return true;
			}
			if (my >= 41 && my < 59) {
				if (party() && mx >= 384 && mx < 402) {
					clearHint(); audio.play(Tuner.TAB); effects.tap(mx, .6f);
					hero = hero == ALL ? lastHero : ALL; return true;
				}
				if (party() && hero != ALL && mx >= 275 && mx < 383) {
					clearHint();
					int selected = (mx - 275) / 18;
					if (hero != selected) { audio.play(Tuner.TAB); effects.tap(mx, .5f); }
					lastHero = hero = selected; return true;
				}
				if (page == 2 && !searching() && mx >= 307 && mx < 402) {
					clearHint(); audio.play(Tuner.PUSH); effects.tap(mx, .6f); dialog.bonuses(); return true;
				}
			}
			if (mx >= 402 && mx < 409 && my >= 41 && my < 198 && maxFirst() > 0) {
				effects.steady();
				drag = Drag.SCROLL;
				grab = my >= railY() && my < railY() + railHeight() ? e.y() - railY() : railHeight() / 2.0;
				scrollBar(e.y()); return true;
			}
		}
		if (mx < 116 || mx >= 402 || (e.button() != InputConstants.MOUSE_BUTTON_LEFT && e.button() != InputConstants.MOUSE_BUTTON_RIGHT)) return false;
		for (int i = first; i < end(); i++) {
			int y = rowY(i);
			if (my >= y && my < y + 22) {
				pressRow(new Key(rows.get(i), hero), e, y);
				return true;
			}
		}
		return false;
	}

	private void pressRow(Key k, MouseButtonEvent e, int y) {
		Field f = k.field();
		double mx = e.x(), n = k.read(model.draft());
		if (f.kind() == Kind.LIST) {
			if (!ready || waiting()) { audio.play(Tuner.DENY); return; }
			clearHint();
			if (editable() && (e.button() == InputConstants.MOUSE_BUTTON_RIGHT || resetAt(k,mx))) {
				if (!model.fuelsDefault()) { model.reset(List.of(k)); audio.resetOne(); }
				return;
			}
			audio.play(Tuner.PUSH); effects.tap((int)mx,.6f);
			dialog.fuels();
			return;
		}
		if (!editable()) {
			audio.play(f.kind() == Kind.CHOICE ? Tuner.PUSH : Tuner.DENY);
			if (f.kind() == Kind.CHOICE) dialog.choices(k); else toast(tr("readonly"));
			return;
		}
		boolean flag = f.kind() == Kind.SWITCH;
		if (e.button() == InputConstants.MOUSE_BUTTON_RIGHT || resetAt(k, mx)) {
			if (model.draft().containsKey(k)) {
				clearHint(); model.reset(List.of(k)); audio.resetOne(); effects.tap((int)mx, .5f);
			}
			return;
		}
		if (flag) {
			clearHint(); model.set(k, 1 - n, true); audio.play(n == 0 ? Tuner.ON : Tuner.OFF);
			effects.tap((int)mx, .6f);
			return;
		}
		ValueBox box = displayedBox(k,n,y);
		int dir = box.direction(mx);
		if (f.kind() == Kind.CHOICE) {
			if (dir == 0 && mx >= box.left - 18 && !box.onText(mx,e.y())) return;
			clearHint();
			audio.play(dir == 0 ? Tuner.PUSH : Tuner.TAB);
			effects.tap((int)mx, .5f);
			if (dir == 0) dialog.choices(k);
			else model.set(k, ((int)n + dir + 3) % 3, true);
			return;
		}
		if (mx < 244) return;
		if (dir == 0 && mx >= box.left - 18 && !box.onText(mx,e.y())) return;
		clearHint();
		if (n > f.trackMax() && mx < box.left - 18) { model.set(k, f.trackMax(), true); audio.play(Tuner.DOWN); return; }
		audio.beginDrag();
		dragged = k; originX = lastX = mx; altered = moved = false; remainder = 0;
		if (dir != 0) {
			beginStep(k,dir,e);
			if (altered) effects.tap((int)mx, .4f);
		} else if (box.onText(mx,e.y())) {
			effects.steady();
			drag = Drag.NUMBER;
		} else {
			effects.steady();
			drag = Drag.SLIDER;
			double delta = mx - 251.5 - f.position(n) * TRAVEL;
			wasFine = e.hasShiftDown();
			grab = Math.abs(delta) < 4.5 ? delta : 0;
			if (grab == 0 && !wasFine) slide(mx);
		}
	}

	private void beginStep(Key key, int dir, MouseButtonEvent e) {
		dragged = key;
		altered = false;
		drag = dir > 0 ? Drag.PLUS : Drag.MINUS;
		bump(e.hasShiftDown(), e.hasControlDown());
		repeatAt = System.currentTimeMillis() + 355;
	}

	private void startEdit(Key key, int y) {
		audio.play(Tuner.PUSH);
		editLeft = displayedBox(key,key.read(model.draft()),y).left;
		closing = null;
		editing = key;
		editStarted = System.currentTimeMillis();
		input.setX(editLeft + 3);
		input.setWidth(386 - editLeft - 6);
		input.setY(y + 7);
		editOriginal = key.field().digits(key.read(model.draft()));
		input.setMaxLength(Math.max(16, editOriginal.length()));
		input.setValue(editOriginal);
		input.moveCursorToEnd(false);
		input.setHighlightPos(0);
		setFocused(input);
	}

	private boolean finishEdit(boolean commit) {
		if (editing == null) return true;
		// Keep higher-precision legacy percentages and concurrent server updates intact on focus loss.
		if (commit && editable() && !input.getValue().strip().equals(editOriginal)) {
			Field f = editing.field();
			var parsed = f.parse(input.getValue());
			if (parsed.isEmpty()) {
				audio.play(Tuner.DENY);
				toast(tr(f.integer() ? "invalidInt" : "invalid", f.digits(f.min()), f.digits(f.max())));
				input.moveCursorToEnd(false); input.setHighlightPos(0);
				return false;
			}
			if (parsed.getAsDouble() != editing.read(model.draft())) {
				model.set(editing, parsed.getAsDouble(), true);
				audio.play(Tuner.PUSH);
			}
		}
		closing = editLeft < 350 && editing.read(model.draft()) <= editing.field().trackMax() ? editing : null;
		closeFrom = editLeft;
		closeStarted = System.currentTimeMillis();
		editing = null;
		setFocused(null);
		return true;
	}

	private void change(double n) {
		if (!editable()) return;
		double v = dragged.field().clamp(n);
		double before = dragged.read(model.draft());
		if (v == before) return;
		model.set(dragged, v, !altered);
		altered = true;
		if (drag == Drag.SLIDER || drag == Drag.NUMBER)
			audio.slide(dragged.field(), before, v, drag == Drag.NUMBER, System.nanoTime() / 1_000_000L);
		else audio.play(v > before ? Tuner.UP : Tuner.DOWN);
	}
	private void bump(boolean fine, boolean coarse) {
		double n = dragged.read(model.draft());
		change(n + (drag == Drag.PLUS ? 1 : -1) * dragged.field().step(n, fine, coarse));
	}
	private void slide(double mx) { change(dragged.field().at((mx - 251.5 - grab) / TRAVEL)); }
	private void scrollBar(double my) {
		first = Math.clamp(Math.round((my - 41 - grab) * maxFirst() / (157 - railHeight())), 0, maxFirst());
	}
	private void endDrag(boolean cancel) {
		if (cancel && altered && dragged != null) { model.undo(); audio.resetOne(); }
		drag = null; dragged = null; altered = false; hover = "";
	}

	@Override public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
		if ((noticeButtons & (1 << event.button())) != 0 || dialog.open()) return true;
		MouseButtonEvent e = local(event);
		if (drag == null) return getFocused() != null && getFocused().mouseDragged(e, dx / scale, dy / scale);
		if (drag == Drag.SCROLL) { scrollBar(e.y()); return true; }
		double mx = e.x();
		boolean fine = e.hasShiftDown();
		Field f = dragged.field();
		double n = dragged.read(model.draft());
		if (drag == Drag.SLIDER && !fine) {
			if (wasFine) grab = mx - 251.5 - f.position(n) * TRAVEL;
			slide(mx); remainder = 0;
		} else if (drag == Drag.NUMBER || drag == Drag.SLIDER) {
			if (!moved && Math.abs(mx - originX) < 1.5) return true;
			moved = true;
			remainder += (mx - lastX) / (fine ? 3 : 2);
			int ticks = (int)remainder;
			remainder -= ticks;
			for (int i = 0; i < Math.abs(ticks); i++) {
				double inc = fine ? f.step(n, true, false) : f.dragStep(ticks < 0 ? n - .00001 : n);
				n = f.clamp(n + Integer.signum(ticks) * inc);
			}
			change(drag == Drag.SLIDER ? Math.min(f.trackMax(), n) : n);
		}
		wasFine = fine; lastX = mx;
		return true;
	}
	@Override public boolean mouseReleased(MouseButtonEvent event) {
		if ((noticeButtons & (1 << event.button())) != 0) {
			noticeButtons &= ~(1 << event.button());
			return true;
		}
		if (drag == null || event.button() != InputConstants.MOUSE_BUTTON_LEFT) return false;
		if (drag == Drag.NUMBER && !moved) startEdit(dragged, rowY(rows.indexOf(dragged.field())));
		endDrag(false);
		return true;
	}
	// A late read can still restore this screen. Only an unconfirmed write needs one read-back.
	boolean needsVerification(long now) {
		if (!waiting() || now < deadline) return false;
		boolean verify = saving;
		lateRead = verify ? 0 : pending;
		pending = 0;
		saving = ready = false;
		toast(tr("timeout"));
		return verify;
	}

	@Override public void tick() {
		if (needsVerification(System.nanoTime())) request(false);
		if (!minecraft.isWindowActive()) {
			noticeButtons = 0;
			if (drag != null && !TunerPreviewTest.holdsSlider(this)) endDrag(true);
			return;
		}
		long now = System.currentTimeMillis();
		if ((drag == Drag.PLUS || drag == Drag.MINUS) && now >= repeatAt) {
			bump(minecraft.hasShiftDown(), minecraft.hasControlDown());
			repeatAt = now + 90;
		}
	}
	@Override public boolean mouseScrolled(double sx, double sy, double dx, double dy) {
		if (saving || dialog.busy() || dy == 0 || drag != null) return true;
		if (noticeButtons != 0 || !minecraft.hasControlDown()
				&& overNotice((int)Math.floor(x(sx)), (int)Math.floor(y(sy)))) return true;
		effects.steady();
		wheel += dy;
		int steps = (int)wheel;
		if (steps == 0) return true;
		wheel -= steps;
		if (minecraft.hasControlDown()) {
			userZoom = Math.clamp(Math.round(scale * minecraft.getWindow().getGuiScale()) + steps, 1, maxZoom);
			fit(); toast(tr("scale", userZoom)); return true;
		}
		if (dialog.open()) { dialog.scroll(steps); return true; }
		if (!finishEdit(true)) return true;
		first = Math.clamp(first - steps, 0, maxFirst());
		hover = "";
		return true;
	}
	@Override public boolean keyPressed(KeyEvent event) {
		if (saving || dialog.busy()) return true;
		int key = event.key();
		// SDL includes the persistent Num Lock and Caps Lock flags in every key event.
		if ((event.modifiers() & (InputConstants.MOD_CONTROL | InputConstants.MOD_SHIFT
				| InputConstants.MOD_ALT | InputConstants.MOD_SUPER)) == 0 && effects.compare(key)) return true;
		if (drag != null) { if (event.isEscape()) endDrag(true); return true; }
		if (dialog.open()) {
			TunerFuelEditor fuel = dialog.fuelEditor();
			if (fuel != null) {
				boolean handled = fuel.handleKey(event.isEscape(), key == InputConstants.KEY_RETURN || key == InputConstants.KEY_NUMPADENTER,
						event.isUp() ? 1 : event.isDown() ? -1 : 0, event.hasShiftDown());
				if (!handled && getFocused() instanceof EditBox editor) editor.keyPressed(event);
			} else if (event.isEscape()) dialog.close();
			return true;
		}
		if (event.hasControlDown() && key == InputConstants.KEY_S) {
			if (finishEdit(true)) { setFocused(null); action(Action.SAVE); }
			return true;
		}
		if (editing != null) {
			if (event.isEscape()) finishEdit(false);
			else if (key == InputConstants.KEY_RETURN || key == InputConstants.KEY_NUMPADENTER) finishEdit(true);
			else input.keyPressed(event);
			return true;
		}
		if (search.isFocused()) {
			if (event.isEscape()) { setFocused(null); selectPage(page); }
			else if (key == InputConstants.KEY_RETURN || key == InputConstants.KEY_NUMPADENTER) setFocused(null);
			else search.keyPressed(event);
			return true;
		}
		if (event.hasControlDown() && key == InputConstants.KEY_Z) { action(Action.UNDO); return true; }
		if (key == InputConstants.KEY_SLASH) {
			effects.steady();
			if (!searching()) offsets[page] = first;
			audio.play(Tuner.PUSH);
			setFocused(search); skipSlash = true; return true;
		}
		if (event.isEscape() && searching()) { selectPage(page); return true; }
		if (minecraft.options.keyInventory.matches(event)) { onClose(); return true; }
		if (event.isUp() || event.isDown()) { first = Math.clamp(first + (event.isUp() ? -1 : 1), 0, maxFirst()); return true; }
		return super.keyPressed(event);
	}
	@Override public boolean charTyped(CharacterEvent event) {
		if (saving || dialog.busy() || dialog.open() && dialog.fuelEditor() == null) return true;
		if (skipSlash) { skipSlash = false; if (event.codepoint() == '/') return true; }
		return getFocused() != null && getFocused().charTyped(event);
	}
	@Override public boolean preeditUpdated(PreeditEvent event) {
		if (saving || dialog.busy() || dialog.open() && dialog.fuelEditor() == null) return true;
		return getFocused() != null && getFocused().preeditUpdated(event);
	}
	@Override public void onFilesDrop(List<Path> files) {
		if (!editable() || waiting() || dialog.busy() || dialog.open() || drag != null || !finishEdit(true)) return;
		if (files.size() != 1) { toast(tr("badPreset")); return; }
		setFocused(null);
		dialog.readPreset(files.getFirst());
	}
}
