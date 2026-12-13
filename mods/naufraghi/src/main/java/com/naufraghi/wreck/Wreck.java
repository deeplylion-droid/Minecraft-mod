package com.naufraghi.wreck;

import com.naufraghi.ModSounds;
import com.naufraghi.Naufraghi;
import com.naufraghi.block.ModBlocks;
import com.naufraghi.entity.BilgePump;
import com.naufraghi.entity.ModEntities;
import com.naufraghi.item.ModItems;
import com.naufraghi.net.Net;
import com.naufraghi.server.Days;
import com.naufraghi.tobia.Glyphs;
import com.naufraghi.tobia.Signs;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CopperBulbBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.templatesystem.LiquidSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * The steamer that came for the castaways' fire and ran onto the rocks: a structure of blocks (the
 * template {@code naufraghi:wreck}, bow at +x) on a reef of its own, a mile from nothing. Nobody is
 * aboard. Its blocks cannot be broken (only used); the captain's door wants its key, two things are
 * stuck and want the crowbar, the bow is holed and floods the hull; patched, the water can be pumped
 * out a layer at a time. Placed by {@link com.naufraghi.rescue.Ships} at the end of the ship's last
 * run.
 */
public final class Wreck {
    private Wreck() {
    }

    public static final Identifier TEMPLATE = Naufraghi.id("wreck");
    /** The template's x at the middle of the hull: what lands on the crash point. */
    public static final int MID_X = 30;
    /** Things that are stuck: the door into the poop (either half), the locker with the pump handle. */
    public static final int[][] JAMS = {WreckLayout.BREAK_DOOR[0], WreckLayout.HANDLE_LOCKER[0]};
    /** The pump: strokes to drain one layer of water, layers (template y 4, 3, 2), ticks between strokes. */
    public static final int STROKES_PER_LAYER = 60;
    public static final int LAYERS = 3;
    public static final int STROKE_TICKS = 8;
    public static final float STROKE_EXHAUSTION = 0.35F;
    /** How far round the hull the reef spreads (blocks). */
    private static final int REEF_MARGIN = 7;
    /** The smoke from the funnel after the crash (ticks). */
    private static final int SMOKE_TICKS = 20 * 150;

    // ------------------------------------------------------------------ the state both sides read

    /** What both sides know of the wreck (the server from its saved data, the clients from {@link Net.WreckState}). */
    public record View(boolean placed, BlockPos origin, Rotation rotation, int jammed, boolean cabinOpen, int patched, int drained, boolean handle) {
        public static final View NONE = new View(false, BlockPos.ZERO, Rotation.NONE, 0, false, 0, 0, false);

        public BlockPos template(BlockPos world) {
            return WreckMask.toTemplate(this.origin, this.rotation, world);
        }

        public BlockPos world(int[] t) {
            return WreckMask.toWorld(this.origin, this.rotation, t);
        }

        public Vec3 centre(int[] t) {
            return WreckMask.cellCentre(this.origin, this.rotation, t[0], t[1], t[2]);
        }
    }

    private static View clientView = View.NONE;

    public static void setClientView(View v) {
        clientView = v;
    }

    public static View view(Level level) {
        if (level.dimension() != Level.OVERWORLD) {
            return View.NONE;
        }
        if (level instanceof ServerLevel sl) {
            WreckData d = WreckData.get(sl.getServer());
            return d.placed ? new View(true, d.origin(), d.rot(), d.jammed, d.cabinOpen, d.patched, d.drained, d.handleFitted) : View.NONE;
        }
        return clientView;
    }

    public static boolean inBox(BlockPos t) {
        return t.getX() >= 0 && t.getY() >= 0 && t.getZ() >= 0 && t.getX() < WreckLayout.SIZE_X && t.getY() < WreckLayout.SIZE_Y
                && t.getZ() < WreckLayout.SIZE_Z;
    }

    /** A block of the ship: it cannot be broken, blown up or burnt. */
    public static boolean isProtected(Level level, BlockPos pos) {
        View v = view(level);
        return v.placed && WreckMask.solid(v.template(pos));
    }

    /** Inside the hull's outline (template space): aboard. */
    public static boolean insideHull(BlockPos t) {
        if (!inBox(t) || t.getY() < 1) {
            return false;
        }
        int hw = WreckLayout.HALF_WIDTH[t.getX()];
        return hw >= 0 && Math.abs(t.getZ() - WreckLayout.CENTRE_Z) <= hw;
    }

    public static boolean aboard(Player p) {
        View v = view(p.level());
        return v.placed && insideHull(v.template(BlockPos.containing(p.getX(), p.getY() + 0.2, p.getZ())));
    }

    private static int jamAt(BlockPos t) {
        for (int i = 0; i < JAMS.length; i++) {
            int[] j = JAMS[i];
            boolean door = i == 0;
            if (t.getX() == j[0] && t.getZ() == j[2] && (t.getY() == j[1] || door && t.getY() == j[1] + 1)) {
                return i;
            }
        }
        return -1;
    }

    private static boolean isCabinDoor(BlockPos t) {
        int[] d = WreckLayout.CABIN_DOOR[0];
        return t.getX() == d[0] && t.getZ() == d[2] && (t.getY() == d[1] || t.getY() == d[1] + 1);
    }

    private static int index(int[][] list, BlockPos t) {
        for (int i = 0; i < list.length; i++) {
            if (list[i][0] == t.getX() && list[i][1] == t.getY() && list[i][2] == t.getZ()) {
                return i;
            }
        }
        return -1;
    }

    // ------------------------------------------------------------------ hooks

    public static void init() {
        UseBlockCallback.EVENT.register(Wreck::useBlock);
        PlayerBlockBreakEvents.BEFORE.register((level, player, pos, state, blockEntity) -> player.isCreative() || !isProtected(level, pos));
        AttackBlockCallback.EVENT.register((player, level, hand, pos, direction) ->
                !player.isCreative() && !player.isSpectator() && isProtected(level, pos) ? InteractionResult.FAIL : InteractionResult.PASS);
    }

    private static final Map<UUID, Long> HINTS = new HashMap<>();

    /** A pictogram in the action bar and a little sound, on the client of who tried (at most every 15 ticks). */
    private static void hint(Player player, Level level, BlockPos pos, String signs, SoundEvent sound) {
        if (!level.isClientSide()) {
            return;
        }
        long now = level.getGameTime();
        Long last = HINTS.get(player.getUUID());
        if (last != null && now - last < 15 && now >= last) {
            return;
        }
        HINTS.put(player.getUUID(), now);
        player.sendOverlayMessage(Signs.component(signs));
        level.playLocalSound(pos, sound, SoundSource.BLOCKS, 0.8F, 1.0F, false);
    }

    private static InteractionResult useBlock(Player player, Level level, InteractionHand hand, BlockHitResult hit) {
        if (player.isSpectator() || hand != InteractionHand.MAIN_HAND) {
            return InteractionResult.PASS;
        }
        View v = view(level);
        if (!v.placed) {
            return InteractionResult.PASS;
        }
        BlockPos pos = hit.getBlockPos();
        BlockPos t = v.template(pos);
        if (!inBox(t)) {
            return InteractionResult.PASS;
        }
        ItemStack held = player.getItemInHand(hand);
        BlockState state = level.getBlockState(pos);
        // the holes in the bow
        if (state.is(ModBlocks.HULL_BREACH)) {
            int i = index(WreckLayout.BREACH, t);
            if (held.is(ModItems.HULL_PATCH) && i >= 0) {
                if (level instanceof ServerLevel sl) {
                    patch(sl, player, pos, i, held);
                }
                return InteractionResult.SUCCESS;
            }
            hint(player, level, pos, Signs.of(Glyphs.CRACK, Glyphs.ARROW_RIGHT, ModItems.HULL_PATCH, Glyphs.QUESTION), SoundEvents.METAL_HIT);
            return InteractionResult.FAIL;
        }
        // things that are stuck: only the crowbar moves them
        int jam = jamAt(t);
        if (jam >= 0 && (v.jammed & (1 << jam)) != 0) {
            if (held.is(ModItems.CROWBAR)) {
                if (level instanceof ServerLevel sl) {
                    unjam(sl, pos, jam, player, held);
                }
                return InteractionResult.SUCCESS;
            }
            hint(player, level, pos, Signs.of(Glyphs.CROSS, Glyphs.ARROW_RIGHT, ModItems.CROWBAR, Glyphs.QUESTION), ModSounds.WRECK_LOCKED);
            return InteractionResult.FAIL;
        }
        // the captain's door: locked until the key turns in it, then it opens by hand
        if (isCabinDoor(t) && state.getBlock() instanceof DoorBlock door) {
            if (!v.cabinOpen) {
                if (held.is(ModItems.BRASS_KEY)) {
                    if (level instanceof ServerLevel sl) {
                        unlock(sl, pos, state, door, player);
                    }
                    return InteractionResult.SUCCESS;
                }
                hint(player, level, pos, Signs.of(Glyphs.KEY, Glyphs.QUESTION), ModSounds.WRECK_LOCKED);
                return InteractionResult.FAIL;
            }
            if (level instanceof ServerLevel) {
                door.setOpen(player, level, state, pos, !state.getValue(DoorBlock.OPEN));
            }
            return InteractionResult.SUCCESS;
        }
        return InteractionResult.PASS;
    }

    private static void patch(ServerLevel level, Player player, BlockPos pos, int i, ItemStack held) {
        WreckData d = WreckData.get(level.getServer());
        if ((d.patched & (1 << i)) != 0) {
            return;
        }
        level.setBlock(pos, ModBlocks.HULL_PATCH_BLOCK.defaultBlockState(), Block.UPDATE_ALL);
        d.patched |= 1 << i;
        d.setDirty();
        held.consume(1, player);
        level.playSound(null, pos, ModSounds.WRECK_PATCH, SoundSource.BLOCKS, 1.0F, 0.9F + level.getRandom().nextFloat() * 0.2F);
        level.playSound(null, pos, ModSounds.WRECK_RIVET, SoundSource.BLOCKS, 0.7F, 1.0F);
        Vec3 c = Vec3.atCenterOf(pos);
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.SPRUCE_PLANKS.defaultBlockState()), c.x, c.y, c.z, 14, 0.35, 0.35, 0.35, 0.05);
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ModBlocks.TAR_PIT.defaultBlockState()), c.x, c.y, c.z, 8, 0.3, 0.3, 0.3, 0.05);
        sync(level.getServer());
    }

    private static void unjam(ServerLevel level, BlockPos pos, int jam, Player player, ItemStack crowbar) {
        WreckData d = WreckData.get(level.getServer());
        d.jammed &= ~(1 << jam);
        d.setDirty();
        level.playSound(null, pos, ModSounds.WRECK_PRY, SoundSource.BLOCKS, 1.0F, 0.9F + level.getRandom().nextFloat() * 0.2F);
        Vec3 c = Vec3.atCenterOf(pos);
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.SPRUCE_PLANKS.defaultBlockState()), c.x, c.y, c.z, 18, 0.3, 0.5, 0.3, 0.08);
        level.sendParticles(ParticleTypes.CRIT, c.x, c.y, c.z, 6, 0.2, 0.3, 0.2, 0.1);
        if (player instanceof ServerPlayer sp) {
            crowbar.hurtAndBreak(1, sp, EquipmentSlot.MAINHAND);
        }
        sync(level.getServer());
    }

    private static void unlock(ServerLevel level, BlockPos pos, BlockState state, DoorBlock door, Player player) {
        WreckData d = WreckData.get(level.getServer());
        d.cabinOpen = true;
        d.setDirty();
        level.playSound(null, pos, ModSounds.WRECK_UNLOCK, SoundSource.BLOCKS, 1.0F, 1.0F);
        door.setOpen(player, level, state, pos, true);
        sync(level.getServer());
    }

    // ------------------------------------------------------------------ the crash: where, and the blocks

    /** The rotation that points the bow (template +x) along a horizontal direction. */
    public static Rotation rotationFor(Direction bow) {
        return switch (bow) {
            case SOUTH -> Rotation.CLOCKWISE_90;
            case WEST -> Rotation.CLOCKWISE_180;
            case NORTH -> Rotation.COUNTERCLOCKWISE_90;
            default -> Rotation.NONE;
        };
    }

    /** The template's origin that puts the middle of the hull on {@code centre} (x, z) at the sea's level. */
    public static BlockPos originFor(ServerLevel level, Vec3 centre, Rotation rot) {
        BlockPos mid = StructureTemplate.transform(new BlockPos(MID_X, 0, WreckLayout.CENTRE_Z), Mirror.NONE, rot, BlockPos.ZERO);
        int y0 = level.getSeaLevel() - 1 - WreckLayout.WATERLINE;
        return new BlockPos(Mth.floor(centre.x) - mid.getX(), y0, Mth.floor(centre.z) - mid.getZ());
    }

    /** Height of the sea floor (the first block of water above it), loaded or not. */
    public static int floor(ServerLevel level, int x, int z) {
        if (level.getChunkSource().getChunkNow(x >> 4, z >> 4) != null) {
            return level.getHeight(Heightmap.Types.OCEAN_FLOOR, x, z);
        }
        return level.getChunkSource().getGenerator().getBaseHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, level,
                level.getChunkSource().randomState());
    }

    /** True where the sea's surface here is water (or the ground under it is below the sea, if not loaded). */
    public static boolean wet(ServerLevel level, int x, int z) {
        int sea = level.getSeaLevel() - 1;
        BlockPos p = new BlockPos(x, sea, z);
        if (level.getChunkSource().getChunkNow(x >> 4, z >> 4) != null) {
            return level.getFluidState(p).is(FluidTags.WATER) && level.getBlockState(p.above()).isAir();
        }
        return floor(level, x, z) <= sea - 1;
    }

    /**
     * How good a place for the hull this is: negative if any of it would lie on land; otherwise higher
     * where the water is between 6 and 24 deep (a reef that does not rise from the abyss).
     */
    public static double score(ServerLevel level, Vec3 centre, Rotation rot) {
        // never on (or against) one of the three islands
        if (com.naufraghi.world.Islands.near(level.getServer(), centre.x, centre.z, 40.0)) {
            return -1.0;
        }
        BlockPos origin = originFor(level, centre, rot);
        int depthSum = 0;
        int samples = 0;
        for (int x = 0; x < WreckLayout.SIZE_X; x += 3) {
            int hw = WreckLayout.HALF_WIDTH[x];
            if (hw < 0) {
                continue;
            }
            for (int z = WreckLayout.CENTRE_Z - hw - 1; z <= WreckLayout.CENTRE_Z + hw + 1; z += Math.max(1, hw)) {
                BlockPos w = WreckMask.toWorld(origin, rot, x, 0, z);
                if (!wet(level, w.getX(), w.getZ())) {
                    return -1.0;
                }
                if (x % 9 == 0) {
                    depthSum += level.getSeaLevel() - floor(level, w.getX(), w.getZ());
                    samples++;
                }
            }
        }
        double depth = samples == 0 ? 10 : depthSum / (double) samples;
        return 10.0 - Math.abs(Mth.clamp(depth, 6.0, 24.0) - depth) - Math.max(0.0, depth - 18.0) * 0.15;
    }

    /**
     * True if the hull fits here this way round: open sea for all its length (a block more all round), and
     * not over one of the islands or the underwater skirt of one (planned, built or put by command).
     */
    public static boolean fits(ServerLevel level, Vec3 centre, Rotation rot) {
        if (com.naufraghi.world.Islands.near(level.getServer(), centre.x, centre.z, MID_X + 1.0)) {
            return false;
        }
        BlockPos origin = originFor(level, centre, rot);
        for (int x = -1; x <= WreckLayout.SIZE_X; x += 2) {
            int hw = WreckLayout.HALF_WIDTH[Mth.clamp(x, 0, WreckLayout.SIZE_X - 1)];
            if (hw < 0) {
                continue;
            }
            for (int z = WreckLayout.CENTRE_Z - hw - 1; z <= WreckLayout.CENTRE_Z + hw + 1; z++) {
                BlockPos w = WreckMask.toWorld(origin, rot, x, 0, z);
                if (!wet(level, w.getX(), w.getZ())) {
                    return false;
                }
            }
        }
        return true;
    }

    /**
     * The way round for a wreck put by command ({@code /place structure naufraghi:relitto}) with its middle
     * on {@code centre}: of those that fit, the one that shows its side to {@code viewer} (if there is one),
     * then the one in the best depth. Null if it fits no way round.
     */
    public static @org.jspecify.annotations.Nullable Rotation fitFor(ServerLevel level, Vec3 centre, @org.jspecify.annotations.Nullable Vec3 viewer) {
        Rotation best = null;
        double bestScore = Double.NEGATIVE_INFINITY;
        for (Rotation rot : Rotation.values()) {
            if (!fits(level, centre, rot)) {
                continue;
            }
            double s = Math.max(score(level, centre, rot), -100.0);
            if (viewer != null) {
                Vec3 bow = com.naufraghi.rescue.Ships.bowVector(rot);
                Vec3 to = new Vec3(viewer.x - centre.x, 0.0, viewer.z - centre.z);
                if (to.lengthSqr() > 1.0) {
                    // the more broadside to whoever put it there, the better (they see all of it)
                    s += 1000.0 * (1.0 - Math.abs(bow.dot(to.normalize())));
                }
            }
            if (s > bestScore) {
                bestScore = s;
                best = rot;
            }
        }
        return best;
    }

    /** The middle of the hull, at the deck's foot (null while there is no wreck). */
    public static @org.jspecify.annotations.Nullable Vec3 middle(Level level) {
        View v = view(level);
        return v.placed() ? WreckMask.toWorld(v.origin(), v.rotation(), MID_X + 0.5, WreckLayout.WATERLINE + 1, WreckLayout.CENTRE_Z + 0.5) : null;
    }

    /**
     * A wreck put by command: it becomes the world's wreck. A ship on its way to run aground is gone (there
     * is one wreck); an old wreck stays where it lay, just planks now (nothing in it is protected or stuck
     * any more, and its pump is rusted solid), and everything starts again on the new one.
     */
    public static boolean placeByCommand(ServerLevel level, Vec3 centre, Rotation rot) {
        WreckData d = WreckData.get(level.getServer());
        boolean again = d.placed;
        com.naufraghi.rescue.Ships.abandon(level);
        if (!place(level, centre, rot)) {
            return false;
        }
        Naufraghi.LOGGER.info("The wreck was put at {} by command{}", BlockPos.containing(centre).toShortString(), again ? " (the old one is just planks now)" : "");
        com.naufraghi.quest.Quests.sync(level.getServer());
        return true;
    }

    /** The crash: the reef, the ship's blocks, the things aboard. False if the template is missing. */
    public static boolean place(ServerLevel level, Vec3 centre, Rotation rot) {
        StructureTemplate template = level.getStructureTemplateManager().get(TEMPLATE).orElse(null);
        if (template == null) {
            Naufraghi.LOGGER.error("The wreck's template {} is missing", TEMPLATE);
            return false;
        }
        BlockPos origin = originFor(level, centre, rot);
        BoundingBox box = template.getBoundingBox(origin, rot, BlockPos.ZERO, Mirror.NONE).inflatedBy(REEF_MARGIN + 1);
        // the chunks under it (generated if they never were: the server waits a moment)
        for (int cx = box.minX() >> 4; cx <= box.maxX() >> 4; cx++) {
            for (int cz = box.minZ() >> 4; cz <= box.maxZ() >> 4; cz++) {
                level.getChunk(cx, cz);
            }
        }
        // whoever is where the hull comes down is thrown into the sea beside it (not buried in its planks)
        BoundingBox hull = template.getBoundingBox(origin, rot, BlockPos.ZERO, Mirror.NONE);
        for (ServerPlayer p : level.players()) {
            BlockPos at = p.blockPosition();
            if (at.getX() >= hull.minX() - 1 && at.getX() <= hull.maxX() + 1 && at.getZ() >= hull.minZ() - 1 && at.getZ() <= hull.maxZ() + 1
                    && at.getY() >= hull.minY() - 2 && at.getY() <= hull.maxY() + 1) {
                double toW = at.getX() - hull.minX();
                double toE = hull.maxX() - at.getX();
                double toN = at.getZ() - hull.minZ();
                double toS = hull.maxZ() - at.getZ();
                double m = Math.min(Math.min(toW, toE), Math.min(toN, toS));
                double x = p.getX();
                double z = p.getZ();
                if (m == toW) {
                    x = hull.minX() - 3.5;
                } else if (m == toE) {
                    x = hull.maxX() + 4.5;
                } else if (m == toN) {
                    z = hull.minZ() - 3.5;
                } else {
                    z = hull.maxZ() + 4.5;
                }
                p.teleportTo(x, level.getSeaLevel() - 0.5, z);
            }
        }
        RandomSource random = RandomSource.create(origin.asLong());
        reef(level, origin, rot, random);
        StructurePlaceSettings settings = new StructurePlaceSettings().setRotation(rot).setMirror(Mirror.NONE).setRotationPivot(BlockPos.ZERO)
                .setIgnoreEntities(true).setLiquidSettings(LiquidSettings.IGNORE_WATERLOGGING);
        boolean placed = template.placeInWorld(level, origin, origin, settings, random, Block.UPDATE_CLIENTS);
        WreckData d = WreckData.get(level.getServer());
        d.place(origin, rot, level.getGameTime(), Days.day(level));
        // the captain's chart is drawn again with the wreck where it lies now
        com.naufraghi.world.Islands.get(level.getServer()).forgetWreck();
        stock(level, d);
        crashFx(level, d);
        sync(level.getServer());
        // how much of the hull is really there (a template whose blocks do not load comes down as air)
        int[] hullNow = integrity(level);
        Naufraghi.LOGGER.info("The wreck lies at {} (bow {}), origin {}: {} of {} blocks of the ship in place", BlockPos.containing(centre), rot, origin,
                hullNow[0], hullNow[1]);
        if (!placed || hullNow[0] < hullNow[1] / 2) {
            Naufraghi.LOGGER.error("The wreck's template {} did not come down as it should ({} of {} blocks)", TEMPLATE, hullNow[0], hullNow[1]);
        }
        return true;
    }

    /**
     * The rocks it ran onto: a mound under the keel, lower and lower all round, and a crown of rocks
     * breaking the surface round the bow (where it struck). Never inside the ship's own cells.
     */
    private static void reef(ServerLevel level, BlockPos origin, Rotation rot, RandomSource random) {
        int sea = level.getSeaLevel() - 1;
        int y0 = origin.getY();
        BlockState[] rock = {Blocks.STONE.defaultBlockState(), Blocks.ANDESITE.defaultBlockState(), Blocks.TUFF.defaultBlockState(),
                Blocks.COBBLESTONE.defaultBlockState(), Blocks.STONE.defaultBlockState(), Blocks.ANDESITE.defaultBlockState()};
        BlockState moss = Blocks.MOSSY_COBBLESTONE.defaultBlockState();
        for (int tx = -REEF_MARGIN; tx < WreckLayout.SIZE_X + REEF_MARGIN; tx++) {
            for (int tz = -REEF_MARGIN; tz < WreckLayout.SIZE_Z + REEF_MARGIN; tz++) {
                // distance from the keel's footprint (x 6..52 inside the bottom's half width)
                int cx = Mth.clamp(tx, 6, 52);
                int hw = Math.max(0, WreckLayout.HALF_WIDTH_KEEL[cx]);
                double dx = Math.max(0, Math.max(6 - tx, tx - 52));
                double dz = Math.max(0, Math.abs(tz - WreckLayout.CENTRE_Z) - hw);
                double dist = Math.sqrt(dx * dx + dz * dz);
                double n = noise(origin, tx, tz);
                double top = y0 - 1 - dist * 1.1 + n * 1.6;
                // the rocks at the bow, breaking the surface
                double bx = tx - 58.5;
                double bz = (tz - WreckLayout.CENTRE_Z) * 1.2;
                double bow = Math.sqrt(bx * bx + bz * bz);
                if (bow < 10.0) {
                    top = Math.max(top, sea + 2.6 - bow * 0.55 + n * 1.8);
                }
                if (top < -60) {
                    continue;
                }
                BlockPos w = WreckMask.toWorld(origin, rot, tx, 0, tz);
                int floor = floor(level, w.getX(), w.getZ());
                int to = (int) Math.floor(top);
                for (int y = Math.max(floor - 1, level.getMinY() + 1); y <= to; y++) {
                    int ty = y - y0;
                    if (ty >= 0 && (WreckMask.solid(tx, ty, tz) || WreckMask.water(tx, ty, tz) || insideHull(new BlockPos(tx, ty, tz)))) {
                        continue; // the ship's own cells
                    }
                    BlockPos p = new BlockPos(w.getX(), y, w.getZ());
                    BlockState here = level.getBlockState(p);
                    if (!here.isAir() && !here.getFluidState().is(FluidTags.WATER) && !here.canBeReplaced()) {
                        continue; // the ground it stands on stays
                    }
                    BlockState s = rock[random.nextInt(rock.length)];
                    if (y < sea - 1 && y == to && random.nextInt(3) == 0) {
                        s = moss;
                    }
                    level.setBlock(p, s, Block.UPDATE_CLIENTS);
                }
            }
        }
    }

    /** A smooth bumpiness in [-1, 1] (value noise on a 5-block grid). */
    private static double noise(BlockPos origin, int x, int z) {
        double fx = x / 5.0;
        double fz = z / 5.0;
        int ix = Mth.floor(fx);
        int iz = Mth.floor(fz);
        double ax = fx - ix;
        double az = fz - iz;
        ax = ax * ax * (3 - 2 * ax);
        az = az * az * (3 - 2 * az);
        double a = hash(origin, ix, iz);
        double b = hash(origin, ix + 1, iz);
        double c = hash(origin, ix, iz + 1);
        double e = hash(origin, ix + 1, iz + 1);
        return Mth.lerp(az, Mth.lerp(ax, a, b), Mth.lerp(ax, c, e));
    }

    private static double hash(BlockPos origin, int x, int z) {
        long h = origin.asLong() * 31 + x * 73856093L ^ z * 19349663L;
        h ^= h >>> 33;
        h *= 0xff51afd7ed558ccdL;
        h ^= h >>> 33;
        return ((h & 0xffff) / 32767.5) - 1.0;
    }

    /** What is aboard: the key in the flooded locker, the pump handle in the stuck one, the captain's things, frames, the cat, the hens, the pump. */
    private static void stock(ServerLevel level, WreckData d) {
        View v = view(level);
        put(level, v.world(WreckLayout.KEY_LOCKER[0]), new ItemStack(ModItems.BRASS_KEY));
        put(level, v.world(WreckLayout.HANDLE_LOCKER[0]), new ItemStack(ModItems.PUMP_HANDLE));
        BlockPos chest = v.world(WreckLayout.CAPTAIN_CHEST[0]);
        if (level.getBlockEntity(chest) instanceof Container c) {
            c.setItem(4, com.naufraghi.world.Islands.chart(level));
            c.setItem(10, new ItemStack(Items.COMPASS));
            c.setItem(12, new ItemStack(ModItems.RUM, 2));
            c.setItem(14, new ItemStack(Items.CLOCK));
            c.setItem(16, new ItemStack(Items.GOLD_NUGGET, 7));
            c.setItem(22, new ItemStack(Items.SPYGLASS));
        }
        Rotation rot = v.rotation();
        frame(level, v.world(WreckLayout.CROWBAR_FRAME[0]), rot.rotate(Direction.SOUTH), new ItemStack(ModItems.CROWBAR));
        frame(level, v.world(WreckLayout.CHART_FRAME[0]), rot.rotate(Direction.EAST), com.naufraghi.world.Islands.chart(level));
        // a cat that kept the wheelhouse, and the hens in their cage
        spawn(level, net.minecraft.world.entity.EntityTypes.CAT, v.centre(WreckLayout.CAT[0]));
        int[] cage = WreckLayout.CHICKENS[0];
        for (int i = 0; i < 2; i++) {
            spawn(level, net.minecraft.world.entity.EntityTypes.CHICKEN, WreckMask.cellCentre(v.origin(), rot, cage[0] + 1, cage[1], cage[2]));
        }
        // the bilge pump on the main deck, its spout over the port side
        BilgePump pump = ModEntities.BILGE_PUMP.create(level, EntitySpawnReason.STRUCTURE);
        if (pump != null) {
            Vec3 at = v.centre(WreckLayout.PUMP[0]);
            pump.snapTo(at.x, at.y, at.z, rot.rotate(Direction.NORTH).toYRot(), 0.0F);
            level.addFreshEntity(pump);
        }
        d.stocked = true;
        d.setDirty();
    }

    private static void put(ServerLevel level, BlockPos pos, ItemStack stack) {
        if (level.getBlockEntity(pos) instanceof Container c) {
            c.setItem(13, stack);
        }
    }

    private static void frame(ServerLevel level, BlockPos pos, Direction facing, ItemStack item) {
        ItemFrame frame = new ItemFrame(level, pos, facing);
        frame.setItem(item, false);
        if (!frame.survives()) {
            // a frame in a block, or with nothing behind it, drops off at its first check (and so does its item)
            Naufraghi.LOGGER.error("The wreck's frame at {} has no wall to hang on", pos.toShortString());
        }
        level.addFreshEntity(frame);
    }

    private static void spawn(ServerLevel level, EntityType<? extends Mob> type, Vec3 at) {
        Mob mob = type.create(level, EntitySpawnReason.STRUCTURE);
        if (mob != null) {
            mob.snapTo(at.x, at.y, at.z, level.getRandom().nextFloat() * 360.0F, 0.0F);
            mob.setPersistenceRequired();
            level.addFreshEntity(mob);
        }
    }

    private static void crashFx(ServerLevel level, WreckData d) {
        View v = view(level);
        Vec3 bow = WreckMask.toWorld(v.origin(), v.rotation(), 57.5, WreckLayout.WATERLINE + 1, WreckLayout.CENTRE_Z + 0.5);
        Vec3 mid = WreckMask.toWorld(v.origin(), v.rotation(), MID_X + 0.5, WreckLayout.WATERLINE + 1, WreckLayout.CENTRE_Z + 0.5);
        level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, true, true, bow.x, bow.y, bow.z, 2, 2.0, 1.0, 2.0, 0.0);
        for (int i = 0; i < 6; i++) {
            Vec3 p = mid.lerp(bow, i / 5.0);
            level.sendParticles(ParticleTypes.SPLASH, true, true, p.x, p.y + 0.5, p.z, 160, 6.0, 1.5, 6.0, 0.6);
            level.sendParticles(ParticleTypes.CLOUD, true, true, p.x, p.y + 1.0, p.z, 30, 5.0, 1.5, 5.0, 0.05);
        }
        for (ServerPlayer p : level.players()) {
            double dist = p.position().distanceTo(mid);
            if (dist < 260.0) {
                Net.send(p, new Net.Shake((float) Mth.clamp(3.0 - dist / 100.0, 0.6, 3.0), 30));
            }
        }
        level.playSound(null, bow.x, bow.y, bow.z, ModSounds.WRECK_CRASH, SoundSource.AMBIENT, 6.0F, 0.6F);
        level.playSound(null, mid.x, mid.y, mid.z, ModSounds.WRECK_CRUNCH, SoundSource.AMBIENT, 6.0F, 0.5F);
    }

    // ------------------------------------------------------------------ every tick

    private static long flickerFrom = -1;

    public static void tick(ServerLevel level) {
        WreckData d = WreckData.get(level.getServer());
        if (!d.placed) {
            return;
        }
        long now = level.getGameTime();
        View v = view(level);
        if (now % 20 == 7) {
            for (ServerPlayer p : level.players()) {
                if (!p.isSpectator() && aboard(p) && !d.boarded) {
                    d.boarded = true;
                    d.setDirty();
                }
            }
        }
        // the smoke dies down after the crash; air escapes from the holes in the bow
        long age = now - d.placedAt;
        if (age >= 0 && age < SMOKE_TICKS && now % 5 == 0) {
            Vec3 f = v.centre(WreckLayout.FUNNEL[0]).add(0, 1.0, 0);
            if (level.getRandom().nextFloat() < 1.0F - age / (float) SMOKE_TICKS) {
                level.sendParticles(ParticleTypes.CAMPFIRE_SIGNAL_SMOKE, true, true, f.x, f.y, f.z, 1, 0.3, 0.1, 0.3, 0.02);
            }
        }
        if (now % 10 == 3 && !d.breachSealed() && anyoneNear(level, v.centre(WreckLayout.BREACH[0]), 28.0)) {
            for (int i = 0; i < WreckLayout.BREACH.length; i++) {
                if ((d.patched & (1 << i)) == 0) {
                    Vec3 c = v.centre(WreckLayout.BREACH[i]).add(0, 0.5, 0);
                    level.sendParticles(ParticleTypes.BUBBLE, c.x, c.y, c.z, 3, 0.3, 0.3, 0.3, 0.02);
                }
            }
        }
        // the ship creaks under whoever is aboard
        if (now % 40 == 13) {
            for (ServerPlayer p : level.players()) {
                if (aboard(p) && level.getRandom().nextInt(6) == 0) {
                    level.playSound(null, p.getX() + level.getRandom().nextGaussian() * 4, p.getY(), p.getZ() + level.getRandom().nextGaussian() * 4,
                            ModSounds.WRECK_CREAK, SoundSource.AMBIENT, 0.7F, 0.6F + level.getRandom().nextFloat() * 0.3F);
                }
            }
        }
        lights(level, d, v, now);
        if (now % 600 == 37) {
            restock(level, d, v);
        }
    }

    private static boolean anyoneNear(ServerLevel level, Vec3 at, double r) {
        for (ServerPlayer p : level.players()) {
            if (p.position().distanceToSqr(at) < r * r) {
                return true;
            }
        }
        return false;
    }

    /** The lights left burning by the crash: on the first night they flicker and go out for good. */
    private static void lights(ServerLevel level, WreckData d, View v, long now) {
        if (d.lightsOff || now - d.placedAt < 1200 || !level.isDarkOutside()) {
            flickerFrom = -1;
            return;
        }
        for (int[] b : WreckLayout.BULB) {
            if (!level.isLoaded(v.world(b))) {
                return; // not while nobody is there
            }
        }
        if (flickerFrom < 0 || flickerFrom > now) {
            flickerFrom = now;
        }
        long f = now - flickerFrom;
        if (f < 70) {
            if (f % 3 == 0) {
                for (int[] b : WreckLayout.BULB) {
                    BlockPos p = v.world(b);
                    BlockState s = level.getBlockState(p);
                    if (s.hasProperty(CopperBulbBlock.LIT)) {
                        level.setBlock(p, s.setValue(CopperBulbBlock.LIT, level.getRandom().nextFloat() < 0.75F - f / 120.0F), Block.UPDATE_CLIENTS);
                    }
                }
                if (f % 12 == 0) {
                    Vec3 c = v.centre(WreckLayout.BULB[2]);
                    level.playSound(null, c.x, c.y, c.z, ModSounds.WRECK_LIGHTS, SoundSource.BLOCKS, 0.8F, 0.7F + level.getRandom().nextFloat() * 0.4F);
                }
            }
            return;
        }
        for (int[] b : WreckLayout.BULB) {
            BlockPos p = v.world(b);
            BlockState s = level.getBlockState(p);
            if (s.hasProperty(CopperBulbBlock.LIT)) {
                level.setBlock(p, s.setValue(CopperBulbBlock.LIT, false), Block.UPDATE_CLIENTS);
            }
        }
        d.lightsOff = true;
        d.setDirty();
        flickerFrom = -1;
    }

    /** A key or a handle lost for good (in lava, in the void) comes back to its locker, so the game can always go on. */
    private static void restock(ServerLevel level, WreckData d, View v) {
        if (!d.cabinOpen) {
            again(level, v.world(WreckLayout.KEY_LOCKER[0]), ModItems.BRASS_KEY);
        }
        if (!d.handleFitted) {
            again(level, v.world(WreckLayout.HANDLE_LOCKER[0]), ModItems.PUMP_HANDLE);
        }
    }

    private static void again(ServerLevel level, BlockPos locker, net.minecraft.world.item.Item item) {
        if (!level.isLoaded(locker) || !(level.getBlockEntity(locker) instanceof Container c)) {
            return;
        }
        for (int i = 0; i < c.getContainerSize(); i++) {
            if (c.getItem(i).is(item)) {
                return;
            }
        }
        for (ServerPlayer p : level.getServer().getPlayerList().getPlayers()) {
            if (p.getInventory().contains(s -> s.is(item))) {
                return;
            }
        }
        for (net.minecraft.world.entity.item.ItemEntity e : level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                new net.minecraft.world.phys.AABB(locker).inflate(64.0), e -> e.getItem().is(item))) {
            return;
        }
        c.setItem(13, new ItemStack(item));
    }

    // ------------------------------------------------------------------ the pump

    /** One stroke of the bilge pump; true if it did something (sound and water on the clients). */
    public static int stroke(ServerLevel level, Player player) {
        WreckData d = WreckData.get(level.getServer());
        if (!d.placed || d.drained >= LAYERS) {
            return 0;
        }
        player.causeFoodExhaustion(STROKE_EXHAUSTION);
        if (!d.breachSealed()) {
            return 1; // it spits water out and the sea pours it back in through the holes
        }
        d.strokes++;
        if (d.strokes >= STROKES_PER_LAYER) {
            d.strokes = 0;
            drain(level, d, WreckLayout.WATERLINE - d.drained);
            d.drained++;
            sync(level.getServer());
        }
        d.setDirty();
        return 2;
    }

    /** The water inside the hull at this template y is gone. */
    private static void drain(ServerLevel level, WreckData d, int y) {
        BlockPos origin = d.origin();
        Rotation rot = d.rot();
        for (int x = 0; x < WreckLayout.SIZE_X; x++) {
            for (int z = 0; z < WreckLayout.SIZE_Z; z++) {
                if (!WreckMask.water(x, y, z)) {
                    continue;
                }
                BlockPos p = WreckMask.toWorld(origin, rot, x, y, z);
                BlockState s = level.getBlockState(p);
                if (!s.getFluidState().is(FluidTags.WATER)) {
                    continue;
                }
                if (s.hasProperty(BlockStateProperties.WATERLOGGED)) {
                    level.setBlock(p, s.setValue(BlockStateProperties.WATERLOGGED, false), Block.UPDATE_CLIENTS);
                } else {
                    level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
            }
        }
        Vec3 c = WreckMask.toWorld(origin, rot, MID_X + 0.5, y, WreckLayout.CENTRE_Z + 0.5);
        level.playSound(null, c.x, c.y, c.z, ModSounds.WRECK_CREAK, SoundSource.BLOCKS, 1.5F, 0.5F);
    }

    /** The handle goes into the pump. */
    public static void fitHandle(ServerLevel level) {
        WreckData d = WreckData.get(level.getServer());
        d.handleFitted = true;
        d.setDirty();
        sync(level.getServer());
    }

    // ------------------------------------------------------------------ for the tests (/naufraghi relitto)

    /** Every hole patched at once. */
    public static void patchAll(ServerLevel level) {
        WreckData d = WreckData.get(level.getServer());
        if (!d.placed) {
            return;
        }
        for (int i = 0; i < WreckLayout.BREACH.length; i++) {
            level.setBlock(WreckMask.toWorld(d.origin(), d.rot(), WreckLayout.BREACH[i]), ModBlocks.HULL_PATCH_BLOCK.defaultBlockState(), Block.UPDATE_ALL);
            d.patched |= 1 << i;
        }
        d.setDirty();
        sync(level.getServer());
    }

    /** All the water pumped out at once (the holes must be patched first, or the sea comes back in). */
    public static void drainAll(ServerLevel level) {
        WreckData d = WreckData.get(level.getServer());
        if (!d.placed) {
            return;
        }
        while (d.drained < LAYERS) {
            drain(level, d, WreckLayout.WATERLINE - d.drained);
            d.drained++;
        }
        d.strokes = 0;
        d.setDirty();
        sync(level.getServer());
    }

    /** For the tests: the ship's blocks still there, all of them, and the cells inside the hull that still hold water. */
    public static int[] integrity(ServerLevel level) {
        WreckData d = WreckData.get(level.getServer());
        int intact = 0;
        int total = 0;
        int wet = 0;
        if (!d.placed) {
            return new int[] {0, 0, 0};
        }
        for (int y = 0; y < WreckLayout.SIZE_Y; y++) {
            for (int z = 0; z < WreckLayout.SIZE_Z; z++) {
                for (int x = 0; x < WreckLayout.SIZE_X; x++) {
                    boolean solid = WreckMask.solid(x, y, z);
                    boolean water = WreckMask.water(x, y, z);
                    if (!solid && !water) {
                        continue;
                    }
                    BlockPos p = WreckMask.toWorld(d.origin(), d.rot(), x, y, z);
                    BlockState s = level.getBlockState(p);
                    if (solid) {
                        total++;
                        if (!s.isAir() && !s.is(Blocks.WATER) && !s.is(Blocks.FIRE)) {
                            intact++;
                        }
                    }
                    if (water && s.getFluidState().is(FluidTags.WATER)) {
                        wet++;
                    }
                }
            }
        }
        return new int[] {intact, total, wet};
    }

    /**
     * For the tests: a place to stand within reach of one of the ship's special places, with a clear
     * view of it, and the yaw and pitch that look at it ({x, y, z, yaw, pitch}); null if there is none.
     */
    public static double @org.jspecify.annotations.Nullable [] standNear(ServerLevel level, int[] t) {
        View v = view(level);
        if (!v.placed) {
            return null;
        }
        return standNear(level, v.world(t));
    }

    /**
     * The nearest free place (feet and head clear, a floor under them, or water) from which the eyes see
     * {@code target} within reach, with the yaw and pitch that look at it and the point looked at:
     * {x, y, z, yaw, pitch, aimX, aimY, aimZ}. The point is the middle of the block's outline, or else the
     * middle of one of its faces: a lever or a furnace seen from above shows a face, not its middle.
     */
    public static double @org.jspecify.annotations.Nullable [] standNear(ServerLevel level, BlockPos target) {
        net.minecraft.world.phys.shapes.VoxelShape shape = level.getBlockState(target).getShape(level, target);
        net.minecraft.world.phys.AABB box = (shape.isEmpty() ? net.minecraft.world.phys.shapes.Shapes.block() : shape).bounds()
                .move(target.getX(), target.getY(), target.getZ());
        Vec3 mid = box.getCenter();
        java.util.List<Vec3> aims = new java.util.ArrayList<>();
        aims.add(mid);
        for (Direction d : Direction.values()) {
            // just inside the face, so that a ray that reaches it has hit the block
            double inside = 0.02;
            aims.add(switch (d) {
                case DOWN -> new Vec3(mid.x, box.minY + inside, mid.z);
                case UP -> new Vec3(mid.x, box.maxY - inside, mid.z);
                case NORTH -> new Vec3(mid.x, mid.y, box.minZ + inside);
                case SOUTH -> new Vec3(mid.x, mid.y, box.maxZ - inside);
                case WEST -> new Vec3(box.minX + inside, mid.y, mid.z);
                case EAST -> new Vec3(box.maxX - inside, mid.y, mid.z);
            });
        }
        // for a door also its other half (the holes of the bow are one over the other: there the block above or
        // below is another hole, and a click on it would patch the wrong one)
        boolean door = level.getBlockState(target).getBlock() instanceof net.minecraft.world.level.block.DoorBlock;
        double[] best = null;
        double bestD = Double.MAX_VALUE;
        for (BlockPos q : BlockPos.betweenClosed(target.offset(-3, -2, -3), target.offset(3, 1, 3))) {
            // not with the feet or the head in the place itself (a frame on the wall would be behind the eyes)
            if (q.equals(target) || q.above().equals(target) || !open(level, q) || !open(level, q.above())) {
                continue;
            }
            BlockPos under = q.below();
            boolean wet = !level.getFluidState(q).isEmpty() || !level.getFluidState(q.above()).isEmpty();
            if (!level.getBlockState(under).isFaceSturdy(level, under, Direction.UP) && !wet) {
                continue;
            }
            Vec3 eye = Vec3.atBottomCenterOf(q).add(0.0, 1.62, 0.0);
            for (Vec3 aim : aims) {
                // a dry place on a floor first: in the water the body sinks or floats away from the aim
                double dist = eye.distanceToSqr(aim) + (wet ? 1000.0 : 0.0);
                if (eye.distanceToSqr(aim) > 4.2 * 4.2 || dist >= bestD) {
                    continue;
                }
                net.minecraft.world.phys.BlockHitResult hit = level.clip(new net.minecraft.world.level.ClipContext(eye, aim,
                        net.minecraft.world.level.ClipContext.Block.OUTLINE, net.minecraft.world.level.ClipContext.Fluid.NONE,
                        net.minecraft.world.phys.shapes.CollisionContext.empty()));
                BlockPos h = hit.getBlockPos();
                boolean seen = hit.getType() == net.minecraft.world.phys.HitResult.Type.MISS ? shape.isEmpty()
                        : h.equals(target) || door && h.getX() == target.getX() && h.getZ() == target.getZ() && Math.abs(h.getY() - target.getY()) <= 1;
                if (!seen) {
                    continue;
                }
                Vec3 dv = aim.subtract(eye);
                float yaw = (float) (Math.atan2(dv.z, dv.x) * (180.0 / Math.PI)) - 90.0F;
                float pitch = (float) (-Math.atan2(dv.y, Math.sqrt(dv.x * dv.x + dv.z * dv.z)) * (180.0 / Math.PI));
                best = new double[] {q.getX() + 0.5, q.getY(), q.getZ() + 0.5, yaw, pitch, aim.x, aim.y, aim.z};
                bestD = dist;
            }
        }
        return best;
    }

    /** For the tests' messages: the point {@link #standNear} looks at, as "mira: x y z;". */
    public static String aimText(double[] at) {
        return at.length < 8 ? "" : String.format(java.util.Locale.ROOT, " mira: %.3f %.3f %.3f;", at[5], at[6], at[7]);
    }

    private static boolean open(ServerLevel level, BlockPos p) {
        return level.getBlockState(p).getCollisionShape(level, p).isEmpty();
    }

    /**
     * A place to stand on the main deck, forward of the bridge, beside the forward hatch (not on it: under
     * its covers the hatch is open down to the flooded hold).
     */
    public static Vec3 deck(ServerLevel level) {
        WreckData d = WreckData.get(level.getServer());
        Vec3 beside = WreckMask.cellCentre(d.origin(), d.rot(), 40, WreckLayout.DECK + 1, WreckLayout.CENTRE_Z + 4);
        for (BlockPos q : BlockPos.withinManhattan(BlockPos.containing(beside), 3)) {
            BlockPos under = q.below();
            if (open(level, q) && open(level, q.above()) && level.getFluidState(q).isEmpty()
                    && level.getBlockState(under).isFaceSturdy(level, under, Direction.UP)) {
                return Vec3.atBottomCenterOf(q);
            }
        }
        return beside;
    }

    // ------------------------------------------------------------------ to the clients

    private static Net.WreckState payload(MinecraftServer server) {
        WreckData d = WreckData.get(server);
        return new Net.WreckState(d.placed, d.origin().asLong(), d.rotation, d.jammed, d.cabinOpen, d.patched, d.drained, d.handleFitted);
    }

    public static void sync(MinecraftServer server) {
        Net.WreckState s = payload(server);
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            Net.send(p, s);
        }
    }

    public static void sync(ServerPlayer player) {
        Net.send(player, payload(player.level().getServer()));
    }

    /** The client's side of {@link Net.WreckState}. */
    public static void receive(Net.WreckState s) {
        setClientView(s.placed() ? new View(true, BlockPos.of(s.origin()), Rotation.values()[Math.floorMod(s.rotation(), 4)], s.jammed(), s.cabinOpen(),
                s.patched(), s.drained(), s.handle()) : View.NONE);
    }
}
