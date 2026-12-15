package com.lightning.northstar.client.renderer.effect;

import com.lightning.northstar.content.NorthstarGameRules;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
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
 * appear in deterministic time slots. Events are placed in the local horizon frame (world +Y is up)
 * so they are always visible in the night sky, including at midnight when the celestial star map
 * has rotated upside down.
 *
 * <p>The {@code northstarSkyEventFrequency} game rule scales how often they appear: 0 disables all
 * events, 1 is the normal rate and values up to 10 multiply the rate (and the number of comets).
 */
public final class NightSky {

    private static final float RADIUS = 90f;
    private static final int SHOOTING_SLOT = 32;
    private static final int METEOR_SLOT = 220;
    private static final float SHOOTING_MAX_DURATION = 28f;
    private static final float METEOR_MAX_DURATION = 54f;

    private NightSky() {
    }

    /** Called from the sky renderers; does nothing during the day. */
    public static void render(ClientLevel level, float partialTick, Matrix4f modelViewMatrix) {
        // getSkyDarken is 1.0 at noon and 0.2 at midnight: night is the low end of the range.
        float night = Mth.clamp((0.55f - level.getSkyDarken(partialTick)) / 0.25f, 0f, 1f);
        if (night <= 0f) {
            return;
        }

        int frequency = Mth.clamp(
                level.getGameRules().getInt(NorthstarGameRules.SKY_EVENT_FREQUENCY),
                NorthstarGameRules.SKY_EVENT_FREQUENCY_MIN,
                NorthstarGameRules.SKY_EVENT_FREQUENCY_MAX);
        if (frequency <= 0) {
            return;
        }

        // Events live in the local horizon frame (world +Y = up): unlike the celestial star map,
        // they must stay visible during the night instead of following the sun below the horizon.
        PoseStack pose = new PoseStack();
        pose.mulPose(modelViewMatrix);
        Matrix4f m = pose.last().pose();

        float now = level.getDayTime() + partialTick;

        RenderSystem.enableBlend();
        RenderSystem.blendFuncSeparate(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE,
                GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ONE);
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);

        BufferBuilder bb = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        renderComets(level, partialTick, m, bb, night, frequency);
        renderShootingStars(now, m, bb, night, frequency);
        renderMeteors(now, m, bb, night, frequency);

        MeshData mesh = bb.build();
        if (mesh != null) {
            BufferUploader.drawWithShader(mesh);
        }

        RenderSystem.enableCull();
        RenderSystem.defaultBlendFunc();
        RenderSystem.depthMask(true);
        RenderSystem.disableBlend();
    }

    private static void renderComets(ClientLevel level, float partialTick, Matrix4f m, BufferBuilder bb, float night, int frequency) {
        long day = Math.floorDiv(level.getDayTime(), 24000L);
        float tod = level.getTimeOfDay(partialTick);
        float progress = Mth.clamp((tod - 0.25f) / 0.5f, 0f, 1f);
        int candidates = 2 * frequency;
        for (int i = 0; i < candidates; i++) {
            Random rnd = new Random(day * 7919L + i * 104729L + 17L);
            if (rnd.nextFloat() > 0.75f) {
                continue;
            }
            float az = rnd.nextFloat() * Mth.TWO_PI;
            float el = 0.35f + rnd.nextFloat() * 0.55f;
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

    private static void renderShootingStars(float now, Matrix4f m, BufferBuilder bb, float night, int frequency) {
        float slotLength = (float) SHOOTING_SLOT / frequency;
        int slot = Mth.floor(now / slotLength);
        int lookback = Mth.ceil(SHOOTING_MAX_DURATION / slotLength) + 1;
        for (int k = slot; k >= slot - lookback; k--) {
            Random rnd = new Random(k * 341873128712L + 0x5DEECE66DL);
            if (rnd.nextFloat() > 0.7f) {
                continue;
            }
            float start = (k + rnd.nextFloat() * 0.75f) * slotLength;
            float duration = 14f + rnd.nextFloat() * 14f;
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

    private static void renderMeteors(float now, Matrix4f m, BufferBuilder bb, float night, int frequency) {
        float slotLength = (float) METEOR_SLOT / frequency;
        int slot = Mth.floor(now / slotLength);
        int lookback = Mth.ceil(METEOR_MAX_DURATION / slotLength) + 1;
        for (int k = slot; k >= slot - lookback; k--) {
            Random rnd = new Random(k * 918273645L + 99L);
            if (rnd.nextFloat() > 0.55f) {
                continue;
            }
            float start = (k + rnd.nextFloat() * 0.7f) * slotLength;
            float duration = 34f + rnd.nextFloat() * 20f;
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
