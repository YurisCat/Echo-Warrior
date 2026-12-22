package com.yuriscat.echowarrior.compat.client;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;

import java.math.BigDecimal;
import java.util.List;
import java.util.function.IntToDoubleFunction;

/** Equipment column shared by both legacy summoner screens. Coordinates are relative to the background. */
final class LegacyGearPanel {
    static final int WIDTH = 20;
    private static final ResourceLocation[] HINTS = {icon("head"), icon("chest"), icon("legs"), icon("feet"), icon("sword")};
    private static final ResourceLocation BOW = icon("bow"), WARNING = icon("warning");
    private static final ResourceLocation INFO = icon("info"), INFO_HOVER = icon("info_hover");
    private static final ResourceLocation[] LOOK = {icon("look_0"), icon("look_1"), icon("look_2")};
    private static final ResourceLocation[] LOOK_HOVER = {icon("look_0_hover"), icon("look_1_hover"), icon("look_2_hover")};
    private final AbstractContainerMenu menu;
    private final IntToDoubleFunction gearPercent;
    private ItemStack previousWeapon = ItemStack.EMPTY;
    private String previousRelic = "";
    private boolean wasOverWeapon;
    private long warningUntil;
    private float warningOpacity;

    LegacyGearPanel(AbstractContainerMenu menu, IntToDoubleFunction gearPercent) {
        this.menu = menu;
        this.gearPercent = gearPercent;
    }

    private static ResourceLocation icon(String name) {
        return LegacyGearPlatform.id("textures/gui/summoner/gear/" + name + ".png");
    }

    static boolean overLook(double x, double y) { return x >= 30 && x < 39 && y >= 22 && y < 30; }
    private static boolean overInfo(int x, int y) { return x >= 5 && x < 23 && y >= 112 && y < 118; }
    private static boolean overWarning(int x, int y) { return x >= 16 && x < 22 && y >= 93 && y < 101; }

    void syncPreview(LivingEntity preview, int look, boolean archer) {
        LegacyGearPlatform.previewLook(preview, look);
        for (int i = 0; i < LegacyGearPlatform.SLOTS.length; i++) {
            var slot = LegacyGearPlatform.SLOTS[i];
            ItemStack item = menu.getSlot(LegacyGearPlatform.START + i).getItem();
            if (i == 4 && !archer && LegacyGearPlatform.ranged(item)) item = ItemStack.EMPTY;
            if (!ItemStack.matches(preview.getItemBySlot(slot), item)) preview.setItemSlot(slot, item.copy());
        }
    }

    void draw(GuiGraphics graphics, int left, int top, int mx, int my, boolean active, boolean archer,
              int look, String relic) {
        int x = mx - left, y = my - top;
        long now = System.nanoTime() / 1_000_000L;
        int filled = 0;
        for (int i = 0; i < HINTS.length; i++) {
            var slot = menu.getSlot(LegacyGearPlatform.START + i);
            if (slot.hasItem()) { filled++; continue; }
            float bow = 0;
            if (i == 4 && archer && active) {
                long phase = now % 4000;
                bow = Math.max(0, Math.min(1, Math.min(phase - 1500, 4000 - phase) / 500F));
            }
            blit(graphics, HINTS[i], left + slot.x, top + slot.y, 16, 16, 1 - bow);
            if (bow > 0) blit(graphics, BOW, left + slot.x, top + slot.y, 16, 16, bow);
        }
        blit(graphics, overInfo(x, y) ? INFO_HOVER : INFO, left + 5, top + 112, 18, 6, 1);
        if (active) {
            boolean hover = overLook(x, y);
            blit(graphics, (hover ? LOOK_HOVER : LOOK)[look], left + 30, top + 22, 9, 8, hover ? 1 : filled * .2F);
        }
        var weapon = menu.getSlot(LegacyGearPlatform.WEAPON);
        boolean over = x >= weapon.x - 1 && x < weapon.x + 17 && y >= weapon.y - 1 && y < weapon.y + 17;
        boolean mismatch = active && weapon.hasItem() && archer != LegacyGearPlatform.ranged(weapon.getItem());
        updateWarning(now, mismatch, over, overWarning(x, y), weapon.getItem(), relic);
    }

    // The warning is an overlay, never a slot or a click target. Damage-only updates don't restart it.
    void updateWarning(long now, boolean mismatch, boolean over, boolean overBadge, ItemStack weapon, String relic) {
        boolean changed = !ItemStack.matches(previousWeapon, weapon);
        boolean newWeapon = changed;
        if (changed && !previousWeapon.isEmpty() && weapon.is(previousWeapon.getItem()) && weapon.isDamageableItem()) {
            ItemStack adjusted = weapon.copy();
            adjusted.setDamageValue(previousWeapon.getDamageValue());
            newWeapon = !ItemStack.matches(previousWeapon, adjusted);
        }
        if (!mismatch) warningUntil = 0;
        else if (newWeapon || !previousRelic.equals(relic) || over && !wasOverWeapon) warningUntil = now + 5000;
        if (mismatch && warningUntil > now - 1000 && overBadge) warningUntil = Math.max(warningUntil, now);
        warningOpacity = mismatch ? Math.max(0, Math.min(1, (warningUntil + 1000 - now) / 1000F)) : 0;
        wasOverWeapon = over;
        previousRelic = relic;
        if (changed) previousWeapon = weapon.copy();
    }

    void drawWarning(GuiGraphics graphics, int left, int top) {
        if (warningOpacity <= 0) return;
        graphics.pose().pushPose();
        graphics.pose().translate(0, 0, 220);
        blit(graphics, WARNING, left + 16, top + 93, 6, 8, warningOpacity);
        graphics.pose().popPose();
    }

    List<Component> tooltip(int x, int y, boolean active, boolean archer, int look) {
        if (warningOpacity > 0 && overWarning(x, y)) {
            String key = archer ? "melee_only" : "unsupported";
            return List.of(title(key), detail(key + ".hint"));
        }
        if (overInfo(x, y)) return List.of(title("info"), detail("armor", percent(0)),
                detail("damage", percent(1)), detail("speed", percent(2)), detail("config"));
        if (active && overLook(x, y)) return List.of(title("look_" + look), detail("cycle"));
        return List.of();
    }

    private String percent(int i) {
        return new BigDecimal(Float.toString((float)gearPercent.applyAsDouble(i))).stripTrailingZeros().toPlainString();
    }

    private static Component title(String key) {
        return Component.translatable("gui.echo_warrior.gear." + key).withStyle(ChatFormatting.GOLD);
    }

    private static Component detail(String key, Object... args) {
        return Component.translatable("gui.echo_warrior.gear." + key, args).withStyle(ChatFormatting.GRAY);
    }

    private static void blit(GuiGraphics graphics, ResourceLocation texture, int x, int y, int w, int h, float alpha) {
        if (alpha <= 0) return;
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        if (alpha < 1) graphics.setColor(1, 1, 1, alpha);
        graphics.blit(texture, x, y, 0F, 0F, w, h, w, h);
        if (alpha < 1) graphics.setColor(1, 1, 1, 1);
        RenderSystem.disableBlend();
    }
}
