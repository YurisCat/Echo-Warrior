package com.yuriscat.echowarrior.config;

import com.mojang.authlib.GameProfile;
import com.yuriscat.echowarrior.compat.binding.EchoBindingSystem1201;
import com.yuriscat.echowarrior.compat.item.EchoProgressionConfig1201;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import java.util.UUID;

/** Version-specific hooks kept outside the shared, server-authoritative tuner. */
final class TunerBindings {
    private TunerBindings() {}

    static void applyLocalMaximum(int value) { EchoProgressionConfig1201.applyLocalMaximum(value); }
    static void receiveServerMaximum(int value) { EchoProgressionConfig1201.receiveServerMaximum(value); }
    static void resetConnection() { EchoProgressionConfig1201.resetConnection(); }
    static void refreshTunerSettings(MinecraftServer server) { EchoBindingSystem1201.refreshTunerSettings(server); }
    static ServerPlayer guest(ServerLevel level) {
        return new ServerPlayer(level.getServer(), level, new GameProfile(UUID.randomUUID(), "TunerGuest"));
    }
}
