package com.troll.client.creature;

import com.troll.ModSounds;
import com.troll.Troll;
import com.troll.client.fx.Clock;
import com.troll.client.hud.Banners;
import com.troll.client.hud.ScreenFx;
import com.troll.creature.CreatureBody;
import com.troll.creature.CreatureFile;
import com.troll.creature.CreaturePower;
import com.troll.data.ModData;
import com.troll.net.Net;
import java.util.Locale;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/** The creature on its own client: keys, powers, what the server says it did; and the announcements for everybody. */
public final class CreatureClient {
    private CreatureClient() {
    }

    /** The power the right button uses (the mouse wheel changes it). */
    private static int selected;
    private static int dryIn;

    public static boolean is() {
        LocalPlayer p = Minecraft.getInstance().player;
        return p != null && CreatureBody.is(p);
    }

    public static int selected() {
        return selected;
    }

    public static void reset() {
        selected = 0;
        Swimmers.reset();
        CreatureVisual.reset();
        CreatureHud.reset();
        Jaws.reset();
    }

    /** Before vanilla reads the keys: 1-4 are the powers, the right button uses the chosen one. */
    public static void keys(Minecraft mc) {
        if (!is() || mc.player.isSpectator()) {
            return;
        }
        boolean free = mc.gui.screen() == null;
        for (int i = 0; i < mc.options.keyHotbarSlots.length; i++) {
            while (mc.options.keyHotbarSlots[i].consumeClick()) {
                if (free && i < CreaturePower.ALL.length) {
                    selected = i;
                    mc.player.getInventory().setSelectedSlot(i);
                    cast(i);
                }
            }
        }
        while (mc.options.keyUse.consumeClick()) {
            if (free) {
                cast(selected);
            }
        }
        // the wheel moved vanilla's slot: follow it, going round among the powers
        int slot = mc.player.getInventory().getSelectedSlot();
        if (slot != selected) {
            int n = CreaturePower.ALL.length;
            selected = slot >= n ? (selected == 0 ? n - 1 : 0) : slot;
            mc.player.getInventory().setSelectedSlot(selected);
        }
        // nothing to swap, drop or open
        while (mc.options.keySwapOffhand.consumeClick()) {
            // no hands
        }
        while (mc.options.keyDrop.consumeClick()) {
            // no pockets
        }
    }

    private static void cast(int i) {
        CreaturePower p = CreaturePower.byIndex(i);
        if (p == null || !ClientPlayNetworking.canSend(Net.CreatureCast.TYPE)) {
            return;
        }
        ClientPlayNetworking.send(new Net.CreatureCast(i));
        LocalPlayer me = Minecraft.getInstance().player;
        CreatureFile f = CreatureFile.client();
        int stage = me.getAttached(ModData.CREATURE).stage();
        if (f.unlocked(p, stage) && ModData.creatureReadyAt(me, i) <= me.level().getGameTime() && p == CreaturePower.CRUNCH) {
            Jaws.bite(true);
        }
    }

    /** The left button: the jaws shut on the screen even when they catch nothing. */
    public static void bite() {
        Jaws.bite(false);
    }

    public static void tick(Minecraft mc) {
        Swimmers.tick(mc);
        CreatureHud.tick(mc);
        if (!is()) {
            return;
        }
        LocalPlayer p = mc.player;
        var air = p.getAttached(ModData.CREATURE_AIR);
        if (air != null && air.dry()) {
            // it gasps, more and more often
            CreatureFile.Stage s = CreatureBody.stage(p);
            float left = air.at(p.level().getGameTime(), Math.max(1, s.dry())) / (float) Math.max(1, s.dry());
            if (--dryIn <= 0) {
                dryIn = left > 0.5F ? 50 : left > 0.2F ? 32 : 18;
                play(ModSounds.CREATURE_DRY, 0.9F + (1.0F - left) * 0.3F, 0.7F);
            }
        } else {
            dryIn = 0;
        }
    }

    private static void play(SoundEvent s, float pitch, float volume) {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(s, pitch, volume));
    }

    /** What the server says happened. False = not about creatures. */
    public static boolean handle(Minecraft mc, Net.Fx fx) {
        ClientLevel level = mc.level;
        Entity e = fx.entity() < 0 ? null : level.getEntity(fx.entity());
        boolean me = e != null && e == mc.player;
        Vec3 at = new Vec3(fx.x(), fx.y(), fx.z());
        CreatureFile f = CreatureFile.client();
        switch (fx.kind()) {
            case Net.CREATURE_BORN -> {
                Component who = me ? Component.translatable("troll.creature.title.you") : name(mc, e, fx.entity());
                Banners.show(new Banners.Banner(stage(0), 64, 32, Component.literal(f.stage(0).name().toUpperCase(Locale.ITALIAN)),
                        me ? Component.translatable("troll.creature.title.eat") : Component.translatable("troll.creature.title.is", who), 0x7FE0FF, me ? 110 : 80));
            }
            case Net.EVOLVED -> {
                int st = fx.data();
                CreatureFile.Stage s = f.stage(st);
                Component line;
                if (me) {
                    CreaturePower power = s.power();
                    line = power == null ? Component.translatable("troll.creature.title.bigger")
                            : Component.translatable("troll.creature.title.power", f.power(power).name(), power.ordinal() + 1);
                    ScreenFx.jolt(1.2F);
                    if (power != null) {
                        play(ModSounds.CREATURE_POWER, 1.0F, 0.9F);
                    }
                } else {
                    line = Component.translatable("troll.creature.title.grown", name(mc, e, fx.entity()));
                }
                Banners.show(new Banners.Banner(stage(SharkModels.body(st, f.last())), 64, 32, Component.literal(s.name().toUpperCase(Locale.ITALIAN) + "!"), line,
                        st >= f.last() ? 0xFFD040 : 0x7FE0FF, 90));
            }
            case Net.GULP -> bubbles(level, at, 10, 0.3);
            case Net.DASHED -> {
                bubbles(level, at, 26, 0.5);
                if (me) {
                    ScreenFx.jolt(0.35F);
                }
            }
            case Net.CRUNCHED -> {
                double d = mc.player.position().distanceTo(at);
                if (fx.data() > 0 && d < 24.0) {
                    ScreenFx.jolt((float) (0.9 * (1.0 - d / 24.0)));
                }
            }
            case Net.SWEPT -> ScreenFx.jolt(1.3F);
            case Net.CALLED -> ScreenFx.jolt((float) Mth.clamp(1.0 - mc.player.position().distanceTo(at) / 40.0, 0.0, 0.7));
            case Net.BITTEN -> {
                Jaws.bitten();
                ScreenFx.jolt(1.1F);
            }
            default -> {
                return false;
            }
        }
        return true;
    }

    private static Component name(Minecraft mc, Entity e, int id) {
        return e != null ? e.getName() : Component.translatable("troll.creature.title.somebody");
    }

    static net.minecraft.resources.Identifier stage(int body) {
        return Troll.id("textures/gui/creatura/stadio_" + (body + 1) + ".png");
    }

    private static void bubbles(ClientLevel level, Vec3 at, int n, double spread) {
        for (int i = 0; i < n; i++) {
            level.addParticle(ParticleTypes.BUBBLE, at.x + level.getRandom().nextGaussian() * spread, at.y + level.getRandom().nextGaussian() * spread,
                    at.z + level.getRandom().nextGaussian() * spread, level.getRandom().nextGaussian() * 0.05, 0.05, level.getRandom().nextGaussian() * 0.05);
        }
    }

    static int clock() {
        return Clock.ticks();
    }
}
