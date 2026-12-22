package com.yuriscat.echowarrior;

import com.yuriscat.echowarrior.compat.ModContent1201;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;

public final class TunerVersion {
    private TunerVersion() {}
    public static ResourceLocation id(String name) { return ModContent1201.id(name); }
    public static Item tablet() { return ModContent1201.ECHO_TUNER; }
}
