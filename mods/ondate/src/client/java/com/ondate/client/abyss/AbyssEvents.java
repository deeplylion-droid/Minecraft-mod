package com.ondate.client.abyss;

import com.ondate.ModSounds;
import com.ondate.client.Sounds;
import com.ondate.client.fx.Shake;
import com.ondate.client.hud.OndateHud;
import com.ondate.net.Fx;
import com.ondate.net.Net;
import java.util.Locale;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;

/** The moments of the dive: the big titles, the sounds everybody hears, the curtain of bubbles. */
public final class AbyssEvents {
    private AbyssEvents() {
    }

    private static final int CYAN = 0xFF7FE9FF;

    public static void event(Net.Event e) {
        String metres = AbyssHud.metres(e.strength());
        switch (e.kind()) {
            case Fx.ABYSS_PREPARE -> {
                OndateHud.show(Component.translatable("ondate.abyss.title.prepare"), Component.translatable("ondate.abyss.title.prepare.sub", e.number()),
                        0xFFFFD23C, 100);
                Sounds.ui(SoundEvents.NOTE_BLOCK_BELL.value(), 0.8F, 1.0F);
                Sounds.ui(ModSounds.COUNT_END, 0.8F, 0.8F);
            }
            case Fx.ABYSS_SIREN -> OndateHud.show(Component.translatable("ondate.abyss.title.siren"), Component.translatable("ondate.abyss.title.siren.sub"),
                    0xFFFF4A3A, 70);
            case Fx.ABYSS_OPEN -> {
                OndateHud.show(Component.translatable("ondate.abyss.title.open"), Component.translatable("ondate.abyss.title.open.sub", Math.max(0, e.number())),
                        0xFFFF7A2E, 55);
                Sounds.ui(ModSounds.ABYSS_AIR_LOW, 0.8F, 0.6F);
            }
            case Fx.ABYSS_SINK -> {
                Curtain.start(true);
                Sounds.ui(SoundEvents.BUCKET_EMPTY, 0.5F, 1.0F);
                Shake.start(0.8F, 40);
            }
            case Fx.ABYSS_DIVE -> OndateHud.show(Component.translatable("ondate.abyss.title.dive"), Component.translatable("ondate.abyss.title.dive.sub", metres, e.text()),
                    CYAN, 70);
            case Fx.ABYSS_STAGE -> {
                OndateHud.show(Component.literal(metres), Component.literal(e.text()), CYAN, 80);
                Sounds.ui(ModSounds.ABYSS_STOP, 1.0F, 0.9F);
                Shake.start(0.5F, 16);
            }
            case Fx.ABYSS_BOSS -> {
                OndateHud.show(Component.literal(metres), Component.translatable("ondate.abyss.title.boss_near"), 0xFFE03030, 80);
                Sounds.ui(ModSounds.ABYSS_STOP, 0.85F, 0.9F);
                Shake.start(0.5F, 16);
            }
            case Fx.ABYSS_BOSS_OUT -> {
                OndateHud.show(Component.literal(e.text().toUpperCase(Locale.ROOT)), Component.translatable("ondate.abyss.title.boss.sub"), 0xFFE03030, 100);
                Sounds.ui(ModSounds.BOSS_ARRIVES, 0.85F, 1.0F);
                Shake.start(0.7F, 30);
            }
            case Fx.ABYSS_BOSS_DEAD -> {
                // beaten: first everybody watches it roll over in the dark, then the words
                boolean beaten = e.number() == 1;
                AbyssSounds.later(beaten ? 30 : 1, () -> {
                    OndateHud.show(Component.translatable(beaten ? "ondate.abyss.title.boss_dead" : "ondate.abyss.title.boss_gone"),
                            Component.translatable("ondate.abyss.title.boss_dead.sub"), 0xFF6CF07A, beaten ? 70 : 48);
                    Sounds.ui(ModSounds.WAVE_CLEARED, 0.8F, 1.0F);
                });
            }
            case Fx.ABYSS_BOTTOM -> {
                OndateHud.show(Component.literal(metres), Component.translatable(e.number() == 1 ? "ondate.abyss.title.bottom.one" : "ondate.abyss.title.bottom",
                        e.text(), e.number()), 0xFFFFD700, 220);
                Sounds.ui(ModSounds.ABYSS_LANDED, 1.0F, 1.0F);
                AbyssSounds.later(16, () -> Sounds.ui(ModSounds.VICTORY, 1.0F, 1.0F));
                Shake.start(1.0F, 8);
                AbyssSounds.later(7, () -> Shake.start(0.8F, 26));
            }
            case Fx.ABYSS_DEFEAT -> {
                OndateHud.show(Component.translatable("ondate.abyss.title.defeat"), Component.translatable("ondate.abyss.title.defeat.sub", metres), 0xFFB0202A, 200);
                Sounds.ui(ModSounds.DEFEAT, 1.0F, 1.0F);
            }
            case Fx.ABYSS_SURFACE -> {
                Curtain.start(false);
                Sounds.ui(SoundEvents.BUCKET_FILL, 0.5F, 1.0F);
            }
            case Fx.ABYSS_CRACK -> AbyssHud.flash(0x70CBE8FF, 10);
            case Fx.ABYSS_BREAK -> AbyssHud.flash(0xA0FF3020, 18);
            case Fx.ABYSS_DARK -> OndateHud.show(Component.translatable("ondate.abyss.title.dark"), Component.translatable("ondate.abyss.title.dark.sub"),
                    0xFFB8C4D8, 90);
            default -> {
            }
        }
    }
}
