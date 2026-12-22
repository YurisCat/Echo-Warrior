package com.yuriscat.echowarrior.compat.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.slf4j.LoggerFactory;

import java.util.Arrays;
import java.util.List;
import java.util.function.IntFunction;

/** Runs only from the opt-in client suite. No live player slots or world entities are modified. */
final class LegacyGearClientSelfTest {
    private LegacyGearClientSelfTest() {}

    static void run(Minecraft client, AbstractContainerMenu menu, List<LivingEntity> previews, IntFunction<ItemStack> boots) {
        int[] y = {20, 38, 56, 74, 94};
        check(menu.slots.size() == 13 + 36 && menu.getSlot(13).x == 28, "player inventory offset");
        for (int i = 0; i < y.length; i++) {
            var slot = menu.getSlot(LegacyGearPlatform.START + i);
            check(slot.x == 6 && slot.y == y[i], "equipment slot " + i);
        }
        check(LegacyGearPanel.overLook(30, 22) && LegacyGearPanel.overLook(38.99, 29.99)
                && !LegacyGearPanel.overLook(39, 22) && !LegacyGearPanel.overLook(30, 30), "look hitbox");
        check(EchoGearTextures.swapRedBlue(0xffc05020) == 0xff2050c0, "ARGB to ABGR");
        LegacyGearPanel panel = new LegacyGearPanel(menu, i -> new double[]{25.5, 50, 75}[i]);
        var info = panel.tooltip(5, 112, false, false, 0);
        check(info.size() == 5 && info.get(1).getString().contains("25.5") && info.get(2).getString().contains("50")
                && info.get(3).getString().contains("75"), "equipment tooltip live values");
        check(panel.tooltip(30, 22, false, false, 0).isEmpty() && panel.tooltip(30, 22, true, false, 2).size() == 2,
                "appearance control requires a relic, not gear");
        checkWarning(panel);
        for (LivingEntity entity : previews) {
            try {
                var renderer = client.getEntityRenderDispatcher().getRenderer(entity);
                ResourceLocation original = renderer.getTextureLocation(entity);
                boolean archer = original.getPath().endsWith("/egyptian_archer_echo.png");
                ItemStack[] gear = {new ItemStack(Items.DIAMOND_HELMET), new ItemStack(Items.IRON_CHESTPLATE),
                        new ItemStack(Items.GOLDEN_LEGGINGS), boots.apply(0xff0000), new ItemStack(archer ? Items.BOW : Items.DIAMOND_SWORD)};
                for (int i = 0; i < gear.length; i++) menu.getSlot(LegacyGearPlatform.START + i).set(gear[i]);
                panel.syncPreview(entity, 0, archer);
                for (int i = 0; i < gear.length; i++) {
                    ItemStack copy = entity.getItemBySlot(LegacyGearPlatform.SLOTS[i]);
                    check(copy != gear[i] && ItemStack.matches(copy, gear[i]), "independent preview stack " + i);
                }
                ResourceLocation a = renderer.getTextureLocation(entity);
                int[] pixelsA = pixels(client, a);
                check(a.equals(renderer.getTextureLocation(entity)), "stable cached appearance");
                panel.syncPreview(entity, 1, archer);
                ResourceLocation b = renderer.getTextureLocation(entity);
                check(!a.equals(b) && !Arrays.equals(pixelsA, pixels(client, b)), "independent A/B masks for " + original);
                panel.syncPreview(entity, 2, archer);
                check(original.equals(renderer.getTextureLocation(entity)) && !entity.getMainHandItem().isEmpty(), "hidden keeps weapon");
                menu.getSlot(LegacyGearPlatform.START + 3).set(boots.apply(0x0000ff));
                panel.syncPreview(entity, 0, archer);
                check(!Arrays.equals(pixelsA, pixels(client, renderer.getTextureLocation(entity))), "leather dye refresh for " + original);
                menu.getSlot(LegacyGearPlatform.WEAPON).set(new ItemStack(Items.BOW));
                panel.syncPreview(entity, 0, archer);
                check(entity.getItemBySlot(EquipmentSlot.MAINHAND).is(Items.BOW) == archer, "unsupported bow remains in menu only");
                for (int i = 0; i < gear.length; i++) menu.getSlot(LegacyGearPlatform.START + i).set(ItemStack.EMPTY);
                panel.syncPreview(entity, 0, archer);
                check(original.equals(renderer.getTextureLocation(entity)), "empty restores original");
            } finally {
                entity.discard();
            }
        }
        LoggerFactory.getLogger("echo_warrior").info("GEAR CLIENT SELFTEST PASSED heroes={} slots=5 skins=A/B/hidden leather=red/blue warnings=timed", previews.size());
    }

    private static int[] pixels(Minecraft client, ResourceLocation id) {
        check(id.getPath().startsWith("dynamic/gear/"), "expected dynamic texture, got " + id);
        var image = ((DynamicTexture) client.getTextureManager().getTexture(id)).getPixels();
        check(image != null && image.getWidth() == 128 && image.getHeight() == 128, "texture dimensions");
        int[] data = new int[128 * 128];
        for (int i = 0; i < data.length; i++) data[i] = image.getPixelRGBA(i % 128, i / 128);
        return data;
    }

    private static void checkWarning(LegacyGearPanel panel) {
        ItemStack bow = new ItemStack(Items.BOW);
        panel.updateWarning(10_000, true, false, false, bow, "first");
        check(panel.tooltip(16, 93, true, false, 0).size() == 2, "initial weapon mismatch");
        bow.setDamageValue(1);
        panel.updateWarning(14_000, true, false, false, bow, "first");
        panel.updateWarning(16_000, true, false, false, bow, "first");
        check(panel.tooltip(16, 93, true, false, 0).isEmpty(), "durability does not rearm warning");
        panel.updateWarning(17_000, true, true, true, bow, "first");
        panel.updateWarning(22_500, true, true, true, bow, "first");
        panel.updateWarning(23_200, true, true, true, bow, "first");
        check(panel.tooltip(16, 93, true, false, 0).size() == 2, "re-enter and hold");
        panel.updateWarning(23_201, false, true, true, bow, "second");
        check(panel.tooltip(16, 93, true, true, 0).isEmpty(), "valid weapon clears warning immediately");
    }

    private static void check(boolean valid, String what) {
        if (!valid) throw new IllegalStateException("Gear client check failed: " + what);
    }
}
