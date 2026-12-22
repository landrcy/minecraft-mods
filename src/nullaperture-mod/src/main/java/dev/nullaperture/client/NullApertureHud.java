package dev.nullaperture.client;

import dev.nullaperture.ModRegistries;
import dev.nullaperture.item.P07DesignatorItem;
import dev.nullaperture.strike.StrikeSettings;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;

/**
 * Cold Aerospace Defense Terminal HUD + Creeping Cinematic Letterbox Bars & HUD Auto-Hide.
 */
public final class NullApertureHud {
    private NullApertureHud() {}

    public static void onRenderGuiLayerPre(RenderGuiLayerEvent.Pre event) {
        var id = event.getName();
        Minecraft mc = Minecraft.getInstance();
        if (id.equals(VanillaGuiLayers.SELECTED_ITEM_NAME) && mc.player != null
                && (mc.player.getMainHandItem().is(ModRegistries.P07_DESIGNATOR.get())
                || mc.player.getOffhandItem().is(ModRegistries.P07_DESIGNATOR.get()))) {
            event.setCanceled(true);
            return;
        }
        if (!ClientStrikeDirector.shouldHideVanillaHud()) return;

        // Auto-hide vanilla gameplay GUI during cinematic strike (keep chat only if user opens it)
        if (id.equals(VanillaGuiLayers.HOTBAR)
                || id.equals(VanillaGuiLayers.PLAYER_HEALTH)
                || id.equals(VanillaGuiLayers.ARMOR_LEVEL)
                || id.equals(VanillaGuiLayers.FOOD_LEVEL)
                || id.equals(VanillaGuiLayers.EXPERIENCE_BAR)
                || id.equals(VanillaGuiLayers.EXPERIENCE_LEVEL)
                || id.equals(VanillaGuiLayers.SELECTED_ITEM_NAME)
                || id.equals(VanillaGuiLayers.CROSSHAIR)
                || id.equals(VanillaGuiLayers.AIR_LEVEL)
                || id.equals(VanillaGuiLayers.VEHICLE_HEALTH)
                || id.equals(VanillaGuiLayers.BOSS_OVERLAY)
                || id.equals(VanillaGuiLayers.EFFECTS)) {
            event.setCanceled(true);
        }
    }

    public static void onRenderGuiPost(RenderGuiEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        Player player = mc.player;
        if (player == null || mc.options.hideGui) return;

        GuiGraphics gg = event.getGuiGraphics();
        int w = gg.guiWidth();
        int h = gg.guiHeight();
        float pt = event.getPartialTick().getGameTimeDeltaPartialTick(true);
        Font font = mc.font;

        // 1. Eerie Vacuum Darkness Vignette (Act 3 dead silence)
        float vac = ClientStrikeDirector.getVacuumDarkness();
        if (vac > 0.01f) {
            int alpha = (int) (vac * 125.0f);
            int tint = (alpha << 24) | 0x04070D;
            gg.fill(0, 0, w, h, tint);
        }

        // 2. Crisp White-Gold Exposure Flash on Distance-Delayed Shockwave Arrival
        float flash = ClientStrikeDirector.getExposureFlash();
        if (flash > 0.01f) {
            int alpha = (int) (Math.min(1.0f, flash) * 215.0f);
            int col = (alpha << 24) | 0xFFF2D4;
            gg.fill(0, 0, w, h, col);
        }

        // 3. Creeping Cinematic Letterbox Bars
        float lb = ClientStrikeDirector.getLetterboxProgress(pt);
        if (lb > 0.005f) {
            int barH = (int) Math.round(h * 0.118f * lb);
            gg.fill(0, 0, w, barH, 0xFF000000);
            gg.fill(0, h - barH, w, h, 0xFF000000);
            // Razor-thin aerospace telemetry border line
            if (barH >= 4) {
                int lineAlpha = (int) (lb * 140.0f);
                int lineCol = (lineAlpha << 24) | 0x3AD6F5;
                gg.fill(0, barH, w, barH + 1, lineCol);
                gg.fill(0, h - barH - 1, w, h - barH, lineCol);
            }
            if (lb > 0.65f) {
                int txtAlpha = (int) (((lb - 0.65f) / 0.35f) * 210.0f);
                int cCyan = (txtAlpha << 24) | 0x7CE8FF;
                int cDim = (txtAlpha << 24) | 0x9AA6B2;
                int ty = Math.max(4, (barH - 8) / 2);
                gg.drawString(font, "P-07 // NULL APERTURE", 12, ty, cCyan, false);
                String status = "PHASE: " + ClientStrikeDirector.getPhaseLabel();
                gg.drawString(font, status, w - font.width(status) - 12, ty, cDim, false);
            }
            return;
        }

        // 4. Cold Aerospace Defense Terminal Reticle & Telemetry when holding P-07 Designator
        ItemStack held = player.getMainHandItem();
        if (!held.is(ModRegistries.P07_DESIGNATOR.get())) {
            held = player.getOffhandItem();
            if (!held.is(ModRegistries.P07_DESIGNATOR.get())) return;
        }

        boolean charging = player.isUsingItem() && player.getUseItem().is(ModRegistries.P07_DESIGNATOR.get());
        float chargeFrac = 0.0f;
        if (charging) {
            int elapsed = held.getUseDuration(player) - player.getUseItemRemainingTicks();
            chargeFrac = Math.min(1.0f, elapsed / (float) P07DesignatorItem.CHARGE_TICKS);
        }

        BlockHitResult hit = P07DesignatorItem.raycastTarget(player);
        boolean hasTarget = hit.getType() == HitResult.Type.BLOCK;
        double dist = hasTarget ? player.getEyePosition(1.0f).distanceTo(hit.getLocation()) : -1.0;

        int cx = w / 2;
        int cy = h / 2;

        // Crisp tactical corner brackets around crosshair
        int br = charging ? (int) (14 - chargeFrac * 4) : 14;
        int bracketCol = charging ? (chargeFrac > 0.75f ? 0xFF3AD6F5 : 0xFFF29820) : (hasTarget ? 0xCCF0F6FA : 0x668894A0);
        // Top-left
        gg.fill(cx - br, cy - br, cx - br + 5, cy - br + 1, bracketCol);
        gg.fill(cx - br, cy - br, cx - br + 1, cy - br + 5, bracketCol);
        // Top-right
        gg.fill(cx + br - 4, cy - br, cx + br + 1, cy - br + 1, bracketCol);
        gg.fill(cx + br, cy - br, cx + br + 1, cy - br + 5, bracketCol);
        // Bottom-left
        gg.fill(cx - br, cy + br, cx - br + 5, cy + br + 1, bracketCol);
        gg.fill(cx - br, cy + br - 4, cx - br + 1, cy + br + 1, bracketCol);
        // Bottom-right
        gg.fill(cx + br - 4, cy + br, cx + br + 1, cy + br + 1, bracketCol);
        gg.fill(cx + br, cy + br - 4, cx + br + 1, cy + br + 1, bracketCol);

        // Quantized 24-tick radial charge ring around crosshair while charging
        if (charging) {
            int segs = 24;
            int lit = Math.round(chargeFrac * segs);
            double rad = 20.0;
            for (int i = 0; i < segs; i++) {
                double a = (i / (double) segs) * Math.PI * 2.0 - Math.PI / 2.0;
                int px = cx + (int) Math.round(Math.cos(a) * rad);
                int py = cy + (int) Math.round(Math.sin(a) * rad);
                int col = (i < lit)
                        ? (chargeFrac > 0.78f ? 0xFF5CE6FF : 0xFFF5A623)
                        : 0x44404A56;
                gg.fill(px - 1, py - 1, px + 1, py + 1, col);
            }
            String acq = hasTarget
                    ? String.format("ACQUIRING VECTOR // %.1fm", dist)
                    : "NO VECTOR IN RANGE";
            gg.drawString(font, acq, cx - font.width(acq) / 2, cy + 26,
                    hasTarget ? 0xFF7CE8FF : 0xFFEC3434, true);
        }

        // Bottom minimal aerospace terminal plate above hotbar
        int panelW = 236;
        int panelH = 26;
        int px0 = cx - panelW / 2;
        int py0 = h - 66;
        gg.fill(px0, py0, px0 + panelW, py0 + panelH, 0xB80A0D13);
        gg.fill(px0, py0, px0 + panelW, py0 + 1, 0xCC3AD6F5);
        gg.fill(px0, py0 + panelH - 1, px0 + panelW, py0 + panelH, 0x66404D5E);

        gg.drawString(font, "P-07 // NULL APERTURE", px0 + 6, py0 + 4, 0xFFE6F4FA, false);
        String terrainTag = StrikeSettings.terrainDamage ? "TERRAIN: ARMED" : "TERRAIN: SIM";
        int terrainCol = StrikeSettings.terrainDamage ? 0xFFF29820 : 0xFF8896A6;
        gg.drawString(font, terrainTag, px0 + panelW - font.width(terrainTag) - 6, py0 + 4, terrainCol, false);

        String vecStr;
        if (hasTarget) {
            BlockPos bp = hit.getBlockPos();
            vecStr = String.format("RNG %5.1fm  [%d, %d, %d]", dist, bp.getX(), bp.getY(), bp.getZ());
        } else {
            vecStr = "RNG  ---.-m  [NO TARGET]";
        }
        gg.drawString(font, vecStr, px0 + 6, py0 + 15, hasTarget ? 0xFF9FB4C7 : 0xFF6B7785, false);

        String cineTag = StrikeSettings.cinemaMode ? "CINE:ON" : "CINE:OFF";
        gg.drawString(font, cineTag, px0 + panelW - font.width(cineTag) - 6, py0 + 15, 0xFF7CE8FF, false);
    }
}
