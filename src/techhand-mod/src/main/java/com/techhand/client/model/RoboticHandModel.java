package com.techhand.client.model;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.techhand.TechHandMod;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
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
 * Articulated Blockbench-authored Minecraft robotic hands model (synced 1:1 with blockbench/tech_hand.bbmodel).
 * - Left hand: layered titanium/gunmetal cybernetic gauntlet, 5 articulated fingers,
 *   4-rail crystal-clear Minecraft glass reactor bay, and a dual-gyro rotating radioactive core.
 * - Right hand: matching 5-finger robotic gauntlet with recessed glass plasma conduit cells
 *   pulsing in sync with the left hand's reactor core.
 */
public class RoboticHandModel {
    public static final ModelLayerLocation METAL_LAYER = new ModelLayerLocation(
            ResourceLocation.fromNamespaceAndPath(TechHandMod.MOD_ID, "robotic_hand_metal"), "main");
    public static final ModelLayerLocation GLASS_LAYER = new ModelLayerLocation(
            ResourceLocation.fromNamespaceAndPath(TechHandMod.MOD_ID, "robotic_hand_glass"), "main");

    public static final ResourceLocation METAL_TEXTURE =
            ResourceLocation.fromNamespaceAndPath(TechHandMod.MOD_ID, "textures/entity/robotic_hand_metal.png");
    public static final ResourceLocation GLOW_TEXTURE =
            ResourceLocation.fromNamespaceAndPath(TechHandMod.MOD_ID, "textures/entity/robotic_hand_glow.png");
    public static final ResourceLocation GLASS_TEXTURE =
            ResourceLocation.fromNamespaceAndPath(TechHandMod.MOD_ID, "textures/entity/robotic_hand_glass.png");

    private final ModelPart leftChassis;
    private final ModelPart[] leftFingerBases;
    private final ModelPart[] leftFingerTips;
    private final float[] leftFingerBaseRestX = {-0.1222F, -0.1745F, -0.2269F, -0.2793F};
    private final float[] leftFingerTipRestX = {-0.2443F, -0.2967F, -0.3491F, -0.4014F};
    private final ModelPart leftThumbBase;
    private final ModelPart leftThumbTip;

    private final ModelPart coreIsotope;
    private final ModelPart coreRingOuter;
    private final ModelPart coreRingInner;

    private final ModelPart rightChassis;
    private final ModelPart[] rightCells;
    private final ModelPart[] rightFingerBases;
    private final ModelPart[] rightFingerTips;
    private final ModelPart rightThumbBase;
    private final ModelPart rightThumbTip;

    private final ModelPart leftGlass;
    private final ModelPart rightGlass;

    public RoboticHandModel(ModelPart metalRoot, ModelPart glassRoot) {
        this.leftChassis = metalRoot.getChild("left_chassis");
        String[] lfNames = {"l_index", "l_middle", "l_ring", "l_pinky"};
        this.leftFingerBases = new ModelPart[4];
        this.leftFingerTips = new ModelPart[4];
        for (int i = 0; i < 4; i++) {
            this.leftFingerBases[i] = metalRoot.getChild(lfNames[i] + "_base");
            this.leftFingerTips[i] = this.leftFingerBases[i].getChild(lfNames[i] + "_tip");
        }
        this.leftThumbBase = metalRoot.getChild("l_thumb_base");
        this.leftThumbTip = this.leftThumbBase.getChild("l_thumb_tip");

        this.coreIsotope = metalRoot.getChild("core_isotope");
        this.coreRingOuter = metalRoot.getChild("core_ring_outer");
        this.coreRingInner = metalRoot.getChild("core_ring_inner");

        this.rightChassis = metalRoot.getChild("right_chassis");
        this.rightCells = new ModelPart[]{
                metalRoot.getChild("right_cell_0"),
                metalRoot.getChild("right_cell_1"),
                metalRoot.getChild("right_cell_2")
        };
        String[] rfNames = {"r_index", "r_middle", "r_ring", "r_pinky"};
        this.rightFingerBases = new ModelPart[4];
        this.rightFingerTips = new ModelPart[4];
        for (int i = 0; i < 4; i++) {
            this.rightFingerBases[i] = metalRoot.getChild(rfNames[i] + "_base");
            this.rightFingerTips[i] = this.rightFingerBases[i].getChild(rfNames[i] + "_tip");
        }
        this.rightThumbBase = metalRoot.getChild("r_thumb_base");
        this.rightThumbTip = this.rightThumbBase.getChild("r_thumb_tip");

        this.leftGlass = glassRoot.getChild("left_glass");
        this.rightGlass = glassRoot.getChild("right_glass");
    }

    public static LayerDefinition createMetalLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition p_left_chassis = root.addOrReplaceChild("left_chassis", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-1.900F, 0.000F, -1.800F, 3.800F, 3.200F, 3.600F)
                .texOffs(13, 0).addBox(-1.600F, 0.200F, 1.600F, 3.200F, 2.800F, 0.500F)
                .texOffs(22, 0).addBox(-2.200F, 0.300F, -1.200F, 0.500F, 2.700F, 2.400F)
                .texOffs(29, 0).addBox(1.700F, 0.300F, -1.200F, 0.500F, 2.700F, 2.400F)
                .texOffs(36, 0).addBox(-2.100F, 2.900F, -2.000F, 4.200F, 0.700F, 4.000F)
                .texOffs(53, 0).addBox(-1.700F, 3.400F, -1.900F, 3.400F, 4.600F, 0.900F)
                .texOffs(62, 0).addBox(-2.050F, 3.400F, 1.350F, 0.650F, 4.700F, 0.650F)
                .texOffs(67, 0).addBox(1.400F, 3.400F, 1.350F, 0.650F, 4.700F, 0.650F)
                .texOffs(72, 0).addBox(-2.050F, 3.400F, -1.950F, 0.650F, 4.700F, 0.650F)
                .texOffs(77, 0).addBox(1.400F, 3.400F, -1.950F, 0.650F, 4.700F, 0.650F)
                .texOffs(82, 0).addBox(-2.400F, 3.800F, -0.500F, 0.450F, 3.800F, 0.900F)
                .texOffs(87, 0).addBox(1.950F, 3.800F, -0.500F, 0.450F, 3.800F, 0.900F)
                .texOffs(92, 0).addBox(-1.100F, 3.300F, -0.700F, 2.200F, 0.600F, 1.800F)
                .texOffs(99, 0).addBox(-1.100F, 7.500F, -0.700F, 2.200F, 0.600F, 1.800F)
                .texOffs(106, 0).addBox(-2.100F, 7.900F, -2.000F, 4.200F, 0.700F, 4.000F)
                .texOffs(0, 7).addBox(-1.700F, 8.500F, -1.400F, 3.400F, 1.100F, 2.800F)
                .texOffs(11, 7).addBox(-2.100F, 8.600F, -0.600F, 0.500F, 0.900F, 1.200F)
                .texOffs(16, 7).addBox(1.600F, 8.600F, -0.600F, 0.500F, 0.900F, 1.200F)
                .texOffs(21, 7).addBox(-1.000F, 8.400F, 1.200F, 0.450F, 1.400F, 0.450F)
                .texOffs(26, 7).addBox(0.550F, 8.400F, 1.200F, 0.450F, 1.400F, 0.450F)
                .texOffs(31, 7).addBox(-2.000F, 9.500F, -1.200F, 4.000F, 3.100F, 2.400F)
                .texOffs(44, 7).addBox(-1.850F, 9.600F, 0.850F, 3.700F, 2.800F, 0.650F)
                .texOffs(53, 7).addBox(-2.150F, 12.000F, 0.650F, 4.300F, 0.850F, 1.050F)
                , PartPose.ZERO);
        PartDefinition p_l_index_base = root.addOrReplaceChild("l_index_base", CubeListBuilder.create()
                .texOffs(64, 7).addBox(-0.420F, -0.200F, -0.450F, 0.840F, 0.550F, 0.900F)
                .texOffs(69, 7).addBox(-0.400F, 0.200F, -0.420F, 0.800F, 1.950F, 0.840F)
                , PartPose.offsetAndRotation(1.450F, 12.550F, 0.100F, -0.1222F, 0.0000F, 0.0000F));
        PartDefinition p_l_index_tip = p_l_index_base.addOrReplaceChild("l_index_tip", CubeListBuilder.create()
                .texOffs(74, 7).addBox(-0.360F, 0.000F, -0.380F, 0.720F, 1.500F, 0.760F)
                , PartPose.offsetAndRotation(0.000F, 2.100F, 0.000F, -0.2443F, 0.0000F, 0.0000F));
        PartDefinition p_l_middle_base = root.addOrReplaceChild("l_middle_base", CubeListBuilder.create()
                .texOffs(79, 7).addBox(-0.420F, -0.200F, -0.450F, 0.840F, 0.550F, 0.900F)
                .texOffs(84, 7).addBox(-0.400F, 0.200F, -0.420F, 0.800F, 2.150F, 0.840F)
                , PartPose.offsetAndRotation(0.480F, 12.550F, 0.100F, -0.1745F, 0.0000F, 0.0000F));
        PartDefinition p_l_middle_tip = p_l_middle_base.addOrReplaceChild("l_middle_tip", CubeListBuilder.create()
                .texOffs(89, 7).addBox(-0.360F, 0.000F, -0.380F, 0.720F, 1.600F, 0.760F)
                , PartPose.offsetAndRotation(0.000F, 2.300F, 0.000F, -0.2967F, 0.0000F, 0.0000F));
        PartDefinition p_l_ring_base = root.addOrReplaceChild("l_ring_base", CubeListBuilder.create()
                .texOffs(94, 7).addBox(-0.420F, -0.200F, -0.450F, 0.840F, 0.550F, 0.900F)
                .texOffs(99, 7).addBox(-0.400F, 0.200F, -0.420F, 0.800F, 1.950F, 0.840F)
                , PartPose.offsetAndRotation(-0.480F, 12.550F, 0.100F, -0.2269F, 0.0000F, 0.0000F));
        PartDefinition p_l_ring_tip = p_l_ring_base.addOrReplaceChild("l_ring_tip", CubeListBuilder.create()
                .texOffs(104, 7).addBox(-0.360F, 0.000F, -0.380F, 0.720F, 1.500F, 0.760F)
                , PartPose.offsetAndRotation(0.000F, 2.100F, 0.000F, -0.3491F, 0.0000F, 0.0000F));
        PartDefinition p_l_pinky_base = root.addOrReplaceChild("l_pinky_base", CubeListBuilder.create()
                .texOffs(109, 7).addBox(-0.420F, -0.200F, -0.450F, 0.840F, 0.550F, 0.900F)
                .texOffs(114, 7).addBox(-0.400F, 0.200F, -0.420F, 0.800F, 1.600F, 0.840F)
                , PartPose.offsetAndRotation(-1.420F, 12.550F, 0.100F, -0.2793F, 0.0000F, 0.0000F));
        PartDefinition p_l_pinky_tip = p_l_pinky_base.addOrReplaceChild("l_pinky_tip", CubeListBuilder.create()
                .texOffs(119, 7).addBox(-0.360F, 0.000F, -0.380F, 0.720F, 1.250F, 0.760F)
                , PartPose.offsetAndRotation(0.000F, 1.750F, 0.000F, -0.4014F, 0.0000F, 0.0000F));
        PartDefinition p_l_thumb_base = root.addOrReplaceChild("l_thumb_base", CubeListBuilder.create()
                .texOffs(124, 7).addBox(-0.450F, -0.250F, -0.480F, 0.900F, 0.650F, 0.960F)
                .texOffs(0, 13).addBox(-0.440F, 0.250F, -0.460F, 0.880F, 1.600F, 0.920F)
                , PartPose.offsetAndRotation(1.950F, 10.350F, -0.250F, -0.2094F, 0.0000F, -0.5934F));
        PartDefinition p_l_thumb_tip = p_l_thumb_base.addOrReplaceChild("l_thumb_tip", CubeListBuilder.create()
                .texOffs(5, 13).addBox(-0.400F, 0.000F, -0.420F, 0.800F, 1.350F, 0.840F)
                , PartPose.offsetAndRotation(0.000F, 1.800F, 0.000F, -0.3142F, 0.0000F, 0.3840F));
        PartDefinition p_core_isotope = root.addOrReplaceChild("core_isotope", CubeListBuilder.create()
                .texOffs(10, 13).addBox(-2.000F, -2.000F, -2.000F, 4.000F, 4.000F, 4.000F)
                , PartPose.offset(0.000F, 5.750F, 0.250F));
        PartDefinition p_core_ring_outer = root.addOrReplaceChild("core_ring_outer", CubeListBuilder.create()
                .texOffs(27, 13).addBox(-1.300F, -0.180F, 1.000F, 2.600F, 0.360F, 0.300F)
                .texOffs(34, 13).addBox(-1.300F, -0.180F, -1.300F, 2.600F, 0.360F, 0.300F)
                .texOffs(41, 13).addBox(-1.300F, -0.180F, -1.000F, 0.300F, 0.360F, 2.000F)
                .texOffs(48, 13).addBox(1.000F, -0.180F, -1.000F, 0.300F, 0.360F, 2.000F)
                , PartPose.offset(0.000F, 5.750F, 0.250F));
        PartDefinition p_core_ring_inner = root.addOrReplaceChild("core_ring_inner", CubeListBuilder.create()
                .texOffs(55, 13).addBox(-1.080F, 0.820F, -0.160F, 2.160F, 0.260F, 0.320F)
                .texOffs(62, 13).addBox(-1.080F, -1.080F, -0.160F, 2.160F, 0.260F, 0.320F)
                .texOffs(69, 13).addBox(-1.080F, -0.820F, -0.160F, 0.260F, 1.640F, 0.320F)
                .texOffs(74, 13).addBox(0.820F, -0.820F, -0.160F, 0.260F, 1.640F, 0.320F)
                , PartPose.offset(0.000F, 5.750F, 0.250F));
        PartDefinition p_right_chassis = root.addOrReplaceChild("right_chassis", CubeListBuilder.create()
                .texOffs(79, 13).addBox(-1.900F, 0.000F, -1.800F, 3.800F, 3.300F, 3.600F)
                .texOffs(92, 13).addBox(-1.600F, 0.200F, 1.600F, 3.200F, 2.900F, 0.500F)
                .texOffs(101, 13).addBox(-2.200F, 0.300F, -1.200F, 0.500F, 2.800F, 2.400F)
                .texOffs(108, 13).addBox(1.700F, 0.300F, -1.200F, 0.500F, 2.800F, 2.400F)
                .texOffs(0, 22).addBox(-2.100F, 3.000F, -2.000F, 4.200F, 0.650F, 4.000F)
                .texOffs(17, 22).addBox(-1.900F, 3.500F, -1.900F, 3.800F, 4.500F, 2.400F)
                .texOffs(28, 22).addBox(-2.150F, 3.600F, -0.800F, 0.650F, 4.400F, 2.500F)
                .texOffs(35, 22).addBox(1.500F, 3.600F, -0.800F, 0.650F, 4.400F, 2.500F)
                .texOffs(42, 22).addBox(-2.400F, 3.900F, -0.500F, 0.450F, 3.600F, 0.850F)
                .texOffs(47, 22).addBox(1.950F, 3.900F, -0.500F, 0.450F, 3.600F, 0.850F)
                .texOffs(52, 22).addBox(-1.200F, 4.500F, 0.450F, 2.400F, 0.350F, 1.050F)
                .texOffs(59, 22).addBox(-1.200F, 6.400F, 0.450F, 2.400F, 0.350F, 1.050F)
                .texOffs(66, 22).addBox(-2.100F, 7.900F, -2.000F, 4.200F, 0.650F, 4.000F)
                .texOffs(83, 22).addBox(-1.700F, 8.500F, -1.400F, 3.400F, 1.100F, 2.800F)
                .texOffs(94, 22).addBox(-2.100F, 8.600F, -0.600F, 0.500F, 0.900F, 1.200F)
                .texOffs(99, 22).addBox(1.600F, 8.600F, -0.600F, 0.500F, 0.900F, 1.200F)
                .texOffs(104, 22).addBox(-1.000F, 8.400F, 1.200F, 0.450F, 1.400F, 0.450F)
                .texOffs(109, 22).addBox(0.550F, 8.400F, 1.200F, 0.450F, 1.400F, 0.450F)
                .texOffs(114, 22).addBox(-2.000F, 9.500F, -1.200F, 4.000F, 3.100F, 2.400F)
                .texOffs(0, 29).addBox(-1.850F, 9.600F, 0.850F, 3.700F, 2.800F, 0.650F)
                .texOffs(9, 29).addBox(-2.150F, 12.000F, 0.650F, 4.300F, 0.850F, 1.050F)
                , PartPose.ZERO);
        PartDefinition p_right_cell_0 = root.addOrReplaceChild("right_cell_0", CubeListBuilder.create()
                .texOffs(20, 29).addBox(-0.850F, 3.800F, 0.550F, 1.700F, 0.950F, 0.750F)
                , PartPose.ZERO);
        PartDefinition p_right_cell_1 = root.addOrReplaceChild("right_cell_1", CubeListBuilder.create()
                .texOffs(25, 29).addBox(-0.850F, 5.050F, 0.550F, 1.700F, 1.200F, 0.750F)
                , PartPose.ZERO);
        PartDefinition p_right_cell_2 = root.addOrReplaceChild("right_cell_2", CubeListBuilder.create()
                .texOffs(30, 29).addBox(-0.850F, 6.850F, 0.550F, 1.700F, 0.950F, 0.750F)
                , PartPose.ZERO);
        PartDefinition p_r_index_base = root.addOrReplaceChild("r_index_base", CubeListBuilder.create()
                .texOffs(35, 29).addBox(-0.420F, -0.200F, -0.450F, 0.840F, 0.550F, 0.900F)
                .texOffs(40, 29).addBox(-0.400F, 0.200F, -0.420F, 0.800F, 1.950F, 0.840F)
                , PartPose.offsetAndRotation(-1.450F, 12.550F, 0.100F, -0.1222F, 0.0000F, 0.0000F));
        PartDefinition p_r_index_tip = p_r_index_base.addOrReplaceChild("r_index_tip", CubeListBuilder.create()
                .texOffs(45, 29).addBox(-0.360F, 0.000F, -0.380F, 0.720F, 1.500F, 0.760F)
                , PartPose.offsetAndRotation(0.000F, 2.100F, 0.000F, -0.2443F, 0.0000F, 0.0000F));
        PartDefinition p_r_middle_base = root.addOrReplaceChild("r_middle_base", CubeListBuilder.create()
                .texOffs(50, 29).addBox(-0.420F, -0.200F, -0.450F, 0.840F, 0.550F, 0.900F)
                .texOffs(55, 29).addBox(-0.400F, 0.200F, -0.420F, 0.800F, 2.150F, 0.840F)
                , PartPose.offsetAndRotation(-0.480F, 12.550F, 0.100F, -0.1745F, 0.0000F, 0.0000F));
        PartDefinition p_r_middle_tip = p_r_middle_base.addOrReplaceChild("r_middle_tip", CubeListBuilder.create()
                .texOffs(60, 29).addBox(-0.360F, 0.000F, -0.380F, 0.720F, 1.600F, 0.760F)
                , PartPose.offsetAndRotation(0.000F, 2.300F, 0.000F, -0.2967F, 0.0000F, 0.0000F));
        PartDefinition p_r_ring_base = root.addOrReplaceChild("r_ring_base", CubeListBuilder.create()
                .texOffs(65, 29).addBox(-0.420F, -0.200F, -0.450F, 0.840F, 0.550F, 0.900F)
                .texOffs(70, 29).addBox(-0.400F, 0.200F, -0.420F, 0.800F, 1.950F, 0.840F)
                , PartPose.offsetAndRotation(0.480F, 12.550F, 0.100F, -0.2269F, 0.0000F, 0.0000F));
        PartDefinition p_r_ring_tip = p_r_ring_base.addOrReplaceChild("r_ring_tip", CubeListBuilder.create()
                .texOffs(75, 29).addBox(-0.360F, 0.000F, -0.380F, 0.720F, 1.500F, 0.760F)
                , PartPose.offsetAndRotation(0.000F, 2.100F, 0.000F, -0.3491F, 0.0000F, 0.0000F));
        PartDefinition p_r_pinky_base = root.addOrReplaceChild("r_pinky_base", CubeListBuilder.create()
                .texOffs(80, 29).addBox(-0.420F, -0.200F, -0.450F, 0.840F, 0.550F, 0.900F)
                .texOffs(85, 29).addBox(-0.400F, 0.200F, -0.420F, 0.800F, 1.600F, 0.840F)
                , PartPose.offsetAndRotation(1.420F, 12.550F, 0.100F, -0.2793F, 0.0000F, 0.0000F));
        PartDefinition p_r_pinky_tip = p_r_pinky_base.addOrReplaceChild("r_pinky_tip", CubeListBuilder.create()
                .texOffs(90, 29).addBox(-0.360F, 0.000F, -0.380F, 0.720F, 1.250F, 0.760F)
                , PartPose.offsetAndRotation(0.000F, 1.750F, 0.000F, -0.4014F, 0.0000F, 0.0000F));
        PartDefinition p_r_thumb_base = root.addOrReplaceChild("r_thumb_base", CubeListBuilder.create()
                .texOffs(95, 29).addBox(-0.450F, -0.250F, -0.480F, 0.900F, 0.650F, 0.960F)
                .texOffs(100, 29).addBox(-0.440F, 0.250F, -0.460F, 0.880F, 1.600F, 0.920F)
                , PartPose.offsetAndRotation(-1.950F, 10.350F, -0.250F, -0.2094F, 0.0000F, 0.5934F));
        PartDefinition p_r_thumb_tip = p_r_thumb_base.addOrReplaceChild("r_thumb_tip", CubeListBuilder.create()
                .texOffs(105, 29).addBox(-0.400F, 0.000F, -0.420F, 0.800F, 1.350F, 0.840F)
                , PartPose.offsetAndRotation(0.000F, 1.800F, 0.000F, -0.3142F, 0.0000F, -0.3840F));
        return LayerDefinition.create(mesh, 128, 128);
    }

    public static LayerDefinition createGlassLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition p_left_glass = root.addOrReplaceChild("left_glass", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-3.000F, -4.000F, -3.000F, 6.000F, 8.000F, 6.000F)
                , PartPose.offset(0.000F, 5.750F, 0.000F));
        PartDefinition p_right_glass = root.addOrReplaceChild("right_glass", CubeListBuilder.create()
                .texOffs(25, 0).addBox(-2.500F, -4.000F, -1.200F, 5.000F, 8.000F, 2.400F)
                , PartPose.offset(0.000F, 5.750F, 1.150F));
        return LayerDefinition.create(mesh, 64, 64);
    }

    private void animateFingers(ModelPart[] bases, ModelPart[] tips, ModelPart thumbBase,
                                float pulseTime, float flexAmount, boolean isRight) {
        for (int i = 0; i < 4; i++) {
            float idle = Mth.sin(pulseTime * 0.65F + i * 0.45F + (isRight ? 1.1F : 0.0F)) * 0.045F;
            float clench = flexAmount * 0.65F;
            bases[i].xRot = leftFingerBaseRestX[i] - idle - clench;
            tips[i].xRot = leftFingerTipRestX[i] - idle * 1.4F - clench * 1.1F;
        }
        float thumbIdle = Mth.sin(pulseTime * 0.55F + (isRight ? 0.8F : 0.0F)) * 0.035F;
        thumbBase.xRot = -0.2094F - thumbIdle - flexAmount * 0.35F;
    }

    public void renderLeftArm(PoseStack poseStack, MultiBufferSource buffer, int packedLight,
                              float coreAngle, float pulseTime, float powerSurge, float clench) {
        animateFingers(this.leftFingerBases, this.leftFingerTips, this.leftThumbBase, pulseTime, clench, false);

        // 1. Opaque sculpted titanium/gunmetal chassis & articulated fingers
        VertexConsumer metal = buffer.getBuffer(RenderType.entityCutoutNoCull(METAL_TEXTURE));
        this.leftChassis.render(poseStack, metal, packedLight, OverlayTexture.NO_OVERLAY, 0xFFFFFFFF);
        for (ModelPart fb : this.leftFingerBases) {
            fb.render(poseStack, metal, packedLight, OverlayTexture.NO_OVERLAY, 0xFFFFFFFF);
        }
        this.leftThumbBase.render(poseStack, metal, packedLight, OverlayTexture.NO_OVERLAY, 0xFFFFFFFF);

        // 2. Fullbright surgical radioactive power conduits & knuckle diodes
        float veinPulse = 0.78F + 0.22F * Mth.sin(pulseTime * 1.6F) + powerSurge * 0.20F;
        int veinColor = FastColor.ARGB32.color(Mth.clamp((int) (veinPulse * 255.0F), 160, 255), 255, 255, 255);
        VertexConsumer glow = buffer.getBuffer(RenderType.entityTranslucentEmissive(GLOW_TEXTURE));
        this.leftChassis.render(poseStack, glow, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, veinColor);

        // 3. Multi-part Rotating Radioactive Core (fullbright Uranium-235 cube + dual orthogonal gyro rings!)
        this.coreIsotope.yRot = coreAngle;
        this.coreIsotope.xRot = coreAngle * 0.65F;
        this.coreIsotope.zRot = Mth.sin(coreAngle * 0.45F) * 0.4F;

        this.coreRingOuter.yRot = -coreAngle * 0.75F;
        this.coreRingOuter.zRot = coreAngle * 0.50F;
        this.coreRingOuter.xRot = Mth.cos(coreAngle * 0.35F) * 0.30F;

        this.coreRingInner.xRot = coreAngle * 0.90F;
        this.coreRingInner.yRot = coreAngle * 0.45F;
        this.coreRingInner.zRot = -coreAngle * 0.60F;

        // Render scaled Uranium cube cleanly around its pivot (0, 5.75, 0.25)
        poseStack.pushPose();
        this.coreIsotope.translateAndRotate(poseStack);
        poseStack.scale(0.45F, 0.45F, 0.45F);
        float oldX = this.coreIsotope.x, oldY = this.coreIsotope.y, oldZ = this.coreIsotope.z;
        float oldRx = this.coreIsotope.xRot, oldRy = this.coreIsotope.yRot, oldRz = this.coreIsotope.zRot;
        this.coreIsotope.setPos(0, 0, 0);
        this.coreIsotope.setRotation(0, 0, 0);
        this.coreIsotope.render(poseStack, metal, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 0xFFFFFFFF);
        this.coreIsotope.render(poseStack, glow, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 0xFFFFFFFF);
        // Subtle pulsing green radioactive halo shell
        float haloScale = 1.24F + 0.10F * Mth.sin(pulseTime * 2.4F) + powerSurge * 0.08F;
        int haloAlpha = Mth.clamp((int) ((0.22F + 0.12F * Mth.sin(pulseTime * 2.4F) + powerSurge * 0.16F) * 255.0F), 40, 140);
        poseStack.scale(haloScale, haloScale, haloScale);
        this.coreIsotope.render(poseStack, glow, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY,
                FastColor.ARGB32.color(haloAlpha, 150, 255, 130));
        this.coreIsotope.setPos(oldX, oldY, oldZ);
        this.coreIsotope.setRotation(oldRx, oldRy, oldRz);
        poseStack.popPose();

        // Render dual counter-rotating containment gyro rings
        this.coreRingOuter.render(poseStack, metal, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 0xFFFFFFFF);
        this.coreRingOuter.render(poseStack, glow, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 0xFFFFFFFF);
        this.coreRingInner.render(poseStack, metal, packedLight, OverlayTexture.NO_OVERLAY, 0xFFFFFFFF);

        // 4. Crystal-clear stepped Minecraft glass chamber rendered LAST for clean transparency
        VertexConsumer glass = buffer.getBuffer(RenderType.entityTranslucent(GLASS_TEXTURE));
        poseStack.pushPose();
        this.leftGlass.translateAndRotate(poseStack);
        poseStack.scale(0.60F, 0.56F, 0.58F);
        float gx = this.leftGlass.x, gy = this.leftGlass.y, gz = this.leftGlass.z;
        this.leftGlass.setPos(0, 0, 0);
        this.leftGlass.render(poseStack, glass, packedLight, OverlayTexture.NO_OVERLAY, 0xFFFFFFFF);
        this.leftGlass.setPos(gx, gy, gz);
        poseStack.popPose();
    }

    public void renderRightArm(PoseStack poseStack, MultiBufferSource buffer, int packedLight,
                               float pulseTime, float powerSurge, float clench) {
        animateFingers(this.rightFingerBases, this.rightFingerTips, this.rightThumbBase, pulseTime, clench, true);

        // 1. Opaque sculpted titanium/gunmetal chassis & articulated fingers
        VertexConsumer metal = buffer.getBuffer(RenderType.entityCutoutNoCull(METAL_TEXTURE));
        this.rightChassis.render(poseStack, metal, packedLight, OverlayTexture.NO_OVERLAY, 0xFFFFFFFF);
        for (ModelPart fb : this.rightFingerBases) {
            fb.render(poseStack, metal, packedLight, OverlayTexture.NO_OVERLAY, 0xFFFFFFFF);
        }
        this.rightThumbBase.render(poseStack, metal, packedLight, OverlayTexture.NO_OVERLAY, 0xFFFFFFFF);

        // 2. Fullbright glowing power veins & knuckle rivets
        float veinPulse = 0.78F + 0.22F * Mth.sin(pulseTime * 1.6F - 0.7F) + powerSurge * 0.20F;
        int veinColor = FastColor.ARGB32.color(Mth.clamp((int) (veinPulse * 255.0F), 160, 255), 255, 255, 255);
        VertexConsumer glow = buffer.getBuffer(RenderType.entityTranslucentEmissive(GLOW_TEXTURE));
        this.rightChassis.render(poseStack, glow, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, veinColor);

        // 3. Sequentially pulsing radioactive plasma cells inside the right glass window
        for (int i = 0; i < this.rightCells.length; i++) {
            float wave = 0.5F + 0.5F * Mth.sin(pulseTime * 2.2F - i * 1.15F);
            float intensity = Mth.clamp(0.45F + wave * 0.55F + powerSurge * 0.25F, 0.45F, 1.0F);
            int r = Mth.clamp((int) (135 + intensity * 120), 0, 255);
            int b = Mth.clamp((int) (95 + intensity * 115), 0, 255);
            int a = Mth.clamp((int) (185 + intensity * 70), 0, 255);
            this.rightCells[i].render(poseStack, glow, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY,
                    FastColor.ARGB32.color(a, r, 255, b));
        }

        // 4. Crystal-clear Minecraft glass conduit window rendered LAST
        VertexConsumer glass = buffer.getBuffer(RenderType.entityTranslucent(GLASS_TEXTURE));
        poseStack.pushPose();
        this.rightGlass.translateAndRotate(poseStack);
        poseStack.scale(0.56F, 0.56F, 0.50F);
        float gx = this.rightGlass.x, gy = this.rightGlass.y, gz = this.rightGlass.z;
        this.rightGlass.setPos(0, 0, 0);
        this.rightGlass.render(poseStack, glass, packedLight, OverlayTexture.NO_OVERLAY, 0xFFFFFFFF);
        this.rightGlass.setPos(gx, gy, gz);
        poseStack.popPose();
    }
}
