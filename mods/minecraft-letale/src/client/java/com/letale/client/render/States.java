package com.letale.client.render;

import com.letale.data.Look;
import com.letale.data.ModData;
import com.letale.item.ModItems;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.spider.CaveSpider;
import net.minecraft.world.entity.monster.spider.Spider;
import net.minecraft.world.entity.player.Player;

/** What the layers of the mod need to know about the creature they draw, copied into its render state. */
public final class States {
    private States() {
    }

    public static final RenderStateDataKey<Boolean> RABID = RenderStateDataKey.create(() -> "letale:rabid");
    /** A grown spider with the egg sac on its back. */
    public static final RenderStateDataKey<Boolean> SAC = RenderStateDataKey.create(() -> "letale:sac");
    public static final RenderStateDataKey<Look> LOOK = RenderStateDataKey.create(() -> "letale:look");
    /** Holds the sniper rifle in the main hand. */
    public static final RenderStateDataKey<Boolean> RIFLE = RenderStateDataKey.create(() -> "letale:rifle");
    /** A leper: the pieces already gone (bits of {@link com.letale.leprosy.LeperPart}). */
    public static final RenderStateDataKey<Integer> LEPER = RenderStateDataKey.create(() -> "letale:leper");
    /** Wears the paper mask. */
    public static final RenderStateDataKey<Boolean> MASK = RenderStateDataKey.create(() -> "letale:mask");
    /** A villager with a cold (red nose), a village kid with chickenpox (spots). */
    public static final RenderStateDataKey<Boolean> VILLAGER_COLD = RenderStateDataKey.create(() -> "letale:villager_cold");
    public static final RenderStateDataKey<Boolean> VILLAGER_POX = RenderStateDataKey.create(() -> "letale:villager_pox");

    public static void extract(LivingEntity entity, LivingEntityRenderState state, float partial) {
        state.setData(RABID, Boolean.TRUE.equals(entity.getAttached(ModData.RABID)) ? Boolean.TRUE : null);
        state.setData(SAC, entity instanceof Spider && !(entity instanceof CaveSpider) && !ModData.spiderling(entity) && !entity.isBaby()
                ? Boolean.TRUE : null);
        Look look = entity instanceof Player ? ModData.look(entity) : null;
        state.setData(LOOK, look);
        if (look != null && look.has(Look.ELECTRIFIED)) {
            // about to be struck: everybody sees them crackle, blue and white, even through the walls
            int t = entity.tickCount + (entity.getId() & 7);
            state.outlineColor = (t / 2) % 3 == 0 ? 0xFFFFFFFF : 0xFF5CC8FF;
        }
        state.setData(RIFLE, entity.getMainHandItem().is(ModItems.SNIPER_RIFLE) ? Boolean.TRUE : null);
        if (entity instanceof Player) {
            com.letale.data.Leper leper = ModData.leper(entity);
            state.setData(LEPER, leper == null ? null : leper.lost());
            state.setData(MASK, entity.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.HEAD).is(ModItems.MASK) ? Boolean.TRUE : null);
        } else {
            state.setData(LEPER, null);
            state.setData(MASK, null);
        }
        boolean villager = entity instanceof net.minecraft.world.entity.npc.villager.Villager;
        state.setData(VILLAGER_COLD, villager && com.letale.illness.Colds.villagerHasCold(entity) ? Boolean.TRUE : null);
        state.setData(VILLAGER_POX, villager && com.letale.illness.Pox.kidHasPox(entity) ? Boolean.TRUE : null);
    }

    public static boolean is(LivingEntityRenderState state, RenderStateDataKey<Boolean> key) {
        return Boolean.TRUE.equals(state.getData(key));
    }
}
