package com.dolci.network;

import com.dolci.DolciMod;
import com.dolci.client.ClientHooks;
import com.dolci.deco.ShopSignBlockEntity;
import com.dolci.director.DirectorAction;
import com.dolci.director.Scenes;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

/** The mod's packets. */
public final class Net {
    private static final String PROTOCOL = "1";
    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            DolciMod.id("main"), () -> PROTOCOL, PROTOCOL::equals, PROTOCOL::equals);

    public static void register() {
        int id = 0;
        CHANNEL.messageBuilder(EffectSync.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(EffectSync::encode).decoder(EffectSync::decode).consumerMainThread(EffectSync::handle).add();
        CHANNEL.messageBuilder(Bubble.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(Bubble::encode).decoder(Bubble::decode).consumerMainThread(Bubble::handle).add();
        CHANNEL.messageBuilder(OpenDirector.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(OpenDirector::encode).decoder(OpenDirector::decode).consumerMainThread(OpenDirector::handle).add();
        CHANNEL.messageBuilder(Action.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(Action::encode).decoder(Action::decode).consumerMainThread(Action::handle).add();
        CHANNEL.messageBuilder(SignEdit.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(SignEdit::encode).decoder(SignEdit::decode).consumerMainThread(SignEdit::handle).add();
    }

    public static void toPlayer(ServerPlayer player, Object packet) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), packet);
    }

    /** To everyone who can see the entity, and to the entity itself if it is a player. */
    public static void toTrackingAndSelf(Entity entity, Object packet) {
        CHANNEL.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> entity), packet);
    }

    /** A sweet starts (sweet = ordinal) or ends (sweet = -1) on an entity. */
    public record EffectSync(int entity, int sweet, long start, int duration) {
        void encode(FriendlyByteBuf buf) {
            buf.writeVarInt(entity);
            buf.writeByte(sweet);
            buf.writeLong(start);
            buf.writeVarInt(duration);
        }

        static EffectSync decode(FriendlyByteBuf buf) {
            return new EffectSync(buf.readVarInt(), buf.readByte(), buf.readLong(), buf.readVarInt());
        }

        void handle(Supplier<NetworkEvent.Context> ctx) {
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientHooks.onEffect(this));
        }
    }

    /** A speech bubble over an entity. Style: see {@code BubbleStyle}. */
    public record Bubble(int entity, String text, int ticks, int style) {
        void encode(FriendlyByteBuf buf) {
            buf.writeVarInt(entity);
            buf.writeUtf(text, 512);
            buf.writeVarInt(ticks);
            buf.writeByte(style);
        }

        static Bubble decode(FriendlyByteBuf buf) {
            return new Bubble(buf.readVarInt(), buf.readUtf(512), buf.readVarInt(), buf.readByte());
        }

        void handle(Supplier<NetworkEvent.Context> ctx) {
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientHooks.onBubble(this));
        }
    }

    /** Opens the director's remote, with what is going on around the shop. */
    public record OpenDirector(boolean shop, int customers, boolean rival, boolean thief, int seals) {
        void encode(FriendlyByteBuf buf) {
            buf.writeBoolean(shop);
            buf.writeVarInt(customers);
            buf.writeBoolean(rival);
            buf.writeBoolean(thief);
            buf.writeVarInt(seals);
        }

        static OpenDirector decode(FriendlyByteBuf buf) {
            return new OpenDirector(buf.readBoolean(), buf.readVarInt(), buf.readBoolean(), buf.readBoolean(), buf.readVarInt());
        }

        void handle(Supplier<NetworkEvent.Context> ctx) {
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientHooks.openDirector(this));
        }
    }

    /** The director pressed a button. */
    public record Action(int action) {
        void encode(FriendlyByteBuf buf) {
            buf.writeByte(action);
        }

        static Action decode(FriendlyByteBuf buf) {
            return new Action(buf.readByte());
        }

        void handle(Supplier<NetworkEvent.Context> ctx) {
            ServerPlayer player = ctx.get().getSender();
            DirectorAction a = DirectorAction.byOrdinal(action);
            if (player != null && a != null) {
                Scenes.run(player, a);
            }
        }
    }

    /** New text and look of a shop sign. */
    public record SignEdit(BlockPos pos, String text, int style, boolean bulbs) {
        void encode(FriendlyByteBuf buf) {
            buf.writeBlockPos(pos);
            buf.writeUtf(text, 64);
            buf.writeByte(style);
            buf.writeBoolean(bulbs);
        }

        static SignEdit decode(FriendlyByteBuf buf) {
            return new SignEdit(buf.readBlockPos(), buf.readUtf(64), buf.readByte(), buf.readBoolean());
        }

        void handle(Supplier<NetworkEvent.Context> ctx) {
            ServerPlayer player = ctx.get().getSender();
            if (player == null || player.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) > 100) {
                return;
            }
            if (player.level().getBlockEntity(pos) instanceof ShopSignBlockEntity sign) {
                sign.edit(text, style, bulbs);
            }
        }
    }

    private Net() {
    }
}
