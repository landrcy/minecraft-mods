package dev.nullaperture.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.nullaperture.entity.NullApertureStrikeEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;

/**
 * Pure-Voxel World-Space Cinema VFX Renderer (Option 2: 100% Voxelized / Pixel-Aligned VFX).
 * Renders:
 * - Stepped voxel containment prism beams connecting the 3 drop-pylons & feeding the hovering core
 * - Counter-rotating quantized voxel Null Aperture core (dark void cube + cyan/amber lattice shells)
 * - Expanding stepped voxel shockwave ring racing outward at 64 blocks/sec
 * - Towering clustered voxel fallout dust blocks over the crater
 */
public final class VoxelVfxRenderer {
    private VoxelVfxRenderer() {}

    public static void onRenderLevelStage(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) return;

        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;

        Vec3 cam = event.getCamera().getPosition();
        PoseStack pose = event.getPoseStack();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        float partialTick = event.getPartialTick().getGameTimeDeltaPartialTick(true);

        pose.pushPose();
        pose.translate(-cam.x, -cam.y, -cam.z);

        VertexConsumer vc = buffers.getBuffer(RenderType.debugQuads());

        for (Entity entity : mc.level.entitiesForRendering()) {
            if (entity instanceof NullApertureStrikeEntity strike) {
                renderStrikeVoxels(pose, vc, strike, partialTick);
            }
        }

        // Render expanding stepped voxel shockwave rings!
        for (ClientStrikeDirector.ShockwaveRing ring : ClientStrikeDirector.getShockwaves()) {
            renderShockwaveRing(pose, vc, ring, partialTick);
        }

        pose.popPose();
        buffers.endBatch(RenderType.debugQuads());
    }

    private static void renderStrikeVoxels(PoseStack pose, VertexConsumer vc, NullApertureStrikeEntity strike, float pt) {
        int t = strike.getStrikeTick();
        float tf = t + pt;
        Vec3 core = strike.getCorePos();

        // 1. Stepped Voxel Containment Prism Beams (ticks 48..230)
        if (t >= 48 && t < NullApertureStrikeEntity.VACUUM_START) {
            float ramp = Math.min(1.0f, (tf - 48.0f) / 28.0f);
            float pulse = 0.85f + 0.15f * (float) Math.sin(tf * 0.45f);
            Vec3 p0 = strike.getPylonCornerTip(0);
            Vec3 p1 = strike.getPylonCornerTip(1);
            Vec3 p2 = strike.getPylonCornerTip(2);

            // Outer equilateral triangle containment fence (quantized stepped voxel cubes!)
            drawVoxelBeam(pose, vc, p0, p1, 0.34f * ramp, 0.22f, 0.84f, 0.96f, 0.78f * ramp * pulse, 1.35f);
            drawVoxelBeam(pose, vc, p1, p2, 0.34f * ramp, 0.22f, 0.84f, 0.96f, 0.78f * ramp * pulse, 1.35f);
            drawVoxelBeam(pose, vc, p2, p0, 0.34f * ramp, 0.22f, 0.84f, 0.96f, 0.78f * ramp * pulse, 1.35f);

            // Feed beams from each pylon crown straight into the hovering Null Aperture Core
            drawVoxelBeam(pose, vc, p0, core, 0.42f * ramp, 0.88f, 0.98f, 1.0f, 0.88f * ramp, 1.15f);
            drawVoxelBeam(pose, vc, p1, core, 0.42f * ramp, 0.88f, 0.98f, 1.0f, 0.88f * ramp, 1.15f);
            drawVoxelBeam(pose, vc, p2, core, 0.42f * ramp, 0.88f, 0.98f, 1.0f, 0.88f * ramp, 1.15f);
        }

        // 2. Quantized Voxel Null Aperture Core (ticks 52..276)
        if (t >= 52 && t <= NullApertureStrikeEntity.DETONATION_TICK) {
            float coreScale;
            if (t < NullApertureStrikeEntity.VACUUM_START) {
                float grow = Math.min(1.0f, (tf - 52.0f) / 50.0f);
                coreScale = 1.2f + grow * 2.4f + 0.18f * (float) Math.sin(tf * 0.35f);
            } else {
                // Act 3 Dead Silence: violently compresses into a hyper-dense 0.6-block dark singularity!
                float vacFrac = Math.min(1.0f, (tf - NullApertureStrikeEntity.VACUUM_START) / 44.0f);
                coreScale = 3.6f * (1.0f - vacFrac * 0.82f);
            }

            // Inner stepped pitch-black void core (3 overlapping axis-aligned boxes forming a chunky voxel octahedron)
            drawVoxelOctahedron(pose, vc, core, coreScale, 0.03f, 0.04f, 0.07f, 0.96f);

            // Outer orbiting quantized cyan & amber voxel lattice cubes (stepped snap rotation!)
            int ringCubes = 12;
            float orbitR = coreScale * 1.48f;
            float snappedAngle = Math.round(tf * 0.14f * 4.0f) / 4.0f;
            for (int i = 0; i < ringCubes; i++) {
                double a = snappedAngle + (i / (double) ringCubes) * Math.PI * 2.0;
                double ox = Math.cos(a) * orbitR;
                double oz = Math.sin(a) * orbitR;
                double oy = Math.sin(a * 2.0 + snappedAngle) * (coreScale * 0.42f);
                float sz = (t >= NullApertureStrikeEntity.VACUUM_START) ? 0.35f : 0.55f;
                boolean amber = (i % 3 == 0);
                drawCube(pose, vc,
                        core.x + ox, core.y + oy, core.z + oz, sz,
                        amber ? 0.96f : 0.30f, amber ? 0.62f : 0.88f, amber ? 0.14f : 0.98f, 0.90f);
            }

            // Crisp thin white-cyan equatorial voxel ring during final second before collapse
            if (t >= NullApertureStrikeEntity.DETONATION_TICK - 18) {
                float flashScale = 1.0f + (tf - (NullApertureStrikeEntity.DETONATION_TICK - 18)) * 0.12f;
                drawCube(pose, vc, core.x, core.y, core.z, coreScale * 1.15f * flashScale, 0.86f, 0.98f, 1.0f, 0.72f);
            }
        }

        // 3. Towering Stepped Voxel Fallout Plume Columns (ticks 278..520)
        if (t > NullApertureStrikeEntity.DETONATION_TICK && t < 520) {
            float elapsed = tf - NullApertureStrikeEntity.DETONATION_TICK;
            float fade = Math.max(0.0f, 1.0f - elapsed / 245.0f);
            int plumeCount = 26;
            for (int i = 0; i < plumeCount; i++) {
                double seedAngle = i * 2.39996323;
                double ringDist = 4.0 + ((i % 7) * 2.8) + elapsed * (0.08 + (i % 4) * 0.02);
                double px = Math.floor(strike.getX() + Math.cos(seedAngle) * ringDist);
                double pz = Math.floor(strike.getZ() + Math.sin(seedAngle) * ringDist);
                double rise = (elapsed * (0.09 + (i % 3) * 0.03)) % 22.0;
                double py = Math.floor(strike.getY() - 1.0 + rise);
                float size = (1.6f + (i % 3) * 0.75f) * (0.65f + 0.35f * fade);
                float shade = 0.24f + (i % 4) * 0.07f;
                drawCube(pose, vc, px, py, pz, size, shade, shade * 1.02f, shade * 1.08f, 0.62f * fade);
            }
        }
    }

    private static void renderShockwaveRing(PoseStack pose, VertexConsumer vc, ClientStrikeDirector.ShockwaveRing ring, float pt) {
        float r = ring.radius + (float) (ClientStrikeDirector.SHOCKWAVE_SPEED_BPT * pt);
        float alpha = Math.max(0.0f, 1.0f - (ring.age + pt) / (float) ring.maxAge);
        if (alpha <= 0.02f || r < 1.0f) return;

        // Quantized voxel ring segments expanding across the world
        int segments = Math.min(96, Math.max(24, (int) (r * 1.35f)));
        float cubeSize = Math.min(2.4f, 0.75f + r * 0.015f);
        for (int i = 0; i < segments; i++) {
            double a = (i / (double) segments) * Math.PI * 2.0;
            // Snap to 0.5-block voxel grid for razor-crisp pixel-aligned shockwave look!
            double vx = Math.round((ring.origin.x + Math.cos(a) * r) * 2.0) * 0.5;
            double vz = Math.round((ring.origin.z + Math.sin(a) * r) * 2.0) * 0.5;
            double vy = ring.origin.y - 4.0;

            // Main bright cyan-white voxel pressure front
            drawCube(pose, vc, vx, vy, vz, cubeSize, 0.72f, 0.96f, 1.0f, 0.78f * alpha);
            // Trailing dark ash voxel wall just behind the pressure front
            double tx = Math.round((ring.origin.x + Math.cos(a) * Math.max(0.5, r - 2.2)) * 2.0) * 0.5;
            double tz = Math.round((ring.origin.z + Math.sin(a) * Math.max(0.5, r - 2.2)) * 2.0) * 0.5;
            drawCube(pose, vc, tx, vy - 1.0, tz, cubeSize * 1.15f, 0.18f, 0.22f, 0.28f, 0.52f * alpha);
        }
    }

    private static void drawVoxelBeam(PoseStack pose, VertexConsumer vc, Vec3 a, Vec3 b,
                                      float size, float r, float g, float bl, float alpha, float step) {
        double len = a.distanceTo(b);
        int count = Math.max(2, (int) (len / step));
        for (int i = 0; i <= count; i++) {
            double f = i / (double) count;
            double x = Math.round((a.x + (b.x - a.x) * f) * 4.0) * 0.25;
            double y = Math.round((a.y + (b.y - a.y) * f) * 4.0) * 0.25;
            double z = Math.round((a.z + (b.z - a.z) * f) * 4.0) * 0.25;
            drawCube(pose, vc, x, y, z, size, r, g, bl, alpha);
        }
    }

    private static void drawVoxelOctahedron(PoseStack pose, VertexConsumer vc, Vec3 c,
                                            float s, float r, float g, float b, float a) {
        drawBox(pose, vc, c.x - s, c.y - s * 0.5, c.z - s * 0.5, c.x + s, c.y + s * 0.5, c.z + s * 0.5, r, g, b, a);
        drawBox(pose, vc, c.x - s * 0.5, c.y - s, c.z - s * 0.5, c.x + s * 0.5, c.y + s, c.z + s * 0.5, r, g, b, a);
        drawBox(pose, vc, c.x - s * 0.5, c.y - s * 0.5, c.z - s, c.x + s * 0.5, c.y + s * 0.5, c.z + s, r, g, b, a);
        drawBox(pose, vc, c.x - s * 0.72, c.y - s * 0.72, c.z - s * 0.72, c.x + s * 0.72, c.y + s * 0.72, c.z + s * 0.72, r, g, b, a);
    }

    private static void drawCube(PoseStack pose, VertexConsumer vc, double cx, double cy, double cz,
                                 float halfSize, float r, float g, float b, float a) {
        drawBox(pose, vc, cx - halfSize, cy - halfSize, cz - halfSize,
                cx + halfSize, cy + halfSize, cz + halfSize, r, g, b, a);
    }

    public static void drawBox(PoseStack pose, VertexConsumer vc,
                               double x0, double y0, double z0,
                               double x1, double y1, double z1,
                               float r, float g, float b, float a) {
        Matrix4f m = pose.last().pose();
        float fx0 = (float) x0, fy0 = (float) y0, fz0 = (float) z0;
        float fx1 = (float) x1, fy1 = (float) y1, fz1 = (float) z1;

        // Top (+Y) - brightest Minecraft directional shading
        quad(vc, m, fx0, fy1, fz0, fx0, fy1, fz1, fx1, fy1, fz1, fx1, fy1, fz0, r, g, b, a);
        // Bottom (-Y)
        quad(vc, m, fx0, fy0, fz0, fx1, fy0, fz0, fx1, fy0, fz1, fx0, fy0, fz1, r * 0.55f, g * 0.55f, b * 0.55f, a);
        // North (-Z)
        quad(vc, m, fx0, fy0, fz0, fx0, fy1, fz0, fx1, fy1, fz0, fx1, fy0, fz0, r * 0.82f, g * 0.82f, b * 0.82f, a);
        // South (+Z)
        quad(vc, m, fx1, fy0, fz1, fx1, fy1, fz1, fx0, fy1, fz1, fx0, fy0, fz1, r * 0.82f, g * 0.82f, b * 0.82f, a);
        // West (-X)
        quad(vc, m, fx0, fy0, fz1, fx0, fy1, fz1, fx0, fy1, fz0, fx0, fy0, fz0, r * 0.68f, g * 0.68f, b * 0.68f, a);
        // East (+X)
        quad(vc, m, fx1, fy0, fz0, fx1, fy1, fz0, fx1, fy1, fz1, fx1, fy0, fz1, r * 0.68f, g * 0.68f, b * 0.68f, a);
    }

    private static void quad(VertexConsumer vc, Matrix4f m,
                             float x0, float y0, float z0,
                             float x1, float y1, float z1,
                             float x2, float y2, float z2,
                             float x3, float y3, float z3,
                             float r, float g, float b, float a) {
        vc.addVertex(m, x0, y0, z0).setColor(r, g, b, a);
        vc.addVertex(m, x1, y1, z1).setColor(r, g, b, a);
        vc.addVertex(m, x2, y2, z2).setColor(r, g, b, a);
        vc.addVertex(m, x3, y3, z3).setColor(r, g, b, a);
    }
}
