package com.claudetto.mixin;

import io.netty.channel.Channel;
import net.minecraft.network.Connection;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.net.SocketAddress;

/** The bot's connection has no socket: it gets a Netty channel that swallows every packet. */
@Mixin(Connection.class)
public interface ConnectionAccessor {
    @Accessor("channel")
    void claudetto$setChannel(Channel channel);

    @Accessor("address")
    void claudetto$setAddress(SocketAddress address);
}
