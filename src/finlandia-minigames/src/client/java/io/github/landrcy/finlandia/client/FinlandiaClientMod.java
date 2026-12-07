package io.github.landrcy.finlandia.client;

import io.github.landrcy.finlandia.FinlandiaMod;
import io.github.landrcy.finlandia.network.ServerHudSyncPayload;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;

/**
 * Client entrypoint registering the Finlandia left-side HUD overlay and server sync receiver.
 */
public final class FinlandiaClientMod implements ClientModInitializer {

    @Override
    public void onInitializeClient() {
        FinlandiaMod.LOGGER.info("Initializing • {} • Client HUD v{}", FinlandiaMod.SERVER_NAME, FinlandiaMod.getModVersion());

        ClientPlayNetworking.registerGlobalReceiver(ServerHudSyncPayload.TYPE, (payload, context) ->
                ClientHudState.update(payload));

        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> ClientHudState.reset());

        HudElementRegistry.attachElementBefore(
                VanillaHudElements.CHAT,
                FinlandiaMod.id("right_server_panel"),
                FinlandiaHudRenderer::render
        );
    }
}
