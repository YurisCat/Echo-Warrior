package com.yuriscat.echowarrior.compat.item;

import com.yuriscat.echowarrior.item.BaseTunerItem;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import java.util.List;

public final class EchoTunerItem1201 extends BaseTunerItem {
    public EchoTunerItem1201() { super(new Properties().stacksTo(1)); }
    @Override public void appendHoverText(ItemStack stack, net.minecraft.world.level.Level level, List<Component> lines, TooltipFlag flags) {
        appendHint(lines::add);
    }
}
