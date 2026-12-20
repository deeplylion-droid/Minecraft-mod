package com.claudetto.client;

import com.claudetto.net.SkinPayload;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

public final class ClaudettoClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        ClientPlayNetworking.registerGlobalReceiver(SkinPayload.TYPE, (payload, context) -> context.client().execute(() -> ClientSkins.receive(payload)));
    }
}
