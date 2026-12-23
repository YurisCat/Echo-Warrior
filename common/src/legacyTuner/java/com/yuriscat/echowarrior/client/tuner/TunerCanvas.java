package com.yuriscat.echowarrior.client.tuner;

import com.mojang.blaze3d.systems.RenderSystem;
import com.yuriscat.echowarrior.config.TunerSchema;
import com.yuriscat.echowarrior.TunerVersion;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** All coordinates are pixels of the artist's 416 x 232 canvas, including hit tests. */
record TunerCanvas(GuiGraphics g, Font font, int mouseX, int mouseY) {
	static final int W = 416, H = 232;
	static final int GREEN = 0xff00dc1f, DARK = 0xff009916, LIGHT = 0xff95ffa3;
	static final int BLACK = 0xff000000;
	private static final Map<String, ResourceLocation> TEXTURES = new HashMap<>();

	static String tr(String key, Object... args) {
		return Component.translatable("gui.echo_warrior.tuner." + key, args).getString();
	}

	boolean over(int x, int y, int w, int h) {
		return mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + h;
	}

	void rect(int x, int y, int w, int h, int color) {
		if (w > 0 && h > 0) g.fill(x, y, x + w, y + h, color);
	}

	private static ResourceLocation texture(String path) {
		return TEXTURES.computeIfAbsent(path, name -> TunerVersion.id("textures/" + name + ".png"));
	}

	void art(String part, int x, int y, int w, int h) {
		art(part, x, y, w, h, -1);
	}

	void art(String part, int x, int y, int w, int h, int tint) {
		// Text and fill batches can disable blending before the next immediate texture draw.
		boolean translucent = (tint >>> 24) < 255;
		if (translucent) {
			RenderSystem.enableBlend();
			RenderSystem.defaultBlendFunc();
		}
		try {
			if (tint != -1) g.setColor((tint >> 16 & 255) / 255f, (tint >> 8 & 255) / 255f,
					(tint & 255) / 255f, (tint >>> 24) / 255f);
			g.blit(texture("gui/tuner/" + part), x, y, 0, 0, w, h, w, h);
		} finally {
			if (tint != -1) g.setColor(1, 1, 1, 1);
			if (translucent) RenderSystem.disableBlend();
		}
	}

	void relic(String hero, int x, int y) {
		g.blit(texture("item/" + hero + "_relic"), x, y, 0, 0, 16, 16, 16, 16);
	}

	static ItemStack fuelStack(String id) {
		var key = ResourceLocation.tryParse(id);
		if (key == null) return ItemStack.EMPTY;
		var item = BuiltInRegistries.ITEM.get(key);
		return item == null || item == Items.AIR ? ItemStack.EMPTY : new ItemStack(item);
	}

	void fuelIcon(ItemStack stack, int x, int y) {
		g.renderItem(stack, x, y);
	}

	void fuelInput(EditBox input) {
		input.render(g, mouseX, mouseY, 0);
	}

	void fieldIcon(TunerSchema.Field field, int x, int y) {
		// Transparent padding belongs to the drawing, including asymmetric offsets.
		g.blit(texture("gui/tuner/fields"), x, y,
				(field.iconColumn() - 1) * 16, field.page() * 16, 16, 16, 144, 96);
	}

	void label(String s, int x, int centerY, int width, int color) {
		text(s, x, centerY, width, color, 1, false);
	}

	void center(String s, int x, int centerY, int width, int color) {
		text(s, x, centerY, width, color, 1, true);
	}

	// Keep the native pixel grid for ordinary labels. Only a third line needs scaling.
	void caption(String s, int x, int centerY, int width, boolean centered) {
		caption(s, x, centerY, width, centered, false, null, false);
	}

	// The tab's horizontal strokes occupy rows 1 and 21. Leave rows 2 and 20 black.
	enum Highlight {
		TAB(2, 17), FIELD(4, 22);
		final int inset, height;
		Highlight(int inset, int height) { this.inset = inset; this.height = height; }
	}

	record Bounds(int x, int y, int width, int height) {
		boolean contains(int px, int py) { return px >= x && px < x + width && py >= y && py < y + height; }
	}

	static Bounds labelBounds(Highlight shape, int x, int centerY, int textWidth) {
		// The selected tab's arrow starts at x=101. Fill x=36..99, leaving column 100 black.
		int width = shape == Highlight.TAB ? 64 : textWidth + 2 * shape.inset;
		return new Bounds(x - shape.inset, centerY - shape.height / 2, width, shape.height);
	}

	private boolean highlight(Highlight shape, int x, int centerY, int textWidth, boolean hot) {
		if (!hot || shape == null) return false;
		Bounds b = labelBounds(shape, x, centerY, textWidth);
		if (shape == Highlight.FIELD && !b.contains(mouseX, mouseY)) return false;
		rect(b.x, b.y, b.width, b.height, GREEN);
		return true;
	}

	private record Wrapped(List<FormattedCharSequence> lines, int width, float scale) {
		int drawnWidth(Font font, int suffix) {
			int longest = 0;
			for (int i = 0; i < lines.size(); i++)
				longest = Math.max(longest, font.width(lines.get(i)) + (i == lines.size()-1 ? suffix : 0));
			return Math.round(longest * scale);
		}
	}

	// Use the same two-line fitting for pointer entry and the green highlight.
	private static Wrapped wrap(Font font, String s, int actual, int width, int suffix) {
		var text = Component.literal(s);
		int wrap = width - suffix;
		var lines = font.split(text, wrap);
		if (lines.size() == 2 && font.width(lines.get(lines.size() - 1)) * 3 < wrap) {
			// A single Cyrillic or Latin letter on its own line is harder to read than a
			// slightly smaller word. Balance longer unspaced labels (e.g. Japanese) instead.
			if (actual + suffix <= width * 1.16f)
				return new Wrapped(List.of(text.getVisualOrderText()), actual, (float)width / (actual + suffix));
			int middle = (actual + 1) / 2;
			for (int at = middle; at < wrap; at += 2) {
				var balanced = font.split(text, at);
				if (balanced.size() == 2) { lines = balanced; break; }
			}
		}
		if (lines.size() > 2) {
			int hi = actual;
			while (wrap < hi) {
				int mid = (wrap + hi) / 2;
				if (font.split(text, mid).size() > 2) wrap = mid + 1;
				else hi = mid;
			}
			lines = font.split(text, wrap);
		}
		return new Wrapped(lines, wrap, (float)width / (wrap + suffix));
	}

	static int captionWidth(Font font, String s, int width, boolean changed) {
		int suffix = changed ? font.width("*") : 0, actual = font.width(s);
		return actual + suffix <= width ? actual + suffix : wrap(font, s, actual, width, suffix).drawnWidth(font, suffix);
	}

	boolean caption(String s, int x, int centerY, int width, boolean centered, boolean changed, Highlight shape, boolean hot) {
		int suffix = changed ? font.width("*") : 0;
		int actual = font.width(s);
		if (actual + suffix <= width) {
			boolean active = highlight(shape, x, centerY, actual + suffix, hot);
			text(changed ? s + "*" : s, x, centerY, width, active ? BLACK : GREEN, 1, centered);
			return active;
		}
		// Reserve room for the mark on the last line, so it never wraps onto a line of its own.
		Wrapped fitted = wrap(font, s, actual, width, suffix);
		var lines = fitted.lines();
		int wrap = fitted.width();
		float scale = fitted.scale();
		boolean active = hot && highlight(shape, x, centerY, fitted.drawnWidth(font, suffix), true);
		int color = active ? BLACK : GREEN;
		int pitch = shape == Highlight.TAB ? 8 : 9;
		g.pose().pushPose();
		g.pose().translate(x, centerY - Math.round((lines.size() == 1 ? 4 : pitch) * scale), 0);
		g.pose().scale(scale, scale, 1);
		for (int i = 0; i < lines.size(); i++) {
			var line = lines.get(i);
			g.drawString(font, line, centered ? (wrap - font.width(line)) / 2 : 0, i * pitch, color, false);
			if (changed && i == lines.size()-1) g.drawString(font, "*", font.width(line), i * pitch, color, false);
		}
		g.pose().popPose();
		return active;
	}

	void text(String s, int x, int centerY, int width, int color, float desired, boolean centered) {
		int actual = font.width(s);
		if (actual <= 0 || width <= 0) return;
		float scale = Math.min(desired, (float)width / actual);
		int dx = centered ? Math.round((width - actual * scale) * .5f) : 0;
		int y = centerY - Math.round(4 * scale);
		if (scale == 1) {
			g.drawString(font, s, x + dx, y, color, false);
			return;
		}
		g.pose().pushPose();
		g.pose().translate(x + dx, y, 0);
		g.pose().scale(scale, scale, 1);
		g.drawString(font, s, 0, 0, color, false);
		g.pose().popPose();
	}

	void window(int x, int y, int w, int h) {
		// Four pixels per edge, one center texel. Reuse the same nine-slice for every overlay.
		ResourceLocation id = texture("gui/tuner/window");
		for (int i = 0; i < 3; i++) {
			for (int j = 0; j < 3; j++) {
				g.blit(id,
                        x + (i == 0 ? 0 : i == 1 ? 4 : w - 4), y + (j == 0 ? 0 : j == 1 ? 4 : h - 4),
                        i == 1 ? w - 8 : 4, j == 1 ? h - 8 : 4,
                        i == 0 ? 0 : i + 3, j == 0 ? 0 : j + 3, i == 1 ? 1 : 4, j == 1 ? 1 : 4, 9, 9);
			}
		}
	}

	static Bounds tipBounds(int mx, int my, int w, int h) {
		// Inner glass, inset from the bezel. Footer tips stay directly above their button.
		boolean footer = my >= 203;
		int x = Mth.clamp(footer ? mx - w / 2 : mx + 9, 12, 405 - w);
		int y = footer ? 196 - h : my + 10 + h <= 196 ? my + 10 : Math.max(13, my - h - 8);
		return new Bounds(x, y, w, h);
	}

	void tip(String body) {
		tip(body, -1);
	}

	// Measure after wrapping with the active font. If a translation needs extra lines,
	// reflow at a slightly smaller scale before reducing the whole paragraph further.
	record Paragraph(List<FormattedCharSequence> lines, float scale, int pitch) {
		int height() { return (int)Math.ceil(lines.size() * pitch * scale); }
		void draw(TunerCanvas c, int x, int y) { draw(c,x,y,GREEN); }
		void draw(TunerCanvas c, int x, int y, int color) {
			c.g.pose().pushPose();
			c.g.pose().translate(x, y, 0);
			c.g.pose().scale(scale, scale, 1);
			for (int i = 0; i < lines.size(); i++) c.g.drawString(c.font, lines.get(i), 0, i * pitch, color, false);
			c.g.pose().popPose();
		}
	}

	static Paragraph paragraph(Font font, String text, int width, int height, int pitch) {
		var body = Component.literal(text);
		int wrapWidth = width;
		var lines = font.split(body, width);
		while (lines.size() * pitch * width > height * wrapWidth && wrapWidth < width * 2) {
			wrapWidth += Math.max(1, width / 16);
			lines = font.split(body, wrapWidth);
		}
		float scale = Math.min((float)width / wrapWidth, (float)height / (pitch * Math.max(1, lines.size())));
		return new Paragraph(lines, scale, pitch);
	}

	void tip(String body, int rowTop) {
		if (body.isBlank()) return;
		int w = Mth.clamp(body.lines().mapToInt(font::width).max().orElse(0) + 18, 54, 223);
		var text = paragraph(font, body, w - 18, 168, 11);
		int h = 14 + text.height();
		Bounds b = tipBounds(mouseX, mouseY, w, h);
		if (rowTop >= 0) {
			// Keep the highlighted caption unobstructed, including tall multi-line explanations.
			if (rowTop + 24 + h <= 196) {
				b = new Bounds(b.x, Math.min(196 - h, Math.max(rowTop + 24,mouseY + 10)), w, h);
			} else if (rowTop - 2 - h >= 13) {
				b = new Bounds(b.x, Math.max(13, Math.min(rowTop - 2 - h,mouseY - 8 - h)), w, h);
			} else {
				w = Math.min(w, 172);
				text = paragraph(font, body, w - 18, 168, 11);
				h = 14 + text.height();
				b = new Bounds(405 - w, Mth.clamp(mouseY - h / 2, 13, Math.max(13,196 - h)), w, h);
			}
		}
		g.flush();
		window(b.x, b.y, w, h);
		text.draw(this, b.x + 9, b.y + 9);
	}

	static int controlColor(boolean hot, boolean held) {
		return held ? DARK : hot ? LIGHT : GREEN;
	}

	void stepButton(String part, int x, int y, boolean enabled, boolean hot, boolean held) {
		art(part, x, y, 15, 18);
		art(part + "_mark", x, y, 15, 18, !enabled ? 0x7700dc1f : controlColor(hot, held));
	}

	void rail(int y, int length) {
		g.blit(texture("gui/tuner/rail"), 405, y, 0, 0, 2, length, 2, 157);
	}

	void slider(int y, int position, boolean hot) {
		art("base", 244, y, 88, 18);
		int left = position + 1;
		rect(246, y + 7, left, 4, GREEN);
		int right = left + 9;
		if (right < 84) g.blit(texture("gui/tuner/dashes"),
				246 + right, y + 7, right, 0, 84 - right, 4, 84, 4);
		// No track behind the thumb, so the transparent pixels reveal the actual row color.
		art("thumb", 246 + left, y, 9, 18);
		if (hot) g.renderOutline(247 + left, y, 7, 18, LIGHT);
	}
}
