package com.yuriscat.echowarrior.client.tuner;

import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import net.minecraft.client.renderer.BindGroupLayouts;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.yuriscat.echowarrior.EchoWarrior;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;
import com.mojang.blaze3d.platform.InputConstants;

/** Screen-local trial. No camera transform, framebuffer copy or changes to the input coordinates. */
public final class TunerEffects {
	public static final RenderPipeline GLASS = RenderPipeline.builder()
			.withLocation(EchoWarrior.id("pipeline/tuner_glass"))
			.withVertexShader("core/position_tex_color")
			.withFragmentShader(EchoWarrior.id("core/tuner_glass"))
			.withBindGroupLayout(BindGroupLayouts.GLOBALS)
			.withBindGroupLayout(BindGroupLayouts.PROJECTION)
			.withBindGroupLayout(BindGroupLayouts.DYNAMIC_TRANSFORMS)
			.withBindGroupLayout(BindGroupLayouts.SAMPLER0)
			.withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT_PREMULTIPLIED_ALPHA))
			.withVertexBinding(0, DefaultVertexFormat.POSITION_TEX_COLOR)
			.withPrimitiveTopology(PrimitiveTopology.QUADS)
			.build();
	private static final Identifier PLATE = EchoWarrior.id("textures/gui/tuner/plate.png");
	enum Mode { BOTH, ORIGINAL, GLASS_ONLY, MOTION_ONLY }
	private Mode mode = Mode.BOTH;
	private long pressed;
	private float pushX, pushY;

	static long now() { return System.nanoTime() / 1_000_000L; }
	Mode mode() { return mode; }

	boolean compare(int key) {
		switch (key) {
			case InputConstants.KEY_F6 -> mode = mode == Mode.ORIGINAL ? Mode.BOTH : Mode.ORIGINAL;
			case InputConstants.KEY_F7 -> mode = Mode.GLASS_ONLY;
			case InputConstants.KEY_F8 -> mode = Mode.MOTION_ONLY;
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

	void move(GuiGraphicsExtractor g, long time, int guiScale, float scale, float strength) {
		if (pushY == 0) return;
		long age = time - pressed;
		if (age >= 186) { steady(); return; }
		float pixels = travel(age) * Math.min(4, guiScale * scale) * strength;
		// Snap the entire plate and its text to physical pixels, even with Ctrl + wheel zoom.
		g.pose().translate(Math.round(pushX * pixels) / (float)guiScale, Math.round(pushY * pixels) / (float)guiScale);
	}

	void glass(GuiGraphicsExtractor g, float strength) {
		if (mode == Mode.ORIGINAL || mode == Mode.MOTION_ONLY || strength <= 0) return;
		g.nextStratum();
		// Artist's glass bounds, exclusive of the metal lip and all seven physical controls.
		g.blit(GLASS, PLATE, 8, 10, 8, 10, 401, 190, TunerCanvas.W, TunerCanvas.H, Math.round(strength * 255) << 24);
	}
}
