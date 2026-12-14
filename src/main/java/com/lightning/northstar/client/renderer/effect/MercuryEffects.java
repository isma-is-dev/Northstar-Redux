package com.lightning.northstar.client.renderer.effect;

import com.lightning.northstar.Northstar;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.math.Axis;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix4f;

/**
 * Mercury's sky: the shared space sky plus a visible sun.
 *
 * <p>Mercury used the plain space effect, which hides the sun and the moon because they are drawn
 * as planets. The planet has no atmosphere, so without a sun the sky reads as an empty starfield at
 * noon. This effect keeps the stars and the other planets and paints the sun as a billboard on the
 * same axis the day/night cycle uses.
 */
public class MercuryEffects extends SpaceEffects {

    /** Generated for the mod: a faceted disc, 128x128, transparent corners. */
    private static final ResourceLocation SUN = Northstar.asResource("textures/environment/sun.png");

    public MercuryEffects() {
        super(true);
    }

    @Override
    public boolean renderSky(ClientLevel level, int ticks, float partialTick, Matrix4f modelViewMatrix,
                             Camera camera, Matrix4f projectionMatrix, boolean isFoggy, Runnable skyFogSetup) {
        boolean handled = super.renderSky(level, ticks, partialTick, modelViewMatrix, camera,
                projectionMatrix, isFoggy, skyFogSetup);
        renderSun(level, partialTick, modelViewMatrix);
        return handled;
    }

    private static void renderSun(ClientLevel level, float partialTick, Matrix4f modelViewMatrix) {
        PoseStack pose = new PoseStack();
        pose.mulPose(modelViewMatrix);
        // Same axis as the planet renderer's sun, so light and disc agree.
        pose.mulPose(Axis.YP.rotationDegrees(-90f));
        pose.mulPose(Axis.XP.rotationDegrees(level.getTimeOfDay(partialTick) * 360f + 90f));
        pose.translate(0, 0, -100);
        Matrix4f matrix = pose.last().pose();

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.depthMask(false);
        RenderSystem.setShader(GameRenderer::getPositionTexShader);
        RenderSystem.setShaderTexture(0, SUN);

        float size = 15f;
        BufferBuilder buffer = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS,
                DefaultVertexFormat.POSITION_TEX);
        buffer.addVertex(matrix, -size, -size, 0).setUv(0, 1);
        buffer.addVertex(matrix, size, -size, 0).setUv(1, 1);
        buffer.addVertex(matrix, size, size, 0).setUv(1, 0);
        buffer.addVertex(matrix, -size, size, 0).setUv(0, 0);
        BufferUploader.drawWithShader(buffer.buildOrThrow());

        RenderSystem.depthMask(true);
        RenderSystem.disableBlend();
    }
}
