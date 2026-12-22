package com.yuriscat.echowarrior.client.tuner;

import com.mojang.blaze3d.systems.RenderSystem;
import org.lwjgl.glfw.GLFW;
import com.yuriscat.echowarrior.TunerVersion;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;

/** The old GUI renderer composites a baked glass mask at the active physical pixel scale. */
public final class TunerEffects {
    private static final ResourceLocation[] GLASS = { null, glassTexture(1), glassTexture(2), glassTexture(3), glassTexture(4) };
    private static ResourceLocation glassTexture(int scale) {
        return TunerVersion.id("textures/gui/tuner/glass_" + scale + ".png");
    }
    private int resolution = 1;
	enum Mode { BOTH, ORIGINAL, GLASS_ONLY, MOTION_ONLY }
	private Mode mode = Mode.BOTH;
	private long pressed;
	private float pushX, pushY;

	static long now() { return System.nanoTime() / 1_000_000L; }
	Mode mode() { return mode; }

	boolean compare(int key) {
		switch (key) {
			case GLFW.GLFW_KEY_F6 -> mode = mode == Mode.ORIGINAL ? Mode.BOTH : Mode.ORIGINAL;
			case GLFW.GLFW_KEY_F7 -> mode = Mode.GLASS_ONLY;
			case GLFW.GLFW_KEY_F8 -> mode = Mode.MOTION_ONLY;
			default -> { return false; }
		}
		steady();
		return true;
	}

	void steady() { pushX = pushY = 0; }

	void tap(int x, float force) {
		if (mode == Mode.ORIGINAL || mode == Mode.GLASS_ONLY) return;
		long time = now();
		// Fast repeat clicks can never accumulate displacement.
		if (pushY != 0 && time - pressed < 100) return;
		pressed = time;
		pushX = (1 - 2f * x / TunerCanvas.W) * .65f * force;
		pushY = force;
	}

	// One short press, one smaller rebound, then exactly still.
	static float travel(long age) {
		if (age < 0 || age >= 186) return 0;
		if (age < 35) return 1 - (1 - age / 35f) * (1 - age / 35f);
		if (age < 112) return 1 - 1.32f * smooth((age - 35) / 77f);
		return -.32f * (1 - smooth((age - 112) / 74f));
	}

	private static float smooth(float t) { return t * t * (3 - 2 * t); }

	void move(GuiGraphics g, long time, int guiScale, float scale, float strength) {
		resolution = Math.max(1, Math.min(4, Math.round(scale * guiScale)));
		if (pushY == 0) return;
		long age = time - pressed;
		if (age >= 186) { steady(); return; }
		float pixels = travel(age) * Math.min(4, guiScale * scale) * strength;
		// Snap the entire plate and its text to physical pixels, even with Ctrl + wheel zoom.
		g.pose().translate(Math.round(pushX * pixels) / (float)guiScale, Math.round(pushY * pixels) / (float)guiScale, 0);
	}

	void glass(GuiGraphics g, float strength) {
		if (mode == Mode.ORIGINAL || mode == Mode.MOTION_ONLY || strength <= 0) return;
        g.flush();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        g.setColor(1, 1, 1, strength);
        g.blit(GLASS[resolution], 8, 10, 0, 0, 401, 190, 401, 190);
        g.setColor(1, 1, 1, 1);
    }
}
