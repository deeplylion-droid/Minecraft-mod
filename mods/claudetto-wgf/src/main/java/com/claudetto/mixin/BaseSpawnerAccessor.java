package com.claudetto.mixin;

import net.minecraft.world.level.BaseSpawner;
import net.minecraft.world.level.SpawnData;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Which mob a spawner makes ("cerca dungeon" says it: a zombie, skeleton or spider dungeon). */
@Mixin(BaseSpawner.class)
public interface BaseSpawnerAccessor {
    @Accessor("nextSpawnData")
    @Nullable SpawnData claudetto$nextSpawnData();
}
