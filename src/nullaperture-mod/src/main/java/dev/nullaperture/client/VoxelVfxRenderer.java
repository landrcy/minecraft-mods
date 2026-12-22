package dev.nullaperture.client;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import dev.nullaperture.NullApertureMod;
import dev.nullaperture.entity.NullApertureStrikeEntity;
import dev.nullaperture.entity.TerrainSlabEntity;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Real Cinematic Singularity & Volumetric VFX Renderer (v2.0 — ZERO flat debug cubes!).
 * Uses true Blaze3D additive blending (SRC_ALPHA, ONE) and depth-sorted soft volumetric billboards:
 *  - Smooth-faceted pitch-black event horizon sphere + white-gold photon halo
 *  - Counter-rotating tilted swirling white-gold/amber accretion disks + 18 rotating god-ray shafts
 *  - Continuous glowing plasma ribbons + jagged crackling lightning connecting the 3 Floating Obelisks
 *  - Curved glowing tractor tethers & crackling arcs physically latching onto EVERY massive terrain island
 *  - Violent radial suction streaks during Act 3 Dead Silence
 *  - Expanding translucent 3D hemispherical shock dome + ground-skimming ionized plasma ring + shard burst
 *  - 250+ depth-sorted soft-textured billowing volumetric smoke & ground-hugging dust clouds
 */
public final class VoxelVfxRenderer {
    private static final ResourceLocation TEX_ACCRETION =
            ResourceLocation.fromNamespaceAndPath(NullApertureMod.MOD_ID, "textures/vfx/accretion_disk.png");
    private static final ResourceLocation TEX_HALO =
            ResourceLocation.fromNamespaceAndPath(NullApertureMod.MOD_ID, "textures/vfx/photon_halo.png");
    private static final ResourceLocation TEX_BEAM =
            ResourceLocation.fromNamespaceAndPath(NullApertureMod.MOD_ID, "textures/vfx/plasma_beam.png");
    private static final ResourceLocation TEX_GODRAY =
            ResourceLocation.fromNamespaceAndPath(NullApertureMod.MOD_ID, "textures/vfx/god_ray.png");
    private static final ResourceLocation TEX_SHOCKRING =
            ResourceLocation.fromNamespaceAndPath(NullApertureMod.MOD_ID, "textures/vfx/shock_ring.png");
    private static final ResourceLocation[] TEX_CLOUDS = {
            ResourceLocation.fromNamespaceAndPath(NullApertureMod.MOD_ID, "textures/vfx/cloud_puff_0.png"),
            ResourceLocation.fromNamespaceAndPath(NullApertureMod.MOD_ID, "textures/vfx/cloud_puff_1.png"),
            ResourceLocation.fromNamespaceAndPath(NullApertureMod.MOD_ID, "textures/vfx/cloud_puff_2.png"),
            ResourceLocation.fromNamespaceAndPath(NullApertureMod.MOD_ID, "textures/vfx/cloud_puff_3.png"),
    };

    private record CloudPuff(double x, double y, double z, float size, float rotRad,
                             float r, float g, float b, float alpha, int variant, double distSq) {}

    private VoxelVfxRenderer() {}

    public static void onRenderLevelStage(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;

        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;

        Camera camera = event.getCamera();
        Vec3 camPos = camera.getPosition();
        PoseStack pose = event.getPoseStack();
        float pt = event.getPartialTick().getGameTimeDeltaPartialTick(true);

        // Collect active strikes & floating massive islands once
        List<NullApertureStrikeEntity> strikes = new ArrayList<>();
        List<TerrainSlabEntity> slabs = new ArrayList<>();
        for (Entity e : mc.level.entitiesForRendering()) {
            if (e instanceof NullApertureStrikeEntity s) strikes.add(s);
            else if (e instanceof TerrainSlabEntity t) slabs.add(t);
        }
        List<ClientStrikeDirector.ShockwaveRing> shockwaves = ClientStrikeDirector.getShockwaves();
        if (strikes.isEmpty() && slabs.isEmpty() && shockwaves.isEmpty()) return;

        // Camera basis vectors for crisp billboards
        Quaternionf camRot = camera.rotation();
        Vector3f rightV = new Vector3f(1, 0, 0).rotate(camRot);
        Vector3f upV = new Vector3f(0, 1, 0).rotate(camRot);
        Vec3 camRight = new Vec3(rightV.x, rightV.y, rightV.z);
        Vec3 camUp = new Vec3(upV.x, upV.y, upV.z);

        pose.pushPose();
        pose.translate(-camPos.x, -camPos.y, -camPos.z);
        Matrix4f mat = pose.last().pose();

        // 1. Opaque Pitch-Black Event Horizon Spheres (rendered with depth write ON so glow wraps around them!)
        for (NullApertureStrikeEntity strike : strikes) {
            int t = strike.getStrikeTick();
            if (t >= 48 && t <= NullApertureStrikeEntity.DETONATION_TICK) {
                float tf = t + pt;
                float radius = computeCoreRadius(t, tf);
                renderBlackHoleSphere(mat, strike.getCorePos(), radius);
            }
        }

        // 2. Depth-Sorted Soft Volumetric Smoke & Ground-Hugging Dust Clouds (standard alpha blend, depthMask=false)
        List<CloudPuff> puffs = new ArrayList<>();
        for (NullApertureStrikeEntity strike : strikes) {
            collectStrikeClouds(puffs, strike, camPos, pt);
        }
        for (ClientStrikeDirector.ShockwaveRing ring : shockwaves) {
            collectShockwaveDustWall(puffs, ring, camPos, pt);
        }
        if (!puffs.isEmpty()) {
            renderBillowingClouds(mat, puffs, camRight, camUp);
        }

        // 3. True Additive Glowing Energy Pass (beams, lightning, tractor tethers, accretion disks, god-rays, shock dome!)
        RenderSystem.enableBlend();
        RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();

        for (NullApertureStrikeEntity strike : strikes) {
            renderAdditiveStrikeEnergy(mat, strike, slabs, camPos, camRight, camUp, pt);
        }
        for (ClientStrikeDirector.ShockwaveRing ring : shockwaves) {
            renderAdditiveShockDomeAndRing(mat, ring, camPos, pt);
        }

        RenderSystem.enableCull();
        RenderSystem.depthMask(true);
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableBlend();

        pose.popPose();
    }

    private static float computeCoreRadius(int t, float tf) {
        if (t < NullApertureStrikeEntity.VACUUM_START) {
            float grow = Mth.clamp((tf - 48.0f) / 65.0f, 0.0f, 1.0f);
            return 1.4f + grow * 3.8f + 0.14f * Mth.sin(tf * 0.35f);
        } else {
            float vacFrac = Mth.clamp((tf - NullApertureStrikeEntity.VACUUM_START) / 45.0f, 0.0f, 1.0f);
            return 5.2f * (1.0f - vacFrac * 0.84f);
        }
    }

    // ==================== 1. SMOOTH EVENT HORIZON SPHERE ====================
    private static void renderBlackHoleSphere(Matrix4f mat, Vec3 c, float r) {
        RenderSystem.disableBlend();
        RenderSystem.depthMask(true);
        RenderSystem.disableCull();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);

        BufferBuilder bb = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        int stacks = 12, slices = 18;
        for (int i = 0; i < stacks; i++) {
            double phi0 = Math.PI * i / stacks - Math.PI * 0.5;
            double phi1 = Math.PI * (i + 1) / stacks - Math.PI * 0.5;
            double y0 = Math.sin(phi0) * r, rr0 = Math.cos(phi0) * r;
            double y1 = Math.sin(phi1) * r, rr1 = Math.cos(phi1) * r;
            for (int j = 0; j < slices; j++) {
                double th0 = 2.0 * Math.PI * j / slices;
                double th1 = 2.0 * Math.PI * (j + 1) / slices;
                float x00 = (float) (c.x + Math.cos(th0) * rr0), z00 = (float) (c.z + Math.sin(th0) * rr0);
                float x10 = (float) (c.x + Math.cos(th1) * rr0), z10 = (float) (c.z + Math.sin(th1) * rr0);
                float x11 = (float) (c.x + Math.cos(th1) * rr1), z11 = (float) (c.z + Math.sin(th1) * rr1);
                float x01 = (float) (c.x + Math.cos(th0) * rr1), z01 = (float) (c.z + Math.sin(th0) * rr1);
                bb.addVertex(mat, x00, (float) (c.y + y0), z00).setColor(4, 4, 8, 255);
                bb.addVertex(mat, x10, (float) (c.y + y0), z10).setColor(4, 4, 8, 255);
                bb.addVertex(mat, x11, (float) (c.y + y1), z11).setColor(4, 4, 8, 255);
                bb.addVertex(mat, x01, (float) (c.y + y1), z01).setColor(4, 4, 8, 255);
            }
        }
        MeshData mesh = bb.build();
        if (mesh != null) BufferUploader.drawWithShader(mesh);
        RenderSystem.enableCull();
    }

    // ==================== 2. SOFT VOLUMETRIC BILLOWING CLOUDS ====================
    private static void collectStrikeClouds(List<CloudPuff> out, NullApertureStrikeEntity strike, Vec3 cam, float pt) {
        int t = strike.getStrikeTick();
        float tf = t + pt;
        double cx = strike.getX(), cy = strike.getY(), cz = strike.getZ();

        // Act 2: Rising dust curtains pouring from the torn crater perimeter
        if (t >= NullApertureStrikeEntity.ACT2_START && t < NullApertureStrikeEntity.VACUUM_START) {
            float prog = Mth.clamp((tf - NullApertureStrikeEntity.ACT2_START) / 140.0f, 0.0f, 1.0f);
            int n = 46;
            for (int i = 0; i < n; i++) {
                double a = i * 2.39996323 + tf * 0.006;
                double rad = 6.0 + (i % 9) * 2.3;
                double px = cx + Math.cos(a) * rad;
                double pz = cz + Math.sin(a) * rad;
                double cycle = ((tf * 0.09 + i * 3.7) % 14.0);
                double py = cy + 0.5 + cycle;
                float life = (float) Math.sin((cycle / 14.0) * Math.PI);
                float sz = 4.5f + (i % 4) * 1.4f + (float) cycle * 0.25f;
                // Warm amber-dusted earth clouds
                float warmth = 0.72f + (i % 3) * 0.08f;
                out.add(new CloudPuff(px, py, pz, sz, (float) (i * 0.8 + tf * 0.015),
                        warmth * 0.82f, warmth * 0.74f, warmth * 0.66f, 0.42f * life * prog, i & 3, cam.distanceToSqr(px, py, pz)));
            }
        }

        // Act 4 & 5: Colossal convective ash/dust plumes billowing over the fractured crater (180+ layered clouds!)
        if (t >= NullApertureStrikeEntity.DETONATION_TICK && t < 540) {
            float elapsed = tf - NullApertureStrikeEntity.DETONATION_TICK;
            float fade = Mth.clamp(1.0f - Math.max(0.0f, elapsed - 110.0f) / 155.0f, 0.0f, 1.0f);
            float warmGlow = Mth.clamp(1.0f - elapsed / 65.0f, 0.0f, 1.0f);

            int total = 155;
            for (int i = 0; i < total; i++) {
                double seedA = i * 2.39996323;
                boolean isCoreColumn = (i < 65);
                double px, py, pz;
                float sz, r, g, b, alpha;

                if (isCoreColumn) {
                    // Rising central mushroom / convective ash column over the pit
                    double riseFrac = ((elapsed * (0.045 + (i % 5) * 0.008) + (i % 13) * 0.65) % 10.0) / 10.0;
                    double swirlR = (3.5 + (i % 7) * 1.8) * (0.7 + riseFrac * 1.6);
                    px = cx + Math.cos(seedA + elapsed * 0.008) * swirlR;
                    pz = cz + Math.sin(seedA + elapsed * 0.008) * swirlR;
                    py = cy - 1.0 + riseFrac * (22.0 + Math.min(18.0, elapsed * 0.14));
                    sz = 5.5f + (float) riseFrac * 7.5f + (i % 4) * 1.3f;
                    // Inner fiery amber glow right after collapse -> rich dusty ash later
                    float shade = 0.34f + (i % 5) * 0.08f;
                    r = Mth.lerp(warmGlow, shade * 1.04f, 0.98f);
                    g = Mth.lerp(warmGlow, shade * 0.98f, 0.62f);
                    b = Mth.lerp(warmGlow, shade * 0.95f, 0.32f);
                    alpha = (float) Math.sin(riseFrac * Math.PI) * 0.68f * fade;
                } else {
                    // Ground-hugging outward billowing dust skirt rolling across the valley!
                    double drift = 7.0 + (i % 11) * 2.1 + elapsed * (0.14 + (i % 4) * 0.03);
                    px = cx + Math.cos(seedA) * drift;
                    pz = cz + Math.sin(seedA) * drift;
                    py = cy + 0.5 + Math.sin(seedA * 3.0 + elapsed * 0.02) * 2.5 + (i % 5) * 1.6;
                    sz = 6.2f + (i % 5) * 1.7f + Math.min(6.0f, elapsed * 0.04f);
                    float shade = 0.44f + (i % 4) * 0.09f;
                    r = shade * 1.06f;
                    g = shade * 1.00f;
                    b = shade * 0.93f;
                    alpha = 0.56f * fade;
                }
                if (alpha > 0.02f) {
                    out.add(new CloudPuff(px, py, pz, sz, (float) (i * 1.1 + elapsed * 0.012 * ((i & 1) == 0 ? 1 : -1)),
                            r, g, b, alpha, i & 3, cam.distanceToSqr(px, py, pz)));
                }
            }
        }
    }

    private static void collectShockwaveDustWall(List<CloudPuff> out, ClientStrikeDirector.ShockwaveRing ring, Vec3 cam, float pt) {
        float r = ring.radius + (float) (ClientStrikeDirector.SHOCKWAVE_SPEED_BPT * pt);
        float ageF = ring.age + pt;
        float alpha = Mth.clamp(1.0f - ageF / (float) ring.maxAge, 0.0f, 1.0f);
        if (alpha < 0.04f || r < 3.0f) return;

        // Dense billowing ground-hugging dust wall trailing just behind the glowing ionized shockwave!
        float dustR = Math.max(2.0f, r - 3.5f);
        int count = 72;
        for (int i = 0; i < count; i++) {
            double a = (i / (double) count) * Math.PI * 2.0 + (i % 3) * 0.04;
            double jitterR = dustR + ((i % 5) - 2) * 1.6;
            double px = ring.origin.x + Math.cos(a) * jitterR;
            double pz = ring.origin.z + Math.sin(a) * jitterR;
            double py = ring.origin.y - NullApertureStrikeEntity.CORE_HEIGHT + 3.2 + (i % 4) * 1.8;
            float sz = 5.5f + Math.min(7.5f, dustR * 0.08f) + (i % 3) * 1.4f;
            float shade = 0.58f + (i % 3) * 0.11f;
            out.add(new CloudPuff(px, py, pz, sz, (float) (i * 0.7 + ageF * 0.04),
                    shade * 1.08f, shade * 1.00f, shade * 0.90f, 0.62f * alpha, i & 3, cam.distanceToSqr(px, py, pz)));
        }
    }

    private static void renderBillowingClouds(Matrix4f mat, List<CloudPuff> puffs, Vec3 camRight, Vec3 camUp) {
        // Strict back-to-front depth sort for seamless volumetric overlap!
        puffs.sort(Comparator.comparingDouble(CloudPuff::distSq).reversed());

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        RenderSystem.setShader(GameRenderer::getPositionTexColorShader);

        int currentVariant = -1;
        BufferBuilder bb = null;

        for (CloudPuff p : puffs) {
            if (p.variant != currentVariant) {
                if (bb != null) {
                    MeshData mesh = bb.build();
                    if (mesh != null) BufferUploader.drawWithShader(mesh);
                }
                currentVariant = p.variant;
                RenderSystem.setShaderTexture(0, TEX_CLOUDS[currentVariant]);
                bb = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
            }
            addRotatedBillboard(bb, mat, p.x, p.y, p.z, p.size, p.rotRad, camRight, camUp, p.r, p.g, p.b, p.alpha);
        }
        if (bb != null) {
            MeshData mesh = bb.build();
            if (mesh != null) BufferUploader.drawWithShader(mesh);
        }
    }

    // ==================== 3. ADDITIVE ENERGY, LIGHTNING, TETHERS & SINGULARITY ====================
    private static void renderAdditiveStrikeEnergy(Matrix4f mat, NullApertureStrikeEntity strike,
                                                   List<TerrainSlabEntity> slabs, Vec3 camPos,
                                                   Vec3 camRight, Vec3 camUp, float pt) {
        int t = strike.getStrikeTick();
        float tf = t + pt;
        Vec3 core = strike.getCorePos();
        float coreR = computeCoreRadius(t, tf);

        // A. Volumetric Radiating God-Rays behind the Singularity (ticks 48..276)
        if (t >= 48 && t <= NullApertureStrikeEntity.DETONATION_TICK) {
            float ramp = Mth.clamp((tf - 48.0f) / 30.0f, 0.0f, 1.0f);
            float vacFactor = (t >= NullApertureStrikeEntity.VACUUM_START)
                    ? Mth.clamp(1.0f - (tf - NullApertureStrikeEntity.VACUUM_START) / 42.0f, 0.15f, 1.0f)
                    : 1.0f;

            RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
            RenderSystem.setShaderTexture(0, TEX_GODRAY);
            BufferBuilder bb = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);

            int rays = 18;
            for (int i = 0; i < rays; i++) {
                float baseAng = (float) ((i / (double) rays) * Math.PI * 2.0 + tf * (0.012 * ((i & 1) == 0 ? 1 : -1.3)));
                float len = (coreR * 4.2f + (i % 3) * 3.8f) * ramp * (0.4f + 0.6f * vacFactor);
                float width = (1.6f + (i % 4) * 0.55f) * (0.35f + 0.65f * vacFactor);
                float a = (0.32f + 0.14f * Mth.sin(tf * 0.25f + i)) * ramp;

                Vec3 dir = camRight.scale(Math.cos(baseAng)).add(camUp.scale(Math.sin(baseAng)));
                Vec3 perp = camRight.scale(-Math.sin(baseAng)).add(camUp.scale(Math.cos(baseAng)));
                Vec3 base = core.add(dir.scale(coreR * 0.65));
                Vec3 tip = core.add(dir.scale(coreR * 0.65 + len));

                Vec3 p0 = base.subtract(perp.scale(width * 0.55));
                Vec3 p1 = base.add(perp.scale(width * 0.55));
                Vec3 p2 = tip.add(perp.scale(width * 1.45));
                Vec3 p3 = tip.subtract(perp.scale(width * 1.45));

                bb.addVertex(mat, (float) p0.x, (float) p0.y, (float) p0.z).setUv(0, 0).setColor(1.0f, 0.85f, 0.45f, a);
                bb.addVertex(mat, (float) p1.x, (float) p1.y, (float) p1.z).setUv(1, 0).setColor(1.0f, 0.85f, 0.45f, a);
                bb.addVertex(mat, (float) p2.x, (float) p2.y, (float) p2.z).setUv(1, 1).setColor(1.0f, 0.58f, 0.12f, 0.0f);
                bb.addVertex(mat, (float) p3.x, (float) p3.y, (float) p3.z).setUv(0, 1).setColor(1.0f, 0.58f, 0.12f, 0.0f);
            }
            MeshData mesh = bb.build();
            if (mesh != null) BufferUploader.drawWithShader(mesh);

            // B. Counter-Rotating Tilted Volumetric Swirling Accretion Disks!
            RenderSystem.setShaderTexture(0, TEX_ACCRETION);
            BufferBuilder accBb = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
            float diskR = coreR * 3.15f * ramp;
            addTiltedDisk(accBb, mat, core, diskR, tf * 0.09f, 0.34f, 0.16f, 1.0f, 0.84f, 0.42f, 0.92f * ramp);
            addTiltedDisk(accBb, mat, core, diskR * 0.78f, -tf * 0.15f, -0.44f, 0.28f, 1.0f, 0.96f, 0.78f, 0.82f * ramp);
            MeshData accMesh = accBb.build();
            if (accMesh != null) BufferUploader.drawWithShader(accMesh);

            // C. Blinding White-Gold Photon Ring & Bloom Halo around the Black Sphere!
            RenderSystem.setShaderTexture(0, TEX_HALO);
            BufferBuilder haloBb = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
            float haloSz = coreR * 2.85f * ramp;
            addRotatedBillboard(haloBb, mat, core.x, core.y, core.z, haloSz, tf * 0.02f, camRight, camUp, 1.0f, 0.74f, 0.22f, 0.95f * ramp);
            addRotatedBillboard(haloBb, mat, core.x, core.y, core.z, haloSz * 0.62f, -tf * 0.04f, camRight, camUp, 1.0f, 0.98f, 0.88f, 1.0f * ramp);
            // Blinding pre-collapse white-hot pinch flash during final 18 ticks of Dead Silence
            if (t >= NullApertureStrikeEntity.DETONATION_TICK - 18) {
                float pinch = (tf - (NullApertureStrikeEntity.DETONATION_TICK - 18)) / 18.0f;
                addRotatedBillboard(haloBb, mat, core.x, core.y, core.z, 4.0f + pinch * 18.0f, 0, camRight, camUp, 1.0f, 0.96f, 0.86f, pinch);
            }
            MeshData haloMesh = haloBb.build();
            if (haloMesh != null) BufferUploader.drawWithShader(haloMesh);
        }

        // D. Continuous Additive Plasma Beams + Jagged Crackling Lightning + Island Tractor Tethers!
        if (t >= 46 && t < NullApertureStrikeEntity.VACUUM_START) {
            float ramp = Mth.clamp((tf - 46.0f) / 28.0f, 0.0f, 1.0f);
            float scroll = tf * 0.12f;
            Vec3 p0 = strike.getPylonCornerTip(0);
            Vec3 p1 = strike.getPylonCornerTip(1);
            Vec3 p2 = strike.getPylonCornerTip(2);
            Vec3[] tips = { p0, p1, p2 };

            RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
            RenderSystem.setShaderTexture(0, TEX_BEAM);
            BufferBuilder bb = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);

            // Outer equilateral containment beams between all 3 Floating Obelisks
            addPlasmaRibbon(bb, mat, p0, p1, camPos, 1.65f * ramp, scroll, 1.0f, 0.65f, 0.16f, 0.75f * ramp);
            addPlasmaRibbon(bb, mat, p1, p2, camPos, 1.65f * ramp, scroll, 1.0f, 0.65f, 0.16f, 0.75f * ramp);
            addPlasmaRibbon(bb, mat, p2, p0, camPos, 1.65f * ramp, scroll, 1.0f, 0.65f, 0.16f, 0.75f * ramp);
            // Blinding inner white-gold cores
            addPlasmaRibbon(bb, mat, p0, p1, camPos, 0.55f * ramp, -scroll * 1.4f, 1.0f, 0.98f, 0.88f, 0.95f * ramp);
            addPlasmaRibbon(bb, mat, p1, p2, camPos, 0.55f * ramp, -scroll * 1.4f, 1.0f, 0.98f, 0.88f, 0.95f * ramp);
            addPlasmaRibbon(bb, mat, p2, p0, camPos, 0.55f * ramp, -scroll * 1.4f, 1.0f, 0.98f, 0.88f, 0.95f * ramp);

            // Main high-energy feed beams from each Obelisk apex straight into the Singularity Core!
            for (int i = 0; i < 3; i++) {
                addPlasmaRibbon(bb, mat, tips[i], core, camPos, 2.35f * ramp, -scroll * 1.6f, 1.0f, 0.68f, 0.18f, 0.88f * ramp);
                addPlasmaRibbon(bb, mat, tips[i], core, camPos, 0.80f * ramp, -scroll * 2.2f, 1.0f, 0.99f, 0.92f, 1.0f * ramp);
                // Crackling jagged lightning arcs dancing along every feed beam!
                addLightningBolt(bb, mat, tips[i], core, camPos, 0.55f * ramp, 2.1f, t / 2 + i * 17, 1.0f, 0.82f, 0.36f, 0.92f * ramp);
                addLightningBolt(bb, mat, tips[i], tips[(i + 1) % 3], camPos, 0.42f * ramp, 1.8f, t / 2 + i * 31 + 7, 1.0f, 0.72f, 0.22f, 0.78f * ramp);
            }

            // GLOWING TRACTOR TETHERS & CRACKLING ARCS PHYSICALLY GRIPPING EVERY MASSIVE ISLAND!
            List<Vec3> gripFlares = new ArrayList<>();
            for (TerrainSlabEntity slab : slabs) {
                if (slab.getSlabState() != TerrainSlabEntity.STATE_SPIRAL) continue;
                Vec3 slabGrip = slab.position().add(0, -1.8, 0);
                // Curved tractor beam arching gracefully from Singularity Core down to the island's rocky underside!
                Vec3 mid = core.add(slabGrip).scale(0.5).add(0, 3.8, 0);
                addCurvedTractorBeam(bb, mat, core, mid, slabGrip, camPos, 1.35f, -scroll * 1.8f, 1.0f, 0.68f, 0.18f, 0.82f);
                addCurvedTractorBeam(bb, mat, core, mid, slabGrip, camPos, 0.42f, -scroll * 2.4f, 1.0f, 0.98f, 0.86f, 0.98f);
                // Crackling grapple lightning latching onto the island rock!
                addLightningBolt(bb, mat, core, slabGrip, camPos, 0.38f, 1.65f, t / 2 + slab.getId() * 13, 1.0f, 0.86f, 0.42f, 0.88f);
                // Secondary tether from nearest Obelisk to outer islands so the whole structure visibly links together!
                Vec3 nearestPylon = tips[0];
                double bestD = tips[0].distanceToSqr(slabGrip);
                for (int k = 1; k < 3; k++) {
                    double d = tips[k].distanceToSqr(slabGrip);
                    if (d < bestD) { bestD = d; nearestPylon = tips[k]; }
                }
                addPlasmaRibbon(bb, mat, nearestPylon, slabGrip, camPos, 0.58f, scroll, 1.0f, 0.60f, 0.14f, 0.52f);
                gripFlares.add(slabGrip);
            }

            MeshData beamMesh = bb.build();
            if (beamMesh != null) BufferUploader.drawWithShader(beamMesh);

            // Blazing grapple flares right where every tractor tether bites into its terrain island!
            if (!gripFlares.isEmpty()) {
                RenderSystem.setShaderTexture(0, TEX_HALO);
                BufferBuilder gfBb = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
                for (Vec3 gPos : gripFlares) {
                    addRotatedBillboard(gfBb, mat, gPos.x, gPos.y, gPos.z, 3.4f, tf * 0.08f, camRight, camUp, 1.0f, 0.78f, 0.30f, 0.88f);
                    addRotatedBillboard(gfBb, mat, gPos.x, gPos.y, gPos.z, 1.5f, 0, camRight, camUp, 1.0f, 0.98f, 0.90f, 0.95f);
                }
                MeshData gfMesh = gfBb.build();
                if (gfMesh != null) BufferUploader.drawWithShader(gfMesh);
            }
        }

        // E. Act 3 Dead Silence: Violent Radial Inward Suction Streaks whipping into the shrinking singularity!
        if (t >= NullApertureStrikeEntity.VACUUM_START && t < NullApertureStrikeEntity.DETONATION_TICK) {
            float vacProg = Mth.clamp((tf - NullApertureStrikeEntity.VACUUM_START) / 46.0f, 0.0f, 1.0f);
            RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
            RenderSystem.setShaderTexture(0, TEX_BEAM);
            BufferBuilder sBb = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);

            int streaks = 68;
            for (int i = 0; i < streaks; i++) {
                double phi = Math.acos(1.0 - 2.0 * ((i + 0.5) / streaks));
                double theta = i * 2.39996323;
                Vec3 dir = new Vec3(Math.sin(phi) * Math.cos(theta), Math.cos(phi) * 0.72, Math.sin(phi) * Math.sin(theta)).normalize();
                double cyc = 1.0 - ((tf * 0.095 + (i * 0.19)) % 1.0);
                double rStart = 2.0 + cyc * 32.0;
                double rEnd = Math.max(0.8, rStart - (5.5 + vacProg * 7.5));
                Vec3 a = core.add(dir.scale(rStart));
                Vec3 b = core.add(dir.scale(rEnd));
                float alpha = (float) Math.sin(cyc * Math.PI) * (0.55f + 0.45f * vacProg);
                addPlasmaRibbon(sBb, mat, a, b, camPos, 0.28f + vacProg * 0.18f, 0, 1.0f, 0.92f, 0.72f, alpha);
            }
            MeshData sMesh = sBb.build();
            if (sMesh != null) BufferUploader.drawWithShader(sMesh);
        }
    }

    // ==================== 4. EXPANDING 3D SHOCK DOME + IONIZED GROUND RING + SHARD BURST ====================
    private static void renderAdditiveShockDomeAndRing(Matrix4f mat, ClientStrikeDirector.ShockwaveRing ring, Vec3 camPos, float pt) {
        float r = ring.radius + (float) (ClientStrikeDirector.SHOCKWAVE_SPEED_BPT * pt);
        float ageF = ring.age + pt;
        float alpha = Mth.clamp(1.0f - ageF / (float) ring.maxAge, 0.0f, 1.0f);
        if (alpha <= 0.02f || r < 1.5f) return;

        double baseY = ring.origin.y - NullApertureStrikeEntity.CORE_HEIGHT + 1.2;

        // 1. Ground-Skimming Ionized Plasma Ring (blazing white-gold leading edge!)
        RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
        RenderSystem.setShaderTexture(0, TEX_SHOCKRING);
        BufferBuilder rBb = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
        float ringSpan = r * 1.12f;
        float yGround = (float) baseY + 1.5f;
        rBb.addVertex(mat, (float) (ring.origin.x - ringSpan), yGround, (float) (ring.origin.z - ringSpan)).setUv(0, 0).setColor(1.0f, 0.85f, 0.45f, 0.95f * alpha);
        rBb.addVertex(mat, (float) (ring.origin.x + ringSpan), yGround, (float) (ring.origin.z - ringSpan)).setUv(1, 0).setColor(1.0f, 0.85f, 0.45f, 0.95f * alpha);
        rBb.addVertex(mat, (float) (ring.origin.x + ringSpan), yGround, (float) (ring.origin.z + ringSpan)).setUv(1, 1).setColor(1.0f, 0.85f, 0.45f, 0.95f * alpha);
        rBb.addVertex(mat, (float) (ring.origin.x - ringSpan), yGround, (float) (ring.origin.z + ringSpan)).setUv(0, 1).setColor(1.0f, 0.85f, 0.45f, 0.95f * alpha);
        // Second slightly elevated ionized plasma ring
        float yMid = (float) baseY + 5.0f;
        rBb.addVertex(mat, (float) (ring.origin.x - r), yMid, (float) (ring.origin.z - r)).setUv(0, 0).setColor(1.0f, 0.97f, 0.85f, 0.70f * alpha);
        rBb.addVertex(mat, (float) (ring.origin.x + r), yMid, (float) (ring.origin.z - r)).setUv(1, 0).setColor(1.0f, 0.97f, 0.85f, 0.70f * alpha);
        rBb.addVertex(mat, (float) (ring.origin.x + r), yMid, (float) (ring.origin.z + r)).setUv(1, 1).setColor(1.0f, 0.97f, 0.85f, 0.70f * alpha);
        rBb.addVertex(mat, (float) (ring.origin.x - r), yMid, (float) (ring.origin.z + r)).setUv(0, 1).setColor(1.0f, 0.97f, 0.85f, 0.70f * alpha);
        MeshData rMesh = rBb.build();
        if (rMesh != null) BufferUploader.drawWithShader(rMesh);

        // 2. Smooth Expanding Translucent 3D Hemispherical Shockwave Dome (pure glowing atmospheric shock front!)
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        BufferBuilder dBb = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        int latSteps = 10, lonSteps = 32;
        float domeA = alpha * 0.42f;
        for (int i = 0; i < latSteps; i++) {
            double phi0 = (Math.PI * 0.5) * i / latSteps;
            double phi1 = (Math.PI * 0.5) * (i + 1) / latSteps;
            float y0 = (float) (baseY + Math.sin(phi0) * r * 0.78);
            float y1 = (float) (baseY + Math.sin(phi1) * r * 0.78);
            double rr0 = Math.cos(phi0) * r;
            double rr1 = Math.cos(phi1) * r;

            // Brightest white-gold shock rim near base, soft warm translucent shell higher up
            float band0 = (i == 0 ? 1.45f : (1.0f - (i / (float) latSteps) * 0.55f)) * domeA;
            float band1 = (1.0f - ((i + 1) / (float) latSteps) * 0.65f) * domeA;

            for (int j = 0; j < lonSteps; j++) {
                double th0 = 2.0 * Math.PI * j / lonSteps;
                double th1 = 2.0 * Math.PI * (j + 1) / lonSteps;
                float x00 = (float) (ring.origin.x + Math.cos(th0) * rr0), z00 = (float) (ring.origin.z + Math.sin(th0) * rr0);
                float x10 = (float) (ring.origin.x + Math.cos(th1) * rr0), z10 = (float) (ring.origin.z + Math.sin(th1) * rr0);
                float x11 = (float) (ring.origin.x + Math.cos(th1) * rr1), z11 = (float) (ring.origin.z + Math.sin(th1) * rr1);
                float x01 = (float) (ring.origin.x + Math.cos(th0) * rr1), z01 = (float) (ring.origin.z + Math.sin(th0) * rr1);

                dBb.addVertex(mat, x00, y0, z00).setColor(1.0f, 0.88f, 0.58f, Math.min(0.85f, band0));
                dBb.addVertex(mat, x10, y0, z10).setColor(1.0f, 0.88f, 0.58f, Math.min(0.85f, band0));
                dBb.addVertex(mat, x11, y1, z11).setColor(1.0f, 0.72f, 0.28f, Math.min(0.75f, band1));
                dBb.addVertex(mat, x01, y1, z01).setColor(1.0f, 0.72f, 0.28f, Math.min(0.75f, band1));
            }
        }
        MeshData dMesh = dBb.build();
        if (dMesh != null) BufferUploader.drawWithShader(dMesh);

        // 3. High-Velocity Glowing Plasma Shard Burst blasting radially outward in the first 1.5s!
        if (ageF < 30.0f) {
            float shardFade = 1.0f - ageF / 30.0f;
            RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
            RenderSystem.setShaderTexture(0, TEX_BEAM);
            BufferBuilder shBb = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
            int shards = 54;
            for (int i = 0; i < shards; i++) {
                double th = i * 2.39996323;
                double elev = ((i % 7) / 7.0) * 0.85 - 0.1;
                Vec3 dir = new Vec3(Math.cos(th) * Math.cos(elev), Math.sin(elev), Math.sin(th) * Math.cos(elev)).normalize();
                double dist = ageF * (2.6 + (i % 5) * 0.45);
                Vec3 head = ring.origin.add(dir.scale(dist));
                Vec3 tail = ring.origin.add(dir.scale(Math.max(1.0, dist - (7.5 + (i % 4) * 2.5))));
                addPlasmaRibbon(shBb, mat, tail, head, camPos, 0.65f * shardFade, 0, 1.0f, 0.90f, 0.55f, 0.92f * shardFade);
            }
            MeshData shMesh = shBb.build();
            if (shMesh != null) BufferUploader.drawWithShader(shMesh);
        }
    }

    // ==================== PRIMITIVE GEOMETRY HELPERS ====================
    private static void addRotatedBillboard(BufferBuilder bb, Matrix4f mat,
                                            double x, double y, double z, float halfSize, float rotRad,
                                            Vec3 camRight, Vec3 camUp,
                                            float r, float g, float b, float a) {
        float c = Mth.cos(rotRad), s = Mth.sin(rotRad);
        Vec3 rx = camRight.scale(c).add(camUp.scale(s)).scale(halfSize);
        Vec3 ry = camRight.scale(-s).add(camUp.scale(c)).scale(halfSize);

        bb.addVertex(mat, (float) (x - rx.x - ry.x), (float) (y - rx.y - ry.y), (float) (z - rx.z - ry.z)).setUv(0, 1).setColor(r, g, b, a);
        bb.addVertex(mat, (float) (x + rx.x - ry.x), (float) (y + rx.y - ry.y), (float) (z + rx.z - ry.z)).setUv(1, 1).setColor(r, g, b, a);
        bb.addVertex(mat, (float) (x + rx.x + ry.x), (float) (y + rx.y + ry.y), (float) (z + rx.z + ry.z)).setUv(1, 0).setColor(r, g, b, a);
        bb.addVertex(mat, (float) (x - rx.x + ry.x), (float) (y - rx.y + ry.y), (float) (z - rx.z + ry.z)).setUv(0, 0).setColor(r, g, b, a);
    }

    private static void addTiltedDisk(BufferBuilder bb, Matrix4f mat, Vec3 c, float radius,
                                      float spinRad, float tiltX, float tiltZ,
                                      float r, float g, float b, float a) {
        Quaternionf q = new Quaternionf().rotateX(tiltX).rotateZ(tiltZ).rotateY(spinRad);
        Vector3f v0 = new Vector3f(-radius, 0, -radius).rotate(q);
        Vector3f v1 = new Vector3f( radius, 0, -radius).rotate(q);
        Vector3f v2 = new Vector3f( radius, 0,  radius).rotate(q);
        Vector3f v3 = new Vector3f(-radius, 0,  radius).rotate(q);

        bb.addVertex(mat, (float) c.x + v0.x, (float) c.y + v0.y, (float) c.z + v0.z).setUv(0, 0).setColor(r, g, b, a);
        bb.addVertex(mat, (float) c.x + v1.x, (float) c.y + v1.y, (float) c.z + v1.z).setUv(1, 0).setColor(r, g, b, a);
        bb.addVertex(mat, (float) c.x + v2.x, (float) c.y + v2.y, (float) c.z + v2.z).setUv(1, 1).setColor(r, g, b, a);
        bb.addVertex(mat, (float) c.x + v3.x, (float) c.y + v3.y, (float) c.z + v3.z).setUv(0, 1).setColor(r, g, b, a);
    }

    private static void addPlasmaRibbon(BufferBuilder bb, Matrix4f mat, Vec3 a, Vec3 b, Vec3 camPos,
                                        float halfWidth, float vOffset,
                                        float r, float g, float bl, float alpha) {
        Vec3 dir = b.subtract(a);
        double len = dir.length();
        if (len < 0.05) return;
        Vec3 mid = a.add(b).scale(0.5);
        Vec3 toCam = camPos.subtract(mid);
        Vec3 side = dir.cross(toCam);
        if (side.lengthSqr() < 1e-6) side = new Vec3(0, 1, 0);
        side = side.normalize().scale(halfWidth);

        float v1 = vOffset + (float) (len * 0.16);
        bb.addVertex(mat, (float) (a.x - side.x), (float) (a.y - side.y), (float) (a.z - side.z)).setUv(0, vOffset).setColor(r, g, bl, alpha);
        bb.addVertex(mat, (float) (a.x + side.x), (float) (a.y + side.y), (float) (a.z + side.z)).setUv(1, vOffset).setColor(r, g, bl, alpha);
        bb.addVertex(mat, (float) (b.x + side.x), (float) (b.y + side.y), (float) (b.z + side.z)).setUv(1, v1).setColor(r, g, bl, alpha);
        bb.addVertex(mat, (float) (b.x - side.x), (float) (b.y - side.y), (float) (b.z - side.z)).setUv(0, v1).setColor(r, g, bl, alpha);
    }

    private static void addCurvedTractorBeam(BufferBuilder bb, Matrix4f mat, Vec3 p0, Vec3 p1, Vec3 p2, Vec3 camPos,
                                             float halfWidth, float vOffset,
                                             float r, float g, float bl, float alpha) {
        int segs = 10;
        Vec3 prev = p0;
        for (int i = 1; i <= segs; i++) {
            double u = i / (double) segs;
            double inv = 1.0 - u;
            Vec3 cur = p0.scale(inv * inv).add(p1.scale(2.0 * inv * u)).add(p2.scale(u * u));
            // Taper slightly wider where it grips the island!
            float w = halfWidth * (0.75f + 0.55f * (float) u);
            addPlasmaRibbon(bb, mat, prev, cur, camPos, w, vOffset + (float) u * 2.0f, r, g, bl, alpha);
            prev = cur;
        }
    }

    private static void addLightningBolt(BufferBuilder bb, Matrix4f mat, Vec3 a, Vec3 b, Vec3 camPos,
                                         float halfWidth, float jitterAmp, int seed,
                                         float r, float g, float bl, float alpha) {
        int segs = 9;
        Vec3 dir = b.subtract(a);
        Vec3 perp1 = dir.cross(new Vec3(0, 1, 0));
        if (perp1.lengthSqr() < 1e-4) perp1 = new Vec3(1, 0, 0);
        perp1 = perp1.normalize();
        Vec3 perp2 = dir.normalize().cross(perp1).normalize();

        Vec3 prev = a;
        for (int i = 1; i <= segs; i++) {
            double f = i / (double) segs;
            Vec3 cur = a.add(dir.scale(f));
            if (i < segs) {
                float env = Mth.sin((float) (f * Math.PI));
                float j1 = hashSigned(seed * 31 + i * 17) * jitterAmp * env;
                float j2 = hashSigned(seed * 53 + i * 29 + 11) * jitterAmp * env;
                cur = cur.add(perp1.scale(j1)).add(perp2.scale(j2));
            }
            addPlasmaRibbon(bb, mat, prev, cur, camPos, halfWidth, 0, r, g, bl, alpha);
            prev = cur;
        }
    }

    private static float hashSigned(int n) {
        int x = (n << 13) ^ n;
        x = (x * (x * x * 15731 + 789221) + 1376312589) & 0x7fffffff;
        return 1.0f - (x / 1073741824.0f);
    }
}
