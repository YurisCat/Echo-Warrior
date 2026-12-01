package com.yuriscat.echowarrior.compat.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.yuriscat.echowarrior.compat.entity.VikingBerserkerEchoEntity1201;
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

public final class VikingBerserkerRenderer1201 extends GeoEntityRenderer<VikingBerserkerEchoEntity1201> {
    private final VikingAxeSweepLayer1201 sweep = new VikingAxeSweepLayer1201();
    private record Eye(long tick, Vec3 position) {}
    private final Map<VikingBerserkerEchoEntity1201, Eye[]> traces = new WeakHashMap<>();
    public VikingBerserkerRenderer1201(EntityRendererProvider.Context context) {
        super(context, new VikingBerserkerModel1201());
        shadowRadius = 0.45F;
    }

    @Override public void renderRecursively(PoseStack pose, VikingBerserkerEchoEntity1201 echo, GeoBone bone, RenderType type,
            MultiBufferSource buffers, VertexConsumer vertices, boolean repeat, float partial, int light, int overlay, float red, float green, float blue, float alpha) {
        int eye = switch (bone.getName()) { case "Eyes_Left_Glow" -> 0; case "Eyes_Right_Glow" -> 1; default -> -1; };
        if (eye >= 0 || bone.getName().equals("Body")) bone.setTrackingMatrices(true);
        super.renderRecursively(pose, echo, bone, type, buffers, vertices, repeat, partial, light, overlay, red, green, blue, alpha);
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
        int steps = net.minecraft.util.Mth.clamp((int)Math.ceil(start.distanceTo(point) / 0.045), 1, 8);
        for (int i = 1; i <= steps; i++) {
            Vec3 pos = start.lerp(point, (double)i / steps);
            var spark = client.particleEngine.createParticle(ParticleTypes.GLOW, pos.x, pos.y, pos.z, 0, 0, 0);
            if (spark != null) { spark.setColor(1.0F, 0.055F, 0.08F); spark.setParticleSpeed(0, 0, 0); spark.scale(0.32F); spark.setLifetime(4); }
        }
    }

    @Override public void renderFinal(PoseStack pose, VikingBerserkerEchoEntity1201 echo,
            software.bernie.geckolib.cache.object.BakedGeoModel model, MultiBufferSource buffers, VertexConsumer vertices,
            float partial, int light, int overlay, float red, float green, float blue, float alpha) {
        super.renderFinal(pose, echo, model, buffers, vertices, partial, light, overlay, red, green, blue, alpha);
        if (!echo.isInvisible() && echo.level().getEntity(echo.getId()) == echo) {
            var controller = echo.getAnimatableInstanceCache().<VikingBerserkerEchoEntity1201>getManagerForId(getInstanceId(echo)).getAnimationControllers().get("action");
            if (controller instanceof VikingBerserkerEchoEntity1201.ActionController action) sweep.draw(action, model, modelRenderTranslations, buffers);
        }
    }
}
