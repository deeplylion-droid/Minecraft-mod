package com.naufraghi.entity;

import com.naufraghi.ModSounds;
import com.naufraghi.item.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The crab race: a little track of four lanes, one crab in each. Right click takes a lane (the thing
 * in your hand is your stake), crouch + right click gives the start; the crabs run as crabs do (they
 * dash, they stop to look at their claws, sometimes they go the wrong way) and whoever jumps near
 * the track cheers their own on. The owner of the first across the line takes every stake.
 */
public class CrabTrack extends Structure {
    public static final int LANES = 4;
    public static final int IDLE = 0;
    public static final int COUNTDOWN = 1;
    public static final int RACING = 2;
    public static final int FINISHED = 3;
    /** Three, two, one. */
    public static final int COUNT_TICKS = 60;
    /** After the finish: the flag and the dance, then (the last BACK_TICKS) the crabs walk back to the gates. */
    public static final int FINISH_TICKS = 150;
    public static final int BACK_TICKS = 50;
    /** A crab at an easy pace covers the track in this many ticks. */
    public static final float RUN_TICKS = 230.0F;
    /** A jump of its owner within this many blocks cheers a crab on, for this many ticks. */
    public static final double CHEER_RANGE = 9.0;
    public static final int CHEER_TICKS = 16;

    // the track as the model has it, in pixels (+x right, +y up, -z forward: the crabs run forward)
    public static final float LANE_X0 = -15.0F;
    public static final float LANE_STEP = 10.0F;
    public static final float START_Z = 36.0F;
    public static final float FINISH_Z = -38.0F;
    public static final float FLOOR_Y = 2.0F;
    public static final float PLATE_Y = 2.7F;
    public static final float PLATE_Z = 45.3F;
    /** Half of its size on the ground (blocks): across and along. */
    public static final double HALF_WIDTH = 1.45;
    public static final double HALF_LENGTH = 3.1;
    public static final double HEIGHT = 0.65;
    /** The lanes' colours (red, blue, yellow, green). */
    public static final int[] COLOURS = {0xE8503E, 0x4A8CF0, 0xF2CB3F, 0x55C465};

    private static final EntityDataAccessor<Integer> STATE = SynchedEntityData.defineId(CrabTrack.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Long> SINCE = SynchedEntityData.defineId(CrabTrack.class, EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Integer> WINNER = SynchedEntityData.defineId(CrabTrack.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<String> NAMES = SynchedEntityData.defineId(CrabTrack.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<String> CHAMPION = SynchedEntityData.defineId(CrabTrack.class, EntityDataSerializers.STRING);
    @SuppressWarnings("unchecked")
    private static final EntityDataAccessor<Float>[] PROGRESS = new EntityDataAccessor[] {
            SynchedEntityData.defineId(CrabTrack.class, EntityDataSerializers.FLOAT), SynchedEntityData.defineId(CrabTrack.class, EntityDataSerializers.FLOAT),
            SynchedEntityData.defineId(CrabTrack.class, EntityDataSerializers.FLOAT), SynchedEntityData.defineId(CrabTrack.class, EntityDataSerializers.FLOAT)};
    @SuppressWarnings("unchecked")
    private static final EntityDataAccessor<ItemStack>[] STAKE = new EntityDataAccessor[] {
            SynchedEntityData.defineId(CrabTrack.class, EntityDataSerializers.ITEM_STACK), SynchedEntityData.defineId(CrabTrack.class, EntityDataSerializers.ITEM_STACK),
            SynchedEntityData.defineId(CrabTrack.class, EntityDataSerializers.ITEM_STACK), SynchedEntityData.defineId(CrabTrack.class, EntityDataSerializers.ITEM_STACK)};
    /** Bit i: the crab of lane i is being cheered on right now. */
    private static final EntityDataAccessor<Integer> CHEERED = SynchedEntityData.defineId(CrabTrack.class, EntityDataSerializers.INT);

    // server
    private final @Nullable UUID[] owners = new UUID[LANES];
    private final String[] names = {"", "", "", ""};
    private final float[] pace = new float[LANES];
    private final int[] paceTicks = new int[LANES];
    private final int[] cheer = new int[LANES];
    private final float[] finalProgress = new float[LANES];
    private final boolean[] wasOnGround = new boolean[LANES];
    private final double[] lastY = new double[LANES];
    private final Map<UUID, Integer> wins = new HashMap<>();
    private final Map<UUID, String> winNames = new HashMap<>();
    // client: what is drawn runs after what is synced
    public final float[] shown = new float[LANES];
    public final float[] shownO = new float[LANES];
    public final float[] legs = new float[LANES];
    public final float[] legsO = new float[LANES];
    private float boxYaw = Float.NaN;

    public CrabTrack(EntityType<? extends CrabTrack> type, Level level) {
        super(type, level);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(STATE, IDLE);
        builder.define(SINCE, 0L);
        builder.define(WINNER, -1);
        builder.define(NAMES, "\n\n\n");
        builder.define(CHAMPION, "");
        builder.define(CHEERED, 0);
        for (int i = 0; i < LANES; i++) {
            builder.define(PROGRESS[i], 0.0F);
            builder.define(STAKE[i], ItemStack.EMPTY);
        }
    }

    @Override
    public ItemStack item() {
        return new ItemStack(ModItems.CRAB_TRACK);
    }

    // ------------------------------------------------------------------ what everybody can read

    public int state() {
        return this.entityData.get(STATE);
    }

    /** Ticks since the state began. */
    public float stateAge(float partial) {
        return Math.max(0.0F, this.level().getGameTime() - this.entityData.get(SINCE) + partial);
    }

    public int winner() {
        return this.entityData.get(WINNER);
    }

    /** Who holds lane {@code i} ("" nobody). */
    public String laneName(int i) {
        String[] all = this.entityData.get(NAMES).split("\n", -1);
        return i < all.length ? all[i] : "";
    }

    /** "name\twins" of who won most often here, or "". */
    public String champion() {
        return this.entityData.get(CHAMPION);
    }

    public ItemStack stake(int i) {
        return this.entityData.get(STAKE[i]);
    }

    public float progress(int i) {
        return this.entityData.get(PROGRESS[i]);
    }

    public boolean cheered(int i) {
        return (this.entityData.get(CHEERED) >> i & 1) != 0;
    }

    /** The middle of lane {@code i} at this share of the run, in the world. */
    public Vec3 lanePoint(int i, float progress, double up) {
        float x = LANE_X0 + LANE_STEP * i;
        float z = Mth.lerp(progress, START_Z, FINISH_Z);
        return this.local(x / 16.0, FLOOR_Y / 16.0 + up, -z / 16.0);
    }

    // ------------------------------------------------------------------ its shape on the ground

    @Override
    protected AABB makeBoundingBox(Vec3 p) {
        // long one way and narrow the other: it is set down square to the compass
        boolean alongX = Math.abs(Mth.sin(this.getYRot() * Mth.DEG_TO_RAD)) > 0.7F;
        double hx = alongX ? HALF_LENGTH : HALF_WIDTH;
        double hz = alongX ? HALF_WIDTH : HALF_LENGTH;
        return new AABB(p.x - hx, p.y, p.z - hz, p.x + hx, p.y + HEIGHT, p.z + hz);
    }

    /** Solid, and a little too high to step on: nobody strolls across the lanes (Tobia did). */
    @Override
    public boolean canBeCollidedWith(@Nullable Entity other) {
        return true;
    }

    @Override
    public void tick() {
        if (this.boxYaw != this.getYRot()) {
            this.boxYaw = this.getYRot();
            this.setBoundingBox(this.makeBoundingBox());
        }
        super.tick();
    }

    // ------------------------------------------------------------------ hands

    private int laneOf(Player player) {
        for (int i = 0; i < LANES; i++) {
            if (player.getUUID().equals(this.owners[i])) {
                return i;
            }
        }
        return -1;
    }

    private static Component lane(int i) {
        return Component.translatable("naufraghi.race.lane." + i).withStyle(s -> s.withColor(COLOURS[i]));
    }

    private static Component crab(int i) {
        return Component.translatable("naufraghi.race.crab." + i).withStyle(s -> s.withColor(COLOURS[i]));
    }

    private static Component what(ItemStack stack) {
        return Component.empty().append(stack.getHoverName()).withStyle(ChatFormatting.WHITE);
    }

    @Override
    protected InteractionResult use(Player player, InteractionHand hand, ItemStack stack) {
        if (!(this.level() instanceof ServerLevel level) || !(player instanceof ServerPlayer sp)) {
            return InteractionResult.SUCCESS;
        }
        int state = this.state();
        int mine = this.laneOf(player);
        if (state != IDLE) {
            if (state != FINISHED) {
                sp.sendOverlayMessage(Component.translatable(mine >= 0 ? "naufraghi.race.cheer" : "naufraghi.race.running").withStyle(ChatFormatting.YELLOW));
            }
            return InteractionResult.SUCCESS_SERVER;
        }
        if (player.isShiftKeyDown()) {
            if (mine < 0) {
                sp.sendOverlayMessage(Component.translatable("naufraghi.race.claim_first").withStyle(ChatFormatting.GRAY));
            } else {
                this.start(level);
            }
            return InteractionResult.SUCCESS_SERVER;
        }
        if (mine >= 0) {
            if (stack.isEmpty()) {
                // out of the race, with the stake
                this.giveBack(level, mine);
                this.owners[mine] = null;
                this.names[mine] = "";
                this.syncNames();
                sp.sendOverlayMessage(Component.translatable("naufraghi.race.left", lane(mine)).withStyle(ChatFormatting.GRAY));
            } else if (this.stake(mine).isEmpty()) {
                this.entityData.set(STAKE[mine], stack.split(1));
                sp.sendOverlayMessage(Component.translatable("naufraghi.race.staked", what(this.stake(mine))).withStyle(ChatFormatting.GREEN));
                this.playSound(ModSounds.CRAB_CLICK, 0.8F, 1.3F);
            } else {
                sp.sendOverlayMessage(Component.translatable("naufraghi.race.already", lane(mine)).withStyle(ChatFormatting.GRAY));
            }
            return InteractionResult.SUCCESS_SERVER;
        }
        int free = -1;
        for (int i = 0; i < LANES && free < 0; i++) {
            if (this.owners[i] == null) {
                free = i;
            }
        }
        if (free < 0) {
            sp.sendOverlayMessage(Component.translatable("naufraghi.race.full").withStyle(ChatFormatting.GRAY));
            return InteractionResult.SUCCESS_SERVER;
        }
        this.owners[free] = player.getUUID();
        this.names[free] = player.getGameProfile().name();
        this.syncNames();
        if (stack.isEmpty()) {
            sp.sendOverlayMessage(Component.translatable("naufraghi.race.claimed", lane(free)).withStyle(ChatFormatting.GREEN));
        } else {
            this.entityData.set(STAKE[free], stack.split(1));
            sp.sendOverlayMessage(Component.translatable("naufraghi.race.claimed_stake", lane(free), what(this.stake(free))).withStyle(ChatFormatting.GREEN));
        }
        this.playSound(ModSounds.CRAB_CLICK, 0.9F, 0.9F + 0.12F * free);
        return InteractionResult.SUCCESS_SERVER;
    }

    private void syncNames() {
        this.entityData.set(NAMES, String.join("\n", this.names));
    }

    /** The stake of a lane back to who put it there (at the track if they are away). */
    private void giveBack(ServerLevel level, int lane) {
        ItemStack stake = this.stake(lane);
        if (stake.isEmpty()) {
            return;
        }
        this.entityData.set(STAKE[lane], ItemStack.EMPTY);
        this.hand(level, this.owners[lane], stake.copy());
    }

    private void hand(ServerLevel level, @Nullable UUID to, ItemStack stack) {
        ServerPlayer p = to == null ? null : level.getServer().getPlayerList().getPlayer(to);
        if (p != null && p.isAlive() && p.level() == level && p.distanceToSqr(this) < 48.0 * 48.0) {
            p.getInventory().placeItemBackInInventory(stack, net.minecraft.util.Prediction.SERVER_ONLY);
        } else {
            ItemEntity item = new ItemEntity(level, this.getX(), this.getY() + 0.7, this.getZ(), stack);
            item.setDefaultPickUpDelay();
            level.addFreshEntity(item);
        }
    }

    @Override
    protected void dropContents(ServerLevel level) {
        for (int i = 0; i < LANES; i++) {
            this.giveBack(level, i);
        }
    }

    // ------------------------------------------------------------------ the race

    private void set(ServerLevel level, int state) {
        this.entityData.set(STATE, state);
        this.entityData.set(SINCE, level.getGameTime());
    }

    private void start(ServerLevel level) {
        for (int i = 0; i < LANES; i++) {
            this.entityData.set(PROGRESS[i], 0.0F);
            this.pace[i] = 0.0F;
            this.paceTicks[i] = 0;
            this.cheer[i] = 0;
        }
        this.entityData.set(WINNER, -1);
        this.entityData.set(CHEERED, 0);
        this.set(level, COUNTDOWN);
        if (Shark.DEBUG) {
            com.naufraghi.Naufraghi.LOGGER.info("[race] start at {}, lanes {}", this.blockPosition().toShortString(), String.join(",", this.names));
        }
        Component msg = Component.translatable("naufraghi.race.ready").withStyle(ChatFormatting.GOLD);
        for (ServerPlayer p : level.players()) {
            if (p.distanceToSqr(this) < 24.0 * 24.0) {
                p.sendOverlayMessage(msg);
            }
        }
    }

    @Override
    protected void serverTick(ServerLevel level) {
        int state = this.state();
        if (state == IDLE) {
            return;
        }
        long age = level.getGameTime() - this.entityData.get(SINCE);
        if (state == COUNTDOWN) {
            if (age % 20 == 0 && age < COUNT_TICKS) {
                level.playSound(null, this.getX(), this.getY() + 0.5, this.getZ(), ModSounds.RACE_COUNT, SoundSource.NEUTRAL, 1.4F, 1.0F);
            }
            if (age >= COUNT_TICKS) {
                level.playSound(null, this.getX(), this.getY() + 0.5, this.getZ(), ModSounds.RACE_GO, SoundSource.NEUTRAL, 1.6F, 1.0F);
                this.set(level, RACING);
                for (int i = 0; i < LANES; i++) {
                    ServerPlayer p = this.owners[i] == null ? null : level.getServer().getPlayerList().getPlayer(this.owners[i]);
                    this.wasOnGround[i] = p == null || p.onGround();
                    this.lastY[i] = p == null ? 0.0 : p.getY();
                }
            }
            return;
        }
        if (state == RACING) {
            this.cheering(level);
            int first = -1;
            float best = 0.0F;
            int cheered = 0;
            for (int i = 0; i < LANES; i++) {
                float p = this.step(i);
                this.entityData.set(PROGRESS[i], p);
                if (this.cheer[i] > 0) {
                    cheered |= 1 << i;
                }
                if (p >= 1.0F && p > best) {
                    best = p;
                    first = i;
                }
            }
            this.entityData.set(CHEERED, cheered);
            if (age % 7 == 0) {
                level.playSound(null, this.getX(), this.getY() + 0.3, this.getZ(), ModSounds.RACE_SCUTTLE, SoundSource.NEUTRAL, 0.7F,
                        0.9F + this.random.nextFloat() * 0.3F);
            }
            if (first >= 0) {
                this.finish(level, first);
            } else if (age > 20 * 90) {
                // crabs being crabs, nobody got there: call it for whoever is ahead
                int lead = 0;
                for (int i = 1; i < LANES; i++) {
                    if (this.progress(i) > this.progress(lead)) {
                        lead = i;
                    }
                }
                this.finish(level, lead);
            }
            return;
        }
        // finished: the crabs walk back at the end
        if (age >= FINISH_TICKS - BACK_TICKS) {
            float k = Mth.clamp((age - (FINISH_TICKS - BACK_TICKS)) / (float) BACK_TICKS, 0.0F, 1.0F);
            for (int i = 0; i < LANES; i++) {
                this.entityData.set(PROGRESS[i], this.finalProgress[i] * (1.0F - k));
            }
        }
        if (age >= FINISH_TICKS) {
            for (int i = 0; i < LANES; i++) {
                this.owners[i] = null;
                this.names[i] = "";
                this.entityData.set(PROGRESS[i], 0.0F);
            }
            this.syncNames();
            this.entityData.set(WINNER, -1);
            this.set(level, IDLE);
        }
    }

    /** One tick of one crab; returns where it is now. */
    private float step(int i) {
        if (--this.paceTicks[i] <= 0) {
            float r = this.random.nextFloat();
            if (r < 0.10F) {
                // it stops to look at its claws
                this.pace[i] = 0.0F;
                this.paceTicks[i] = 10 + this.random.nextInt(14);
            } else if (r < 0.14F) {
                // the wrong way
                this.pace[i] = -0.6F;
                this.paceTicks[i] = 6 + this.random.nextInt(8);
            } else if (r < 0.27F) {
                // a dash
                this.pace[i] = 1.9F;
                this.paceTicks[i] = 8 + this.random.nextInt(10);
            } else {
                this.pace[i] = 0.6F + this.random.nextFloat() * 0.9F;
                this.paceTicks[i] = 10 + this.random.nextInt(16);
            }
        }
        float v = this.pace[i];
        if (this.cheer[i] > 0) {
            this.cheer[i]--;
            // a cheered crab does not dawdle
            v = Math.max(v, 0.55F) * 1.25F;
        }
        return Mth.clamp(this.progress(i) + v / RUN_TICKS, 0.0F, 1.02F);
    }

    /** A jump of its owner near the track cheers a crab on. */
    private void cheering(ServerLevel level) {
        for (int i = 0; i < LANES; i++) {
            if (this.owners[i] == null) {
                continue;
            }
            ServerPlayer p = level.getServer().getPlayerList().getPlayer(this.owners[i]);
            if (p == null || p.level() != level || p.distanceToSqr(this) > CHEER_RANGE * CHEER_RANGE) {
                continue;
            }
            boolean ground = p.onGround();
            if (this.wasOnGround[i] && !ground && p.getY() > this.lastY[i] + 0.05) {
                this.cheer[i] = CHEER_TICKS;
                if (Shark.DEBUG) {
                    com.naufraghi.Naufraghi.LOGGER.info("[race] lane {} cheered on at {}", i, this.progress(i));
                }
                Vec3 at = this.lanePoint(i, this.progress(i), 0.45);
                level.sendParticles(ParticleTypes.NOTE, at.x, at.y, at.z, 0, (i + 1) / 6.0, 0.0, 0.0, 1.0);
                level.playSound(null, at.x, at.y, at.z, ModSounds.CRAB_CLICK, SoundSource.NEUTRAL, 0.6F, 1.5F + 0.1F * i);
            }
            this.wasOnGround[i] = ground;
            this.lastY[i] = p.getY();
        }
    }

    private void finish(ServerLevel level, int lane) {
        for (int i = 0; i < LANES; i++) {
            this.finalProgress[i] = Math.min(1.0F, this.progress(i));
            this.entityData.set(PROGRESS[i], this.finalProgress[i]);
        }
        this.entityData.set(WINNER, lane);
        this.entityData.set(CHEERED, 0);
        this.set(level, FINISHED);
        if (Shark.DEBUG) {
            com.naufraghi.Naufraghi.LOGGER.info("[race] lane {} wins ({}), progress {} {} {} {}", lane, this.owners[lane] == null ? "nobody's" : this.names[lane],
                    this.finalProgress[0], this.finalProgress[1], this.finalProgress[2], this.finalProgress[3]);
        }
        Vec3 line = this.lanePoint(lane, 1.0F, 0.6);
        level.sendParticles(ParticleTypes.FIREWORK, line.x, line.y, line.z, 24, 0.25, 0.3, 0.25, 0.06);
        level.sendParticles(ParticleTypes.HAPPY_VILLAGER, line.x, line.y, line.z, 10, 0.3, 0.3, 0.3, 0.0);
        // the pot
        List<ItemStack> pot = new ArrayList<>();
        for (int i = 0; i < LANES; i++) {
            if (!this.stake(i).isEmpty()) {
                pot.add(this.stake(i).copy());
            }
        }
        UUID winner = this.owners[lane];
        MutableComponent msg;
        if (winner == null) {
            // nobody's crab: every stake goes home
            for (int i = 0; i < LANES; i++) {
                this.giveBack(level, i);
            }
            msg = Component.translatable(pot.isEmpty() ? "naufraghi.race.wild" : "naufraghi.race.wild_pot", crab(lane)).withStyle(ChatFormatting.YELLOW);
        } else {
            for (int i = 0; i < LANES; i++) {
                this.entityData.set(STAKE[i], ItemStack.EMPTY);
            }
            MutableComponent loot = Component.empty();
            for (int i = 0; i < pot.size(); i++) {
                if (i > 0) {
                    loot.append(", ");
                }
                loot.append(pot.get(i).getHoverName());
                this.hand(level, winner, pot.get(i));
            }
            this.wins.merge(winner, 1, Integer::sum);
            this.winNames.put(winner, this.names[lane]);
            this.syncChampion();
            Component who = Component.literal(this.names[lane]).withStyle(s -> s.withColor(COLOURS[lane]).withBold(true));
            msg = pot.isEmpty() ? Component.translatable("naufraghi.race.won", who, crab(lane)).withStyle(ChatFormatting.GOLD)
                    : Component.translatable("naufraghi.race.won_pot", who, crab(lane), loot.withStyle(ChatFormatting.WHITE)).withStyle(ChatFormatting.GOLD);
        }
        for (ServerPlayer p : level.players()) {
            if (p.distanceToSqr(this) > 40.0 * 40.0) {
                continue;
            }
            p.sendSystemMessage(msg);
            boolean lost = winner != null && !p.getUUID().equals(winner) && this.laneOf(p) >= 0;
            level.playSound(null, p.getX(), p.getY(), p.getZ(), lost ? ModSounds.RACE_LOSE : ModSounds.RACE_WIN, SoundSource.NEUTRAL, 1.0F, 1.0F);
        }
    }

    private void syncChampion() {
        UUID best = null;
        int most = 0;
        for (Map.Entry<UUID, Integer> e : this.wins.entrySet()) {
            if (e.getValue() > most) {
                most = e.getValue();
                best = e.getKey();
            }
        }
        this.entityData.set(CHAMPION, best == null ? "" : this.winNames.getOrDefault(best, "?") + "\t" + most);
    }

    // ------------------------------------------------------------------ client

    @Override
    protected void clientTick() {
        int state = this.state();
        for (int i = 0; i < LANES; i++) {
            this.shownO[i] = this.shown[i];
            this.legsO[i] = this.legs[i];
            float to = this.progress(i);
            float d = (to - this.shown[i]) * 0.5F;
            this.shown[i] += d;
            // the legs go with the ground covered (and fidget a little at the gates)
            this.legs[i] += Math.abs(d) * 160.0F;
            if (state == RACING && Math.abs(d) > 0.0015F && this.random.nextInt(3) == 0) {
                Vec3 at = this.lanePoint(i, this.shown[i], 0.02);
                this.level().addParticle(new net.minecraft.core.particles.BlockParticleOption(ParticleTypes.BLOCK, net.minecraft.world.level.block.Blocks.SAND.defaultBlockState()),
                        at.x, at.y, at.z, 0.0, 0.02, 0.0);
            }
        }
    }

    // ------------------------------------------------------------------ saving

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        for (int i = 0; i < LANES; i++) {
            String id = input.getStringOr("owner" + i, "");
            try {
                this.owners[i] = id.isEmpty() ? null : UUID.fromString(id);
            } catch (IllegalArgumentException e) {
                this.owners[i] = null;
            }
            this.names[i] = this.owners[i] == null ? "" : input.getStringOr("name" + i, "");
            this.entityData.set(STAKE[i], input.read("stake" + i, ItemStack.CODEC).orElse(ItemStack.EMPTY));
        }
        this.syncNames();
        this.wins.clear();
        this.winNames.clear();
        for (String part : input.getStringOr("wins", "").split(";")) {
            String[] f = part.split(",", 3);
            if (f.length == 3) {
                try {
                    UUID id = UUID.fromString(f[0]);
                    this.wins.put(id, Integer.parseInt(f[1]));
                    this.winNames.put(id, f[2]);
                } catch (IllegalArgumentException e) {
                    // a line nobody can read: forget it
                }
            }
        }
        this.syncChampion();
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        for (int i = 0; i < LANES; i++) {
            if (this.owners[i] != null) {
                output.putString("owner" + i, this.owners[i].toString());
                output.putString("name" + i, this.names[i]);
            }
            if (!this.stake(i).isEmpty()) {
                output.store("stake" + i, ItemStack.CODEC, this.stake(i));
            }
        }
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<UUID, Integer> e : this.wins.entrySet()) {
            if (sb.length() > 0) {
                sb.append(';');
            }
            sb.append(e.getKey()).append(',').append(e.getValue()).append(',').append(this.winNames.getOrDefault(e.getKey(), "?").replace(';', ' ').replace(',', ' '));
        }
        output.putString("wins", sb.toString());
    }
}
