package com.yuriscat.echowarrior.tutorial;

import com.yuriscat.echowarrior.ModItems;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

public final class TutorialManualStackData {
	private static final String BOOKMARK = "EchoWarriorTutorialPage";

	private TutorialManualStackData() {
	}

	public static int bookmark(ItemStack stack) {
		if (!stack.is(ModItems.TUTORIAL_MANUAL)) return 0;
		var tag = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
		if (tag.contains("EchoWarriorTutorialPageId")) return TutorialManualCatalog.indexOf(tag.getStringOr("EchoWarriorTutorialPageId", "cover"));
		int page = tag.getIntOr(BOOKMARK, 0);
		// In the original 44-page edition the four credit pages started at index 40.
		if (page >= 40) page = TutorialManualCatalog.indexOf("thanks") + Math.min(3, page - 40);
		else if (page >= TutorialManualCatalog.indexOf("viking_berserker")) page++;
		return Math.clamp(page, 0, TutorialManualCatalog.pageCount() - 1);
	}

	public static void setBookmark(ItemStack stack, int page) {
		if (!stack.is(ModItems.TUTORIAL_MANUAL)) return;
		int normalized = Math.clamp(page, 0, TutorialManualCatalog.pageCount() - 1);
		CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> {
			tag.putInt(BOOKMARK, normalized);
			tag.putString("EchoWarriorTutorialPageId", TutorialManualCatalog.page(normalized).id());
		});
	}

	/** The renderer calls this only for the old and new snapshots of one hand slot. */
	public static boolean isSamePhysicalManual(ItemStack first, ItemStack second) {
		return first.is(ModItems.TUTORIAL_MANUAL) && second.is(ModItems.TUTORIAL_MANUAL);
	}
}
