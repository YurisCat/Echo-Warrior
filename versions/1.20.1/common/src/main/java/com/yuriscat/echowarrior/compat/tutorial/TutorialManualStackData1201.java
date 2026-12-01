package com.yuriscat.echowarrior.compat.tutorial;

import com.yuriscat.echowarrior.compat.ModContent1201;
import net.minecraft.world.item.ItemStack;

public final class TutorialManualStackData1201 {
    private static net.minecraft.nbt.CompoundTag readTag(ItemStack stack) {
        return stack.hasTag() ? stack.getTag().copy() : new net.minecraft.nbt.CompoundTag();
    }
    private static void updateTag(ItemStack stack, java.util.function.Consumer<net.minecraft.nbt.CompoundTag> update) {
        var tag = readTag(stack);
        update.accept(tag);
        stack.setTag(tag);
    }

    private static final String BOOKMARK = "EchoWarriorTutorialPage";

    private TutorialManualStackData1201() {
    }

    public static int bookmark(ItemStack stack) {
        if (!stack.is(ModContent1201.TUTORIAL_MANUAL)) return 0;
        var tag = readTag(stack);
        if (tag.contains("EchoWarriorTutorialPageId")) return TutorialManualCatalog1201.indexOf(tag.getString("EchoWarriorTutorialPageId"));
        int page = tag.getInt(BOOKMARK);
        if (page >= 40) page = TutorialManualCatalog1201.indexOf("thanks") + Math.min(3, page - 40);
        else if (page >= TutorialManualCatalog1201.indexOf("viking_berserker")) page++;
        return net.minecraft.util.Mth.clamp(page, 0, TutorialManualCatalog1201.pageCount() - 1);
    }

    public static void setBookmark(ItemStack stack, int page) {
        if (!stack.is(ModContent1201.TUTORIAL_MANUAL)) return;
        int normalized = net.minecraft.util.Mth.clamp(page, 0, TutorialManualCatalog1201.pageCount() - 1);
        updateTag(stack, tag -> {
            tag.putInt(BOOKMARK, normalized);
            tag.putString("EchoWarriorTutorialPageId", TutorialManualCatalog1201.page(normalized).id());
        });
    }

    /** The renderer calls this only for the old and new snapshots of one hand slot. */
    public static boolean isSamePhysicalManual(ItemStack first, ItemStack second) {
        return first.is(ModContent1201.TUTORIAL_MANUAL) && second.is(ModContent1201.TUTORIAL_MANUAL);
    }
}
