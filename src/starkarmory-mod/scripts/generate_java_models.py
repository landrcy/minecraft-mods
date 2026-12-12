#!/usr/bin/env python3
"""
Generates com.starkarmory.client.model.IronManSuitModel.java directly from
suits_geometry_spec.json so every Minecraft ModelPart box, pivot, and UV matches
the Blockbench .bbmodel files and 128x128 pixel-art textures with 100% precision.
"""

import json
import os

SPEC_PATH = "/home/antigravity/minecraft-models/iron_man_stark_armory/suits_geometry_spec.json"
OUT_PATH = "/home/antigravity/landrcy/minecraft-mods/src/starkarmory-mod/src/main/java/com/starkarmory/client/model/IronManSuitModel.java"
os.makedirs(os.path.dirname(OUT_PATH), exist_ok=True)

with open(SPEC_PATH) as f:
    specs = json.load(f)


def emit_layer_method(method_name, bones):
    lines = [
        f"    public static LayerDefinition {method_name}() {{",
        "        MeshDefinition mesh = new MeshDefinition();",
        "        PartDefinition root = mesh.getRoot();",
    ]
    var_map = {None: "root"}
    for b in bones:
        bname = b["name"]
        parent_var = var_map[b["parent"]]
        px, py, pz = b["pivot"]
        vname = "p_" + bname
        var_map[bname] = vname
        lines.append(f"        PartDefinition {vname} = {parent_var}.addOrReplaceChild(\"{bname}\",")
        lines.append("                CubeListBuilder.create()")
        for c in b["cubes"]:
            ox, oy, oz = c["origin"]
            dx, dy, dz = c["size"]
            u, v = c["uv"]
            lines.append(
                f"                        .texOffs({u}, {v}).addBox({ox}f, {oy}f, {oz}f, {dx}f, {dy}f, {dz}f)"
            )
        lines.append(f"                , PartPose.offset({px}f, {py}f, {pz}f));")
    lines.append("        return LayerDefinition.create(mesh, 128, 128);")
    lines.append("    }")
    return "\n".join(lines)


java_code = f'''package com.starkarmory.client.model;

import com.starkarmory.StarkArmoryMod;
import com.starkarmory.suit.SuitState;
import com.starkarmory.suit.SuitType;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.Nullable;

/**
 * 1:1 Blockbench-synchronized 3D Iron Man armor model for Mark 46, Mark 50, and Mark 85.
 * Supports articulated folding faceplate, dorsal Sentry hatches, Mark 50 Crab Cannon / Nano Blade / Nano Shield / Wings,
 * Mark 85 6-Pod Lightning Refocuser / Holographic Shield / Nano Blade, nanite wave scaling, and boot thrusters.
 */
public class IronManSuitModel {{
    public static final ModelLayerLocation MARK46_LAYER = new ModelLayerLocation(
            Identifier.fromNamespaceAndPath(StarkArmoryMod.MOD_ID, "iron_man_mark46"), "main");
    public static final ModelLayerLocation MARK50_LAYER = new ModelLayerLocation(
            Identifier.fromNamespaceAndPath(StarkArmoryMod.MOD_ID, "iron_man_mark50"), "main");
    public static final ModelLayerLocation MARK85_LAYER = new ModelLayerLocation(
            Identifier.fromNamespaceAndPath(StarkArmoryMod.MOD_ID, "iron_man_mark85"), "main");

    public final SuitType suitType;
    public final ModelPart root;
    public final ModelPart head;
    public final ModelPart faceplate;
    public final ModelPart body;
    public final ModelPart arcHousing;
    public final ModelPart rightArm;
    public final ModelPart leftArm;
    public final ModelPart rightLeg;
    public final ModelPart leftLeg;
    public final ModelPart rightThruster;
    public final ModelPart leftThruster;

    @Nullable public final ModelPart backHatchLeft;
    @Nullable public final ModelPart backHatchRight;
    @Nullable public final ModelPart nanoWingLeft;
    @Nullable public final ModelPart nanoWingRight;
    @Nullable public final ModelPart crabCannon;
    @Nullable public final ModelPart nanoBlade;
    @Nullable public final ModelPart nanoShield;
    @Nullable public final ModelPart holoShield;
    public final ModelPart[] refocuserPods = new ModelPart[6];

    public IronManSuitModel(SuitType suitType, ModelPart root) {{
        this.suitType = suitType;
        this.root = root;
        this.head = root.getChild("head");
        this.faceplate = this.head.getChild("faceplate");
        this.body = root.getChild("body");
        this.arcHousing = this.body.getChild("arc_housing");
        this.rightArm = root.getChild("right_arm");
        this.leftArm = root.getChild("left_arm");
        this.rightLeg = root.getChild("right_leg");
        this.leftLeg = root.getChild("left_leg");
        this.rightThruster = this.rightLeg.getChild("right_thruster");
        this.leftThruster = this.leftLeg.getChild("left_thruster");

        this.backHatchLeft = this.body.hasChild("back_hatch_left") ? this.body.getChild("back_hatch_left") : null;
        this.backHatchRight = this.body.hasChild("back_hatch_right") ? this.body.getChild("back_hatch_right") : null;
        this.nanoWingLeft = this.body.hasChild("nano_wing_left") ? this.body.getChild("nano_wing_left") : null;
        this.nanoWingRight = this.body.hasChild("nano_wing_right") ? this.body.getChild("nano_wing_right") : null;
        this.crabCannon = this.rightArm.hasChild("crab_cannon") ? this.rightArm.getChild("crab_cannon") : null;
        this.nanoBlade = this.rightArm.hasChild("nano_blade") ? this.rightArm.getChild("nano_blade") : null;
        this.nanoShield = this.leftArm.hasChild("nano_shield") ? this.leftArm.getChild("nano_shield") : null;
        this.holoShield = this.leftArm.hasChild("holo_shield") ? this.leftArm.getChild("holo_shield") : null;
        for (int i = 0; i < 6; i++) {{
            String key = "refocuser_pod_" + i;
            this.refocuserPods[i] = this.body.hasChild(key) ? this.body.getChild(key) : null;
        }}
    }}

    public void resetAllPoses() {{
        root.resetPose();
        head.resetPose();
        faceplate.resetPose();
        body.resetPose();
        arcHousing.resetPose();
        rightArm.resetPose();
        leftArm.resetPose();
        rightLeg.resetPose();
        leftLeg.resetPose();
        rightThruster.resetPose();
        leftThruster.resetPose();
        if (backHatchLeft != null) backHatchLeft.resetPose();
        if (backHatchRight != null) backHatchRight.resetPose();
        if (nanoWingLeft != null) nanoWingLeft.resetPose();
        if (nanoWingRight != null) nanoWingRight.resetPose();
        if (crabCannon != null) crabCannon.resetPose();
        if (nanoBlade != null) nanoBlade.resetPose();
        if (nanoShield != null) nanoShield.resetPose();
        if (holoShield != null) holoShield.resetPose();
        for (ModelPart pod : refocuserPods) {{
            if (pod != null) pod.resetPose();
        }}
    }}

    public void copyFromHumanoid(HumanoidModel<?> parent) {{
        copyPart(parent.head, this.head);
        copyPart(parent.body, this.body);
        copyPart(parent.rightArm, this.rightArm);
        copyPart(parent.leftArm, this.leftArm);
        copyPart(parent.rightLeg, this.rightLeg);
        copyPart(parent.leftLeg, this.leftLeg);
    }}

    private static void copyPart(ModelPart src, ModelPart dst) {{
        dst.x = src.x;
        dst.y = src.y;
        dst.z = src.z;
        dst.xRot = src.xRot;
        dst.yRot = src.yRot;
        dst.zRot = src.zRot;
        dst.xScale = 1.0f;
        dst.yScale = 1.0f;
        dst.zScale = 1.0f;
    }}

    /**
     * Applies live player SuitState animations (folding faceplate, nanite wave suit-up,
     * Crab Cannon bloom, Nano Blade/Shield, 6-Pod Refocuser fan-out, boot thrusters).
     */
    public void applyPlayerSuitState(SuitState st, float ageTicks, boolean showHead, boolean showBody, boolean showLegs, boolean showBoots) {{
        // Reset child animations before applying live state
        faceplate.resetPose();
        arcHousing.resetPose();
        if (backHatchLeft != null) backHatchLeft.resetPose();
        if (backHatchRight != null) backHatchRight.resetPose();
        if (nanoWingLeft != null) nanoWingLeft.resetPose();
        if (nanoWingRight != null) nanoWingRight.resetPose();
        if (crabCannon != null) crabCannon.resetPose();
        if (nanoBlade != null) nanoBlade.resetPose();
        if (nanoShield != null) nanoShield.resetPose();
        if (holoShield != null) holoShield.resetPose();
        for (ModelPart pod : refocuserPods) if (pod != null) pod.resetPose();

        // Untransformed Nanotech Housing Mode (Mark 50 & Mark 85 chest unit ONLY!)
        if (suitType.nanotech && st.transformProgress <= 0.02f) {{
            head.visible = false;
            rightArm.visible = false;
            leftArm.visible = false;
            rightLeg.visible = false;
            leftLeg.visible = false;
            body.visible = true;
            body.skipDraw = true; // Draw only child arcHousing over player's normal skin!
            arcHousing.visible = true;
            if (nanoWingLeft != null) nanoWingLeft.visible = false;
            if (nanoWingRight != null) nanoWingRight.visible = false;
            for (ModelPart pod : refocuserPods) if (pod != null) pod.visible = false;
            return;
        }}

        body.skipDraw = false;
        arcHousing.visible = true;

        // Progressive Nanite Wave Suit-Up scaling (Chest -> Arms -> Legs -> Helmet!)
        float p = suitType.nanotech ? st.transformProgress : 1.0f;
        float bodyScale = suitType.nanotech ? Mth.clamp(p * 3.2f, 0.0f, 1.0f) : 1.0f;
        float armScale = suitType.nanotech ? Mth.clamp((p - 0.18f) * 3.2f, 0.0f, 1.0f) : 1.0f;
        float legScale = suitType.nanotech ? Mth.clamp((p - 0.28f) * 3.2f, 0.0f, 1.0f) : 1.0f;
        float headScale = suitType.nanotech ? Mth.clamp((p - 0.48f) * 2.8f, 0.0f, 1.0f) : 1.0f;

        head.visible = showHead && headScale > 0.02f;
        body.visible = showBody && bodyScale > 0.02f;
        rightArm.visible = showBody && armScale > 0.02f;
        leftArm.visible = showBody && armScale > 0.02f;
        rightLeg.visible = (showLegs || showBoots) && legScale > 0.02f;
        leftLeg.visible = (showLegs || showBoots) && legScale > 0.02f;

        setUniformScale(body, bodyScale);
        setUniformScale(rightArm, armScale);
        setUniformScale(leftArm, armScale);
        setUniformScale(rightLeg, legScale);
        setUniformScale(leftLeg, legScale);
        setUniformScale(head, headScale);

        // Folding Faceplate (rotates cleanly upward around forehead brow hinge!)
        faceplate.visible = head.visible;
        faceplate.xRot = -st.maskOpenProgress * 1.38f;
        if (suitType.nanotech && st.maskOpenProgress > 0.85f) {{
            faceplate.visible = false; // Nanites fully peel away when mask open!
        }}

        // Mark 50 Dorsal Flight Wings
        if (nanoWingLeft != null && nanoWingRight != null) {{
            boolean wingsOut = st.flying || st.boosting;
            nanoWingLeft.visible = body.visible && (wingsOut || p > 0.85f);
            nanoWingRight.visible = body.visible && (wingsOut || p > 0.85f);
            float spread = st.boosting ? 0.72f : (st.flying ? 0.35f : 0.0f);
            nanoWingLeft.yRot = -spread;
            nanoWingLeft.zRot = -spread * 0.45f;
            nanoWingRight.yRot = spread;
            nanoWingRight.zRot = spread * 0.45f;
        }}

        // Mark 85 6-Pod Nano Lightning Refocuser (fans out on [R] Unibeam Charge / Fire!)
        float refocuserOpen = (st.beamChargeTicks > 0)
                ? Math.min(1.0f, st.beamChargeTicks / 16.0f)
                : (st.beamFireTicks > 0 ? 1.0f : 0.0f);
        for (int i = 0; i < 6; i++) {{
            ModelPart pod = refocuserPods[i];
            if (pod == null) continue;
            pod.visible = body.visible && refocuserOpen > 0.01f;
            float side = (i % 2 == 0) ? -1.0f : 1.0f;
            pod.yRot = refocuserOpen * side * 0.75f;
            pod.xRot = refocuserOpen * (i < 2 ? -0.35f : (i > 3 ? 0.35f : 0.0f));
            pod.x += side * refocuserOpen * 1.6f;
        }}

        // Mark 50 Crab Cannon (blooms on [R] Aim!)
        if (crabCannon != null) {{
            crabCannon.visible = rightArm.visible && st.aiming && st.isSuitActive();
            float pulse = 0.96f + 0.08f * Mth.sin(ageTicks * 0.45f);
            setUniformScale(crabCannon, pulse);
        }}

        // Nano Energy Blade (Mark 50 & Mark 85 right forearm!)
        if (nanoBlade != null) {{
            nanoBlade.visible = rightArm.visible && st.weaponMode == SuitState.WEAPON_BLADE && st.isSuitActive();
        }}

        // Mark 50 Nano Shield & Mark 85 Holographic Energy Shield (left forearm!)
        if (nanoShield != null) {{
            nanoShield.visible = leftArm.visible && st.weaponMode == SuitState.WEAPON_SHIELD && st.isSuitActive();
        }}
        if (holoShield != null) {{
            holoShield.visible = leftArm.visible && st.weaponMode == SuitState.WEAPON_SHIELD && st.isSuitActive();
            if (holoShield.visible && st.blockingShield) {{
                setUniformScale(holoShield, 1.15f);
            }}
        }}

        // Boot Ion Thruster Plumes (visible when hovering or flying!)
        boolean thrustersOn = (st.flying || st.hovering) && showBoots && st.isSuitActive();
        rightThruster.visible = thrustersOn;
        leftThruster.visible = thrustersOn;
        if (thrustersOn) {{
            float flicker = (st.boosting ? 1.55f : 0.95f) + 0.35f * Mth.sin(ageTicks * 1.6f);
            rightThruster.yScale = flicker;
            leftThruster.yScale = flicker;
        }}
    }}

    /**
     * Applies Mark 46 Sentry Mode pose (hinged dorsal hatches open when in Open Entry Mode!).
     */
    public void applySentryPose(float headYawRad, float headPitchRad, boolean aiming, boolean hovering, float hatchOpen, float ageTicks) {{
        resetAllPoses();
        body.skipDraw = false;
        head.yRot = headYawRad;
        head.xRot = headPitchRad;

        if (aiming) {{
            rightArm.xRot = -1.52f + headPitchRad;
            rightArm.yRot = headYawRad * 0.4f;
        }} else if (hovering) {{
            rightArm.zRot = 0.22f + Mth.sin(ageTicks * 0.14f) * 0.05f;
            leftArm.zRot = -0.22f - Mth.sin(ageTicks * 0.14f) * 0.05f;
        }} else {{
            rightArm.zRot = 0.08f;
            leftArm.zRot = -0.08f;
        }}

        if (backHatchLeft != null && backHatchRight != null) {{
            backHatchLeft.yRot = -hatchOpen * 1.15f;
            backHatchRight.yRot = hatchOpen * 1.15f;
        }}

        rightThruster.visible = hovering && hatchOpen < 0.15f;
        leftThruster.visible = hovering && hatchOpen < 0.15f;
        if (rightThruster.visible) {{
            float fl = 0.95f + 0.3f * Mth.sin(ageTicks * 1.5f);
            rightThruster.yScale = fl;
            leftThruster.yScale = fl;
        }}
    }}

    /**
     * Applies stately Hall of Armor standing pose for Suit Display Stands.
     */
    public void applyDisplayStandPose() {{
        resetAllPoses();
        body.skipDraw = false;
        rightArm.zRot = 0.09f;
        leftArm.zRot = -0.09f;
        rightThruster.visible = false;
        leftThruster.visible = false;
        if (crabCannon != null) crabCannon.visible = false;
        if (nanoBlade != null) nanoBlade.visible = false;
        if (nanoShield != null) nanoShield.visible = false;
        if (holoShield != null) holoShield.visible = false;
        if (nanoWingLeft != null) nanoWingLeft.visible = true;
        if (nanoWingRight != null) nanoWingRight.visible = true;
        for (ModelPart pod : refocuserPods) if (pod != null) pod.visible = false;
    }}

    private static void setUniformScale(ModelPart part, float s) {{
        part.xScale = s;
        part.yScale = s;
        part.zScale = s;
    }}

{emit_layer_method("createMark46Layer", specs["mark46"])}

{emit_layer_method("createMark50Layer", specs["mark50"])}

{emit_layer_method("createMark85Layer", specs["mark85"])}
}}
'''

with open(OUT_PATH, "w") as f:
    f.write(java_code)
print("SUCCESS: Generated 1:1 Blockbench-synchronized IronManSuitModel.java ->", OUT_PATH)
