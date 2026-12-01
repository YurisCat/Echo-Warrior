package com.yuriscat.echowarrior.compat.client;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.util.Mth;
import org.joml.Quaternionf;
import org.joml.Vector3f;

abstract class VikingQuadParticle1201 extends TextureSheetParticle {
    protected VikingQuadParticle1201(ClientLevel level, double x,double y,double z) { super(level,x,y,z); }
    protected void renderRotatedQuad(VertexConsumer out, Camera camera, Quaternionf rotation, float partial) {
        var origin = camera.getPosition();
        renderRotatedQuad(out, rotation, (float)(Mth.lerp(partial,xo,x)-origin.x), (float)(Mth.lerp(partial,yo,y)-origin.y), (float)(Mth.lerp(partial,zo,z)-origin.z), partial);
    }
    protected void renderRotatedQuad(VertexConsumer out, Quaternionf rotation, float dx, float dy, float dz,float partial) {
        vertex(out,rotation,-1,-1, dx,dy,dz,getU1(),getV1(),partial); vertex(out,rotation,-1,1, dx,dy,dz,getU1(),getV0(),partial);
        vertex(out,rotation,1,1, dx,dy,dz,getU0(),getV0(),partial); vertex(out,rotation,1,-1, dx,dy,dz,getU0(),getV1(),partial);
    }
    private void vertex(VertexConsumer out, Quaternionf rot, float x, float y, float dx, float dy, float dz, float u,float v,float partial) {
        Vector3f corner = new Vector3f(x,y,0).rotate(rot).mul(getQuadSize(partial)).add(dx,dy,dz);
        out.vertex(corner.x,corner.y,corner.z).uv(u,v).color(rCol,gCol,bCol,alpha).uv2(getLightColor(partial)).endVertex();
    }
}
