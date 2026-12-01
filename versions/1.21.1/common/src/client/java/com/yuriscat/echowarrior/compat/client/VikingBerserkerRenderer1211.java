package com.yuriscat.echowarrior.compat.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.yuriscat.echowarrior.compat.entity.VikingBerserkerEchoEntity1211;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

import java.util.Map;
import java.util.WeakHashMap;

public final class VikingBerserkerRenderer1211 extends GeoEntityRenderer<VikingBerserkerEchoEntity1211> {
    private final VikingAxeSweepLayer1211 sweep = new VikingAxeSweepLayer1211();
    private record Eye(long tick, Vec3 position) {}
    private final Map<VikingBerserkerEchoEntity1211, Eye[]> traces = new WeakHashMap<>();
    public VikingBerserkerRenderer1211(EntityRendererProvider.Context context) {
        super(context, new VikingBerserkerModel1211());
        shadowRadius = 0.45F;
    }

    @Override public void renderRecursively(PoseStack pose, VikingBerserkerEchoEntity1211 echo, GeoBone bone, RenderType type,
            MultiBufferSource buffers, VertexConsumer vertices, boolean repeat, float partial, int light, int overlay, int color) {
        int eye = switch (bone.getName()) { case "Eyes_Left_Glow" -> 0; case "Eyes_Right_Glow" -> 1; default -> -1; };
        if (eye >= 0 || bone.getName().equals("Body")) bone.setTrackingMatrices(true);
        super.renderRecursively(pose, echo, bone, type, buffers, vertices, repeat, partial, light, overlay, color);
        if (eye < 0 || repeat || !echo.enraged() || echo.isInvisible()) return;
        var client = Minecraft.getInstance();
        if (client.isPaused() || echo.level().getEntity(echo.getId()) != echo) return;
        var xyz = bone.getWorldPosition();
        var point = new Vec3(xyz.x, xyz.y, xyz.z);
        if (client.gameRenderer.getMainCamera().getPosition().distanceToSqr(point) > 1024) return;
        var eyes = traces.computeIfAbsent(echo, ignored -> new Eye[2]);
        var prev = eyes[eye];
        long now = echo.level().getGameTime();
        if (prev != null && prev.tick == now) return;
        Vec3 start = prev != null && prev.tick == now - 1 && prev.position.distanceToSqr(point) <= 2.25 ? prev.position : point;
        eyes[eye] = new Eye(now, point);
        int steps = Math.clamp((int)Math.ceil(start.distanceTo(point) / 0.045), 1, 8);
        for (int i = 1; i <= steps; i++) {
            Vec3 pos = start.lerp(point, (double)i / steps);
            var spark = client.particleEngine.createParticle(ParticleTypes.GLOW, pos.x, pos.y, pos.z, 0, 0, 0);
            if (spark != null) { spark.setColor(1.0F, 0.055F, 0.08F); spark.setParticleSpeed(0, 0, 0); spark.scale(0.32F); spark.setLifetime(4); }
        }
    }

    @Override public void renderFinal(PoseStack pose, VikingBerserkerEchoEntity1211 echo,
            software.bernie.geckolib.cache.object.BakedGeoModel model, MultiBufferSource buffers, VertexConsumer vertices,
            float partial, int light, int overlay, int color) {
        super.renderFinal(pose, echo, model, buffers, vertices, partial, light, overlay, color);
        if (!echo.isInvisible() && echo.level().getEntity(echo.getId()) == echo) {
            var controller = echo.getAnimatableInstanceCache().<VikingBerserkerEchoEntity1211>getManagerForId(getInstanceId(echo)).getAnimationControllers().get("action");
            if (controller instanceof VikingBerserkerEchoEntity1211.ActionController action) sweep.draw(action, model, modelRenderTranslations, buffers);
        }
    }
}
