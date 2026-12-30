package com.canta.client.render;

import com.canta.client.ClientShow;
import com.canta.client.NameTags;
import com.canta.client.fx.Notes;
import com.canta.item.ModItems;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import org.jspecify.annotations.Nullable;

/** What is needed to draw the singer, taken once a frame (null = he is not the singer). */
public final class SingerVisual {
    public static final RenderStateDataKey<SingerVisual> KEY = RenderStateDataKey.create(() -> "canta:cantante");

    /** The arm with the microphone, or null. */
    public @Nullable HumanoidArm arm;
    /** She is singing (as the light says). */
    public boolean sings;
    public float time;
    /** How dirty of tomato, 0-1. */
    public float stains;

    public static void extract(Avatar entity, AvatarRenderState state, float partial) {
        if (!(entity instanceof Player p)) {
            state.setData(KEY, null);
            return;
        }
        NameTags.extract(p, state);
        if (!ClientShow.isSinger(p.getUUID()) || p.isSpectator()) {
            state.setData(KEY, null);
            return;
        }
        SingerVisual v = new SingerVisual();
        v.sings = ClientShow.counts() && ClientShow.green();
        v.time = p.tickCount + partial;
        v.stains = Notes.stains(p.getUUID(), partial);
        if (p.getOffhandItem().is(ModItems.MICROPHONE)) {
            v.arm = p.getMainArm().getOpposite();
        } else if (p.getMainHandItem().is(ModItems.MICROPHONE)) {
            v.arm = p.getMainArm();
        }
        state.setData(KEY, v);
    }
}
