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
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Real Cinematic Singularity & Pyroclastic Cataclysm Renderer (v3.0).
 *  - Stage 2 Seismic Prelude: 9 glowing amber/molten fault fissures spider-webbing across the terrain + boiling dust
 *  - Stage 3 Escalation: Smooth pitch-black Event Horizon, swirling white-gold accretion disks, 18 god-rays,
 *    blazing containment beams + crackling lightning + curved glowing tractor tethers gripping 14 massive islands
 *  - Stage 4 Dead Silence: Violent radial inward suction filaments whipping into the compressing pinpoint singularity
 *  - Stage 5 Cataclysm Detonation: 190-block Stratospheric Collapse Pillar + 3 razor-thin Mach/Wilson condensation
 *    shock rings (ZERO banded yellow dome! ZERO stick lines!)
 *  - Stage 5-6 Fallout: 340+ tightly clustered crisp 256x256 dark pyroclastic smoke billows lit molten-orange inside!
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
    private static final ResourceLocation TEX_PILLAR =
            ResourceLocation.fromNamespaceAndPath(NullApertureMod.MOD_ID, "textures/vfx/collapse_pillar.png");
    private static final ResourceLocation TEX_SHOCKRING =
            ResourceLocation.fromNamespaceAndPath(NullApertureMod.MOD_ID, "textures/vfx/shock_ring.png");
    private static final ResourceLocation TEX_MACH =
            ResourceLocation.fromNamespaceAndPath(NullApertureMod.MOD_ID, "textures/vfx/mach_condensation.png");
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

        List<NullApertureStrikeEntity> strikes = new ArrayList<>();
        List<TerrainSlabEntity> slabs = new ArrayList<>();
        for (Entity e : mc.level.entitiesForRendering()) {
            if (e instanceof NullApertureStrikeEntity s) strikes.add(s);
            else if (e instanceof TerrainSlabEntity t) slabs.add(t);
        }
        List<ClientStrikeDirector.ShockwaveRing> shockwaves = ClientStrikeDirector.getShockwaves();
        if (strikes.isEmpty() && slabs.isEmpty() && shockwaves.isEmpty()) return;

        Quaternionf camRot = camera.rotation();
        Vector3f rightV = new Vector3f(1, 0, 0).rotate(camRot);
        Vector3f upV = new Vector3f(0, 1, 0).rotate(camRot);
        Vec3 camRight = new Vec3(rightV.x, rightV.y, rightV.z);
        Vec3 camUp = new Vec3(upV.x, upV.y, upV.z);

        pose.pushPose();
        pose.translate(-camPos.x, -camPos.y, -camPos.z);
        Matrix4f mat = pose.last().pose();

        // 1. Opaque Smooth Pitch-Black Event Horizon Spheres (gradually grows from tiny pinpoint in Stage 2!)
        for (NullApertureStrikeEntity strike : strikes) {
            int t = strike.getStrikeTick();
            if (t >= NullApertureStrikeEntity.SEISMIC_START && t <= NullApertureStrikeEntity.DETONATION_TICK) {
                float tf = t + pt;
                float radius = computeCoreRadius(t, tf);
                renderBlackHoleSphere(mat, strike.getCorePos(), radius);
            }
        }

        // 2. Depth-Sorted Crisp 256x256 Tightly Clustered Pyroclastic Smoke Walls & Plumes
        List<CloudPuff> puffs = new ArrayList<>();
        for (NullApertureStrikeEntity strike : strikes) {
            collectPyroclasticClouds(puffs, strike, camPos, pt);
        }
        for (ClientStrikeDirector.ShockwaveRing ring : shockwaves) {
            collectBaseSurgeDustWall(puffs, ring, camPos, pt);
        }
        if (!puffs.isEmpty()) {
            renderBillowingClouds(mat, puffs, camRight, camUp);
        }

        // 3. True Additive Glowing Energy Pass (ground fissures, beams, lightning, tethers, Stratospheric Pillar & Mach rings!)
        RenderSystem.enableBlend();
        RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();

        for (NullApertureStrikeEntity strike : strikes) {
            renderAdditiveStrikeEnergy(mat, strike, slabs, camPos, camRight, camUp, pt);
        }
        for (ClientStrikeDirector.ShockwaveRing ring : shockwaves) {
            renderStratosphericPillarAndMachRings(mat, ring, camPos, camRight, camUp, pt);
        }

        RenderSystem.enableCull();
        RenderSystem.depthMask(true);
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableBlend();

        pose.popPose();
    }

    private static float computeCoreRadius(int t, float tf) {
        if (t < NullApertureStrikeEntity.ACT2_START) {
            // Stage 2 Seismic Prelude: slowly awakens from tiny 0.45-block dark seed -> 2.1 blocks
            float f = Mth.clamp((tf - NullApertureStrikeEntity.SEISMIC_START) / 110.0f, 0.0f, 1.0f);
            return 0.45f + f * f * 1.75f;
        } else if (t < NullApertureStrikeEntity.VACUUM_START) {
            // Stage 3 Escalation: swells dramatically up to 6.0-block Gargantua sphere!
            float f = Mth.clamp((tf - NullApertureStrikeEntity.ACT2_START) / 130.0f, 0.0f, 1.0f);
            return 2.2f + f * 3.8f + 0.16f * Mth.sin(tf * 0.38f);
        } else {
            // Stage 4 Dead Silence: violently pinches down to a searing 0.75-block singularity!
            float vacFrac = Mth.clamp((tf - NullApertureStrikeEntity.VACUUM_START) / 46.0f, 0.0f, 1.0f);
            return 6.0f * (1.0f - vacFrac * 0.87f);
        }
    }

    // ==================== 1. SMOOTH EVENT HORIZON SPHERE ====================
    private static void renderBlackHoleSphere(Matrix4f mat, Vec3 c, float r) {
        RenderSystem.disableBlend();
        RenderSystem.depthMask(true);
        RenderSystem.disableCull();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);

        BufferBuilder bb = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        int stacks = 12, slices = 20;
        for (int i = 0; i < stacks; i++) {
            double phi0 = Math.PI * i / stacks - Math.PI * 0.5;
            double phi1 = Math.PI * (i + 1) / stacks - Math.PI * 0.5;
            double y0 = Math.sin(phi0) * r, rr0 = Math.cos(phi0) * r;
            double y1 = Math.sin(phi1) * r, rr1 = Math.cos(phi1) * r;
            for (int j = 0; j < slices; j++) {
                double th0 = 2.0 * Math.PI * j / slices;
                double th1 = 2.0 * Math.PI * (j + 1) / slices;
                bb.addVertex(mat, (float) (c.x + Math.cos(th0) * rr0), (float) (c.y + y0), (float) (c.z + Math.sin(th0) * rr0)).setColor(4, 4, 8, 255);
                bb.addVertex(mat, (float) (c.x + Math.cos(th1) * rr0), (float) (c.y + y0), (float) (c.z + Math.sin(th1) * rr0)).setColor(4, 4, 8, 255);
                bb.addVertex(mat, (float) (c.x + Math.cos(th1) * rr1), (float) (c.y + y1), (float) (c.z + Math.sin(th1) * rr1)).setColor(4, 4, 8, 255);
                bb.addVertex(mat, (float) (c.x + Math.cos(th0) * rr1), (float) (c.y + y1), (float) (c.z + Math.sin(th0) * rr1)).setColor(4, 4, 8, 255);
            }
        }
        MeshData mesh = bb.build();
        if (mesh != null) BufferUploader.drawWithShader(mesh);
        RenderSystem.enableCull();
    }

    // ==================== 2. COHESIVE VOLUMETRIC NUCLEAR MUSHROOM & BASE SURGE (256x256 FBM) ====================
    private static void collectPyroclasticClouds(List<CloudPuff> out, NullApertureStrikeEntity strike, Vec3 cam, float pt) {
        int t = strike.getStrikeTick();
        float tf = t + pt;
        double cx = strike.getX(), cy = strike.getY(), cz = strike.getZ();

        // Stage 2 & 3: Boiling volcanic dust rising out of the 9 cracking ground fault fissures
        if (t >= NullApertureStrikeEntity.SEISMIC_START && t < NullApertureStrikeEntity.VACUUM_START) {
            float prog = Mth.clamp((tf - NullApertureStrikeEntity.SEISMIC_START) / 135.0f, 0.0f, 1.0f);
            int n = 72;
            for (int i = 0; i < n; i++) {
                int arm = i % 9;
                double armAng = (arm / 9.0) * Math.PI * 2.0 + Math.PI / 6.0;
                double distAlong = 2.5 + hash01(i * 131 + 7) * (30.0 * prog);
                double jag = Math.sin(distAlong * 0.35 + arm * 2.1) * 0.14;
                double px = cx + Math.cos(armAng + jag) * distAlong + (hash01(i * 257 + 19) - 0.5) * 3.0;
                double pz = cz + Math.sin(armAng + jag) * distAlong + (hash01(i * 389 + 31) - 0.5) * 3.0;
                double cyc = ((tf * 0.095 + hash01(i * 521 + 3) * 10.0) % 10.0);
                double py = cy + 0.5 + cyc * 0.85;
                float life = (float) Math.sin((cyc / 10.0) * Math.PI);
                float sz = 2.8f + hash01(i * 641 + 11) * 2.2f + (float) cyc * 0.16f;
                float hot = Mth.clamp(1.0f - (float) cyc / 4.2f, 0.0f, 1.0f) * 0.52f;
                float shade = 0.34f + hash01(i * 773 + 5) * 0.18f;
                out.add(new CloudPuff(px, py, pz, sz, (float) (i * 0.9 + tf * 0.018),
                        Mth.lerp(hot, shade * 1.05f, 1.0f),
                        Mth.lerp(hot, shade * 0.98f, 0.56f),
                        Mth.lerp(hot, shade * 0.90f, 0.20f),
                        0.68f * life * prog, i & 3, cam.distanceToSqr(px, py, pz)));
            }
        }

        // Stage 5 & 6: 350 OVERLAPPING 256x256 FBM BILLOWS FORMING A TRUE COHESIVE NUCLEAR MUSHROOM & BASE SURGE!
        // Uses uncorrelated hash01 coordinates so there are ZERO bead-lines or spiral Y-branches!
        if (t >= NullApertureStrikeEntity.DETONATION_TICK && t < 700) {
            float elapsed = tf - NullApertureStrikeEntity.DETONATION_TICK;
            float riseProg = Mth.clamp(elapsed / 85.0f, 0.0f, 1.0f);
            float smoothRise = 1.0f - (float) Math.pow(1.0f - riseProg, 2.2);
            float fade = Mth.clamp(1.0f - Math.max(0.0f, elapsed - 155.0f) / 135.0f, 0.0f, 1.0f);
            float fireGlow = Mth.clamp(1.0f - elapsed / 92.0f, 0.0f, 1.0f);

            // PART A: 130 dense ground-hugging Pyroclastic Base Surge billows rolling smoothly across the valley (R=8..44)
            for (int i = 0; i < 130; i++) {
                float uA = hash01(i * 193 + 17);
                float uR = hash01(i * 359 + 41);
                float uY = hash01(i * 577 + 67);
                double ang = uA * Math.PI * 2.0 + elapsed * 0.002 * ((i & 1) == 0 ? 1 : -1);
                double maxSurgeR = 14.0 + smoothRise * 32.0;
                double dist = 7.0 + Math.sqrt(uR) * (maxSurgeR - 7.0);
                double px = cx + Math.cos(ang) * dist;
                double pz = cz + Math.sin(ang) * dist;
                // Hugs the valley floor with thick rolling turbulence (Y = 0..11)
                double py = cy + 0.6 + uY * (5.5 + smoothRise * 5.0) + Math.sin(ang * 3.0 + elapsed * 0.04) * 1.2;
                float sz = 4.6f + hash01(i * 811 + 13) * 3.2f;
                float innerHeat = Mth.clamp((1.0f - (float) ((dist - 6.0) / 28.0)) * fireGlow * 0.95f, 0.0f, 1.0f);
                float shade = 0.22f + hash01(i * 947 + 23) * 0.16f;
                float r = Mth.lerp(innerHeat, shade * 1.08f, 1.0f);
                float g = Mth.lerp(innerHeat, shade * 1.00f, 0.48f);
                float b = Mth.lerp(innerHeat, shade * 0.94f, 0.12f);
                float alpha = 0.80f * fade;
                if (alpha > 0.03f) {
                    out.add(new CloudPuff(px, py, pz, sz, (float) (uA * 6.28 + elapsed * 0.014 * ((i & 1) == 0 ? 1 : -1)),
                            r, g, b, alpha, i & 3, cam.distanceToSqr(px, py, pz)));
                }
            }

            // PART B: 95 dense Turbulent Rising Mushroom Stem billows (R=0..11, Y=3..40)
            double stemTop = 12.0 + smoothRise * 32.0;
            for (int i = 0; i < 95; i++) {
                float uA = hash01(i * 227 + 53);
                float uR = hash01(i * 419 + 89);
                float uH = hash01(i * 613 + 101);
                double hFrac = (uH + elapsed * 0.0042) % 1.0;
                double py = cy + 2.0 + hFrac * stemTop;
                // Slight hourglass waist narrowing mid-stem then flaring into the anvil cap
                double waist = 1.0 - 0.25 * Math.sin(hFrac * Math.PI) + 0.35 * Math.pow(hFrac, 2.5);
                double dist = (2.0 + Math.sqrt(uR) * 8.5) * waist;
                double ang = uA * Math.PI * 2.0 + elapsed * 0.012 * ((i & 1) == 0 ? 1 : -1);
                double px = cx + Math.cos(ang) * dist;
                double pz = cz + Math.sin(ang) * dist;
                float sz = 4.4f + hash01(i * 751 + 19) * 2.8f;
                float innerHeat = Mth.clamp((1.0f - (float) (dist / 12.0)) * fireGlow * 1.05f, 0.0f, 1.0f);
                float shade = 0.17f + hash01(i * 887 + 7) * 0.14f;
                float r = Mth.lerp(innerHeat, shade * 1.06f, 1.0f);
                float g = Mth.lerp(innerHeat, shade * 1.00f, 0.54f);
                float b = Mth.lerp(innerHeat, shade * 0.96f, 0.16f);
                float alpha = 0.86f * fade * (float) Math.sin(Math.min(0.95, hFrac + 0.12) * Math.PI);
                if (alpha > 0.03f) {
                    out.add(new CloudPuff(px, py, pz, sz, (float) (uA * 6.28 + elapsed * 0.016),
                            r, g, b, alpha, i & 3, cam.distanceToSqr(px, py, pz)));
                }
            }

            // PART C: 135 massive Boiling Mushroom Anvil Cap billows (toroidal dome curling outward at top!)
            double capCenterY = cy + 12.0 + smoothRise * 36.0;
            double capMaxR = 11.0 + smoothRise * 22.0;
            double capThick = 7.0 + smoothRise * 10.0;
            for (int i = 0; i < 135; i++) {
                float uA = hash01(i * 271 + 113);
                float uR = hash01(i * 467 + 149);
                float uPhi = hash01(i * 683 + 181);
                double ang = uA * Math.PI * 2.0 + elapsed * 0.006 * ((i & 1) == 0 ? 1 : -1);
                // Toroidal turnover: rolls up inside, expands outward on top, curls down at the rim!
                double rNorm = Math.sqrt(uR);
                double dist = rNorm * capMaxR;
                double domeArch = Math.sqrt(Math.max(0.0, 1.0 - rNorm * rNorm * 0.82)) * capThick;
                double py = capCenterY + (uPhi - 0.32) * domeArch * 1.55 - rNorm * rNorm * 3.5;
                double px = cx + Math.cos(ang) * dist;
                double pz = cz + Math.sin(ang) * dist;
                float sz = 5.4f + hash01(i * 919 + 29) * 3.4f;
                // Underbelly glows molten orange from the crater below; top crown is deep volcanic charcoal/grey!
                float underLit = Mth.clamp((1.0f - uPhi) * (1.0f - (float) rNorm * 0.55f) * fireGlow * 1.1f, 0.0f, 1.0f);
                float shade = 0.20f + uPhi * 0.22f + hash01(i * 997 + 37) * 0.08f;
                float r = Mth.lerp(underLit, shade * 1.04f, 1.0f);
                float g = Mth.lerp(underLit, shade * 1.00f, 0.46f);
                float b = Mth.lerp(underLit, shade * 0.97f, 0.14f);
                float alpha = 0.84f * fade * Mth.clamp(elapsed / 18.0f, 0.0f, 1.0f);
                if (alpha > 0.03f) {
                    out.add(new CloudPuff(px, py, pz, sz, (float) (uA * 6.28 + elapsed * 0.012 * ((i & 1) == 0 ? 1 : -1)),
                            r, g, b, alpha, i & 3, cam.distanceToSqr(px, py, pz)));
                }
            }
        }
    }

    private static void collectBaseSurgeDustWall(List<CloudPuff> out, ClientStrikeDirector.ShockwaveRing ring, Vec3 cam, float pt) {
        // Keep the initial ground-level dust collar tight near the blast zone (R <= 46) — NO floating beads around the Mach ring!
        float ageF = ring.age + pt;
        if (ageF > 32.0f) return;
        float r = Math.min(46.0f, ring.radius + (float) (ClientStrikeDirector.SHOCKWAVE_SPEED_BPT * pt));
        float alpha = Mth.clamp(1.0f - ageF / 32.0f, 0.0f, 1.0f);
        if (alpha < 0.04f || r < 4.0f) return;

        float dustR = Math.max(4.0f, r * 0.52f);
        float heat = Mth.clamp(1.0f - ageF / 24.0f, 0.0f, 1.0f);
        int count = 64;
        for (int i = 0; i < count; i++) {
            double a = (i / (double) count) * Math.PI * 2.0 + hash01(i * 151 + 9) * 0.12;
            double jitterR = dustR + (hash01(i * 313 + 17) - 0.5) * 6.0;
            double px = ring.origin.x + Math.cos(a) * jitterR;
            double pz = ring.origin.z + Math.sin(a) * jitterR;
            double py = ring.origin.y - NullApertureStrikeEntity.CORE_HEIGHT + 1.5 + hash01(i * 499 + 23) * 4.5;
            float sz = 4.5f + hash01(i * 673 + 31) * 2.4f;
            float shade = 0.24f + hash01(i * 829 + 5) * 0.12f;
            out.add(new CloudPuff(px, py, pz, sz, (float) (i * 0.8 + ageF * 0.04),
                    Mth.lerp(heat * 0.72f, shade * 1.08f, 1.0f),
                    Mth.lerp(heat * 0.72f, shade * 1.00f, 0.52f),
                    Mth.lerp(heat * 0.72f, shade * 0.90f, 0.16f),
                    0.76f * alpha, i & 3, cam.distanceToSqr(px, py, pz)));
        }
    }

    private static void renderBillowingClouds(Matrix4f mat, List<CloudPuff> puffs, Vec3 camRight, Vec3 camUp) {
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

    // ==================== 3. SEISMIC CRACKS, ADDITIVE BEAMS, TETHERS & SINGULARITY ====================
    private static void renderAdditiveStrikeEnergy(Matrix4f mat, NullApertureStrikeEntity strike,
                                                   List<TerrainSlabEntity> slabs, Vec3 camPos,
                                                   Vec3 camRight, Vec3 camUp, float pt) {
        int t = strike.getStrikeTick();
        float tf = t + pt;
        Vec3 core = strike.getCorePos();
        float coreR = computeCoreRadius(t, tf);

        // A. STAGE 2 & 3: 9 TERRAIN-HUGGING GLOWING MOLTEN/AMBER SEISMIC FAULT FISSURE WEBS!
        if (t >= NullApertureStrikeEntity.SEISMIC_START && t < NullApertureStrikeEntity.VACUUM_START) {
            Minecraft mcLevelRef = Minecraft.getInstance();
            float crackGrow = Mth.clamp((tf - NullApertureStrikeEntity.SEISMIC_START) / 105.0f, 0.0f, 1.0f);
            float pulse = 0.80f + 0.20f * Mth.sin(tf * 0.35f);
            RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
            RenderSystem.setShaderTexture(0, TEX_BEAM);
            BufferBuilder fBb = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);

            double maxLen = 4.5 + crackGrow * 35.0;
            for (int arm = 0; arm < 9; arm++) {
                double baseA = (arm / 9.0) * Math.PI * 2.0 + Math.PI / 6.0;
                Vec3 prev = new Vec3(strike.getX(), strike.getY() + 0.55, strike.getZ());
                int segs = 11;
                for (int s = 1; s <= segs; s++) {
                    double r = (s / (double) segs) * maxLen;
                    double jag = Math.sin(r * 0.35 + arm * 2.1) * 0.14;
                    double wx = strike.getX() + Math.cos(baseA + jag) * r;
                    double wz = strike.getZ() + Math.sin(baseA + jag) * r;
                    double wy = strike.getY() + 0.55;
                    if (mcLevelRef.level != null) {
                        int hy = mcLevelRef.level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) Math.floor(wx), (int) Math.floor(wz));
                        if (hy > mcLevelRef.level.getMinBuildHeight() + 4) {
                            wy = hy + 0.45;
                        }
                    }
                    Vec3 cur = new Vec3(wx, wy, wz);
                    float w = (float) (1.45 - (s / (double) segs) * 0.85) * pulse;
                    addPlasmaRibbon(fBb, mat, prev, cur, camPos, w, -tf * 0.08f, 1.0f, 0.52f, 0.08f, 0.92f * pulse);
                    addPlasmaRibbon(fBb, mat, prev, cur, camPos, w * 0.40f, -tf * 0.12f, 1.0f, 0.96f, 0.70f, 0.98f * pulse);
                    prev = cur;
                }
            }
            MeshData fMesh = fBb.build();
            if (fMesh != null) BufferUploader.drawWithShader(fMesh);
        }

        // B. Singularity God-Rays, Swirling Accretion Disks & White-Gold Photon Halo (luminous pinhole even in Stage 2!)
        if (t >= NullApertureStrikeEntity.SEISMIC_START && t <= NullApertureStrikeEntity.DETONATION_TICK) {
            float power = (t < NullApertureStrikeEntity.ACT2_START)
                    ? (0.28f + Mth.clamp((tf - NullApertureStrikeEntity.SEISMIC_START) / 110.0f, 0.0f, 1.0f) * 0.34f)
                    : (0.62f + Mth.clamp((tf - NullApertureStrikeEntity.ACT2_START) / 90.0f, 0.0f, 1.0f) * 0.38f);
            float vacFactor = (t >= NullApertureStrikeEntity.VACUUM_START)
                    ? Mth.clamp(1.0f - (tf - NullApertureStrikeEntity.VACUUM_START) / 44.0f, 0.18f, 1.0f)
                    : 1.0f;

            RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
            RenderSystem.setShaderTexture(0, TEX_GODRAY);
            BufferBuilder bb = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);

            int rays = 18;
            for (int i = 0; i < rays; i++) {
                float baseAng = (float) ((i / (double) rays) * Math.PI * 2.0 + tf * (0.012 * ((i & 1) == 0 ? 1 : -1.3)));
                float len = (coreR * 4.4f + (i % 3) * 4.2f) * power * (0.35f + 0.65f * vacFactor);
                float width = (1.6f + (i % 4) * 0.55f) * (0.35f + 0.65f * vacFactor);
                float a = (0.34f + 0.14f * Mth.sin(tf * 0.25f + i)) * power;

                Vec3 dir = camRight.scale(Math.cos(baseAng)).add(camUp.scale(Math.sin(baseAng)));
                Vec3 perp = camRight.scale(-Math.sin(baseAng)).add(camUp.scale(Math.cos(baseAng)));
                Vec3 base = core.add(dir.scale(coreR * 0.62));
                Vec3 tip = core.add(dir.scale(coreR * 0.62 + len));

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

            RenderSystem.setShaderTexture(0, TEX_ACCRETION);
            BufferBuilder accBb = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
            float diskR = Math.max(3.6f, coreR * 3.35f) * (0.5f + 0.5f * power);
            addTiltedDisk(accBb, mat, core, diskR, tf * 0.09f, 0.34f, 0.16f, 1.0f, 0.84f, 0.42f, 0.94f * power);
            addTiltedDisk(accBb, mat, core, diskR * 0.78f, -tf * 0.15f, -0.44f, 0.28f, 1.0f, 0.96f, 0.78f, 0.85f * power);
            MeshData accMesh = accBb.build();
            if (accMesh != null) BufferUploader.drawWithShader(accMesh);

            RenderSystem.setShaderTexture(0, TEX_HALO);
            BufferBuilder haloBb = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
            float haloSz = Math.max(4.4f, coreR * 3.1f) * (0.55f + 0.45f * power);
            addRotatedBillboard(haloBb, mat, core.x, core.y, core.z, haloSz, tf * 0.02f, camRight, camUp, 1.0f, 0.74f, 0.22f, 0.96f * power);
            addRotatedBillboard(haloBb, mat, core.x, core.y, core.z, haloSz * 0.58f, -tf * 0.04f, camRight, camUp, 1.0f, 0.98f, 0.88f, 1.0f * power);
            if (t >= NullApertureStrikeEntity.DETONATION_TICK - 18) {
                float pinch = (tf - (NullApertureStrikeEntity.DETONATION_TICK - 18)) / 18.0f;
                addRotatedBillboard(haloBb, mat, core.x, core.y, core.z, 5.0f + pinch * 22.0f, 0, camRight, camUp, 1.0f, 0.96f, 0.86f, pinch);
            }
            MeshData haloMesh = haloBb.build();
            if (haloMesh != null) BufferUploader.drawWithShader(haloMesh);
        }

        // C. Stage 2 Starter Lightning -> Stage 3 Blazing Beams + Island Tractor Tethers!
        if (t >= NullApertureStrikeEntity.SEISMIC_START && t < NullApertureStrikeEntity.VACUUM_START) {
            boolean isPrelude = t < NullApertureStrikeEntity.ACT2_START;
            float ramp = isPrelude
                    ? Mth.clamp((tf - NullApertureStrikeEntity.SEISMIC_START) / 110.0f, 0.0f, 1.0f) * 0.42f
                    : (0.42f + Mth.clamp((tf - NullApertureStrikeEntity.ACT2_START) / 40.0f, 0.0f, 1.0f) * 0.58f);
            float scroll = tf * 0.13f;
            Vec3 p0 = strike.getPylonCornerTip(0);
            Vec3 p1 = strike.getPylonCornerTip(1);
            Vec3 p2 = strike.getPylonCornerTip(2);
            Vec3[] tips = { p0, p1, p2 };

            RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
            RenderSystem.setShaderTexture(0, TEX_BEAM);
            BufferBuilder bb = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);

            if (isPrelude) {
                // Stage 2: Hesitant crackling starter arcs & thin amber charge beams building tension!
                for (int i = 0; i < 3; i++) {
                    addLightningBolt(bb, mat, tips[i], core, camPos, 0.36f + ramp * 0.4f, 2.8f, t / 2 + i * 19, 1.0f, 0.72f, 0.22f, 0.85f);
                    if (ramp > 0.2f) {
                        addPlasmaRibbon(bb, mat, tips[i], core, camPos, 0.65f * ramp, -scroll, 1.0f, 0.68f, 0.18f, 0.65f * ramp);
                    }
                }
            } else {
                // Stage 3: Full blazing containment perimeter + feed beams + crackling arcs!
                addPlasmaRibbon(bb, mat, p0, p1, camPos, 1.85f * ramp, scroll, 1.0f, 0.65f, 0.16f, 0.78f * ramp);
                addPlasmaRibbon(bb, mat, p1, p2, camPos, 1.85f * ramp, scroll, 1.0f, 0.65f, 0.16f, 0.78f * ramp);
                addPlasmaRibbon(bb, mat, p2, p0, camPos, 1.85f * ramp, scroll, 1.0f, 0.65f, 0.16f, 0.78f * ramp);
                addPlasmaRibbon(bb, mat, p0, p1, camPos, 0.62f * ramp, -scroll * 1.4f, 1.0f, 0.98f, 0.88f, 0.96f * ramp);
                addPlasmaRibbon(bb, mat, p1, p2, camPos, 0.62f * ramp, -scroll * 1.4f, 1.0f, 0.98f, 0.88f, 0.96f * ramp);
                addPlasmaRibbon(bb, mat, p2, p0, camPos, 0.62f * ramp, -scroll * 1.4f, 1.0f, 0.98f, 0.88f, 0.96f * ramp);

                for (int i = 0; i < 3; i++) {
                    addPlasmaRibbon(bb, mat, tips[i], core, camPos, 2.55f * ramp, -scroll * 1.6f, 1.0f, 0.68f, 0.18f, 0.90f * ramp);
                    addPlasmaRibbon(bb, mat, tips[i], core, camPos, 0.88f * ramp, -scroll * 2.2f, 1.0f, 0.99f, 0.92f, 1.0f * ramp);
                    addLightningBolt(bb, mat, tips[i], core, camPos, 0.58f * ramp, 2.4f, t / 2 + i * 17, 1.0f, 0.82f, 0.36f, 0.92f * ramp);
                    addLightningBolt(bb, mat, tips[i], tips[(i + 1) % 3], camPos, 0.45f * ramp, 2.0f, t / 2 + i * 31 + 7, 1.0f, 0.72f, 0.22f, 0.80f * ramp);
                }

                // Glowing curved tractor tethers & crackling grapple arcs latching onto EVERY massive island!
                List<Vec3> gripFlares = new ArrayList<>();
                for (TerrainSlabEntity slab : slabs) {
                    if (slab.getSlabState() != TerrainSlabEntity.STATE_SPIRAL) continue;
                    Vec3 slabGrip = slab.position().add(0, -2.0, 0);
                    Vec3 mid = core.add(slabGrip).scale(0.5).add(0, 4.2, 0);
                    addCurvedTractorBeam(bb, mat, core, mid, slabGrip, camPos, 1.45f, -scroll * 1.8f, 1.0f, 0.68f, 0.18f, 0.85f);
                    addCurvedTractorBeam(bb, mat, core, mid, slabGrip, camPos, 0.46f, -scroll * 2.4f, 1.0f, 0.98f, 0.86f, 0.98f);
                    addLightningBolt(bb, mat, core, slabGrip, camPos, 0.42f, 1.85f, t / 2 + slab.getId() * 13, 1.0f, 0.86f, 0.42f, 0.88f);
                    Vec3 nearestPylon = tips[0];
                    double bestD = tips[0].distanceToSqr(slabGrip);
                    for (int k = 1; k < 3; k++) {
                        double d = tips[k].distanceToSqr(slabGrip);
                        if (d < bestD) { bestD = d; nearestPylon = tips[k]; }
                    }
                    addPlasmaRibbon(bb, mat, nearestPylon, slabGrip, camPos, 0.62f, scroll, 1.0f, 0.60f, 0.14f, 0.56f);
                    gripFlares.add(slabGrip);
                }

                MeshData beamMesh = bb.build();
                if (beamMesh != null) BufferUploader.drawWithShader(beamMesh);

                if (!gripFlares.isEmpty()) {
                    RenderSystem.setShaderTexture(0, TEX_HALO);
                    BufferBuilder gfBb = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
                    for (Vec3 gPos : gripFlares) {
                        addRotatedBillboard(gfBb, mat, gPos.x, gPos.y, gPos.z, 3.8f, tf * 0.08f, camRight, camUp, 1.0f, 0.78f, 0.30f, 0.90f);
                        addRotatedBillboard(gfBb, mat, gPos.x, gPos.y, gPos.z, 1.6f, 0, camRight, camUp, 1.0f, 0.98f, 0.90f, 0.96f);
                    }
                    MeshData gfMesh = gfBb.build();
                    if (gfMesh != null) BufferUploader.drawWithShader(gfMesh);
                }
                return;
            }
            MeshData preludeMesh = bb.build();
            if (preludeMesh != null) BufferUploader.drawWithShader(preludeMesh);
        }

        // D. Stage 4 Dead Silence: Curved swirling plasma wisps spiraling into the compressing singularity (ZERO straight needles!)
        if (t >= NullApertureStrikeEntity.VACUUM_START && t < NullApertureStrikeEntity.DETONATION_TICK) {
            float vacProg = Mth.clamp((tf - NullApertureStrikeEntity.VACUUM_START) / 46.0f, 0.0f, 1.0f);
            RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
            RenderSystem.setShaderTexture(0, TEX_BEAM);
            BufferBuilder sBb = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);

            int wisps = 28;
            for (int i = 0; i < wisps; i++) {
                double baseAng = (i / (double) wisps) * Math.PI * 2.0 + tf * 0.065;
                double elev = (hash01(i * 179 + 11) - 0.5) * 18.0;
                double cyc = 1.0 - ((tf * 0.055 + hash01(i * 311 + 29)) % 1.0);
                double rOuter = 4.0 + cyc * 28.0;
                double rMid = Math.max(1.8, rOuter * 0.56);
                double rInner = Math.max(0.9, rOuter * 0.18);
                Vec3 pOut = core.add(Math.cos(baseAng) * rOuter, elev * cyc, Math.sin(baseAng) * rOuter);
                Vec3 pMid = core.add(Math.cos(baseAng + 0.85) * rMid, elev * cyc * 0.45, Math.sin(baseAng + 0.85) * rMid);
                Vec3 pIn = core.add(Math.cos(baseAng + 1.65) * rInner, elev * cyc * 0.12, Math.sin(baseAng + 1.65) * rInner);
                float a = (float) Math.sin(cyc * Math.PI) * (0.45f + 0.45f * vacProg);
                addCurvedTractorBeam(sBb, mat, pOut, pMid, pIn, camPos, 0.36f + vacProg * 0.18f, -tf * 0.15f, 1.0f, 0.78f, 0.32f, a);
                addCurvedTractorBeam(sBb, mat, pOut, pMid, pIn, camPos, 0.14f, -tf * 0.22f, 1.0f, 0.98f, 0.88f, a * 0.95f);
            }
            MeshData sMesh = sBb.build();
            if (sMesh != null) BufferUploader.drawWithShader(sMesh);

            // Pulsing golden-white Einstein gravitational lensing halo around the pinching singularity
            RenderSystem.setShaderTexture(0, TEX_SHOCKRING);
            BufferBuilder lBb = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
            float lensSz = coreR * (1.85f + 0.45f * vacProg);
            addRotatedBillboard(lBb, mat, core.x, core.y, core.z, lensSz, tf * 0.04f, camRight, camUp, 1.0f, 0.92f, 0.65f, 0.75f + 0.25f * vacProg);
            MeshData lMesh = lBb.build();
            if (lMesh != null) BufferUploader.drawWithShader(lMesh);
        }
    }

    // ==================== 4. STRATOSPHERIC COLLAPSE PILLAR + CORE FIREBALL + 3 CRISP MACH RINGS ====================
    private static void renderStratosphericPillarAndMachRings(Matrix4f mat, ClientStrikeDirector.ShockwaveRing ring,
                                                              Vec3 camPos, Vec3 camRight, Vec3 camUp, float pt) {
        float r = ring.radius + (float) (ClientStrikeDirector.SHOCKWAVE_SPEED_BPT * pt);
        float ageF = ring.age + pt;
        float alpha = Mth.clamp(1.0f - ageF / (float) ring.maxAge, 0.0f, 1.0f);
        if (alpha <= 0.02f || r < 1.0f) return;

        double baseY = ring.origin.y - NullApertureStrikeEntity.CORE_HEIGHT - 8.0;
        double topY = baseY + 195.0;

        // 1. COLOSSAL STRATOSPHERIC COLLAPSE PILLAR punching 190+ blocks straight into the sky!
        float pillarLife = Mth.clamp(1.0f - ageF / 82.0f, 0.0f, 1.0f);
        if (pillarLife > 0.02f) {
            float pulse = 0.92f + 0.08f * Mth.sin(ageF * 0.9f);
            float outerW = (4.5f + 10.5f * (float) Math.pow(pillarLife, 0.65)) * pulse;
            float innerW = outerW * 0.36f;
            float scrollV = -ageF * 0.24f;

            RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
            RenderSystem.setShaderTexture(0, TEX_PILLAR);
            BufferBuilder pBb = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);

            Vec3 bot = new Vec3(ring.origin.x, baseY, ring.origin.z);
            Vec3 top = new Vec3(ring.origin.x, topY, ring.origin.z);

            for (int k = 0; k < 4; k++) {
                double ang = (k / 4.0) * Math.PI;
                Vec3 side = new Vec3(Math.cos(ang), 0, Math.sin(ang));
                addVerticalPillarPlane(pBb, mat, bot, top, side.scale(outerW), scrollV, 1.0f, 0.72f, 0.24f, 0.80f * pillarLife);
                addVerticalPillarPlane(pBb, mat, bot, top, side.scale(innerW), scrollV * 1.6f, 1.0f, 0.98f, 0.90f, 0.98f * pillarLife);
            }
            for (int k = 0; k < 4; k++) {
                double a = k * (Math.PI * 0.5) + ageF * 0.08;
                Vec3 lBot = new Vec3(ring.origin.x + Math.cos(a) * (outerW * 0.85), baseY + 6.0, ring.origin.z + Math.sin(a) * (outerW * 0.85));
                Vec3 lTop = new Vec3(ring.origin.x + Math.cos(a + 1.2) * (outerW * 0.55), baseY + 110.0, ring.origin.z + Math.sin(a + 1.2) * (outerW * 0.55));
                addLightningBolt(pBb, mat, lBot, lTop, camPos, 0.72f * pillarLife, 4.5f, (int) ageF / 2 + k * 23, 1.0f, 0.86f, 0.45f, 0.90f * pillarLife);
            }
            MeshData pMesh = pBb.build();
            if (pMesh != null) BufferUploader.drawWithShader(pMesh);

            // Blinding molten-amber & white-gold volumetric CORE FIREBALL erupting at ground zero!
            RenderSystem.setShaderTexture(0, TEX_HALO);
            BufferBuilder flBb = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
            float flareR = 20.0f + 26.0f * pillarLife;
            addRotatedBillboard(flBb, mat, ring.origin.x, baseY + 16.0, ring.origin.z, flareR, ageF * 0.03f, camRight, camUp, 1.0f, 0.64f, 0.16f, 0.88f * pillarLife);
            addRotatedBillboard(flBb, mat, ring.origin.x, baseY + 16.0, ring.origin.z, flareR * 0.52f, -ageF * 0.05f, camRight, camUp, 1.0f, 0.98f, 0.90f, 0.98f * pillarLife);

            float fireBallLife = Mth.clamp(1.0f - ageF / 46.0f, 0.0f, 1.0f);
            if (fireBallLife > 0.02f) {
                float expandR = 7.0f + (1.0f - fireBallLife) * 16.0f;
                for (int f = 0; f < 18; f++) {
                    double a = hash01(f * 163 + 11) * Math.PI * 2.0 + ageF * 0.02;
                    double rad = hash01(f * 293 + 23) * expandR;
                    double fy = baseY + 11.0 + hash01(f * 431 + 37) * (10.0 + (1.0f - fireBallLife) * 14.0);
                    float fSz = 7.5f + hash01(f * 599 + 5) * 6.5f;
                    addRotatedBillboard(flBb, mat, ring.origin.x + Math.cos(a) * rad, fy, ring.origin.z + Math.sin(a) * rad,
                            fSz, (float) (a + ageF * 0.03), camRight, camUp, 1.0f, 0.56f, 0.12f, 0.58f * fireBallLife);
                }
            }
            MeshData flMesh = flBb.build();
            if (flMesh != null) BufferUploader.drawWithShader(flMesh);
        }

        // 2. RAZOR-THIN GROUND-SKIMMING IONIZED PLASMA SHOCK RING (256x256 sharp leading edge!)
        RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
        RenderSystem.setShaderTexture(0, TEX_SHOCKRING);
        BufferBuilder rBb = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
        addHorizontalRingQuad(rBb, mat, ring.origin.x, baseY + 10.5, ring.origin.z, r * 1.15f, 1.0f, 0.86f, 0.48f, 0.95f * alpha);
        MeshData rMesh = rBb.build();
        if (rMesh != null) BufferUploader.drawWithShader(rMesh);

        // 3. TWO CRISP WHITE ATMOSPHERIC MACH / WILSON CONDENSATION RINGS encircling the Stratospheric Pillar!
        RenderSystem.setShaderTexture(0, TEX_MACH);
        BufferBuilder mBb = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
        addHorizontalRingQuad(mBb, mat, ring.origin.x, baseY + 26.0, ring.origin.z, r * 0.74f, 0.96f, 0.98f, 1.0f, 0.88f * alpha);
        addHorizontalRingQuad(mBb, mat, ring.origin.x, baseY + 48.0, ring.origin.z, r * 0.48f, 0.94f, 0.97f, 1.0f, 0.76f * alpha);
        MeshData mMesh = mBb.build();
        if (mMesh != null) BufferUploader.drawWithShader(mMesh);
    }

    // ==================== GEOMETRY HELPERS ====================
    private static void addHorizontalRingQuad(BufferBuilder bb, Matrix4f mat, double cx, double y, double cz,
                                              float span, float r, float g, float b, float a) {
        float fy = (float) y;
        bb.addVertex(mat, (float) (cx - span), fy, (float) (cz - span)).setUv(0, 0).setColor(r, g, b, a);
        bb.addVertex(mat, (float) (cx + span), fy, (float) (cz - span)).setUv(1, 0).setColor(r, g, b, a);
        bb.addVertex(mat, (float) (cx + span), fy, (float) (cz + span)).setUv(1, 1).setColor(r, g, b, a);
        bb.addVertex(mat, (float) (cx - span), fy, (float) (cz + span)).setUv(0, 1).setColor(r, g, b, a);
    }

    private static void addVerticalPillarPlane(BufferBuilder bb, Matrix4f mat, Vec3 bot, Vec3 top, Vec3 halfSide,
                                               float vOff, float r, float g, float b, float a) {
        float vTop = vOff + 6.0f;
        bb.addVertex(mat, (float) (bot.x - halfSide.x), (float) bot.y, (float) (bot.z - halfSide.z)).setUv(0, vOff).setColor(r, g, b, a);
        bb.addVertex(mat, (float) (bot.x + halfSide.x), (float) bot.y, (float) (bot.z + halfSide.z)).setUv(1, vOff).setColor(r, g, b, a);
        bb.addVertex(mat, (float) (top.x + halfSide.x), (float) top.y, (float) (top.z + halfSide.z)).setUv(1, vTop).setColor(r, g, b, a * 0.55f);
        bb.addVertex(mat, (float) (top.x - halfSide.x), (float) top.y, (float) (top.z - halfSide.z)).setUv(0, vTop).setColor(r, g, b, a * 0.55f);
    }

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

    private static float hash01(int n) {
        int x = (n << 13) ^ n;
        x = (x * (x * x * 15731 + 789221) + 1376312589) & 0x7fffffff;
        return x / 2147483647.0f;
    }
}
