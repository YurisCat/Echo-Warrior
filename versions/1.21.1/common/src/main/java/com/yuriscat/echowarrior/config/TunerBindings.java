package com.yuriscat.echowarrior.config;

import com.mojang.authlib.GameProfile;
import com.yuriscat.echowarrior.compat.binding.EchoBindingSystem1211;
import com.yuriscat.echowarrior.compat.item.EchoProgressionConfig1211;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import java.util.UUID;

/** Version-specific hooks kept outside the shared, server-authoritative tuner. */
final class TunerBindings {
    private TunerBindings() {}

    static void applyLocalMaximum(int value) { EchoProgressionConfig1211.applyLocalMaximum(value); }
    static void receiveServerMaximum(int value) { EchoProgressionConfig1211.receiveServerMaximum(value); }
    static void resetConnection() { EchoProgressionConfig1211.resetConnection(); }
    static void refreshTunerSettings(MinecraftServer server) { EchoBindingSystem1211.refreshTunerSettings(server); }
    static ServerPlayer guest(ServerLevel level) {
        return new ServerPlayer(level.getServer(), level, new GameProfile(UUID.randomUUID(), "TunerGuest"), net.minecraft.server.level.ClientInformation.createDefault());
    }
}
