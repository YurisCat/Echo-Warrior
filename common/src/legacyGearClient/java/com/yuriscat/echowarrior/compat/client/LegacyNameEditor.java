package com.yuriscat.echowarrior.compat.client;

import com.yuriscat.echowarrior.item.EchoNameRules;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

/** The editor owns keyboard input only while the same relic is in the menu. */
final class LegacyNameEditor {
    @FunctionalInterface
    interface Submit {
        void send(String relicId, boolean toggle, String text);
    }

    private final EditBox field;
    private final Font font;
    private final Submit submit;
    private String editingId = "";
    private int left;
    private int top;
    private int buttons;

    LegacyNameEditor(Font font, Submit submit) {
        this.font = font;
        this.submit = submit;
        field = new EditBox(font, 0, 0, 80, 11, label("edit"));
        field.setBordered(false);
        field.setTextColor(0xFFFFFF);
        field.setMaxLength(EchoNameRules.MAX_CHARS * 2);
        field.setFilter(EchoNameRules::valid);
    }

    private static Component label(String key) {
        return Component.translatable("gui.echo_warrior.gear." + key);
    }

    void layout(int contentLeft, int screenTop, int traits, String relicId) {
        left = contentLeft + 8;
        top = screenTop + 7;
        buttons = contentLeft + 144 - 11 * Integer.bitCount(traits);
        field.setX(left);
        field.setY(top);
        field.setWidth(Math.max(12, buttons - left - 4));
        if (!editingId.equals(relicId)) cancel();
    }

    boolean editing() { return !editingId.isEmpty(); }

    private void cancel() {
        editingId = "";
        field.setFocused(false);
    }

    private void confirm() {
        submit.send(editingId, false, field.getValue().strip());
        cancel();
    }

    boolean keyPressed(int key, int scanCode, int modifiers) {
        if (!editing()) return false;
        if (key == GLFW.GLFW_KEY_ESCAPE) cancel();
        else if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) confirm();
        else field.keyPressed(key, scanCode, modifiers);
        return true;
    }

    boolean charTyped(char character, int modifiers) {
        if (!editing()) return false;
        field.charTyped(character, modifiers);
        return true;
    }

    private int button(double x, double y) {
        if (y < top || y >= top + 9) return -1;
        if (x >= buttons && x < buttons + 9) return 0;
        if (x >= buttons + 11 && x < buttons + 20) return 1;
        return -1;
    }

    boolean click(double x, double y, int mouseButton, String id, String name, Component title) {
        if (id.isEmpty() || mouseButton != 0) return false;
        int index = button(x, y);
        if (index < 0) {
            if (editing() && field.isMouseOver(x, y)) return field.mouseClicked(x, y, mouseButton);
            cancel();
            return false;
        }
        if (editing()) {
            if (index == 0) cancel();
            else confirm();
        } else if (index == 0) {
            submit.send(id, true, "");
        } else {
            editingId = id;
            field.setValue(name);
            field.setHint(title);
            field.setHighlightPos(0);
            field.setFocused(true);
        }
        return true;
    }

    void draw(GuiGraphics graphics, int mouseX, int mouseY, float tick, Component title, boolean visible) {
        int width = field.getWidth();
        if (editing()) {
            field.render(graphics, mouseX, mouseY, tick);
        } else if (font.width(title) <= width) {
            graphics.drawString(font, title, left, top, 0xFFFFFF, true);
        } else {
            String shortened = font.plainSubstrByWidth(title.getString(), width - font.width("…")) + "…";
            graphics.drawString(font, shortened, left, top, 0xFFFFFF, true);
            if (mouseX >= left && mouseX < left + width && mouseY >= top && mouseY < top + 10)
                graphics.renderTooltip(font, title, mouseX, mouseY);
        }
        int hovered = button(mouseX, mouseY);
        for (int i = 0; i < 2; i++) {
            String icon = i == 0 ? (visible ? "show" : "hide") : "edit";
            if (editing()) icon = i == 0 ? "cancel" : "ok";
            LegacyGearPanel.blit(graphics, LegacyGearPanel.icon(icon), buttons + 11 * i, top,
                    9, 9, hovered == i ? 1 : .5F);
            if (hovered == i) graphics.renderTooltip(font, label(icon), mouseX, mouseY);
        }
    }
}
