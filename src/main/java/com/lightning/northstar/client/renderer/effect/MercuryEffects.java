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
 * The mod's sun, shared by the planets that show one.
 *
 * <p>The space effect hides the sun and the moon because the planet renderer draws them as bodies.
 * Mercury and Mars have no sky glow worth speaking of, so the disc is drawn here on the same axis
 * the day/night cycle uses. Venus reuses it under its haze.
 */
public class MercuryEffects extends SpaceEffects {

    /** Generated for the mod: a faceted disc, 128x128, transparent corners. */
    private static final ResourceLocation SUN = Northstar.asResource("textures/environment/sun.png");

    /** Mercury: deliberately huge, the black sky makes it the only landmark. */
    public static final float MERCURY_SIZE = 60f;
    /** Mars: smaller than Earth's sun (the vanilla disc is 30 units wide, this is 20). */
    public static final float MARS_SIZE = 10f;
    /** Venus: the same disc as Mercury, seen through the sulfuric haze. */
    public static final float VENUS_SIZE = 60f;

    public MercuryEffects() {
        super(true);
    }

    @Override
    public boolean renderSky(ClientLevel level, int ticks, float partialTick, Matrix4f modelViewMatrix,
                             Camera camera, Matrix4f projectionMatrix, boolean isFoggy, Runnable skyFogSetup) {
        boolean handled = super.renderSky(level, ticks, partialTick, modelViewMatrix, camera,
                projectionMatrix, isFoggy, skyFogSetup);
        renderSun(level, partialTick, modelViewMatrix, MERCURY_SIZE, 1.0f);
        return handled;
    }

    /** Draws the sun billboard on the same axis the planet renderer uses for the sun. */
    public static void renderSun(ClientLevel level, float partialTick, Matrix4f modelViewMatrix,
                                 float size, float alpha) {
        PoseStack pose = new PoseStack();
        pose.mulPose(modelViewMatrix);
        pose.mulPose(Axis.YP.rotationDegrees(-90f));
        pose.mulPose(Axis.XP.rotationDegrees(level.getTimeOfDay(partialTick) * 360f + 90f));
        pose.translate(0, 0, -100);
        Matrix4f matrix = pose.last().pose();

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.depthMask(false);
        RenderSystem.setShader(GameRenderer::getPositionTexShader);
        RenderSystem.setShaderTexture(0, SUN);
        RenderSystem.setShaderColor(1f, 1f, 1f, alpha);

        BufferBuilder buffer = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS,
                DefaultVertexFormat.POSITION_TEX);
        buffer.addVertex(matrix, -size, -size, 0).setUv(0, 1);
        buffer.addVertex(matrix, size, -size, 0).setUv(1, 1);
        buffer.addVertex(matrix, size, size, 0).setUv(1, 0);
        buffer.addVertex(matrix, -size, size, 0).setUv(0, 0);
        BufferUploader.drawWithShader(buffer.buildOrThrow());

        RenderSystem.setShaderColor(1f, 1f, 1f, 1f);
        RenderSystem.depthMask(true);
        RenderSystem.disableBlend();
    }
}
