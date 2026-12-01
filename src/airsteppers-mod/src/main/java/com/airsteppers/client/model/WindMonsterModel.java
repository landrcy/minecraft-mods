package com.airsteppers.client.model;

import com.airsteppers.AirSteppersMod;
import com.airsteppers.logic.AirPlayerData;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;

/**
 * Full-Body Towering (~5.0-block) Articulated Spectral Wind Monster Colossus!
 * Features:
 * - Sculpted horned phantom head + pure luminous glowing eyes
 * - Swept storm pauldrons + open ghostly ribcage suspending the player right inside its chest core
 * - Massive articulated clawed arms that execute live attack animations (punch, slash, surge, cyclone, barrage!)
 * - FULL articulated lower body: sculpted pelvis, billowing storm coat-tails, massive thighs, knee spurs,
 *   articulated calves/shins, and 3-taloned clawed feet that stride dynamically as you move!
 *
 * Rendered with THREE strictly sequential GPU passes (MC 1.21.1 safe):
 * 1) Translucent misty white phantom silhouette
 * 2) Live scrolling RenderType.breezeWind gale currents racing across the entire full body
 * 3) Pure luminous RenderType.eyes glowing eyes
 */
public final class WindMonsterModel {
    public static final ModelLayerLocation LAYER =
            new ModelLayerLocation(AirSteppersMod.id("wind_monster"), "main");
    public static final ResourceLocation TEXTURE =
            AirSteppersMod.id("textures/entity/wind_monster.png");
    public static final ResourceLocation EYES_TEXTURE =
            AirSteppersMod.id("textures/entity/wind_monster_eyes.png");
    public static final ResourceLocation WIND_FLOW_TEX =
            AirSteppersMod.id("textures/entity/wind_swirl_flow.png");

    private final ModelPart root;
    private final ModelPart head;
    private final ModelPart torsoShell;
    private final ModelPart pelvis;
    private final ModelPart vortexWaist;
    private final ModelPart leftShoulder;
    private final ModelPart rightShoulder;
    private final ModelPart leftArm;
    private final ModelPart rightArm;
    private final ModelPart leftLeg;
    private final ModelPart rightLeg;
    private final ModelPart leftShin;
    private final ModelPart rightShin;

    public WindMonsterModel(ModelPart root) {
        this.root = root;
        this.head = root.getChild("head");
        this.torsoShell = root.getChild("torso_shell");
        this.pelvis = root.getChild("pelvis");
        this.vortexWaist = root.getChild("vortex_waist");
        this.leftShoulder = root.getChild("left_shoulder");
        this.rightShoulder = root.getChild("right_shoulder");
        this.leftArm = root.getChild("left_arm");
        this.rightArm = root.getChild("right_arm");
        this.leftLeg = root.getChild("left_leg");
        this.rightLeg = root.getChild("right_leg");
        this.leftShin = this.leftLeg.getChild("shin");
        this.rightShin = this.rightLeg.getChild("shin");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();

        // 1. Sculpted tapered spectral phantom hood/mask towering above the player
        PartDefinition head = root.addOrReplaceChild("head",
                CubeListBuilder.create()
                        .texOffs(0, 0).addBox(-5.8F, -9.8F, -5.8F, 11.6F, 9.8F, 10.8F, CubeDeformation.NONE)
                        // Sharp pointed phantom hood cowl crest
                        .texOffs(18, 22).addBox(-3.2F, -15.2F, -3.6F, 6.4F, 5.8F, 9.8F, CubeDeformation.NONE)
                        // Tapered wispy jaw/chin
                        .texOffs(46, 0).addBox(-4.0F, -1.2F, -5.2F, 8.0F, 3.0F, 6.4F, CubeDeformation.NONE),
                PartPose.offset(0.0F, -25.5F, -1.0F)
        );
        // Swept curved 2-segment spectral horns
        PartDefinition hornL = head.addOrReplaceChild("horn_l",
                CubeListBuilder.create().texOffs(0, 22).addBox(-1.6F, -8.2F, -1.6F, 3.2F, 8.6F, 3.4F, CubeDeformation.NONE),
                PartPose.offsetAndRotation(5.8F, -8.8F, -1.0F, -0.34F, 0.0F, 0.38F)
        );
        hornL.addOrReplaceChild("horn_l_tip",
                CubeListBuilder.create().texOffs(0, 22).addBox(-1.1F, -8.2F, -1.1F, 2.2F, 8.6F, 2.4F, CubeDeformation.NONE),
                PartPose.offsetAndRotation(0.4F, -7.6F, 0.0F, -0.36F, 0.0F, 0.24F)
        );
        PartDefinition hornR = head.addOrReplaceChild("horn_r",
                CubeListBuilder.create().texOffs(0, 22).addBox(-1.6F, -8.2F, -1.6F, 3.2F, 8.6F, 3.4F, CubeDeformation.NONE),
                PartPose.offsetAndRotation(-5.8F, -8.8F, -1.0F, -0.34F, 0.0F, -0.38F)
        );
        hornR.addOrReplaceChild("horn_r_tip",
                CubeListBuilder.create().texOffs(0, 22).addBox(-1.1F, -8.2F, -1.1F, 2.2F, 8.6F, 2.4F, CubeDeformation.NONE),
                PartPose.offsetAndRotation(-0.4F, -7.6F, 0.0F, -0.36F, 0.0F, -0.24F)
        );
        // Piercing glowing pure-white eyes
        head.addOrReplaceChild("eyes",
                CubeListBuilder.create()
                        .texOffs(46, 14).addBox(-4.6F, -6.4F, -6.1F, 3.4F, 1.8F, 0.6F, CubeDeformation.NONE)
                        .texOffs(46, 14).addBox(1.2F, -6.4F, -6.1F, 3.4F, 1.8F, 0.6F, CubeDeformation.NONE),
                PartPose.ZERO
        );

        // 2. Massive swept storm pauldrons with tapered wing-fins
        root.addOrReplaceChild("left_shoulder",
                CubeListBuilder.create()
                        .texOffs(0, 38).addBox(0.0F, -4.5F, -5.8F, 11.5F, 8.0F, 12.0F, CubeDeformation.NONE)
                        .texOffs(48, 38).addBox(6.0F, -11.5F, -2.0F, 4.4F, 9.2F, 8.4F, CubeDeformation.NONE)
                        .texOffs(48, 38).addBox(9.2F, -16.0F, 1.5F, 2.6F, 7.2F, 7.2F, CubeDeformation.NONE),
                PartPose.offsetAndRotation(11.5F, -19.0F, 0.0F, -0.14F, 0.0F, 0.16F)
        );
        root.addOrReplaceChild("right_shoulder",
                CubeListBuilder.create()
                        .texOffs(0, 38).addBox(-11.5F, -4.5F, -5.8F, 11.5F, 8.0F, 12.0F, CubeDeformation.NONE)
                        .texOffs(48, 38).addBox(-10.4F, -11.5F, -2.0F, 4.4F, 9.2F, 8.4F, CubeDeformation.NONE)
                        .texOffs(48, 38).addBox(-11.8F, -16.0F, 1.5F, 2.6F, 7.2F, 7.2F, CubeDeformation.NONE),
                PartPose.offsetAndRotation(-11.5F, -19.0F, 0.0F, -0.14F, 0.0F, -0.16F)
        );

        // 3. Open ghostly ribcage, spine & billowing rear storm mantle framing the suspended player in center
        root.addOrReplaceChild("torso_shell",
                CubeListBuilder.create()
                        // Tall sculpted spectral spine & back-plate behind the player
                        .texOffs(0, 62).addBox(-12.0F, -21.0F, 8.2F, 24.0F, 27.0F, 3.6F, CubeDeformation.NONE)
                        // Upper collarbone bridge
                        .texOffs(58, 62).addBox(-13.5F, -20.5F, -5.0F, 27.0F, 3.2F, 4.0F, CubeDeformation.NONE)
                        // 6 curved floating spectral ribs wrapping cleanly around the player's torso
                        .texOffs(58, 62).addBox(-15.0F, -15.5F, -5.0F, 2.8F, 3.0F, 14.2F, CubeDeformation.NONE)
                        .texOffs(58, 62).addBox(12.2F, -15.5F, -5.0F, 2.8F, 3.0F, 14.2F, CubeDeformation.NONE)
                        .texOffs(58, 62).addBox(-14.0F, -9.5F, -4.0F, 2.6F, 2.8F, 13.0F, CubeDeformation.NONE)
                        .texOffs(58, 62).addBox(11.4F, -9.5F, -4.0F, 2.6F, 2.8F, 13.0F, CubeDeformation.NONE)
                        .texOffs(58, 62).addBox(-12.5F, -3.5F, -3.0F, 2.4F, 2.6F, 11.8F, CubeDeformation.NONE)
                        .texOffs(58, 62).addBox(10.1F, -3.5F, -3.0F, 2.4F, 2.6F, 11.8F, CubeDeformation.NONE),
                PartPose.ZERO
        );

        // 4. Sculpted spectral pelvis, hip tassets & billowing storm coat-tails
        root.addOrReplaceChild("pelvis",
                CubeListBuilder.create()
                        .texOffs(0, 62).addBox(-11.0F, 5.5F, -5.5F, 22.0F, 6.8F, 12.5F, CubeDeformation.NONE)
                        // Side hip wind-tassets
                        .texOffs(48, 38).addBox(-13.5F, 6.0F, -4.5F, 3.2F, 11.5F, 9.5F, CubeDeformation.NONE)
                        .texOffs(48, 38).addBox(10.3F, 6.0F, -4.5F, 3.2F, 11.5F, 9.5F, CubeDeformation.NONE)
                        // Flowing twin rear storm coat-tails
                        .texOffs(0, 62).addBox(-9.5F, 10.0F, 6.8F, 8.2F, 19.0F, 2.4F, CubeDeformation.NONE)
                        .texOffs(0, 62).addBox(1.3F, 10.0F, 6.8F, 8.2F, 19.0F, 2.4F, CubeDeformation.NONE),
                PartPose.ZERO
        );

        // Subtle swirling wind-current halo around waist
        root.addOrReplaceChild("vortex_waist",
                CubeListBuilder.create()
                        .texOffs(0, 92).addBox(-14.5F, 0.0F, -14.5F, 29.0F, 2.2F, 2.0F, CubeDeformation.NONE)
                        .texOffs(0, 92).addBox(-14.5F, 0.0F, 12.5F, 29.0F, 2.2F, 2.0F, CubeDeformation.NONE)
                        .texOffs(52, 92).addBox(-14.5F, 0.0F, -12.5F, 2.0F, 2.2F, 25.0F, CubeDeformation.NONE)
                        .texOffs(52, 92).addBox(12.5F, 0.0F, -12.5F, 2.0F, 2.2F, 25.0F, CubeDeformation.NONE),
                PartPose.offset(0.0F, 6.5F, 0.0F)
        );

        // 5. Massive articulated arms + arched palms + curved 2-segment phantom claws
        buildClawedArm(root, "left_arm", true);
        buildClawedArm(root, "right_arm", false);

        // 6. FULL ARTICULATED LOWER BODY LEGS (thigh + knee spur + articulated shin + 3-taloned clawed foot!)
        // Hip pivot at y=11.5 -> thigh(12.0) -> knee at y=23.5 -> shin(10.5) -> foot sole at y=36.0 (exact ground!)
        buildClawedLeg(root, "left_leg", true);
        buildClawedLeg(root, "right_leg", false);

        return LayerDefinition.create(mesh, 128, 128);
    }

    private static void buildClawedArm(PartDefinition root, String name, boolean isLeft) {
        float x = isLeft ? 22.5F : -22.5F;
        PartDefinition arm = root.addOrReplaceChild(name,
                CubeListBuilder.create()
                        // Upper bicep + tapered forearm + swept elbow fin
                        .texOffs(80, 0).addBox(-4.2F, -3.0F, -4.2F, 8.4F, 18.0F, 8.4F, CubeDeformation.NONE)
                        .texOffs(48, 38).addBox(isLeft ? 3.5F : -5.9F, 1.5F, 1.0F, 2.4F, 11.5F, 6.0F, CubeDeformation.NONE)
                        // Sculpted phantom palm
                        .texOffs(80, 28).addBox(-4.8F, 15.0F, -5.0F, 9.6F, 7.0F, 7.2F, CubeDeformation.NONE),
                PartPose.offset(x, -13.0F, -2.0F)
        );

        float[] cx = {-3.8F, 0.0F, 3.8F};
        for (int i = 0; i < 3; i++) {
            float len = i == 1 ? 7.4F : 6.4F;
            PartDefinition base = arm.addOrReplaceChild("claw_" + i,
                    CubeListBuilder.create().texOffs(94, 46).addBox(-1.1F, 0.0F, -1.2F, 2.2F, len, 2.4F, CubeDeformation.NONE),
                    PartPose.offsetAndRotation(cx[i], 21.5F, -4.4F, -0.35F, 0.0F, (i - 1) * 0.14F)
            );
            base.addOrReplaceChild("tip_" + i,
                    CubeListBuilder.create().texOffs(96, 56).addBox(-0.75F, 0.0F, -0.85F, 1.5F, len * 0.92F, 1.7F, CubeDeformation.NONE),
                    PartPose.offsetAndRotation(0.0F, len - 0.4F, 0.0F, -0.52F, 0.0F, 0.0F)
            );
        }
        arm.addOrReplaceChild("thumb",
                CubeListBuilder.create().texOffs(106, 46).addBox(-1.1F, 0.0F, -1.2F, 2.2F, 7.6F, 2.4F, CubeDeformation.NONE),
                PartPose.offsetAndRotation(isLeft ? -5.2F : 5.2F, 17.0F, -5.0F, -0.58F, 0.0F, isLeft ? -0.42F : 0.42F)
        );
    }

    private static void buildClawedLeg(PartDefinition root, String name, boolean isLeft) {
        float x = isLeft ? 7.2F : -7.2F;
        PartDefinition leg = root.addOrReplaceChild(name,
                CubeListBuilder.create()
                        // Powerful muscular spectral thigh
                        .texOffs(80, 0).addBox(-4.6F, 0.0F, -4.8F, 9.2F, 12.5F, 9.6F, CubeDeformation.NONE)
                        // Outer thigh wind-fin armor
                        .texOffs(48, 38).addBox(isLeft ? 3.8F : -6.2F, 2.0F, -2.5F, 2.4F, 9.5F, 6.8F, CubeDeformation.NONE)
                        // Pointed knee crest guard
                        .texOffs(18, 22).addBox(-3.2F, 9.8F, -6.2F, 6.4F, 4.2F, 3.0F, CubeDeformation.NONE),
                PartPose.offset(x, 11.5F, 0.0F)
        );

        PartDefinition shin = leg.addOrReplaceChild("shin",
                CubeListBuilder.create()
                        // Tapered lower calf/shin
                        .texOffs(80, 0).addBox(-3.6F, 0.0F, -3.6F, 7.2F, 10.5F, 7.4F, CubeDeformation.NONE)
                        // Rear ankle wind-spur
                        .texOffs(48, 38).addBox(-1.4F, 2.5F, 3.2F, 2.8F, 7.0F, 4.2F, CubeDeformation.NONE)
                        // Heavy clawed spectral foot base (ends at y=12.5 -> total y=11.5+12.0+12.5 = 36.0!)
                        .texOffs(80, 28).addBox(-4.4F, 9.5F, -6.8F, 8.8F, 3.0F, 11.5F, CubeDeformation.NONE),
                PartPose.offset(0.0F, 12.0F, 0.4F)
        );

        // 3 forward spectral talons on each foot
        float[] tx = {-3.2F, 0.0F, 3.2F};
        for (int i = 0; i < 3; i++) {
            shin.addOrReplaceChild("talon_" + i,
                    CubeListBuilder.create().texOffs(94, 46).addBox(-1.0F, -0.8F, -4.2F, 2.0F, 2.2F, 4.6F, CubeDeformation.NONE),
                    PartPose.offsetAndRotation(tx[i], 11.2F, -6.5F, 0.14F, (i - 1) * 0.16F, 0.0F)
            );
        }
    }

    public void render(
            PoseStack poseStack,
            MultiBufferSource buffer,
            float ageInTicks,
            float headYawDeg,
            float headPitchDeg,
            float limbSwing,
            float limbSwingAmount,
            boolean isRocketFlying,
            boolean tendrilActive,
            int castAnimType,
            int castAnimTicks
    ) {
        float breathe = Mth.sin(ageInTicks * 0.14F) * 1.1F;
        this.head.y = -25.5F + breathe * 0.55F;
        this.head.yRot = headYawDeg * Mth.DEG_TO_RAD * 0.65F;
        this.head.xRot = headPitchDeg * Mth.DEG_TO_RAD * 0.45F;

        this.vortexWaist.yRot = ageInTicks * 0.28F;
        this.leftShoulder.y = -19.0F + breathe * 0.5F;
        this.rightShoulder.y = -19.0F + breathe * 0.5F;

        // --- FULL-BODY LEG STRIDE / FLIGHT ANIMATION ---
        if (isRocketFlying) {
            this.leftLeg.xRot = 0.42F + Mth.sin(ageInTicks * 0.25F) * 0.08F;
            this.rightLeg.xRot = 0.55F - Mth.sin(ageInTicks * 0.25F) * 0.08F;
            this.leftLeg.zRot = -0.08F;
            this.rightLeg.zRot = 0.08F;
            this.leftShin.xRot = 0.52F;
            this.rightShin.xRot = 0.64F;
        } else {
            float stride = Mth.cos(limbSwing * 0.6662F) * 0.85F * Math.min(1.0F, limbSwingAmount);
            float idleHover = Mth.sin(ageInTicks * 0.12F) * 0.06F;
            this.leftLeg.xRot = stride + idleHover;
            this.rightLeg.xRot = -stride - idleHover;
            this.leftLeg.zRot = -0.05F;
            this.rightLeg.zRot = 0.05F;
            this.leftShin.xRot = Math.max(0.08F, -stride * 0.65F + 0.14F);
            this.rightShin.xRot = Math.max(0.08F, stride * 0.65F + 0.14F);
        }

        // --- MASSIVE CLAWED ARMS: FLIGHT, IDLE, TENDRIL & LIVE CASTING ANIMATIONS ---
        float lXRot, rXRot, lYRot = 0.0F, rYRot = 0.0F, lZRot, rZRot;
        if (isRocketFlying) {
            lXRot = -2.55F + Mth.sin(ageInTicks * 0.35F) * 0.12F;
            rXRot = -2.55F - Mth.sin(ageInTicks * 0.35F) * 0.12F;
            lZRot = -0.18F;
            rZRot = 0.18F;
        } else {
            float sway = Mth.sin(ageInTicks * 0.12F) * 0.15F;
            lXRot = -0.52F + sway;
            rXRot = tendrilActive ? -1.58F : (-0.52F - sway);
            lZRot = -0.16F + sway * 0.4F;
            rZRot = 0.16F - sway * 0.4F;
        }

        // Overlay bold casting choreography onto the Wind Monster's giant clawed arms!
        if (castAnimTicks > 0 && castAnimType != AirPlayerData.CAST_NONE) {
            float dur = switch (castAnimType) {
                case AirPlayerData.CAST_Q_SURGE -> 22.0F;
                case AirPlayerData.CAST_X_CYCLONE, AirPlayerData.CAST_C_BARRAGE -> 16.0F;
                case AirPlayerData.CAST_CRESCENT -> 14.0F;
                case AirPlayerData.CAST_TENDRIL_THROW -> 11.0F;
                default -> 10.0F;
            };
            float p = Mth.clamp(1.0F - (castAnimTicks / dur), 0.0F, 1.0F);
            float punch = Mth.sin(p * Mth.PI);
            switch (castAnimType) {
                case AirPlayerData.CAST_LANCE -> {
                    rXRot = -1.65F * punch - 0.35F * (1.0F - punch);
                    lXRot = 0.35F * punch - 0.45F * (1.0F - punch);
                }
                case AirPlayerData.CAST_CRESCENT -> {
                    rXRot = -1.45F;
                    rYRot = Mth.lerp(p, -1.15F, 1.15F);
                    rZRot = 0.45F * punch;
                }
                case AirPlayerData.CAST_Q_SURGE -> {
                    if (p < 0.3F) {
                        float k = p / 0.3F;
                        lXRot = -1.2F * k;
                        rXRot = -1.2F * k;
                        lYRot = -0.65F * k;
                        rYRot = 0.65F * k;
                    } else {
                        float k = Mth.sin(((p - 0.3F) / 0.7F) * Mth.PI);
                        lXRot = -1.85F * k - 0.4F;
                        rXRot = -1.85F * k - 0.4F;
                        lZRot = -0.55F * k;
                        rZRot = 0.55F * k;
                    }
                }
                case AirPlayerData.CAST_Z_BLINK, AirPlayerData.CAST_AIR_DASH -> {
                    lXRot = 0.95F * punch;
                    rXRot = 0.95F * punch;
                    lZRot = -0.45F * punch;
                    rZRot = 0.45F * punch;
                }
                case AirPlayerData.CAST_X_CYCLONE -> {
                    float heave = Mth.sin(p * Mth.PI);
                    lXRot = -2.45F * heave - 0.3F;
                    rXRot = -2.45F * heave - 0.3F;
                    lZRot = -0.45F * heave;
                    rZRot = 0.45F * heave;
                }
                case AirPlayerData.CAST_C_BARRAGE -> {
                    float alt = Mth.sin(p * Mth.TWO_PI * 1.5F);
                    lXRot = -1.45F + alt * 0.45F;
                    rXRot = -1.45F - alt * 0.45F;
                    lYRot = alt * 0.85F;
                    rYRot = -alt * 0.85F;
                }
                case AirPlayerData.CAST_TENDRIL_THROW -> {
                    rXRot = Mth.lerp(p, -1.95F, -0.65F);
                    rYRot = Mth.sin(p * Mth.PI) * 0.95F;
                }
                default -> {
                }
            }
        }

        this.leftArm.xRot = lXRot;
        this.rightArm.xRot = rXRot;
        this.leftArm.yRot = lYRot;
        this.rightArm.yRot = rYRot;
        this.leftArm.zRot = lZRot;
        this.rightArm.zRot = rZRot;

        float alphaBase = Mth.clamp(0.46F + Mth.sin(ageInTicks * 0.22F) * 0.04F, 0.40F, 0.54F);
        int baseTint = FastColor.ARGB32.color((int) (alphaBase * 255.0F), 238, 244, 255);

        // Pass 1: Shadow-free luminous translucent full-body phantom silhouette (zero dark shadow/depth-fight bugs!)
        VertexConsumer bodyVc = buffer.getBuffer(RenderType.entityTranslucentEmissive(TEXTURE));
        this.root.render(poseStack, bodyVc, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, baseTint);

        // Pass 2: Live scrolling RenderType.breezeWind wind currents racing upward across the entire full body
        poseStack.pushPose();
        poseStack.scale(1.032F, 1.022F, 1.032F);
        float scrollU = (ageInTicks * 0.018F) % 1.0F;
        float scrollV = (-ageInTicks * 0.058F) % 1.0F;
        int windTint = FastColor.ARGB32.color(218, 252, 254, 255);
        VertexConsumer windVc = buffer.getBuffer(RenderType.breezeWind(WIND_FLOW_TEX, scrollU, scrollV));
        this.root.render(poseStack, windVc, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, windTint);
        poseStack.popPose();

        // Pass 3: Piercing luminous pure-white eyes glowing cleanly through the wind shroud
        VertexConsumer eyesVc = buffer.getBuffer(RenderType.eyes(EYES_TEXTURE));
        this.root.render(poseStack, eyesVc, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
    }
}
