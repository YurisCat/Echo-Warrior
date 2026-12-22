package com.yuriscat.echowarrior.platform;

import com.yuriscat.echowarrior.network.TunerPackets.Reply;
import com.yuriscat.echowarrior.network.TunerPackets.Request;
import net.minecraft.server.level.ServerPlayer;

import java.nio.file.Path;
import java.util.Objects;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Predicate;

/** Loader transports register on their own side. No screen types may enter the dedicated server. */
public final class PlatformServices {
    private static Path directory;
    private static BiConsumer<ServerPlayer, Reply> replies;
    private static Predicate<Request> requests = request -> false;
    private static Consumer<Reply> receiver;

    private PlatformServices() {}

    public static void setConfigDirectory(Path path) { directory = Objects.requireNonNull(path); }
    public static Path configDirectory() { return Objects.requireNonNull(directory, "No configuration directory"); }
    public static void installServer(BiConsumer<ServerPlayer, Reply> sender) { replies = sender; }
    public static void installClient(Predicate<Request> sender, Consumer<Reply> listener) {
        requests = sender;
        receiver = listener;
    }

    public static void sendToPlayer(ServerPlayer player, Reply message) { replies.accept(player, message); }
    public static boolean sendToServer(Request message) { return requests.test(message); }
    public static void receive(Reply reply) { receiver.accept(reply); }
}
