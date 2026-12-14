package com.lightning.northstar.client.renderer.effect;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.math.Axis;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.Random;

/**
 * Night-sky events shared by every Northstar sky: comets, shooting stars and meteors.
 *
 * <p>Everything is a pure function of game time and seeds, so no block entity or packet is needed:
 * a given night always shows the same comets drifting slowly, while shooting stars and meteors
 * appear in deterministic time slots. The events are drawn additively on the same celestial frame
 * the stars use, so they set and rise with the rest of the sky.
 */
public final class NightSky {

    private static final float RADIUS = 90f;
    private static final int SHOOTING_SLOT = 70;
    private static final int METEOR_SLOT = 520;

    private NightSky() {
    }

    /** Called from the sky renderers; does nothing during the day. */
    public static void render(ClientLevel level, float partialTick, Matrix4f modelViewMatrix) {
        float night = Mth.clamp((level.getSkyDarken(partialTick) - 0.45f) / 0.35f, 0f, 1f);
        if (night <= 0f) {
            return;
        }

        PoseStack pose = new PoseStack();
        pose.mulPose(modelViewMatrix);
        pose.mulPose(Axis.YP.rotationDegrees(-90f));
        pose.mulPose(Axis.XP.rotationDegrees(level.getTimeOfDay(partialTick) * 360f));
        Matrix4f m = pose.last().pose();

        float now = level.getDayTime() + partialTick;

        RenderSystem.enableBlend();
        RenderSystem.blendFuncSeparate(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE,
                GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ONE);
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);

        BufferBuilder bb = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        renderComets(level, partialTick, m, bb, night);
        renderShootingStars(now, m, bb, night);
        renderMeteors(now, m, bb, night);

        MeshData mesh = bb.build();
        if (mesh != null) {
            BufferUploader.drawWithShader(mesh);
        }

        RenderSystem.enableCull();
        RenderSystem.defaultBlendFunc();
        RenderSystem.depthMask(true);
        RenderSystem.disableBlend();
    }

    private static void renderComets(ClientLevel level, float partialTick, Matrix4f m, BufferBuilder bb, float night) {
        long day = Math.floorDiv(level.getDayTime(), 24000L);
        float tod = level.getTimeOfDay(partialTick);
        float progress = Mth.clamp((tod - 0.25f) / 0.5f, 0f, 1f);
        for (int i = 0; i < 2; i++) {
            Random rnd = new Random(day * 7919L + i * 104729L + 17L);
            if (rnd.nextFloat() > 0.65f) {
                continue;
            }
            float az = rnd.nextFloat() * Mth.TWO_PI;
            float el = 0.45f + rnd.nextFloat() * 0.6f;
            float drift = (rnd.nextFloat() * 0.25f + 0.1f) * (rnd.nextBoolean() ? 1f : -1f);
            az += progress * drift;

            Vector3f nucleusDir = direction(az, el);
            Vector3f nucleus = new Vector3f(nucleusDir).mul(RADIUS);
            Vector3f tailDir = direction(az + 0.12f, Math.min(1.45f, el + 0.48f));
            Vector3f tailFar = new Vector3f(nucleusDir).lerp(tailDir, 0.45f).normalize().mul(RADIUS);

            float pulse = 0.85f + 0.15f * Mth.sin(tod * 240f + i);
            float a = night * pulse;
            streak(bb, m, tailFar, nucleus, 0f, 4.2f, 0.55f, 0.72f, 1f, 0f, 0.70f, 0.84f, 1f, a * 0.30f);
            streak(bb, m, tailFar, nucleus, 0f, 1.8f, 0.75f, 0.86f, 1f, 0f, 0.88f, 0.94f, 1f, a * 0.55f);
            Vector3f behind = new Vector3f(nucleusDir).lerp(tailDir, 0.012f).normalize().mul(RADIUS);
            streak(bb, m, behind, nucleus, 0.9f, 1.6f, 0.95f, 0.98f, 1f, a * 0.4f, 1f, 1f, 1f, a);
        }
    }

    private static void renderShootingStars(float now, Matrix4f m, BufferBuilder bb, float night) {
        int slot = Mth.floor(now / SHOOTING_SLOT);
        for (int k = slot; k >= slot - 2; k--) {
            Random rnd = new Random(k * 341873128712L + 0x5DEECE66DL);
            if (rnd.nextFloat() > 0.55f) {
                continue;
            }
            float start = k * SHOOTING_SLOT + rnd.nextFloat() * (SHOOTING_SLOT - 24f);
            float duration = 10f + rnd.nextFloat() * 12f;
            float age = now - start;
            if (age < 0f || age > duration) {
                continue;
            }
            float p = age / duration;
            Vector3f startPos = direction(rnd.nextFloat() * Mth.TWO_PI, 0.25f + rnd.nextFloat() * 0.95f);
            Vector3f dir = new Vector3f(rnd.nextFloat() - 0.5f, -0.08f - rnd.nextFloat() * 0.22f,
                    rnd.nextFloat() - 0.5f).normalize();
            float travel = 0.35f + rnd.nextFloat() * 0.35f;
            Vector3f head = new Vector3f(startPos).add(new Vector3f(dir).mul(travel * p))
                    .normalize().mul(RADIUS);
            Vector3f tail = new Vector3f(startPos).add(new Vector3f(dir).mul(travel * Math.max(0f, p - 0.28f)))
                    .normalize().mul(RADIUS);
            float fade = (float) Math.sin(p * Math.PI);
            float a = night * fade;
            streak(bb, m, tail, head, 0.02f, 0.35f, 0.75f, 0.85f, 1f, 0f, 0.92f, 0.96f, 1f, a * 0.9f);
            streak(bb, m, tail, head, 0f, 0.16f, 1f, 1f, 1f, 0f, 1f, 1f, 1f, a);
        }
    }

    private static void renderMeteors(float now, Matrix4f m, BufferBuilder bb, float night) {
        int slot = Mth.floor(now / METEOR_SLOT);
        for (int k = slot; k >= slot - 1; k--) {
            Random rnd = new Random(k * 918273645L + 99L);
            if (rnd.nextFloat() > 0.4f) {
                continue;
            }
            float start = k * METEOR_SLOT + rnd.nextFloat() * (METEOR_SLOT - 60f);
            float duration = 26f + rnd.nextFloat() * 18f;
            float age = now - start;
            if (age < 0f || age > duration) {
                continue;
            }
            float p = age / duration;
            Vector3f startPos = direction(rnd.nextFloat() * Mth.TWO_PI, 0.35f + rnd.nextFloat() * 0.85f);
            Vector3f dir = new Vector3f(rnd.nextFloat() - 0.5f, -0.05f - rnd.nextFloat() * 0.18f,
                    rnd.nextFloat() - 0.5f).normalize();
            float travel = 0.45f + rnd.nextFloat() * 0.25f;
            Vector3f head = new Vector3f(startPos).add(new Vector3f(dir).mul(travel * p))
                    .normalize().mul(RADIUS);
            Vector3f tail = new Vector3f(startPos).add(new Vector3f(dir).mul(travel * Math.max(0f, p - 0.30f)))
                    .normalize().mul(RADIUS);
            float fade = (float) Math.sin(Math.min(1f, p * 1.15f) * Math.PI);
            float a = night * fade;
            streak(bb, m, tail, head, 0f, 0.9f, 1f, 0.55f, 0.2f, 0f, 1f, 0.85f, 0.6f, a * 0.55f);
            streak(bb, m, tail, head, 0f, 0.35f, 1f, 0.75f, 0.4f, 0f, 1f, 0.97f, 0.9f, a);
        }
    }

    private static Vector3f direction(float az, float el) {
        float ce = Mth.cos(el);
        return new Vector3f(ce * Mth.cos(az), Mth.sin(el), ce * Mth.sin(az));
    }

    /** One tapered glowing streak from tail (transparent) to head (bright). */
    private static void streak(BufferBuilder bb, Matrix4f m, Vector3f tail, Vector3f head,
                               float tailWidth, float headWidth,
                               float tr, float tg, float tb, float ta,
                               float hr, float hg, float hb, float ha) {
        Vector3f axis = new Vector3f(head).sub(tail);
        if (axis.lengthSquared() < 1e-6f) {
            return;
        }
        axis.normalize();
        Vector3f side = new Vector3f(head).cross(axis);
        if (side.lengthSquared() < 1e-6f) {
            return;
        }
        side.normalize();
        Vector3f tA = new Vector3f(side).mul(-tailWidth).add(tail);
        Vector3f tB = new Vector3f(side).mul(tailWidth).add(tail);
        Vector3f hA = new Vector3f(side).mul(-headWidth).add(head);
        Vector3f hB = new Vector3f(side).mul(headWidth).add(head);
        bb.addVertex(m, tA.x, tA.y, tA.z).setColor(tr, tg, tb, ta);
        bb.addVertex(m, tB.x, tB.y, tB.z).setColor(tr, tg, tb, ta);
        bb.addVertex(m, hB.x, hB.y, hB.z).setColor(hr, hg, hb, ha);
        bb.addVertex(m, hA.x, hA.y, hA.z).setColor(hr, hg, hb, ha);
    }
}
