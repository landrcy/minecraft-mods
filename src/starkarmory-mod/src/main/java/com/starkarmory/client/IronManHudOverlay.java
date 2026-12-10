package com.starkarmory.client;

import com.starkarmory.StarkArmoryMod;
import com.starkarmory.config.StarkConfig;
import com.starkarmory.suit.SuitState;
import com.starkarmory.suit.SuitStateManager;
import com.starkarmory.suit.SuitType;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;

/**
 * Full Fisk's Superheroes Iron Man HUD + JARVIS/FRIDAY Holographic Visor:
 * - Translucent JARVIS/FRIDAY visor overlay when helmet faceplate is closed (cleanly powers off when mask opens!)
 * - Dynamic center targeting reticle locking onto aimed entities with live HP & distance telemetry
 * - Top-right flight telemetry readout (Suit Name, Tier, Mode, Altitude, Speed m/s, Pitch)
 * - Left-edge signature Fisk-style Ability Cards with live rebindable key labels & cooldown/charge gauges
 * - Fisk Damage Reduction + Orange Metal Skin Fire-Shield gauge, Nanite/Shield bars & Active Sentry badge!
 */
public final class IronManHudOverlay {
    private static final Identifier VISOR_TEX =
            Identifier.fromNamespaceAndPath(StarkArmoryMod.MOD_ID, "textures/gui/iron_man_visor.png");

    private IronManHudOverlay() {}

    public static void extract(GuiGraphicsExtractor gg, DeltaTracker dt) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null) return;

        SuitType equipped = SuitType.detectEquipped(player);
        if (equipped == SuitType.NONE) return;

        SuitState st = SuitStateManager.getClient(player.getId());
        if (st == null) {
            st = new SuitState();
            st.suit = equipped;
            st.transformed = !equipped.nanotech;
            st.transformProgress = st.transformed ? 1.0f : 0.0f;
        }

        int sw = gg.guiWidth();
        int sh = gg.guiHeight();
        Font font = mc.font;

        // 1. JARVIS / FRIDAY Holographic Visor Overlay (only when helmet is active & closed in 1st-person!)
        float visorAlpha = (1.0f - st.maskOpenProgress) * st.transformProgress;
        if (st.isSuitActive()
                && visorAlpha > 0.04f
                && StarkConfig.ENABLE_JARVIS_VISOR.get()
                && mc.options.getCameraType().isFirstPerson()) {
            float op = visorAlpha * StarkConfig.VISOR_OPACITY.get().floatValue();
            int alphaByte = Mth.clamp((int) (op * 255.0f), 0, 255);
            int tint = (alphaByte << 24) | 0x00FFFFFF;
            gg.blit(RenderPipelines.GUI_TEXTURED, VISOR_TEX, 0, 0, 0.0f, 0.0f, sw, sh, 256, 144, 256, 144, tint);

            drawVisorReticleAndScanner(gg, font, mc, player, st, sw, sh, op);
        }

        // 2. Top-Right Stark Flight Telemetry & Suit Header
        drawTelemetryPanel(gg, font, player, st, sw);

        // 3. Left-Edge Signature Fisk-Style Ability Cards & Status Bars
        drawFiskAbilityStack(gg, font, st, sh);
    }

    private static void drawVisorReticleAndScanner(
            GuiGraphicsExtractor gg, Font font, Minecraft mc, LocalPlayer player, SuitState st,
            int sw, int sh, float op
    ) {
        int cx = sw / 2;
        int cy = sh / 2;
        int a = Mth.clamp((int) (op * 210), 40, 220);
        int cyan = (a << 24) | 0x4EEAFF;
        int gold = (a << 24) | 0xFFD052;
        int soft = ((a / 2) << 24) | 0x22B8E6;

        // Sleek targeting brackets around center crosshair
        int r = st.aiming || st.beamFireTicks > 0 ? 11 : 16;
        int c = st.beamFireTicks > 0 ? 0xFFFF7040 : (st.aiming ? gold : cyan);
        gg.horizontalLine(cx - r, cx - r + 5, cy - r, c);
        gg.verticalLine(cx - r, cy - r, cy - r + 5, c);
        gg.horizontalLine(cx + r - 5, cx + r, cy - r, c);
        gg.verticalLine(cx + r, cy - r, cy - r + 5, c);
        gg.horizontalLine(cx - r, cx - r + 5, cy + r, c);
        gg.verticalLine(cx - r, cy + r - 5, cy + r, c);
        gg.horizontalLine(cx + r - 5, cx + r, cy + r, c);
        gg.verticalLine(cx + r, cy + r - 5, cy + r, c);

        // Artificial pitch horizon bars while airborne
        if (st.flying || st.hovering || st.diving) {
            int pitchOff = Mth.clamp((int) (-player.getXRot() * 0.45f), -34, 34);
            gg.horizontalLine(cx - 42, cx - 22, cy + pitchOff, soft);
            gg.horizontalLine(cx + 22, cx + 42, cy + pitchOff, soft);
        }

        // Mark 85 Beam Charge / Fire Ring Progress right beneath reticle
        if (st.beamChargeTicks > 0) {
            float pct = st.beamChargeTicks / 20.0f;
            int bw = 48;
            gg.fill(cx - bw / 2, cy + 20, cx + bw / 2, cy + 24, 0x88081420);
            gg.fill(cx - bw / 2, cy + 20, cx - bw / 2 + (int) (bw * pct), cy + 24, 0xFF4EEAFF);
            gg.centeredText(font, "CHARGING", cx, cy + 27, 0xFF88F4FF);
        } else if (st.beamFireTicks > 0) {
            float pct = st.beamFireTicks / 40.0f;
            int bw = 54;
            gg.fill(cx - bw / 2, cy + 20, cx + bw / 2, cy + 24, 0x88140808);
            gg.fill(cx - bw / 2, cy + 20, cx - bw / 2 + (int) (bw * pct), cy + 24, 0xFFFF9838);
            gg.centeredText(font, "UNIBEAM ACTIVE", cx, cy + 27, 0xFFFFD86A);
        }

        // JARVIS Entity Target Lock Scanner
        if (mc.crosshairPickEntity instanceof LivingEntity target) {
            double dist = player.distanceTo(target);
            String name = target.getDisplayName().getString();
            String hp = String.format("HP %.0f/%.0f  |  %.1fm", target.getHealth(), target.getMaxHealth(), dist);
            int tx = cx + 22;
            int ty = cy - 12;
            gg.fill(tx - 3, ty - 2, tx + Math.max(font.width(name), font.width(hp)) + 5, ty + 20, 0x88061522);
            gg.outline(tx - 3, ty - 2, Math.max(font.width(name), font.width(hp)) + 8, 22, cyan);
            gg.text(font, name, tx, ty, 0xFFFFD052, true);
            gg.text(font, hp, tx, ty + 10, 0xFF70EEFF, true);
        }
    }

    private static void drawTelemetryPanel(GuiGraphicsExtractor gg, Font font, LocalPlayer player, SuitState st, int sw) {
        int panelW = 136;
        int x = sw - panelW - 8;
        int y = 8;
        int panelH = st.activeSentryCount > 0 ? 52 : 41;

        gg.fill(x, y, x + panelW, y + panelH, 0x9206121E);
        gg.outline(x, y, panelW, panelH, st.isSuitActive() ? 0xCC4EEAFF : 0x888898AA);

        String title = st.suit.displayName + "  T" + st.suit.tier;
        gg.text(font, title, x + 5, y + 4, 0xFFFFD258, true);

        String mode;
        int modeCol;
        if (!st.isSuitActive()) {
            mode = "HOUSING STANDBY";
            modeCol = 0xFF9FB0C4;
        } else if (st.diving) {
            mode = "DIVE";
            modeCol = 0xFFFF8A40;
        } else if (st.boosting) {
            mode = "SUPERSONIC";
            modeCol = 0xFF52F2FF;
        } else if (st.flying) {
            mode = "FLIGHT";
            modeCol = 0xFF7CEEFF;
        } else if (st.hovering) {
            mode = "HOVER";
            modeCol = 0xFF88FFD8;
        } else {
            mode = st.maskOpen ? "MASK OPEN" : "COMBAT READY";
            modeCol = st.maskOpen ? 0xFFFFCC66 : 0xFF72EEFF;
        }
        gg.text(font, mode, x + 5, y + 15, modeCol, true);

        int alt = (int) Math.round(player.getY());
        String tele = String.format("ALT %dm  SPD %.1f", alt, st.flightSpeed);
        gg.text(font, tele, x + 5, y + 27, 0xFFD0F4FF, true);

        if (st.activeSentryCount > 0) {
            gg.text(font, "SENTRIES ONLINE: " + st.activeSentryCount, x + 5, y + 39, 0xFFFFB84D, true);
        }
    }

    private static void drawFiskAbilityStack(GuiGraphicsExtractor gg, Font font, SuitState st, int sh) {
        int x = 8;
        int y = Math.max(10, sh / 2 - 74);
        int cardW = 132;

        // ---- Status Bars (Fisk Damage Reduction + Orange Metal Skin Fire Gauge!) ----
        if (st.isSuitActive()) {
            String drText = String.format("DR %.1f%%  |  METAL SKIN", st.effectiveDamageReduction() * 100.0f);
            gg.fill(x, y, x + cardW, y + 20, 0x99071320);
            gg.outline(x, y, cardW, 20, 0xAA38C8F0);
            gg.text(font, drText, x + 4, y + 3, 0xFFE8FAFF, true);
            // Cyan base DR bar + Orange Metal Skin heat-shield bar (exact Fisk aesthetic!)
            gg.fill(x + 4, y + 13, x + cardW - 4, y + 17, 0xFF152536);
            int msW = (int) ((cardW - 8) * Mth.clamp(st.metalSkinCharge / 100.0f, 0.0f, 1.0f));
            gg.fill(x + 4, y + 13, x + 4 + msW, y + 17, 0xFFFF8C24);
            y += 23;

            // Nanite Energy or Shield HP bar for Mark 50 / Mark 85
            if (st.suit.nanotech) {
                boolean showShield = st.weaponMode == SuitState.WEAPON_SHIELD || st.shieldHealth < st.suit.maxShieldHealth;
                String barLabel = showShield
                        ? String.format("SHIELD %.0f/%.0f", st.shieldHealth, st.suit.maxShieldHealth)
                        : String.format("NANITES %.0f%%", st.naniteEnergy);
                float ratio = showShield
                        ? Mth.clamp(st.shieldHealth / Math.max(1.0f, st.suit.maxShieldHealth), 0.0f, 1.0f)
                        : Mth.clamp(st.naniteEnergy / 100.0f, 0.0f, 1.0f);
                gg.fill(x, y, x + cardW, y + 18, 0x99071320);
                gg.outline(x, y, cardW, 18, 0xAA4EEAFF);
                gg.text(font, barLabel, x + 4, y + 2, 0xFF8AF2FF, true);
                gg.fill(x + 4, y + 12, x + cardW - 4, y + 15, 0xFF142434);
                gg.fill(x + 4, y + 12, x + 4 + (int) ((cardW - 8) * ratio), y + 15, showShield ? 0xFF36F0FF : 0xFFE83A3A);
                y += 21;
            }
        }

        // ---- Ability Cards (Dynamic per Suit & Keybinds!) ----
        String kPrimary = StarkKeyMappings.shortKeyLabel(StarkKeyMappings.KEY_PRIMARY);
        String kSecondary = StarkKeyMappings.shortKeyLabel(StarkKeyMappings.KEY_SECONDARY);
        String kHover = StarkKeyMappings.shortKeyLabel(StarkKeyMappings.KEY_HOVER);
        String kTrans = StarkKeyMappings.shortKeyLabel(StarkKeyMappings.KEY_TRANSFORM);
        String kMask = StarkKeyMappings.shortKeyLabel(StarkKeyMappings.KEY_MASK);

        if (st.suit == SuitType.MARK46) {
            float cd = 1.0f - Mth.clamp(st.primaryCooldown / (float) SuitType.MARK46.primaryCooldownTicks, 0.0f, 1.0f);
            drawAbilityCard(gg, font, x, y, cardW, kPrimary, "Repulsor Blast (R+RC)", st.aiming, cd);
            y += 21;
            drawAbilityCard(gg, font, x, y, cardW, kHover, "Hover Mode", st.hovering, 1.0f);
            y += 21;
            drawAbilityCard(gg, font, x, y, cardW, kTrans, "Sentry Mode Eject", false, 1.0f);
            y += 21;
            drawAbilityCard(gg, font, x, y, cardW, kMask, st.maskOpen ? "Close Faceplate" : "Open Faceplate", st.maskOpen, 1.0f);
        } else {
            // Mark 50 / Mark 85 Nanotech Suits
            drawAbilityCard(gg, font, x, y, cardW, kTrans,
                    st.transformed ? "Retract Nanites" : "Nanite Suit-Up", st.transformed, st.naniteEnergy / 100.0f);
            y += 21;
            if (st.isSuitActive()) {
                if (st.suit == SuitType.MARK50) {
                    float cd = 1.0f - Mth.clamp(st.primaryCooldown / (float) SuitType.MARK50.primaryCooldownTicks, 0.0f, 1.0f);
                    drawAbilityCard(gg, font, x, y, cardW, kPrimary, "Crab Cannon (R+RC)", st.aiming, cd);
                    y += 21;
                    String secLabel = st.weaponMode == SuitState.WEAPON_BLADE ? "Nano Blade [ACTIVE]"
                            : (st.weaponMode == SuitState.WEAPON_SHIELD ? "Nano Shield [ACTIVE]" : "Blade / Shift:Shield");
                    drawAbilityCard(gg, font, x, y, cardW, kSecondary, secLabel, st.weaponMode != SuitState.WEAPON_NONE, 1.0f);
                    y += 21;
                } else {
                    float cd = st.beamFireTicks > 0
                            ? st.beamFireTicks / 40.0f
                            : (st.beamChargeTicks > 0 ? st.beamChargeTicks / 20.0f
                            : 1.0f - Mth.clamp(st.primaryCooldown / (float) SuitType.MARK85.primaryCooldownTicks, 0.0f, 1.0f));
                    drawAbilityCard(gg, font, x, y, cardW, kPrimary, "Repulsor Beam (Hold)", st.aiming || st.beamFireTicks > 0, cd);
                    y += 21;
                    String secLabel = st.weaponMode == SuitState.WEAPON_SHIELD ? "Holo Shield [ACTIVE]"
                            : (st.weaponMode == SuitState.WEAPON_BLADE ? "Nano Blade [ACTIVE]" : "Holo Shield / Blade");
                    drawAbilityCard(gg, font, x, y, cardW, kSecondary, secLabel, st.weaponMode != SuitState.WEAPON_NONE, 1.0f);
                    y += 21;
                }
                drawAbilityCard(gg, font, x, y, cardW, kHover, "Hover Mode", st.hovering, 1.0f);
                y += 21;
                drawAbilityCard(gg, font, x, y, cardW, kMask, st.maskOpen ? "Close Helmet" : "Open Helmet", st.maskOpen, 1.0f);
            }
        }
    }

    private static void drawAbilityCard(
            GuiGraphicsExtractor gg, Font font, int x, int y, int w,
            String keyLabel, String label, boolean active, float fillRatio
    ) {
        int h = 18;
        int bg = active ? 0xBB103048 : 0x8C08131E;
        int border = active ? 0xFF52F2FF : 0x883A7E9E;
        gg.fill(x, y, x + w, y + h, bg);
        gg.outline(x, y, w, h, border);

        // Cooldown / Charge fill bar along bottom of card
        int barW = (int) ((w - 2) * Mth.clamp(fillRatio, 0.0f, 1.0f));
        gg.fill(x + 1, y + h - 3, x + 1 + barW, y + h - 1, active ? 0xFFFFD052 : 0xFF3CCCE8);

        // Keybind pill
        int kw = Math.max(14, font.width(keyLabel) + 6);
        gg.fill(x + 2, y + 2, x + 2 + kw, y + h - 4, active ? 0xFF2896BA : 0xFF182C3E);
        gg.text(font, keyLabel, x + 5, y + 4, 0xFFFFE27A, true);
        gg.text(font, label, x + kw + 6, y + 4, active ? 0xFFFFFFFF : 0xFFC2DCE8, true);
    }
}
