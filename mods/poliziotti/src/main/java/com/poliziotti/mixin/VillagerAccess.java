package com.poliziotti.mixin;

import net.minecraft.world.entity.npc.villager.Villager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** A villager that turns into a crook frees its bed and job site first (as vanilla does for the witch). */
@Mixin(Villager.class)
public interface VillagerAccess {
    @Invoker("releaseAllPois")
    void poliziotti$releaseAllPois();
}
