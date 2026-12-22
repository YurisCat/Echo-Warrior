package com.yuriscat.echowarrior.client.tuner;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.client.renderer.item.properties.select.SelectItemModelProperty;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/** Both views follow the holder. Remote players already interpolate head and pitch updates. */
public record TunerTiltProperty() implements SelectItemModelProperty<String> {
	public static final Type<TunerTiltProperty, String> TYPE = Type.create(MapCodec.unit(new TunerTiltProperty()), Codec.STRING);

	@Override
	public @Nullable String get(ItemStack stack, @Nullable ClientLevel level, @Nullable LivingEntity owner,
			int seed, ItemDisplayContext context) {
		if (level == null || owner == null || owner.tickCount < 8) return null;
		boolean thirdPerson = context == ItemDisplayContext.THIRD_PERSON_LEFT_HAND
				|| context == ItemDisplayContext.THIRD_PERSON_RIGHT_HAND;
		if (thirdPerson && owner instanceof RemotePlayer remote) {
			return tilt(remote.yHeadRot - remote.yHeadRotO, remote.getXRot() - remote.xRotO);
		}
		if (!(owner instanceof LocalPlayer player) || (!thirdPerson && context != ItemDisplayContext.GUI
				&& !context.firstPerson())) return null;
		Minecraft client = Minecraft.getInstance();
		if (client.getCameraEntity() != player || client.gui.screen() != null) return null;
		float time = client.getDeltaTracker().getGameTimeDeltaPartialTick(false);
		return tilt(player.getViewYRot(time) - Mth.lerp(time, player.yBobO, player.yBob),
				player.getViewXRot(time) - Mth.lerp(time, player.xBobO, player.xBob));
	}

	static @Nullable String tilt(float yaw, float pitch) {
		// Prefer horizontal turns on diagonals and ignore small aim corrections.
		float turn = Mth.wrapDegrees(yaw);
		float delta = Math.abs(pitch) > Math.abs(turn) * 1.5f ? pitch : turn;
		if (Math.abs(delta) < 1.5f) return null;
		return delta < 0 ? "left" : "right";
	}

	@Override public Codec<String> valueCodec() { return Codec.STRING; }
	@Override public Type<TunerTiltProperty, String> type() { return TYPE; }
}
