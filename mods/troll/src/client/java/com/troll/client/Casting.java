package com.troll.client;

import com.troll.ModSounds;
import com.troll.net.Net;
import com.troll.power.Power;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;

import java.util.Optional;

/** The king choosing something on the wheel: checked here for a quick answer, decided by the server. */
public final class Casting {
    private Casting() {
    }

    private static int saidAt = -1000;
    private static int clock;
    private static Component said;

    public static void tick() {
        clock++;
    }

    public static void cast(Power p) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer me = mc.player;
        if (me == null || !ClientState.amKing()) {
            return;
        }
        var pc = ClientState.config.power(p);
        if (!pc.active()) {
            refuse(Component.translatable("troll.cast.off", pc.name()));
            return;
        }
        long cooling = ClientState.cooling(p);
        if (cooling > 0) {
            refuse(Component.translatable("troll.cast.cooldown", pc.name(), (cooling + 19) / 20));
            return;
        }
        AbstractClientPlayer target = Targeting.current(mc);
        if (p.needsTarget && target == null) {
            refuse(Component.translatable("troll.cast.no_target"));
            return;
        }
        ClientPlayNetworking.send(new Net.Cast(p.ordinal(), p.needsTarget ? Optional.of(target.getUUID()) : Optional.empty()));
        say(p.needsTarget ? Component.translatable("troll.cast.sent", pc.name(), target.getDisplayName()) : Component.literal(pc.name()));
        play(ModSounds.WHEEL_PICK, 1.0F);
    }

    public static void toggleForm() {
        if (ClientState.amKing()) {
            ClientPlayNetworking.send(Net.Form.INSTANCE);
            play(ModSounds.WHEEL_PICK, 1.2F);
        }
    }

    private static void refuse(Component why) {
        Minecraft.getInstance().gui.hud.setOverlayMessage(why.copy().withStyle(ChatFormatting.RED), false);
        play(ModSounds.WHEEL_PICK, 0.6F);
    }

    private static void say(Component c) {
        said = c;
        saidAt = clock;
    }

    /** "Scambio di posto → Mario", for a moment under the crosshair, or null. */
    public static Component lastSaid() {
        return clock - saidAt < 30 ? said : null;
    }

    public static int saidAge() {
        return clock - saidAt;
    }

    public static void play(SoundEvent sound, float pitch) {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(sound, pitch, 1.0F));
    }
}
