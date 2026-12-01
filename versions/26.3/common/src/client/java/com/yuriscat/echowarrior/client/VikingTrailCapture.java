package com.yuriscat.echowarrior.client;

import com.mojang.blaze3d.platform.NativeImage;
import com.yuriscat.echowarrior.ModEntities;
import com.yuriscat.echowarrior.entity.VikingBerserkerEchoEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.util.ARGB;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.phys.Vec3;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;

/** Optional framebuffer evidence from the same world renderer used during gameplay. */
final class VikingTrailCapture {
	private static VikingBerserkerEchoEntity viking;
	private static Entity originalCamera;
	private static Vec3 origin;
	private static boolean hiddenGui;
	private static int ticks;
	private static int angerTicks;
	private static boolean readingFrame, savedAnger;
	private record Shot(String name, double time) {}
	private record SweepCapture(int action, String clip, int duration, int impact, Shot... shots) {}
	private static final SweepCapture[] SWEEPS = {
			new SweepCapture(1, "attack_right", 18, 8, new Shot("right-0", .37), new Shot("right-1", .405), new Shot("right-2", .44)),
			new SweepCapture(2, "attack_left", 18, 8, new Shot("left-0", .37), new Shot("left-1", .405), new Shot("left-2", .44)),
			new SweepCapture(3, "hook_axe", 34, 16, new Shot("hook-cast", .42), new Shot("hook-pull", .70), new Shot("hook-chop", 1.045)),
			new SweepCapture(4, "jump_slash", 25, 16, new Shot("jump-chop", .425), new Shot("jump-land", .81))
	};
	private static int sweepIndex, nextShot, sweepStart = 15;

	static boolean finished(Minecraft client) {
		boolean sweep = Boolean.getBoolean("echo_warrior.test.capture_viking_sweep");
		if (!sweep && !Boolean.getBoolean("echo_warrior.test.capture_viking_trail")) return true;
		if (ticks++ == 0) {
			originalCamera = client.getCameraEntity();
			hiddenGui = client.gui.hud.isHidden();
			if (!hiddenGui) client.gui.hud.toggle();
			var camera = net.minecraft.world.entity.EntityTypes.ARMOR_STAND.create(client.level, EntitySpawnReason.LOAD);
			camera.snapTo(client.player.position().add(0, 5, 0), 0, 0);
			client.setCameraEntity(camera);
			origin = camera.getEyePosition().add(0, -1.5, 3.2);
			viking = (VikingBerserkerEchoEntity)EchoPreviewFactory.create(client.level,
					com.yuriscat.echowarrior.item.EchoHeroType.VIKING_BERSERKER);
			viking.snapTo(origin, 180F, 0);
			viking.setNoGravity(true);
			viking.setVisualAttentionPoint(camera.getEyePosition());
			viking.setVisualEyeAttentionPoint(camera.getEyePosition());
			client.level.addEntity(viking);
		}
		viking.setYRot(180F); viking.setYHeadRot(180F); viking.setYBodyRot(180F);
		viking.setDeltaMovement(Vec3.ZERO);
		if (sweep) {
			if (!captureSweeps(client)) return false;
			return finish(client);
		}
		if (ticks == 18) capture(client, "normal");
		if (ticks == 20) viking.setPreviewEnraged(true);
		if (ticks == 26 && !savedAnger) {
			if (angerTicks % 12 == 0) triggerDamage(client);
			if (!readingFrame) captureAnger(client);
			if (++angerTicks > 100) throw new IllegalStateException("No rendered rage particle above the Viking's head");
			ticks--;
			return false;
		}
		if (ticks == 44) capture(client, "front");
		if (ticks > 48 && ticks <= 72) {
			float yaw = 180F + 1.8F * (ticks - 48);
			viking.setPos(origin.add(0.48 * Math.sin((ticks - 48) * 0.22), 0, 0));
			viking.setYRot(yaw); viking.setYHeadRot(yaw); viking.setYBodyRot(yaw);
			var aim = viking.getEyePosition().add(Vec3.directionFromRotation(0, yaw).scale(4));
			viking.setVisualAttentionPoint(aim); viking.setVisualEyeAttentionPoint(aim);
		}
		if (ticks == 66) capture(client, "turn");
		if (ticks == 74) {
			var state = new net.minecraft.nbt.CompoundTag();
			state.putInt("Rage", 75);
			viking.readMigrationState(state);
			viking.snapTo(origin, 180F, 0);
			var aim = client.getCameraEntity().getEyePosition();
			viking.setVisualAttentionPoint(aim);
			viking.setVisualEyeAttentionPoint(aim);
		}
		if (ticks == 112) capture(client, "body");
		if (ticks < 118) return false;
		return finish(client);
	}

	private static boolean finish(Minecraft client) {
		viking.discard();
		client.setCameraEntity(originalCamera);
		if (client.gui.hud.isHidden() != hiddenGui) client.gui.hud.toggle();
		return true;
	}

	private static boolean captureSweeps(Minecraft client) {
		if (sweepIndex == SWEEPS.length) return ticks >= sweepStart;
		var scene = SWEEPS[sweepIndex];
		if (ticks == sweepStart) {
			try {
				var start = viking.getClass().getDeclaredMethod("start", int.class, long.class, int.class, int.class,
						net.minecraft.world.entity.LivingEntity.class, float.class);
				start.setAccessible(true);
				start.invoke(viking, scene.action, client.level.getGameTime(), scene.duration, scene.impact, null, 0.22F);
			} catch (ReflectiveOperationException error) {
				throw new IllegalStateException("Unable to pose the sweep capture", error);
			}
		}
		var controller = viking.getAnimatableInstanceCache().getManagerForId(viking.getId()).getAnimationControllers().get("action");
		var point = controller.getCurrentAnimationPoint();
		var shot = scene.shots[nextShot];
		if (point != null && point.animation().name().equals("animation.viking_berserker." + scene.clip)
				&& point.animTime() >= shot.time && point.animTime() < shot.time + 0.045) {
			capture(client, "sweep-" + shot.name);
			if (++nextShot == scene.shots.length) {
				sweepIndex++;
				nextShot = 0;
				sweepStart = ticks + 8;
			}
		}
		if (ticks - sweepStart > 180) throw new IllegalStateException("Missing axe sweep screenshot: " + shot.name);
		return false;
	}

	private static void triggerDamage(Minecraft client) {
		var server = client.getSingleplayerServer();
		var dimension = client.level.dimension();
		Vec3 location = viking.position();
		server.execute(() -> {
			var level = server.getLevel(dimension);
			var fixture = ModEntities.VIKING_BERSERKER_ECHO.create(level, EntitySpawnReason.LOAD);
			fixture.snapTo(location);
			fixture.hurtServer(level, level.damageSources().generic(), 2);
			fixture.discard();
		});
	}

	// Damage and frame extraction run on different clocks. Save a frame containing the actual sprite.
	private static void captureAnger(Minecraft client) {
		readingFrame = true;
		Screenshot.takeScreenshot(client.gameRenderer.mainRenderTarget(), image -> {
			try (image) {
				if (hasGoldenPixelsAboveHead(image)) {
					var dir = Files.createDirectories(client.gameDirectory.toPath().resolve("screenshots"));
					image.writeToFile(dir.resolve("viking-anger.png"));
					savedAnger = true;
				}
			} catch (IOException error) {
				throw new UncheckedIOException(error);
			} finally {
				readingFrame = false;
			}
		});
	}

	private static boolean hasGoldenPixelsAboveHead(NativeImage image) {
		int h = image.getHeight(), mid = image.getWidth() / 2, gold = 0;
		for (int y = h / 8; y < h * 3 / 8; y++) {
			for (int x = mid - h / 10; x < mid + h / 10; x++) {
				int color = image.getPixel(x, y);
				if (ARGB.red(color) > 150 && ARGB.green(color) > 105 && ARGB.blue(color) < ARGB.green(color) * 0.65 && ++gold >= 8) return true;
			}
		}
		return false;
	}

	private static void capture(Minecraft client, String name) {
		Screenshot.grab(client.gameDirectory, "viking-" + name + ".png", client.gameRenderer.mainRenderTarget(), 1, message ->
				com.yuriscat.echowarrior.EchoWarrior.LOGGER.info("Viking framebuffer {}: {}", name, message.getString()));
	}
}
