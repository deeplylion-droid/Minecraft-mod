package com.claudetto.bot;

import com.claudetto.Claudetto;
import com.claudetto.config.Config;
import com.claudetto.net.SkinPayload;
import com.google.common.collect.LinkedHashMultimap;
import com.google.common.collect.Multimap;
import com.mojang.authlib.GameProfile;
import com.mojang.authlib.properties.Property;
import com.mojang.authlib.properties.PropertyMap;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.UUID;

/**
 * His skin. Two ways, both at once:
 * <ul>
 * <li>config/claudetto/skin.png (or the temporary one in the jar) goes to the clients that have this mod;</li>
 * <li>signed textures in the config (skin_value / skin_signature, for example from mineskin.org) go in his
 * profile, so every client, even without the mod, downloads the skin from Mojang.</li>
 * </ul>
 */
public final class BotSkin {
    private static byte[] png = new byte[0];
    private static boolean slim;

    private BotSkin() {}

    public static GameProfile profile(UUID id, String name) {
        Config c = Config.get();
        if (!c.skin_value.isBlank()) {
            Multimap<String, Property> properties = LinkedHashMultimap.create();
            properties.put("textures", c.skin_signature.isBlank()
                    ? new Property("textures", c.skin_value.trim())
                    : new Property("textures", c.skin_value.trim(), c.skin_signature.trim()));
            return new GameProfile(id, name, new PropertyMap(properties));
        }
        return new GameProfile(id, name);
    }

    /** Reads skin.png (or the temporary skin) and works out wide or slim arms. */
    public static void load() {
        byte[] bytes = null;
        Path custom = Config.file("skin.png");
        try {
            if (Files.exists(custom)) bytes = Files.readAllBytes(custom);
        } catch (IOException e) {
            Claudetto.LOG.warn("Cannot read config/claudetto/skin.png: using the temporary skin", e);
        }
        if (bytes != null && !valid(bytes)) {
            Claudetto.LOG.warn("config/claudetto/skin.png is not a 64x64 skin: using the temporary skin");
            bytes = null;
        }
        if (bytes == null) {
            try (InputStream in = BotSkin.class.getResourceAsStream("/assets/claudetto/skin/claudetto.png")) {
                bytes = in != null ? in.readAllBytes() : new byte[0];
            } catch (IOException e) {
                bytes = new byte[0];
            }
        }
        png = bytes;
        String arms = Config.get().skin_braccia.toLowerCase(Locale.ROOT);
        if (arms.startsWith("sottil") || arms.equals("slim")) slim = true;
        else if (arms.startsWith("larg") || arms.equals("wide")) slim = false;
        else slim = detectSlim(bytes);
    }

    private static boolean valid(byte[] bytes) {
        try {
            BufferedImage image = ImageIO.read(new ByteArrayInputStream(bytes));
            return image != null && image.getWidth() == 64 && image.getHeight() == 64;
        } catch (IOException e) {
            return false;
        }
    }

    /** Slim skins leave the last column of the right arm empty (pixel 54, 20 is transparent). */
    static boolean detectSlim(byte[] bytes) {
        try {
            BufferedImage image = ImageIO.read(new ByteArrayInputStream(bytes));
            return image != null && image.getWidth() == 64 && image.getHeight() == 64 && (image.getRGB(54, 20) >>> 24) == 0;
        } catch (IOException e) {
            return false;
        }
    }

    public static boolean slim() {
        return slim;
    }

    public static void sendTo(ServerPlayer player) {
        if (png.length == 0 || Bots.isBot(player)) return;
        if (ServerPlayNetworking.canSend(player, SkinPayload.TYPE)) {
            ServerPlayNetworking.send(player, new SkinPayload(Bots.botId(), png, slim));
        }
    }

    public static void sendToAll(MinecraftServer server) {
        for (ServerPlayer player : server.getPlayerList().getPlayers()) sendTo(player);
    }
}
