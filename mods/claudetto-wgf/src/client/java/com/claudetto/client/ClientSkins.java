package com.claudetto.client;

import com.claudetto.Claudetto;
import com.claudetto.net.SkinPayload;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.core.ClientAsset;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.entity.player.PlayerSkin;
import org.jspecify.annotations.Nullable;

import java.io.IOException;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** The bot's skin, sent by the server as a PNG: drawn without asking Mojang. */
public final class ClientSkins {
    private static final Map<UUID, PlayerSkin> SKINS = new ConcurrentHashMap<>();

    private ClientSkins() {}

    public static @Nullable PlayerSkin get(UUID id) {
        return SKINS.isEmpty() ? null : SKINS.get(id);
    }

    static void receive(SkinPayload payload) {
        try {
            NativeImage image = NativeImage.read(payload.png());
            Identifier id = Claudetto.id("skins/" + payload.bot());
            Minecraft.getInstance().getTextureManager().register(id, new DynamicTexture(id::toString, image));
            SKINS.put(payload.bot(), new PlayerSkin(new ClientAsset.ResourceTexture(id, id), null, null,
                    payload.slim() ? PlayerModelType.SLIM : PlayerModelType.WIDE, true));
        } catch (IOException | RuntimeException e) {
            Claudetto.LOG.warn("Cannot read the skin of ClaudettoWGF", e);
        }
    }
}
