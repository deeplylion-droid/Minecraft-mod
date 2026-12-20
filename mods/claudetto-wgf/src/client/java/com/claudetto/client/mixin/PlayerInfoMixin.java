package com.claudetto.client.mixin;

import com.claudetto.client.ClientSkins;
import com.mojang.authlib.GameProfile;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.world.entity.player.PlayerSkin;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** ClaudettoWGF wears the skin the server sent (in the world, in first person, in the tab list). */
@Mixin(PlayerInfo.class)
public abstract class PlayerInfoMixin {
    @Shadow
    public abstract GameProfile getProfile();

    @Inject(method = "getSkin", at = @At("HEAD"), cancellable = true)
    private void claudetto$skin(CallbackInfoReturnable<PlayerSkin> cir) {
        PlayerSkin skin = ClientSkins.get(getProfile().id());
        if (skin != null) cir.setReturnValue(skin);
    }
}
