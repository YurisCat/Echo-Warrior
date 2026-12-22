package com.yuriscat.echowarrior.config;

import com.yuriscat.echowarrior.EchoWarrior;
import com.yuriscat.echowarrior.binding.EchoBindingSystem;
import com.yuriscat.echowarrior.network.TunerPackets;
import com.yuriscat.echowarrior.network.TunerPackets.Reply;
import com.yuriscat.echowarrior.network.TunerPackets.Request;
import com.yuriscat.echowarrior.network.TunerPackets.Result;
import com.yuriscat.echowarrior.platform.PlatformServices;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.Permissions;

import java.io.IOException;
import java.util.Map;

/** All mutations run on the logical server thread, including in singleplayer. */
public final class TunerServer {
	private TunerServer() {}

	static boolean editable(ServerPlayer player) {
		return player.level().getServer().isSingleplayerOwner(player.nameAndId())
				|| player.permissions().hasPermission(Permissions.COMMANDS_ADMIN);
	}

	public static void sync(ServerPlayer player) { reply(player, 0, Result.SYNC); }

	private static void reply(ServerPlayer player, long request, Result result) {
		var state = TunerConfig.server();
		PlatformServices.sendToPlayer(player, new Reply(request, state.revision(), result, editable(player), state.overrides()));
	}

	static Result commit(boolean authorized, Request request) {
		if (request.edits().isEmpty()) return Result.SYNC;
		if (!authorized) return Result.DENIED;
		var state = TunerConfig.server();
		if (request.revision() != state.revision()) return Result.STALE;
		try {
			Map<String, Double> next = TunerPackets.apply(state.overrides(), request.edits());
			if (!next.equals(state.overrides())) TunerConfig.save(next);
			return Result.SAVED;
		} catch (IllegalArgumentException invalid) {
			return Result.INVALID;
		} catch (TunerStore.ConflictException changed) {
			return Result.FILE_CHANGED;
		} catch (TunerStore.InvalidConfigException invalid) {
			return Result.FILE_INVALID;
		} catch (IOException | SecurityException error) {
			EchoWarrior.LOGGER.error("Could not persist Echo Tuner settings", error);
			return Result.IO_ERROR;
		}
	}

	public static void handle(ServerPlayer player, Request request) {
		var server = player.level().getServer();
		if (server.getPlayerList().getPlayer(player.getUUID()) != player) return;
		long before = TunerConfig.server().revision();
		Result result = commit(editable(player), request);
		if (before != TunerConfig.server().revision()) {
			EchoWarrior.LOGGER.info("Echo Tuner revision {} saved by {} ({} fields)",
					TunerConfig.server().revision(), player.getUUID(), request.edits().size());
			for (var other : server.getPlayerList().getPlayers()) if (other != player) sync(other);
			EchoBindingSystem.refreshTunerSettings(server);
		}
		reply(player, request.request(), result);
	}
}
