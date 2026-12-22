package com.troll.client.render;

import com.troll.Troll;
import com.troll.client.ClientState;
import com.troll.client.fx.GlitchFx;
import com.troll.config.TrollConfig;
import com.troll.data.King;
import com.troll.data.ModData;
import com.troll.data.Status;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.player.Player;

import java.util.UUID;

/**
 * What the glitch does to one player's (or fake copy's) look this frame, worked out when his render
 * state is filled: the king's glitch form, the model split after a hit, ghost, floating, frozen by the
 * lag, protected; and the name over the head (the king's becomes his character's, broken; the others
 * get the icon of the trick working on them).
 */
public final class TrollVisual {
    public static final RenderStateDataKey<TrollVisual> KEY = RenderStateDataKey.create(() -> "troll:visual");

    private static final FontDescription ICONS = new FontDescription.Resource(Troll.id("icons"));
    public static final String ICON_INVERTED = "\uE001";
    public static final String ICON_GHOST = "\uE002";
    public static final String ICON_FLOAT = "\uE003";
    public static final String ICON_SHIELD = "\uE004";
    public static final String ICON_LAG = "\uE005";

    /** Age of the last glitch, in ticks, or -1. */
    public float split = -1.0F;
    public boolean form;
    public boolean ghost;
    public boolean floating;
    public boolean lagging;
    public boolean immune;
    public boolean installing;
    /** The invisible king as he sees himself, or as someone with the antivirus sees him. */
    public boolean revealed;
    public float time;
    public int id;

    public static void extract(Avatar entity, AvatarRenderState state, float partial) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || entity.level() != mc.level) {
            state.setData(KEY, null);
            return;
        }
        long now = mc.level.getGameTime();
        UUID owner = entity.getAttached(ModData.DECOY);
        King k;
        if (owner != null) {
            Player o = mc.level.getPlayerByUUID(owner);
            k = o == null ? King.NONE : ModData.king(o);
        } else {
            k = ModData.king(entity);
        }
        Status s = ModData.status(entity);
        TrollVisual v = new TrollVisual();
        v.split = GlitchFx.age(entity.getId(), partial);
        v.form = k.king() && k.form();
        v.ghost = s.ghost(now);
        v.floating = s.floating(now);
        v.lagging = s.lagging(now);
        v.immune = s.immune(now);
        v.installing = s.installUntil() > now;
        v.revealed = owner == null && k.invisible(now);
        v.time = now + partial;
        v.id = entity.getId();
        if (v.revealed) {
            // only the king himself and the antivirus get here (EntityRendererMixin hides him from the rest)
            state.isInvisibleToPlayer = false;
        }
        if (state.nameTag != null) {
            if (v.form) {
                state.nameTag = brokenName(ClientState.config, v.time);
            } else {
                MutableComponent icons = Component.empty();
                boolean any = false;
                if (s.inverted(now)) {
                    icons.append(glyph(ICON_INVERTED));
                    any = true;
                }
                if (v.ghost) {
                    icons.append(glyph(ICON_GHOST));
                    any = true;
                }
                if (v.floating) {
                    icons.append(glyph(ICON_FLOAT));
                    any = true;
                }
                if (v.lagging) {
                    icons.append(glyph(ICON_LAG));
                    any = true;
                }
                if (v.immune) {
                    icons.append(glyph(ICON_SHIELD));
                    any = true;
                }
                if (any) {
                    state.nameTag = Component.empty().append(state.nameTag).append(" ").append(icons);
                }
            }
        }
        boolean plain = !v.form && v.split < 0.0F && !v.ghost && !v.floating && !v.lagging && !v.immune && !v.installing && !v.revealed;
        state.setData(KEY, plain ? null : v);
    }

    private static Component glyph(String s) {
        return Component.literal(s).withStyle(Style.EMPTY.withFont(ICONS).withColor(0xFFFFFF));
    }

    /** "Re Glitch" with letters that keep breaking, in the character's two colours. */
    public static Component brokenName(TrollConfig cfg, float time) {
        MutableComponent out = Component.empty();
        long step = (long) (time / 3.0F);
        String name = cfg.name();
        for (int i = 0; i < name.length(); i++) {
            float r = hash(step, i);
            boolean broken = r < 0.13F;
            boolean other = hash(step / 2, i + 50) < 0.25F;
            String ch = broken && r < 0.05F ? String.valueOf((char) ('!' + (int) (hash(step, i + 100) * 60))) : name.substring(i, i + 1);
            out.append(Component.literal(ch).withStyle(Style.EMPTY.withColor(other ? cfg.color2() : cfg.color())
                    .withBold(true).withObfuscated(broken && r >= 0.05F)));
        }
        return out;
    }

    static float hash(long a, int b) {
        long x = a * 341873128712L + b * 132897987541L;
        x = (x ^ (x >>> 13)) * 1274126177L;
        x ^= x >>> 16;
        return (x & 0xFFFFF) / (float) 0x100000;
    }
}
