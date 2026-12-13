package com.naufraghi.mixin;

import net.minecraft.advancements.triggers.LootTableTrigger;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.storage.loot.LootTable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A player opened a container with a loot table (a chest, a barrel...): the escape wants to know about some. */
@Mixin(LootTableTrigger.class)
public abstract class LootTableTriggerMixin {
    @Inject(method = "trigger(Lnet/minecraft/server/level/ServerPlayer;Lnet/minecraft/resources/ResourceKey;)V", at = @At("HEAD"))
    private void naufraghi$opened(ServerPlayer player, ResourceKey<LootTable> table, CallbackInfo ci) {
        com.naufraghi.escape.Escape.lootOpened(player, table);
    }
}
