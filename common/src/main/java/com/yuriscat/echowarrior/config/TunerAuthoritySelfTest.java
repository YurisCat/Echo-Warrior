package com.yuriscat.echowarrior.config;

import com.mojang.authlib.GameProfile;
import com.yuriscat.echowarrior.EchoWarrior;
import com.yuriscat.echowarrior.network.TunerPackets.Edit;
import com.yuriscat.echowarrior.network.TunerPackets.Request;
import com.yuriscat.echowarrior.network.TunerPackets.Result;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

import java.util.List;
import java.util.UUID;

/** Negative cases only. The disposable GUI fixture separately exercises a successful commit. */
public final class TunerAuthoritySelfTest {
	private TunerAuthoritySelfTest() {}

	public static void run(ServerLevel level) {
		var guest = new ServerPlayer(level.getServer(), level,
				new GameProfile(UUID.randomUUID(), "TunerGuest"), ClientInformation.createDefault());
		var before = TunerConfig.server();
		long rev = before.revision();
		if (TunerServer.editable(guest)) throw new IllegalStateException("Unprivileged tuner guest can edit");
		var attack = new Edit("attack", false, 2.25);
		expect(Result.SYNC, false, rev);
		expect(Result.DENIED, false, rev, attack);
		expect(Result.STALE, true, rev - 1, attack);
		expect(Result.INVALID, true, rev, attack, new Edit("unknown", true, 0));
		expect(Result.INVALID, true, rev, attack, attack);
		expect(Result.INVALID, true, rev, new Edit("maxLevel", false, 1.5));
		expect(Result.INVALID, true, rev, new Edit("maxLevel", false, 1_000_001));
		expect(Result.INVALID, true, rev, new Edit("move", false, Double.NaN));
		expect(Result.DENIED, false, rev, new Edit("fuel@minecraft:coal", false, 100));
		expect(Result.INVALID, true, rev, new Edit("fuel@minecraft:air", false, 5));
		expect(Result.INVALID, true, rev, new Edit("fuel@minecraft:coal", false, 0.25));
		expect(Result.INVALID, true, rev, new Edit("fuel@minecraft:coal", false, 1001));
		expect(Result.INVALID, true, rev, new Edit("customFuels", true, 0));
		if (before != TunerConfig.server()) throw new IllegalStateException("Rejected request changed tuner state");
		EchoWarrior.LOGGER.info("ECHO TUNER AUTHORITY PASSED guest=true stale=true invalid=true unchanged=true");
	}

	private static void expect(Result expected, boolean authorized, long revision, Edit... edits) {
		Result actual = TunerServer.commit(authorized, new Request(1, revision, List.of(edits)));
		if (actual != expected) throw new IllegalStateException("Expected tuner " + expected + ", got " + actual);
	}
}
