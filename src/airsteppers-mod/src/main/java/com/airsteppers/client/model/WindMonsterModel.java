package com.airsteppers.client.model;

import com.airsteppers.AirSteppersMod;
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
 * Upgraded Towering (~4.2-block) Ethereal Phantom / Anime Wind Monster Colossus.
 * Rendered with THREE GPU passes in-game:
 * 1) Translucent misty phantom silhouette framing the suspended player inside its open chest core
 * 2) Live scrolling RenderType.breezeWind flowing wind-current coat racing up & around the colossus
 * 3) Pure luminous RenderType.eyes piercing pale-cyan eyes glowing cleanly through the wind mist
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
    private final ModelPart vortexUpper;
    private final ModelPart vortexMid;
    private final ModelPart vortexLower;
    private final ModelPart leftArm;
    private final ModelPart rightArm;
    private final ModelPart leftShoulder;
    private final ModelPart rightShoulder;

    public WindMonsterModel(ModelPart root) {
        this.root = root;
        this.head = root.getChild("head");
        this.torsoShell = root.getChild("torso_shell");
        this.vortexUpper = root.getChild("vortex_upper");
        this.vortexMid = root.getChild("vortex_mid");
        this.vortexLower = root.getChild("vortex_lower");
        this.leftArm = root.getChild("left_arm");
        this.rightArm = root.getChild("right_arm");
        this.leftShoulder = root.getChild("left_shoulder");
        this.rightShoulder = root.getChild("right_shoulder");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();

        // Sculpted tapered spectral phantom hood/mask towering above player
        PartDefinition head = root.addOrReplaceChild("head",
                CubeListBuilder.create()
                        .texOffs(0, 0).addBox(-5.5F, -9.5F, -5.5F, 11.0F, 9.5F, 10.5F, CubeDeformation.NONE)
                        // Sharp pointed phantom hood cowl crest
                        .texOffs(18, 22).addBox(-3.0F, -14.5F, -3.5F, 6.0F, 5.5F, 9.5F, CubeDeformation.NONE)
                        // Tapered wispy jaw/chin
                        .texOffs(46, 0).addBox(-3.8F, -1.2F, -5.0F, 7.6F, 2.8F, 6.2F, CubeDeformation.NONE),
                PartPose.offset(0.0F, -25.0F, -1.0F)
        );
        // Swept curved 2-segment spectral horns
        PartDefinition hornL = head.addOrReplaceChild("horn_l",
                CubeListBuilder.create().texOffs(0, 22).addBox(-1.5F, -7.5F, -1.5F, 3.0F, 8.0F, 3.2F, CubeDeformation.NONE),
                PartPose.offsetAndRotation(5.5F, -8.5F, -1.0F, -0.32F, 0.0F, 0.36F)
        );
        hornL.addOrReplaceChild("horn_l_tip",
                CubeListBuilder.create().texOffs(0, 22).addBox(-1.0F, -7.5F, -1.0F, 2.0F, 8.0F, 2.2F, CubeDeformation.NONE),
                PartPose.offsetAndRotation(0.4F, -7.0F, 0.0F, -0.36F, 0.0F, 0.22F)
        );
        PartDefinition hornR = head.addOrReplaceChild("horn_r",
                CubeListBuilder.create().texOffs(0, 22).addBox(-1.5F, -7.5F, -1.5F, 3.0F, 8.0F, 3.2F, CubeDeformation.NONE),
                PartPose.offsetAndRotation(-5.5F, -8.5F, -1.0F, -0.32F, 0.0F, -0.36F)
        );
        hornR.addOrReplaceChild("horn_r_tip",
                CubeListBuilder.create().texOffs(0, 22).addBox(-1.0F, -7.5F, -1.0F, 2.0F, 8.0F, 2.2F, CubeDeformation.NONE),
                PartPose.offsetAndRotation(-0.4F, -7.0F, 0.0F, -0.36F, 0.0F, -0.22F)
        );
        // Piercing glowing pale-cyan eyes (rendered separately via RenderType.eyes!)
        head.addOrReplaceChild("eyes",
                CubeListBuilder.create()
                        .texOffs(46, 14).addBox(-4.4F, -6.2F, -5.85F, 3.2F, 1.7F, 0.6F, CubeDeformation.NONE)
                        .texOffs(46, 14).addBox(1.2F, -6.2F, -5.85F, 3.2F, 1.7F, 0.6F, CubeDeformation.NONE),
                PartPose.ZERO
        );

        // Swept spectral wind pauldrons with tapered streaming wing-fins
        root.addOrReplaceChild("left_shoulder",
                CubeListBuilder.create()
                        .texOffs(0, 38).addBox(0.0F, -4.5F, -5.5F, 10.5F, 7.5F, 11.5F, CubeDeformation.NONE)
                        .texOffs(48, 38).addBox(5.5F, -10.5F, -2.0F, 4.0F, 8.5F, 8.0F, CubeDeformation.NONE)
                        .texOffs(48, 38).addBox(8.5F, -14.5F, 1.5F, 2.4F, 6.5F, 7.0F, CubeDeformation.NONE),
                PartPose.offsetAndRotation(11.0F, -18.5F, 0.0F, -0.14F, 0.0F, 0.16F)
        );
        root.addOrReplaceChild("right_shoulder",
                CubeListBuilder.create()
                        .texOffs(0, 38).addBox(-10.5F, -4.5F, -5.5F, 10.5F, 7.5F, 11.5F, CubeDeformation.NONE)
                        .texOffs(48, 38).addBox(-9.5F, -10.5F, -2.0F, 4.0F, 8.5F, 8.0F, CubeDeformation.NONE)
                        .texOffs(48, 38).addBox(-10.9F, -14.5F, 1.5F, 2.4F, 6.5F, 7.0F, CubeDeformation.NONE),
                PartPose.offsetAndRotation(-11.0F, -18.5F, 0.0F, -0.14F, 0.0F, -0.16F)
        );

        // Open ghostly ribcage & billowing rear wind cloak framing the suspended player in center
        root.addOrReplaceChild("torso_shell",
                CubeListBuilder.create()
                        .texOffs(0, 62).addBox(-11.5F, -20.0F, 8.0F, 23.0F, 24.0F, 3.0F, CubeDeformation.NONE)
                        // 6 curved floating wind rib-streamers
                        .texOffs(58, 62).addBox(-14.5F, -16.0F, -4.5F, 2.6F, 2.8F, 13.5F, CubeDeformation.NONE)
                        .texOffs(58, 62).addBox(11.9F, -16.0F, -4.5F, 2.6F, 2.8F, 13.5F, CubeDeformation.NONE)
                        .texOffs(58, 62).addBox(-13.5F, -10.0F, -3.5F, 2.4F, 2.6F, 12.0F, CubeDeformation.NONE)
                        .texOffs(58, 62).addBox(11.1F, -10.0F, -3.5F, 2.4F, 2.6F, 12.0F, CubeDeformation.NONE)
                        .texOffs(58, 62).addBox(-11.5F, -4.5F, -2.5F, 2.2F, 2.4F, 10.5F, CubeDeformation.NONE)
                        .texOffs(58, 62).addBox(9.3F, -4.5F, -2.5F, 2.2F, 2.4F, 10.5F, CubeDeformation.NONE),
                PartPose.ZERO
        );

        // Triple-tier swirling tornado funnel underneath the suspended player
        buildVortexRing(root, "vortex_upper", 11.5F, 2.6F, 3.2F, 4.5F);
        buildVortexRing(root, "vortex_mid", 8.5F, 2.2F, 3.6F, 10.0F);
        buildVortexRing(root, "vortex_lower", 5.2F, 1.8F, 4.2F, 15.5F);

        // Sleek elongated forearms + arched palms + curved 2-segment phantom claws
        buildClawedArm(root, "left_arm", true);
        buildClawedArm(root, "right_arm", false);

        return LayerDefinition.create(mesh, 128, 128);
    }

    private static void buildVortexRing(PartDefinition root, String name, float r, float thick, float h, float yOff) {
        root.addOrReplaceChild(name,
                CubeListBuilder.create()
                        .texOffs(0, 92).addBox(-r, 0.0F, -r, r * 2.0F, h, thick, CubeDeformation.NONE)
                        .texOffs(0, 92).addBox(-r, 0.0F, r - thick, r * 2.0F, h, thick, CubeDeformation.NONE)
                        .texOffs(52, 92).addBox(-r, 0.0F, -r + thick, thick, h, (r - thick) * 2.0F, CubeDeformation.NONE)
                        .texOffs(52, 92).addBox(r - thick, 0.0F, -r + thick, thick, h, (r - thick) * 2.0F, CubeDeformation.NONE),
                PartPose.offset(0.0F, yOff, 0.0F)
        );
    }

    private static void buildClawedArm(PartDefinition root, String name, boolean isLeft) {
        float x = isLeft ? 21.5F : -21.5F;
        PartDefinition arm = root.addOrReplaceChild(name,
                CubeListBuilder.create()
                        // Tapered ethereal forearm with swept elbow fin
                        .texOffs(80, 0).addBox(-3.8F, -2.0F, -3.8F, 7.6F, 15.5F, 7.6F, CubeDeformation.NONE)
                        .texOffs(48, 38).addBox(isLeft ? 3.2F : -5.4F, 1.0F, 1.0F, 2.2F, 10.0F, 5.5F, CubeDeformation.NONE)
                        // Sculpted phantom palm
                        .texOffs(80, 28).addBox(-4.6F, 13.5F, -4.8F, 9.2F, 6.5F, 6.8F, CubeDeformation.NONE),
                PartPose.offset(x, -12.5F, -2.0F)
        );

        // 3 articulated curved 2-segment razor wind claws + opposable thumb claw
        float[] cx = {-3.6F, 0.0F, 3.6F};
        for (int i = 0; i < 3; i++) {
            float len = i == 1 ? 6.8F : 5.8F;
            PartDefinition base = arm.addOrReplaceChild("claw_" + i,
                    CubeListBuilder.create().texOffs(94, 46).addBox(-1.0F, 0.0F, -1.1F, 2.0F, len, 2.2F, CubeDeformation.NONE),
                    PartPose.offsetAndRotation(cx[i], 19.5F, -4.2F, -0.35F, 0.0F, (i - 1) * 0.14F)
            );
            base.addOrReplaceChild("tip_" + i,
                    CubeListBuilder.create().texOffs(96, 56).addBox(-0.7F, 0.0F, -0.8F, 1.4F, len * 0.92F, 1.6F, CubeDeformation.NONE),
                    PartPose.offsetAndRotation(0.0F, len - 0.4F, 0.0F, -0.52F, 0.0F, 0.0F)
            );
        }
        arm.addOrReplaceChild("thumb",
                CubeListBuilder.create().texOffs(106, 46).addBox(-1.0F, 0.0F, -1.1F, 2.0F, 7.2F, 2.2F, CubeDeformation.NONE),
                PartPose.offsetAndRotation(isLeft ? -5.0F : 5.0F, 15.5F, -4.8F, -0.58F, 0.0F, isLeft ? -0.42F : 0.42F)
        );
    }

    public void render(
            PoseStack poseStack,
            MultiBufferSource buffer,
            float ageInTicks,
            float headYawDeg,
            float headPitchDeg,
            float energyFraction,
            boolean isRocketFlying,
            boolean tendrilActive
    ) {
        float hover = Mth.sin(ageInTicks * 0.14F) * 1.5F;
        this.head.y = -25.0F + hover * 0.55F;
        this.head.yRot = headYawDeg * Mth.DEG_TO_RAD * 0.65F;
        this.head.xRot = headPitchDeg * Mth.DEG_TO_RAD * 0.45F;

        this.vortexUpper.yRot = ageInTicks * 0.24F;
        this.vortexMid.yRot = -ageInTicks * 0.34F;
        this.vortexLower.yRot = ageInTicks * 0.48F;
        this.leftShoulder.y = -18.5F + hover * 0.6F;
        this.rightShoulder.y = -18.5F + hover * 0.6F;

        if (isRocketFlying) {
            this.leftArm.xRot = -2.45F;
            this.rightArm.xRot = -2.45F;
            this.leftArm.zRot = -0.22F;
            this.rightArm.zRot = 0.22F;
        } else {
            float sway = Mth.sin(ageInTicks * 0.12F) * 0.16F;
            this.leftArm.xRot = -0.58F + sway;
            this.rightArm.xRot = tendrilActive ? -1.52F : (-0.58F - sway);
            this.leftArm.zRot = -0.18F + sway * 0.45F;
            this.rightArm.zRot = 0.18F - sway * 0.45F;
        }

        // Diegetic minimalist energy feedback (zero HUD bars): aura opacity & brightness subtly breathe with energy
        float alphaBase = Mth.clamp(0.32F + energyFraction * 0.30F + Mth.sin(ageInTicks * 0.22F) * 0.04F, 0.26F, 0.68F);
        int baseTint = FastColor.ARGB32.color((int) (alphaBase * 255.0F), 215, 248, 255);

        // Pass 1: Ghostly misty translucent silhouette
        VertexConsumer bodyVc = buffer.getBuffer(RenderType.entityTranslucent(TEXTURE));
        this.root.render(poseStack, bodyVc, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, baseTint);

        // Pass 2: Live scrolling RenderType.breezeWind wind currents racing upward across the entire colossus!
        poseStack.pushPose();
        poseStack.scale(1.035F, 1.025F, 1.035F);
        float scrollU = (ageInTicks * 0.018F) % 1.0F;
        float scrollV = (-ageInTicks * 0.055F) % 1.0F;
        int windTint = FastColor.ARGB32.color((int) Mth.clamp((0.48F + energyFraction * 0.38F) * 255.0F, 100, 230), 235, 254, 255);
        VertexConsumer windVc = buffer.getBuffer(RenderType.breezeWind(WIND_FLOW_TEX, scrollU, scrollV));
        this.root.render(poseStack, windVc, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, windTint);
        poseStack.popPose();

        // Pass 3: Piercing luminous pale-cyan eyes glowing cleanly through the wind shroud!
        VertexConsumer eyesVc = buffer.getBuffer(RenderType.eyes(EYES_TEXTURE));
        this.root.render(poseStack, eyesVc, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
    }
}
