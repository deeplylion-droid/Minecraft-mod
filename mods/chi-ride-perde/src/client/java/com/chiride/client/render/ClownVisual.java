package com.chiride.client.render;

import com.chiride.client.ClientMatch;
import com.chiride.client.NameTags;
import com.chiride.client.fx.Laughs;
import com.chiride.client.hud.TemptHud;
import com.chiride.game.Costume;
import com.chiride.game.Temptation;
import java.util.UUID;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.animal.parrot.Parrot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** What is needed to draw one player, taken once a frame (null = nothing special). */
public final class ClownVisual {
    public static final RenderStateDataKey<ClownVisual> KEY = RenderStateDataKey.create(() -> "chiride:pagliaccio");

    /** Pieces of the costume, and how much of the last one has popped out (0-1, more for a moment). */
    public int pieces;
    public float pop = 1.0F;
    public float time;
    /** How much he is laughing: the whole body shakes, the bow tie spins. */
    public float laugh;
    public float spin;
    /** Giant head, 0-1. */
    public float head;
    /** He dances (0-1), each at his own beat. */
    public float dance;
    public float beat;
    /** A parrot is on the left shoulder: that side of the wig makes room for it. */
    public boolean parrot;

    public boolean has(Costume c) {
        return this.pieces > c.ordinal();
    }

    public static void extract(Avatar entity, AvatarRenderState state, float partial) {
        if (!(entity instanceof Player p)) {
            state.setData(KEY, null);
            return;
        }
        NameTags.extract(p, state, partial);
        UUID id = p.getUUID();
        ClownVisual v = new ClownVisual();
        v.pieces = p.isSpectator() ? 0 : ClientMatch.pieces(id);
        v.time = p.tickCount + partial;
        v.pop = Laughs.pop(id, partial);
        v.laugh = Laughs.laughing(id, partial);
        v.spin = Laughs.spin(id, partial);
        if (ClientMatch.tempt() != null && ClientMatch.person(id) != null) {
            switch (ClientMatch.tempt()) {
                case HEADS -> {
                    // it swells, and at the end it is a bit too much and comes back
                    float in = ClientMatch.heads(partial);
                    v.head = in * in * (3.0F - 2.0F * in) + 0.12F * Mth.sin(ClientMatch.temptIn(partial, ClientMatch.SOUND_AT + 22, 14) * Mth.TWO_PI);
                }
                case UPSIDE_DOWN -> state.isUpsideDown = ClientMatch.temptIn(partial, ClientMatch.SOUND_AT + 8, 1) >= 1.0F;
                case DANCE -> {
                    v.dance = ClientMatch.temptIn(partial, TemptHud.MUSIC, 8) * Mth.clamp(1.0F - state.walkAnimationSpeed * 3.0F, 0.0F, 1.0F);
                    // on the beat, half of them the other way round
                    v.beat = TemptHud.dancing(partial) * Mth.PI / 10.0F + (id.hashCode() & 1) * Mth.PI;
                }
                case PARROT -> {
                    if (ClientMatch.temptIn(partial, ClientMatch.SOUND_AT, 1) >= 1.0F && state.parrotOnLeftShoulder == null) {
                        state.parrotOnLeftShoulder = Parrot.Variant.values()[Math.floorMod(id.hashCode(), Parrot.Variant.values().length)];
                    }
                }
                default -> {
                }
            }
        }
        if (v.pieces == 0 && v.laugh <= 0.0F && v.head == 0.0F && v.dance == 0.0F) {
            state.setData(KEY, null);
            return;
        }
        v.parrot = state.parrotOnLeftShoulder != null;
        // the costume goes over the armour
        if (v.has(Costume.WIG)) {
            state.headEquipment = ItemStack.EMPTY;
            state.heldOnHead.clear();
        }
        if (v.has(Costume.JACKET)) {
            state.chestEquipment = ItemStack.EMPTY;
        }
        if (v.has(Costume.TROUSERS)) {
            state.legsEquipment = ItemStack.EMPTY;
        }
        if (v.has(Costume.SHOES)) {
            state.feetEquipment = ItemStack.EMPTY;
        }
        state.setData(KEY, v);
    }
}
