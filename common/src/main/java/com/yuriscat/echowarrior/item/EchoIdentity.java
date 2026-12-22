package com.yuriscat.echowarrior.item;

import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

/** Hero identity travels with the relic. Only the visual preset travels with the summoner. */
public final class EchoIdentity {
    private static final String NAME = "EchoHeroName";
    private static final String VISIBLE = "EchoNameVisible";
    private static final String LOOK = "EchoGearLook";
    public static final int MAX_CHARS = 32;
    private EchoIdentity() {}

    public static String name(ItemStack relic) {
        return relic.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getStringOr(NAME, "");
    }

    public static Component title(ItemStack relic) {
        String name = name(relic);
        return name.isEmpty() ? Component.translatable(EchoHeroType.fromRelic(relic).nameTranslationKey()) : Component.literal(name);
    }

    public static boolean visible(ItemStack relic) {
        return relic.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getBooleanOr(VISIBLE, false);
    }

    public static void toggle(ItemStack relic) {
        boolean show = !visible(relic);
        CustomData.update(DataComponents.CUSTOM_DATA, relic, tag -> tag.putBoolean(VISIBLE, show));
    }

    public static boolean rename(ItemStack relic, String text) {
        String value = text.strip();
        if (!(relic.getItem() instanceof EchoRelicItem) || value.codePointCount(0, value.length()) > MAX_CHARS
                || value.codePoints().anyMatch(c -> c == 167 || Character.isISOControl(c)
                || c >= 0xd800 && c <= 0xdfff || c >= 0x2028 && c <= 0x202e || c >= 0x2066 && c <= 0x2069)) return false;
        CustomData.update(DataComponents.CUSTOM_DATA, relic, tag -> {
            tag.putString(NAME, value);
            if (!value.isEmpty() && !tag.contains(VISIBLE)) tag.putBoolean(VISIBLE, true);
        });
        return true;
    }

    public static void apply(LivingEntity entity, ItemStack relic) {
        var tag = relic.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        if (!tag.contains(NAME) && !tag.contains(VISIBLE)) return; // Preserve old third-party names.
        String custom = tag.getStringOr(NAME, "");
        boolean show = tag.getBooleanOr(VISIBLE, false);
        entity.setCustomName(custom.isEmpty() ? (show ? entity.getType().getDescription() : null) : Component.literal(custom));
        entity.setCustomNameVisible(show);
    }

    public static int look(ItemStack summoner) {
        return Math.clamp(summoner.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getIntOr(LOOK, 0), 0, 2);
    }

    public static void setLook(ItemStack summoner, int look) {
        if (look(summoner) != look) CustomData.update(DataComponents.CUSTOM_DATA, summoner, tag -> tag.putInt(LOOK, look));
    }
}
