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
 * High-detail 3D Ethereal Phantom / Anime Wind winged aero boots model for the Air Steppers.
 * Uses multi-pass rendering:
 * 1) Brushed silver-white armored greaves & layered 3-feather swept wings
 * 2) Full-bright emissive pale-cyan ankle turbine vents, sole air-thrusters & wing highlights
 * 3) Live scrolling RenderType.breezeWind wind-coat aura around the boots during air movement
 */
public final class AirSteppersBootsModel {
    public static final ModelLayerLocation LAYER =
            new ModelLayerLocation(AirSteppersMod.id("air_steppers_boots"), "main");
    public static final ResourceLocation TEXTURE =
            AirSteppersMod.id("textures/entity/air_steppers_boots.png");
    public static final ResourceLocation GLOW_TEXTURE =
            AirSteppersMod.id("textures/entity/air_steppers_boots_glow.png");
    public static final ResourceLocation WIND_FLOW_TEX =
            AirSteppersMod.id("textures/entity/wind_swirl_flow.png");

    private final ModelPart leftBoot;
    private final ModelPart rightBoot;
    private final ModelPart leftWingTop;
    private final ModelPart leftWingMid;
    private final ModelPart leftWingLow;
    private final ModelPart rightWingTop;
    private final ModelPart rightWingMid;
    private final ModelPart rightWingLow;

    public AirSteppersBootsModel(ModelPart root) {
        this.leftBoot = root.getChild("left_boot");
        this.rightBoot = root.getChild("right_boot");
        this.leftWingTop = this.leftBoot.getChild("wing_top");
        this.leftWingMid = this.leftBoot.getChild("wing_mid");
        this.leftWingLow = this.leftBoot.getChild("wing_low");
        this.rightWingTop = this.rightBoot.getChild("wing_top");
        this.rightWingMid = this.rightBoot.getChild("wing_mid");
        this.rightWingLow = this.rightBoot.getChild("wing_low");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();

        buildBoot(root, "left_boot", true);
        buildBoot(root, "right_boot", false);

        return LayerDefinition.create(mesh, 64, 64);
    }

    private static void buildBoot(PartDefinition root, String name, boolean isLeft) {
        float outSign = isLeft ? 1.0F : -1.0F;
        PartDefinition boot = root.addOrReplaceChild(name,
                CubeListBuilder.create()
                        // Sculpted brushed silver-white boot cuff & shin plate
                        .texOffs(0, 0).addBox(-2.4F, 6.2F, -2.4F, 4.8F, 5.8F, 4.8F, new CubeDeformation(0.05F))
                        // Raised front shin aero ridge
                        .texOffs(2, 2).addBox(-1.6F, 5.5F, -2.75F, 3.2F, 4.4F, 0.7F, CubeDeformation.NONE)
                        // Glowing pale-cyan ankle wind turbine collar
                        .texOffs(0, 12).addBox(-2.65F, 7.0F, -2.65F, 5.3F, 1.4F, 5.3F, new CubeDeformation(0.02F))
                        // Sleek forward aero toe cap
                        .texOffs(0, 20).addBox(-2.2F, 9.5F, -3.65F, 4.4F, 2.4F, 1.65F, CubeDeformation.NONE)
                        // Sole air cushion & bounce thruster rim
                        .texOffs(22, 0).addBox(-2.55F, 11.4F, -3.75F, 5.1F, 1.0F, 6.6F, CubeDeformation.NONE)
                        // Rear heel thruster housing
                        .texOffs(22, 10).addBox(-1.6F, 8.0F, 2.2F, 3.2F, 3.6F, 1.3F, CubeDeformation.NONE),
                PartPose.ZERO
        );

        // Layered 3-feather swept translucent aerodynamic wing blades!
        boot.addOrReplaceChild("wing_top",
                CubeListBuilder.create()
                        .texOffs(0, 28).addBox(isLeft ? 0.0F : -0.6F, -1.5F, 0.0F, 0.6F, 2.2F, 6.2F, CubeDeformation.NONE)
                        .texOffs(16, 28).addBox(isLeft ? 0.15F : -0.65F, -2.2F, 3.4F, 0.5F, 1.5F, 4.2F, CubeDeformation.NONE),
                PartPose.offsetAndRotation(outSign * 2.45F, 7.4F, 0.5F, 0.36F, outSign * 0.36F, 0.0F)
        );
        boot.addOrReplaceChild("wing_mid",
                CubeListBuilder.create()
                        .texOffs(0, 38).addBox(isLeft ? 0.0F : -0.6F, -1.2F, 0.0F, 0.6F, 1.8F, 5.0F, CubeDeformation.NONE),
                PartPose.offsetAndRotation(outSign * 2.45F, 8.8F, 0.9F, 0.22F, outSign * 0.28F, 0.0F)
        );
        boot.addOrReplaceChild("wing_low",
                CubeListBuilder.create()
                        .texOffs(24, 38).addBox(isLeft ? 0.0F : -0.5F, -0.9F, 0.0F, 0.5F, 1.4F, 3.6F, CubeDeformation.NONE)
                        // Small inner stabilizing fin
                        .texOffs(28, 28).addBox(-outSign * 4.85F, -1.4F, 0.4F, 0.5F, 1.9F, 3.2F, CubeDeformation.NONE),
                PartPose.offsetAndRotation(outSign * 2.40F, 10.0F, 1.2F, 0.10F, outSign * 0.20F, 0.0F)
        );
    }

    public void renderBoot(
            PoseStack poseStack,
            MultiBufferSource buffer,
            int packedLight,
            boolean isLeft,
            float ageInTicks,
            float flightIntensity
    ) {
        float flutter = Mth.sin(ageInTicks * (0.34F + flightIntensity * 0.72F)) * (0.12F + flightIntensity * 0.28F);
        float spread = flightIntensity * 0.24F;
        if (isLeft) {
            this.leftWingTop.yRot = 0.36F + spread + flutter;
            this.leftWingMid.yRot = 0.28F + spread * 0.7F + flutter * 0.85F;
            this.leftWingLow.yRot = 0.20F + spread * 0.5F + flutter * 0.6F;
        } else {
            this.rightWingTop.yRot = -0.36F - spread - flutter;
            this.rightWingMid.yRot = -0.28F - spread * 0.7F - flutter * 0.85F;
            this.rightWingLow.yRot = -0.20F - spread * 0.5F - flutter * 0.6F;
        }

        ModelPart part = isLeft ? this.leftBoot : this.rightBoot;

        // Pass 1: Brushed silver-white sculpted boots & translucent wings
        VertexConsumer baseVc = buffer.getBuffer(RenderType.entityTranslucent(TEXTURE));
        part.render(poseStack, baseVc, packedLight, OverlayTexture.NO_OVERLAY);

        // Pass 2: Full-bright glowing pale-cyan turbine collar, sole thrusters & feathered wing glow
        VertexConsumer glowVc = buffer.getBuffer(RenderType.entityTranslucentEmissive(GLOW_TEXTURE));
        part.render(poseStack, glowVc, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);

        // Pass 3: Live animated Breeze wind-current sheath racing over the boots during air movement!
        if (flightIntensity > 0.05F) {
            poseStack.pushPose();
            poseStack.scale(1.06F, 1.04F, 1.06F);
            float scrollU = (ageInTicks * 0.045F) % 1.0F;
            float scrollV = (-ageInTicks * (0.08F + flightIntensity * 0.14F)) % 1.0F;
            VertexConsumer windVc = buffer.getBuffer(RenderType.breezeWind(WIND_FLOW_TEX, scrollU, scrollV));
            int alpha = (int) Mth.clamp(95 + flightIntensity * 125, 80, 225);
            part.render(poseStack, windVc, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY,
                    FastColor.ARGB32.color(alpha, 225, 252, 255));
            poseStack.popPose();
        }
    }
}
