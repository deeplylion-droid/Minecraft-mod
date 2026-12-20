package com.claudetto.mixin;

import com.claudetto.bot.BotConnection;
import net.minecraft.network.Connection;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.AbstractSet;
import java.util.Collections;
import java.util.Iterator;
import java.util.Set;

/**
 * Our mods send away players whose client does not have them (they check which channels the client can receive).
 * The bot has no client: he "can receive" every channel, so every mod lets him in. What they send him is dropped.
 */
@Mixin(targets = "net.fabricmc.fabric.impl.networking.AbstractChanneledNetworkAddon", remap = false)
public abstract class ChanneledNetworkAddonMixin {
    private static final Set<Identifier> EVERYTHING = new AbstractSet<>() {
        @Override
        public boolean contains(Object o) {
            return o instanceof Identifier;
        }

        @Override
        public Iterator<Identifier> iterator() {
            return Collections.emptyIterator();
        }

        @Override
        public int size() {
            return 0;
        }
    };

    @Shadow(remap = false)
    @Final
    protected Connection connection;

    @Inject(method = "getSendableChannels", at = @At("HEAD"), cancellable = true, remap = false)
    private void claudetto$everything(CallbackInfoReturnable<Set<Identifier>> cir) {
        if (connection instanceof BotConnection) cir.setReturnValue(EVERYTHING);
    }
}
