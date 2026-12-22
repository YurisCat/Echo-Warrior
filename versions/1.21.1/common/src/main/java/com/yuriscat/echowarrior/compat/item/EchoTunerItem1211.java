package com.yuriscat.echowarrior.compat.item;

import com.yuriscat.echowarrior.item.BaseTunerItem;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import java.util.List;

public final class EchoTunerItem1211 extends BaseTunerItem {
    public EchoTunerItem1211() { super(new Properties().stacksTo(1)); }
    @Override public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flags) {
        appendHint(lines::add);
    }
}
