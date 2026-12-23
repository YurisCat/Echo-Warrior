package com.yuriscat.echowarrior.network;

import com.yuriscat.echowarrior.EchoWarrior;
import com.yuriscat.echowarrior.config.TunerSchema;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;

/** Only bounded field IDs and numbers cross the network. File names and imported JSON stay local. */
public final class TunerPackets {
	private TunerPackets() {}
	public enum Result { SYNC, SAVED, STALE, DENIED, INVALID, FILE_CHANGED, FILE_INVALID, IO_ERROR }
	public record Edit(String key, boolean reset, double value) {}

	public record Request(long request, long revision, List<Edit> edits) implements CustomPacketPayload {
		public static final Type<Request> TYPE = new Type<>(EchoWarrior.id("tuner_request"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Request> CODEC = CustomPacketPayload.codec(Request::write, Request::new);
		private Request(RegistryFriendlyByteBuf buf) { this(buf.readLong(), buf.readLong(), readEdits(buf)); }
		private void write(RegistryFriendlyByteBuf buf) {
			buf.writeLong(request);
			buf.writeLong(revision);
			writeEdits(buf, edits);
		}
		@Override public Type<Request> type() { return TYPE; }
	}

	public record Reply(long request, long revision, Result result, boolean editable, Map<String, Double> values)
			implements CustomPacketPayload {
		public static final Type<Reply> TYPE = new Type<>(EchoWarrior.id("tuner_reply"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Reply> CODEC = CustomPacketPayload.codec(Reply::write, Reply::new);
		private Reply(RegistryFriendlyByteBuf buf) {
			this(buf.readLong(), buf.readLong(), buf.readEnum(Result.class), buf.readBoolean(), snapshot(buf));
		}
		private void write(RegistryFriendlyByteBuf buf) {
			buf.writeLong(request);
			buf.writeLong(revision);
			buf.writeEnum(result);
			buf.writeBoolean(editable);
			writeEdits(buf, values.entrySet().stream().map(e -> new Edit(e.getKey(), false, e.getValue())).toList());
		}
		@Override public Type<Reply> type() { return TYPE; }
	}

	private static void writeEdits(RegistryFriendlyByteBuf buf, List<Edit> edits) {
		buf.writeVarInt(edits.size());
		for (var edit : edits) {
			buf.writeUtf(edit.key(), TunerSchema.MAX_ITEM_ID + 5);
			buf.writeBoolean(edit.reset());
			if (!edit.reset()) buf.writeDouble(edit.value());
		}
	}

	private static List<Edit> readEdits(RegistryFriendlyByteBuf buf) {
		int count = buf.readVarInt();
		if (count < 0 || count > TunerSchema.MAX_EDITS) throw new IllegalArgumentException("Invalid tuner entry count");
		var result = new ArrayList<Edit>(count);
		for (int i = 0; i < count; i++) {
			String key = buf.readUtf(TunerSchema.MAX_ITEM_ID + 5);
			boolean reset = buf.readBoolean();
			result.add(new Edit(key, reset, reset ? 0 : buf.readDouble()));
		}
		return List.copyOf(result);
	}

	private static Map<String, Double> snapshot(RegistryFriendlyByteBuf buf) {
		return apply(Map.of(), readEdits(buf));
	}

	public static Map<String, Double> apply(Map<String, Double> baseline, List<Edit> edits) {
		var values = new HashMap<>(baseline);
		var seen = new HashSet<String>();
		for (var edit : edits) {
			if (TunerSchema.field(edit.key()).kind() == TunerSchema.Kind.LIST)
				throw new IllegalArgumentException("A fuel edit requires an item ID");
			if (!seen.add(edit.key())) throw new IllegalArgumentException("Duplicate setting");
			if (edit.reset()) values.remove(edit.key());
			else values.put(edit.key(), edit.value());
		}
		return TunerSchema.normalize(values);
	}
}
