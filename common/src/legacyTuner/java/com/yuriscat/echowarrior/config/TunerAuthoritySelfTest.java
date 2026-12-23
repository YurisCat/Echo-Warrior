package com.yuriscat.echowarrior.config;

import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import org.slf4j.LoggerFactory;
import com.yuriscat.echowarrior.network.TunerPackets.Reply;
import com.yuriscat.echowarrior.network.TunerPackets.Edit;
import com.yuriscat.echowarrior.network.TunerPackets.Request;
import com.yuriscat.echowarrior.network.TunerPackets.Result;
import net.minecraft.server.level.ServerLevel;

import java.util.List;
import java.util.Map;

/** Codec and read-only authority checks. The disposable GUI fixture separately exercises a successful commit. */
public final class TunerAuthoritySelfTest {
	private TunerAuthoritySelfTest() {}

	public static void run(ServerLevel level) {
		codec();
		var guest = TunerBindings.guest(level);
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
		LoggerFactory.getLogger("echo_warrior").info("ECHO TUNER AUTHORITY PASSED guest=true stale=true invalid=true unchanged=true codec=true");
	}

	private static void codec() {
		var buffer = new FriendlyByteBuf(Unpooled.buffer());
		try {
			var edits = TunerSchema.KEYS.stream().map(k -> new Edit(k.name(), false, k.field().start())).toList();
			var request = new Request(12, 31, edits);
			request.encode(buffer);
			if (!request.equals(Request.decode(buffer))) throw new IllegalStateException("Tuner request codec");
			buffer.clear();
			var reply = new Reply(12, 32, Result.SAVED, true,
					Map.of("attack", 1.25, "roman_legionary.attack", 1.0, "maxLevel", 2000.0));
			reply.encode(buffer);
			if (!reply.equals(Reply.decode(buffer))) throw new IllegalStateException("Tuner reply codec");
			buffer.clear();
			buffer.writeLong(1).writeLong(1);
			buffer.writeVarInt(TunerSchema.MAX_EDITS + 1);
			try {
				Request.decode(buffer);
				throw new IllegalStateException("Tuner accepted excessive field count");
			} catch (IllegalArgumentException expected) {
				// Rejected before allocating a list or reading any fields.
			}
		} finally {
			buffer.release();
		}
	}

	private static void expect(Result expected, boolean authorized, long revision, Edit... edits) {
		Result actual = TunerServer.commit(authorized, new Request(1, revision, List.of(edits)));
		if (actual != expected) throw new IllegalStateException("Expected tuner " + expected + ", got " + actual);
	}
}
