package com.soldi.net;

import com.soldi.Soldi;
import com.soldi.config.PriceList;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;

/** Every packet of the mod. */
public final class Net {
    private Net() {
    }

    // ------------------------------------------------------------------ server -> client

    /** One player of the match, as everybody sees him. */
    public record Entry(UUID id, String name, int balance, int cash, boolean out, int outNumber, boolean online, boolean winner, boolean watcher,
                        int start, int earned, int spent, int worst) {
        public int total() {
            return this.balance + this.cash;
        }
    }

    /**
     * The match (sent every two seconds and when something changes; the client counts the times down in between).
     *
     * @param phase   {@link com.soldi.game.MatchData.Phase}
     * @param taxLeft ticks to the next tax (-1 = no tax)
     * @param tax     the next tax, plus {@code percent} of what each one has
     * @param sale    what the counter pays, multiplied by the running event
     * @param cost    what everything costs, multiplied by the running event
     * @param broke   from this balance down the screen turns red
     */
    public record MatchState(int phase, boolean paused, int serial, int elapsed, int taxLeft, int taxTotal, int tax, float percent, String event,
                             String eventIcon, float sale, float cost, int eventLeft, int eventTotal, String director, boolean directing,
                             boolean dragon, int broke, List<Entry> players) implements CustomPacketPayload {
        public static final Type<MatchState> TYPE = new Type<>(Soldi.id("partita"));
        public static final StreamCodec<ByteBuf, MatchState> CODEC = new StreamCodec<>() {
            @Override
            public MatchState decode(ByteBuf b) {
                int phase = VI(b);
                boolean paused = b.readBoolean();
                int serial = VI(b);
                int elapsed = VI(b);
                int taxLeft = b.readInt();
                int taxTotal = VI(b);
                int tax = VI(b);
                float percent = b.readFloat();
                String event = S(b);
                String icon = S(b);
                float sale = b.readFloat();
                float cost = b.readFloat();
                int eventLeft = VI(b);
                int eventTotal = VI(b);
                String director = S(b);
                boolean directing = b.readBoolean();
                boolean dragon = b.readBoolean();
                int broke = VI(b);
                int n = VI(b);
                List<Entry> list = new ArrayList<>(n);
                for (int i = 0; i < n; i++) {
                    UUID id = UUIDUtil.STREAM_CODEC.decode(b);
                    String name = S(b);
                    int balance = VI(b);
                    int cash = VI(b);
                    int flags = b.readByte();
                    list.add(new Entry(id, name, balance, cash, (flags & 1) != 0, VI(b), (flags & 2) != 0, (flags & 4) != 0, (flags & 8) != 0, VI(b),
                            VI(b), VI(b), VI(b) - 1));
                }
                return new MatchState(phase, paused, serial, elapsed, taxLeft, taxTotal, tax, percent, event, icon, sale, cost, eventLeft, eventTotal,
                        director, directing, dragon, broke, list);
            }

            @Override
            public void encode(ByteBuf b, MatchState s) {
                VI(b, s.phase);
                b.writeBoolean(s.paused);
                VI(b, s.serial);
                VI(b, s.elapsed);
                b.writeInt(s.taxLeft);
                VI(b, s.taxTotal);
                VI(b, s.tax);
                b.writeFloat(s.percent);
                S(b, s.event);
                S(b, s.eventIcon);
                b.writeFloat(s.sale);
                b.writeFloat(s.cost);
                VI(b, s.eventLeft);
                VI(b, s.eventTotal);
                S(b, s.director);
                b.writeBoolean(s.directing);
                b.writeBoolean(s.dragon);
                VI(b, s.broke);
                VI(b, s.players.size());
                for (Entry e : s.players) {
                    UUIDUtil.STREAM_CODEC.encode(b, e.id);
                    S(b, e.name);
                    VI(b, e.balance);
                    VI(b, e.cash);
                    b.writeByte((e.out ? 1 : 0) | (e.online ? 2 : 0) | (e.winner ? 4 : 0) | (e.watcher ? 8 : 0));
                    VI(b, e.outNumber);
                    VI(b, e.start);
                    VI(b, e.earned);
                    VI(b, e.spent);
                    VI(b, e.worst + 1);
                }
            }
        };

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** The price list: base prices, the counter's prices and the special ones, by item. */
    public record Prices(int eat, int sleep, int craft, int nether, int end, int respawn, Map<Item, Float> sales, Map<Item, Integer> foods,
                         Map<Item, Integer> crafts) implements CustomPacketPayload {
        public static final Type<Prices> TYPE = new Type<>(Soldi.id("listino"));
        public static final StreamCodec<ByteBuf, Prices> CODEC = new StreamCodec<>() {
            @Override
            public Prices decode(ByteBuf b) {
                int eat = VI(b);
                int sleep = VI(b);
                int craft = VI(b);
                int nether = VI(b);
                int end = VI(b);
                int respawn = VI(b);
                Map<Item, Float> sales = new LinkedHashMap<>();
                for (int n = VI(b); n > 0; n--) {
                    Item item = BuiltInRegistries.ITEM.byId(VI(b));
                    sales.put(item, b.readFloat());
                }
                return new Prices(eat, sleep, craft, nether, end, respawn, sales, ints(b), ints(b));
            }

            private static Map<Item, Integer> ints(ByteBuf b) {
                Map<Item, Integer> out = new LinkedHashMap<>();
                for (int n = VI(b); n > 0; n--) {
                    Item item = BuiltInRegistries.ITEM.byId(VI(b));
                    out.put(item, VI(b));
                }
                return out;
            }

            @Override
            public void encode(ByteBuf b, Prices p) {
                VI(b, p.eat);
                VI(b, p.sleep);
                VI(b, p.craft);
                VI(b, p.nether);
                VI(b, p.end);
                VI(b, p.respawn);
                VI(b, p.sales.size());
                p.sales.forEach((item, price) -> {
                    VI(b, BuiltInRegistries.ITEM.getId(item));
                    b.writeFloat(price);
                });
                write(b, p.foods);
                write(b, p.crafts);
            }

            private static void write(ByteBuf b, Map<Item, Integer> map) {
                VI(b, map.size());
                map.forEach((item, price) -> {
                    VI(b, BuiltInRegistries.ITEM.getId(item));
                    VI(b, price);
                });
            }
        };

        public static Prices of(PriceList list) {
            Map<Item, Float> sales = new LinkedHashMap<>();
            list.allSales().forEach((item, p) -> {
                if (p > 0.0) {
                    sales.put(item, p.floatValue());
                }
            });
            Map<Item, Integer> foods = new LinkedHashMap<>();
            list.allFoods().forEach((item, p) -> foods.put(item, p.intValue()));
            Map<Item, Integer> crafts = new LinkedHashMap<>();
            list.allCrafts().forEach((item, p) -> crafts.put(item, p.intValue()));
            return new Prices(list.eat, list.sleep, list.craft, list.netherPortal, list.endPortal, list.respawn, sales, foods, crafts);
        }

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** A line of your receipt: why ({@link com.soldi.economy.Reason}), how much, what is left, and what it was for. */
    public record Receipt(int reason, int amount, int balance, Component what) implements CustomPacketPayload {
        public static final Type<Receipt> TYPE = new Type<>(Soldi.id("scontrino"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Receipt> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Receipt::reason,
                ByteBufCodecs.INT, Receipt::amount,
                ByteBufCodecs.VAR_INT, Receipt::balance,
                ComponentSerialization.TRUSTED_STREAM_CODEC, Receipt::what,
                Receipt::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** Somebody near paid or earned: the amount pops up above his head. */
    public record Pop(int entity, int amount) implements CustomPacketPayload {
        public static final Type<Pop> TYPE = new Type<>(Soldi.id("cifra"));
        public static final StreamCodec<ByteBuf, Pop> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Pop::entity,
                ByteBufCodecs.INT, Pop::amount,
                Pop::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** Something to show or hear now: see {@link Fx}. */
    public record Event(int kind, int a, int b, String text) implements CustomPacketPayload {
        public static final Type<Event> TYPE = new Type<>(Soldi.id("evento"));
        public static final StreamCodec<ByteBuf, Event> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Event::kind,
                ByteBufCodecs.INT, Event::a,
                ByteBufCodecs.INT, Event::b,
                ByteBufCodecs.STRING_UTF8, Event::text,
                Event::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** The lottery: the faces on the strip, who wins, how much, and how long it runs. */
    public record Lottery(List<UUID> ids, List<String> names, int winner, int prize, int ticks, String name) implements CustomPacketPayload {
        public static final Type<Lottery> TYPE = new Type<>(Soldi.id("lotteria"));
        public static final StreamCodec<ByteBuf, Lottery> CODEC = StreamCodec.composite(
                UUIDUtil.STREAM_CODEC.apply(ByteBufCodecs.list()), Lottery::ids,
                ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list()), Lottery::names,
                ByteBufCodecs.VAR_INT, Lottery::winner,
                ByteBufCodecs.VAR_INT, Lottery::prize,
                ByteBufCodecs.VAR_INT, Lottery::ticks,
                ByteBufCodecs.STRING_UTF8, Lottery::name,
                Lottery::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** The counter at {@code pos} was opened with an empty hand. */
    public record OpenCounter(long pos) implements CustomPacketPayload {
        public static final Type<OpenCounter> TYPE = new Type<>(Soldi.id("apri_banco"));
        public static final StreamCodec<ByteBuf, OpenCounter> CODEC = StreamCodec.composite(ByteBufCodecs.LONG, OpenCounter::pos, OpenCounter::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** One event on the remote. */
    public record Button(String icon, String name) {
        static final StreamCodec<ByteBuf, Button> CODEC = StreamCodec.composite(
                ByteBufCodecs.STRING_UTF8, Button::icon,
                ByteBufCodecs.STRING_UTF8, Button::name,
                Button::new);
    }

    /** The remote: its buttons, the amount for the next match, the problems of the file, the answer to the last button. */
    public record Remote(boolean open, List<Button> buttons, int amount, String director, List<String> problems, String message, boolean error)
            implements CustomPacketPayload {
        public static final Type<Remote> TYPE = new Type<>(Soldi.id("telecomando"));
        public static final StreamCodec<ByteBuf, Remote> CODEC = StreamCodec.composite(
                ByteBufCodecs.BOOL, Remote::open,
                Button.CODEC.apply(ByteBufCodecs.list()), Remote::buttons,
                ByteBufCodecs.VAR_INT, Remote::amount,
                ByteBufCodecs.STRING_UTF8, Remote::director,
                ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list()), Remote::problems,
                ByteBufCodecs.STRING_UTF8, Remote::message,
                ByteBufCodecs.BOOL, Remote::error,
                Remote::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    // ------------------------------------------------------------------ the guide

    /** A place of the current step: dimension (0 overworld, 1 Nether, 2 End) and position. */
    public record Target(int dim, int x, int y, int z) {
        public static final StreamCodec<ByteBuf, Target> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Target::dim,
                ByteBufCodecs.VAR_INT, Target::x,
                ByteBufCodecs.VAR_INT, Target::y,
                ByteBufCodecs.VAR_INT, Target::z,
                Target::new);
    }

    /** The guide: a bit of {@code done} per finished step, the one to do now, how much of it is done. */
    public record GuideState(int route, int done, int current, int progress, int max, List<Target> targets, boolean on)
            implements CustomPacketPayload {
        public static final Type<GuideState> TYPE = new Type<>(Soldi.id("guide"));
        public static final StreamCodec<ByteBuf, GuideState> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, GuideState::route,
                ByteBufCodecs.VAR_INT, GuideState::done,
                ByteBufCodecs.VAR_INT, GuideState::current,
                ByteBufCodecs.VAR_INT, GuideState::progress,
                ByteBufCodecs.VAR_INT, GuideState::max,
                Target.CODEC.apply(ByteBufCodecs.list()), GuideState::targets,
                ByteBufCodecs.BOOL, GuideState::on,
                GuideState::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** A step of the guide was just finished (or, with the number of steps, the dragon is dead). */
    public record Celebrate(int route, int step) implements CustomPacketPayload {
        public static final Type<Celebrate> TYPE = new Type<>(Soldi.id("celebrate"));
        public static final StreamCodec<ByteBuf, Celebrate> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Celebrate::route,
                ByteBufCodecs.VAR_INT, Celebrate::step,
                Celebrate::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    // ------------------------------------------------------------------ client -> server

    /** A button of the remote ({@link com.soldi.server.Remote}), with a number. */
    public record Press(int action, int number) implements CustomPacketPayload {
        public static final Type<Press> TYPE = new Type<>(Soldi.id("tasto"));
        public static final StreamCodec<ByteBuf, Press> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Press::action,
                ByteBufCodecs.VAR_INT, Press::number,
                Press::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** Banknotes out of the wallet. */
    public record Withdraw(int value, int count) implements CustomPacketPayload {
        public static final Type<Withdraw> TYPE = new Type<>(Soldi.id("preleva"));
        public static final StreamCodec<ByteBuf, Withdraw> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Withdraw::value,
                ByteBufCodecs.VAR_INT, Withdraw::count,
                Withdraw::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** Sell everything of a kind (or just enough for one euro) at the counter at {@code pos}. */
    public record Sell(long pos, int item, boolean one) implements CustomPacketPayload {
        public static final Type<Sell> TYPE = new Type<>(Soldi.id("vendi"));
        public static final StreamCodec<ByteBuf, Sell> CODEC = StreamCodec.composite(
                ByteBufCodecs.LONG, Sell::pos,
                ByteBufCodecs.VAR_INT, Sell::item,
                ByteBufCodecs.BOOL, Sell::one,
                Sell::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    private static int VI(ByteBuf b) {
        return ByteBufCodecs.VAR_INT.decode(b);
    }

    private static void VI(ByteBuf b, int v) {
        ByteBufCodecs.VAR_INT.encode(b, v);
    }

    private static String S(ByteBuf b) {
        return ByteBufCodecs.STRING_UTF8.decode(b);
    }

    private static void S(ByteBuf b, String s) {
        ByteBufCodecs.STRING_UTF8.encode(b, s);
    }

    public static void init() {
        PayloadTypeRegistry.clientboundPlay().register(MatchState.TYPE, MatchState.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(Prices.TYPE, Prices.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(Receipt.TYPE, Receipt.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(Pop.TYPE, Pop.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(Event.TYPE, Event.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(Lottery.TYPE, Lottery.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(OpenCounter.TYPE, OpenCounter.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(Remote.TYPE, Remote.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(GuideState.TYPE, GuideState.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(Celebrate.TYPE, Celebrate.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(Press.TYPE, Press.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(Withdraw.TYPE, Withdraw.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(Sell.TYPE, Sell.CODEC);
    }

    public static void send(ServerPlayer player, CustomPacketPayload payload) {
        if (ServerPlayNetworking.canSend(player, payload.type())) {
            ServerPlayNetworking.send(player, payload);
        }
    }

    public static void sendAll(MinecraftServer server, CustomPacketPayload payload) {
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            send(p, payload);
        }
    }
}
