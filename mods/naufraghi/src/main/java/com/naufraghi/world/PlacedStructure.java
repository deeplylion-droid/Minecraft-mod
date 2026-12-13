package com.naufraghi.world;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.naufraghi.Naufraghi;
import com.naufraghi.wreck.Wreck;
import java.util.Optional;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The new islands, the wreck, the hut on stilts and the lifeboat as structures for {@code /place structure}
 * ({@code naufraghi:isola_mangrovie}, {@code isola_scogliera}, {@code isola_vulcano}, {@code relitto},
 * {@code palafitta}, {@code scialuppa}): files in {@code data/naufraghi/worldgen/structure/}, in no
 * structure set, so the world's generator never makes them on its own.
 *
 * <p>The command gives a structure only the chunk: {@code mixin/PlaceCommandMixin} keeps the command's
 * request (who, and the exact block) while it runs, so each goes exactly where it was asked, and the
 * reasons for a refusal go to whoever asked. Without a request (anything but the command) they never
 * start. Nothing is placed by the structure's piece itself: it hands the work to the code that already
 * builds these things in the game. An island is raised over the next seconds by {@link Islands} (a slice
 * per tick, like the three of the plan; whoever stands there is moved out to sea); the wreck comes down at
 * once with {@link Wreck#placeByCommand}; the hut and the lifeboat at once.
 */
public final class PlacedStructure extends Structure {
    public enum What implements StringRepresentable {
        MANGROVES("isola_mangrovie"),
        CLIFFS("isola_scogliera"),
        VOLCANO("isola_vulcano"),
        ATOLL("isola_atollo"),
        LIGHTHOUSE("isola_faro"),
        GRAVEYARD("isola_cimitero"),
        JUNGLE("isola_giungla"),
        WRECK("relitto"),
        HUT("palafitta"),
        LIFEBOAT("scialuppa");

        public static final Codec<What> CODEC = StringRepresentable.fromEnum(What::values);

        public final String id;

        What(String id) {
            this.id = id;
        }

        @Override
        public String getSerializedName() {
            return this.id;
        }

        @Nullable Islands.Kind island() {
            return switch (this) {
                case MANGROVES -> Islands.Kind.MANGROVES;
                case CLIFFS -> Islands.Kind.CLIFFS;
                case VOLCANO -> Islands.Kind.VOLCANO;
                case ATOLL -> Islands.Kind.ATOLL;
                case LIGHTHOUSE -> Islands.Kind.LIGHTHOUSE;
                case GRAVEYARD -> Islands.Kind.GRAVEYARD;
                case JUNGLE -> Islands.Kind.JUNGLE;
                default -> null;
            };
        }

        static What byId(String id) {
            for (What w : values()) {
                if (w.id.equals(id)) {
                    return w;
                }
            }
            return HUT;
        }
    }

    public static final MapCodec<PlacedStructure> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            settingsCodec(i),
            What.CODEC.fieldOf("what").forGetter(s -> s.what)
    ).apply(i, PlacedStructure::new));

    public static StructureType<PlacedStructure> TYPE;
    public static StructurePieceType PIECE;

    /** The wreck is kept this far (blocks) from the middle of an island put by command: the island would bury it. */
    private static final double WRECK_GAP = Wreck.MID_X + 6.0;

    private final What what;

    /** The {@code /place structure} running now on this thread: who asked, and where exactly. */
    private record Request(CommandSourceStack source, BlockPos pos) {
    }

    private static final ThreadLocal<Request> REQUEST = new ThreadLocal<>();

    public static void commandStarts(CommandSourceStack source, BlockPos pos) {
        REQUEST.set(new Request(source, pos.immutable()));
    }

    public static void commandEnds() {
        REQUEST.remove();
    }

    public PlacedStructure(StructureSettings settings, What what) {
        super(settings);
        this.what = what;
    }

    public static void init() {
        TYPE = Registry.register(BuiltInRegistries.STRUCTURE_TYPE, Naufraghi.id("placed"), () -> CODEC);
        PIECE = Registry.register(BuiltInRegistries.STRUCTURE_PIECE, Naufraghi.id("placed"), (StructurePieceType.ContextlessType) Piece::new);
    }

    @Override
    public StructureType<?> type() {
        return TYPE;
    }

    @Override
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        Request r = REQUEST.get();
        if (r == null || !(context.heightAccessor() instanceof ServerLevel level)) {
            return Optional.empty(); // never by the world's generator: only by the command
        }
        int x = r.pos().getX();
        int z = r.pos().getZ();
        BlockPos at = new BlockPos(x, level.getSeaLevel(), z);
        Vec3 middle = new Vec3(x + 0.5, level.getSeaLevel(), z + 0.5);
        // whoever ran it (if a player did), or else the player nearest to the spot
        ServerPlayer viewer = r.source().getEntity() instanceof ServerPlayer p && p.level() == level && !p.isSpectator() ? p : nearest(level, middle);
        Islands.Kind island = this.what.island();
        if (island != null || this.what == What.WRECK) {
            // the islands and the wreck belong to the sea of the overworld (and its quests, chart and ship)
            if (level.dimension() != Level.OVERWORLD) {
                tell(level, middle, Component.translatable("naufraghi.place.overworld"), true);
                return Optional.empty();
            }
        }
        int turn = 0;
        if (island != null) {
            Vec3 wreck = Wreck.middle(level);
            if (wreck != null && Math.hypot(wreck.x - middle.x, wreck.z - middle.z) < island.box() + WRECK_GAP) {
                tell(level, middle, Component.translatable("naufraghi.place.island_wreck", (int) Math.ceil(island.box() + WRECK_GAP)), true);
                return Optional.empty();
            }
        } else if (this.what == What.WRECK) {
            Rotation rot = Wreck.fitFor(level, middle, viewer == null ? null : viewer.position());
            if (rot == null) {
                tell(level, middle, Component.translatable("naufraghi.place.wreck_water"), true);
                return Optional.empty();
            }
            turn = rot.ordinal();
        } else {
            // the hut and the lifeboat turn towards whoever put them there (standing on the spot: the way
            // they look)
            Direction facing = Direction.SOUTH;
            if (viewer != null) {
                double dx = viewer.getX() - middle.x;
                double dz = viewer.getZ() - middle.z;
                facing = dx * dx + dz * dz > 4.0 ? Direction.getApproximateNearest(dx, 0.0, dz) : viewer.getDirection();
            }
            turn = facing.get2DDataValue();
        }
        What w = this.what;
        int t = turn;
        return Optional.of(new GenerationStub(at, builder -> builder.addPiece(new Piece(w, at, t))));
    }

    private static @Nullable ServerPlayer nearest(ServerLevel level, Vec3 at) {
        ServerPlayer best = null;
        double bestD = 256.0 * 256.0;
        for (ServerPlayer p : level.players()) {
            double d = p.distanceToSqr(at.x, p.getY(), at.z);
            if (!p.isSpectator() && d < bestD) {
                bestD = d;
                best = p;
            }
        }
        return best;
    }

    /**
     * Why it did not go there (or what happens now): to whoever ran the command (a refusal in red, as the
     * command's own errors). Without one (it cannot be, but just in case) to the players round it, or else to
     * the operators.
     */
    private static void tell(ServerLevel level, Vec3 at, Component message, boolean refused) {
        Request r = REQUEST.get();
        if (r != null) {
            if (refused) {
                r.source().sendFailure(message);
            } else {
                Component ok = message.copy().withStyle(ChatFormatting.GOLD);
                r.source().sendSuccess(() -> ok, false);
            }
            return;
        }
        Component m = message.copy().withStyle(ChatFormatting.GOLD);
        boolean told = false;
        for (ServerPlayer p : level.players()) {
            if (p.distanceToSqr(at.x, p.getY(), at.z) < 320.0 * 320.0) {
                p.sendSystemMessage(m);
                told = true;
            }
        }
        if (!told) {
            for (ServerPlayer p : level.getServer().getPlayerList().getPlayers()) {
                if (level.getServer().getPlayerList().isOp(p.nameAndId())) {
                    p.sendSystemMessage(m);
                }
            }
        }
    }

    /** The one piece: where, what, and which way round. It does its work through the game's own builders. */
    public static final class Piece extends StructurePiece {
        private final What what;
        /** The wreck's {@link Rotation#ordinal()}, or the 2D value of the direction the hut or lifeboat faces. */
        private final int turn;

        Piece(What what, BlockPos at, int turn) {
            super(PIECE, 0, new BoundingBox(at));
            this.what = what;
            this.turn = turn;
        }

        Piece(CompoundTag tag) {
            super(PIECE, tag);
            this.what = What.byId(tag.getStringOr("what", ""));
            this.turn = tag.getIntOr("turn", 0);
        }

        @Override
        protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
            tag.putString("what", this.what.id);
            tag.putInt("turn", this.turn);
        }

        @Override
        public void postProcess(WorldGenLevel worldGen, StructureManager structureManager, ChunkGenerator generator, RandomSource random,
                BoundingBox chunkBB, ChunkPos chunkPos, BlockPos referencePos) {
            if (!(worldGen instanceof ServerLevel level)) {
                return;
            }
            BlockPos at = new BlockPos(this.boundingBox.minX(), this.boundingBox.minY(), this.boundingBox.minZ());
            Vec3 middle = new Vec3(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
            try {
                Islands.Kind island = this.what.island();
                if (island != null) {
                    if (Islands.get(level.getServer()).addExtra(level, island, at)) {
                        tell(level, middle, Component.translatable("naufraghi.place.island_rising"), false);
                    }
                } else if (this.what == What.WRECK) {
                    Wreck.placeByCommand(level, middle, Rotation.values()[Math.floorMod(this.turn, 4)]);
                } else if (this.what == What.HUT) {
                    Islands.placeHut(level, at, Direction.from2DDataValue(this.turn));
                } else {
                    Islands.placeLifeboat(level, at, Direction.from2DDataValue(this.turn));
                }
            } catch (RuntimeException e) {
                // a command must never bring the server down
                Naufraghi.LOGGER.error("Putting {} at {} failed", this.what.id, at.toShortString(), e);
            }
        }
    }
}
