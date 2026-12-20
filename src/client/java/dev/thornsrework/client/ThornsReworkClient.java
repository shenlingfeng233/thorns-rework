package dev.thornsrework.client;

import dev.thornsrework.ConflictWarningPayload;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.MinecraftClient;

/** Shows the server's conflict notice as a dismissible in-game warning screen. */
public final class ThornsReworkClient implements ClientModInitializer {
    private static ConflictWarningPayload pendingWarning;

    @Override
    public void onInitializeClient() {
        ClientPlayNetworking.registerGlobalReceiver(ConflictWarningPayload.ID, (payload, context) ->
                context.client().execute(() -> pendingWarning = payload));
        ClientTickEvents.END_CLIENT_TICK.register(ThornsReworkClient::showPendingWarning);
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> pendingWarning = null);
    }

    private static void showPendingWarning(MinecraftClient client) {
        if (pendingWarning == null || client.player == null || client.world == null || client.currentScreen != null) {
            return;
        }
        ConflictWarningPayload payload = pendingWarning;
        pendingWarning = null;
        client.setScreen(new ConflictWarningScreen(payload));
    }
}
