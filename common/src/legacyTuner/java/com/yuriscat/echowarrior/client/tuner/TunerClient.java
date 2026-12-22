package com.yuriscat.echowarrior.client.tuner;

import com.yuriscat.echowarrior.item.BaseTunerItem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;

public final class TunerClient {
    private static final boolean AUTOMATED = Boolean.getBoolean("echo_warrior.auto_pause_after_quick_play");

    private TunerClient() {}

    public static void initialize() {
        BaseTunerItem.setClientOpener(() -> Minecraft.getInstance().setScreen(new EchoTunerScreen()));
    }

    public static boolean tick(Minecraft client) {
        return TunerPreviewTest.tick(client, AUTOMATED);
    }

    /** Legacy model predicates select the last matching threshold, 0 front, 0.5 left and 1 right. */
    public static float tilt(LivingEntity holder) {
        if (holder == null || holder.tickCount < 8) return 0;
        if (holder instanceof RemotePlayer player)
            return direction(player.yHeadRot - player.yHeadRotO, player.getXRot() - player.xRotO);
        var client = Minecraft.getInstance();
        if (!(holder instanceof LocalPlayer player) || client.screen != null || client.getCameraEntity() != player) return 0;
        return direction(player.getYRot() - player.yBob, player.getXRot() - player.xBob);
    }

    private static float direction(float yaw, float pitch) {
        float turn = Mth.wrapDegrees(yaw);
        float delta = Math.abs(pitch) > Math.abs(turn) * 1.5f ? pitch : turn;
        return Math.abs(delta) < 1.5f ? 0 : delta < 0 ? .5f : 1;
    }
}
