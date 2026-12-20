package com.claudetto.bot;

import com.claudetto.mixin.ConnectionAccessor;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelOutboundHandlerAdapter;
import io.netty.channel.ChannelPromise;
import io.netty.channel.embedded.EmbeddedChannel;
import io.netty.util.ReferenceCountUtil;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;

/**
 * The connection of the fake player. It is a normal {@link Connection} with a Netty {@link EmbeddedChannel}
 * whose only handler swallows what the server sends: nothing is encoded, nothing is queued, and the few packets
 * the bot needs to "see" (chat, titles, teleports) go to {@link BotInbox}. Closing the channel works like a real
 * disconnection, so kicks, /kick and the server stopping all remove him normally.
 * <p>
 * The connection is not in the server's connection list, so it is never ticked: the player's movement is
 * simulated from {@code ServerPlayer.tick} (see the mixin) and there are no keep-alive timeouts.
 */
public final class BotConnection extends Connection {
    public BotConnection() {
        super(PacketFlow.SERVERBOUND);
        EmbeddedChannel channel = new EmbeddedChannel(new Sink());
        ((ConnectionAccessor) (Object) this).claudetto$setChannel(channel);
        ((ConnectionAccessor) (Object) this).claudetto$setAddress(channel.remoteAddress());
    }

    private static final class Sink extends ChannelOutboundHandlerAdapter {
        @Override
        public void write(ChannelHandlerContext ctx, Object msg, ChannelPromise promise) {
            try {
                if (msg instanceof Packet<?> packet) BotInbox.offer(packet);
            } catch (Throwable ignored) {
                // Never let something the bot does not understand break a packet send on the server
            } finally {
                ReferenceCountUtil.release(msg);
                promise.trySuccess();
            }
        }

        @Override
        public void flush(ChannelHandlerContext ctx) {
            // Nothing is ever written to the channel itself
        }
    }
}
