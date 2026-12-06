package com.limiti.mixin;

import com.limiti.server.Speech;
import com.mojang.brigadier.ParseResults;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Commands.class)
public abstract class CommandsMixin {
    /** The mute: /msg, /tell, /w, /me, /say, /teammsg are talking too. */
    @Inject(method = "performCommand", at = @At("HEAD"), cancellable = true)
    private void limiti$mute(ParseResults<CommandSourceStack> command, String commandString, CallbackInfo ci) {
        if (Speech.blocks(command.getContext().getSource(), commandString)) {
            ci.cancel();
        }
    }
}
