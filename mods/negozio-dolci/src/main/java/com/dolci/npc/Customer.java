package com.dolci.npc;

import com.dolci.client.ClientHooks;
import com.dolci.network.Net;
import com.dolci.registry.ModBlockEntities;
import com.dolci.registry.ModBlocks;
import com.dolci.registry.ModEntities;
import com.dolci.registry.ModItems;
import com.dolci.registry.ModSounds;
import com.dolci.shop.Later;
import com.dolci.shop.Sales;
import com.dolci.shop.Shop;
import com.dolci.sweet.Effects;
import com.dolci.sweet.Sweet;
import com.dolci.sweet.SweetItem;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.OpenDoorGoal;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.npc.VillagerData;
import net.minecraft.world.entity.npc.VillagerDataHolder;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.entity.npc.VillagerType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import org.joml.Vector3f;

/**
 * A customer sent by the director's remote: a villager with a name, a character and requests from the
 * customers file. Normal customers line up in front of the cash register, ask for something with a
 * bubble and wait (forever: no timers) until somebody sells them a sweet; then they eat it, react, enjoy
 * the effect and walk out. The plot twists are customers with a role: the sick one who faints, the
 * inspector who seals the furniture and the door, the thief who runs away with the register, the rich one
 * who pays with hundreds, the rival who shouts from his stall.
 */
public class Customer extends PathfinderMob implements VillagerDataHolder {
    public enum Role { NORMAL, SICK, INSPECTOR, THIEF, RICH, RIVAL }

    public enum State { ARRIVE, WAIT, BUY, EFFECT, LEAVE, SICK, FAINTED, WAKE, INSPECT, GRAB, FLEE, TAUNT, VENDOR }

    private static final EntityDataAccessor<VillagerData> DATA_VILLAGER = SynchedEntityData.defineId(Customer.class, EntityDataSerializers.VILLAGER_DATA);
    private static final EntityDataAccessor<Byte> DATA_ROLE = SynchedEntityData.defineId(Customer.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Byte> DATA_STATE = SynchedEntityData.defineId(Customer.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Long> DATA_STATE_TIME = SynchedEntityData.defineId(Customer.class, EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Integer> DATA_LOOKS = SynchedEntityData.defineId(Customer.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_CARRY = SynchedEntityData.defineId(Customer.class, EntityDataSerializers.BOOLEAN);

    /**
     * Speeds, times the movement speed 0.5. A mob covers about 2.2 × (0.5 × speed)² blocks a tick: WALK is a
     * villager's stroll (2.75 blocks a second), RUN a dash (8.9, the thief once he has dropped the register),
     * CARRY the thief with the register in his arms (4.6): faster than someone walking (4.3), slower than
     * someone sprinting (5.6), so the players can catch him if they run after him.
     */
    public static final double WALK = 0.5;
    public static final double RUN = 0.9;
    public static final double CARRY = 0.65;
    /** How many sweets the rich customer buys before going. */
    public static final int RICH_PURCHASES = 5;

    private String profileName = "";
    private String character = "allegro";
    private long ticket;
    @Nullable
    private BlockPos register;
    private Direction facing = Direction.NORTH;
    @Nullable
    private Vec3 exit;
    private String requestPhrase = "";
    private int requestSweet = -1;
    private boolean inLine;
    private boolean requested;
    private boolean greeted;
    private int purchases;
    private int index;
    @Nullable
    private CompoundTag stolen;
    @Nullable
    private BlockState stolenState;
    @Nullable
    private UUID stall;
    @Nullable
    private Vec3 home;
    private final List<BlockPos> furniture = new ArrayList<>();
    private boolean inspected;
    private int furnitureIndex;
    private int phase;
    private long phaseTime;
    @Nullable
    private BlockPos door;
    @Nullable
    private Direction doorOut;
    private boolean doorSealed;
    @Nullable
    private Vec3 fleeTarget;
    @Nullable
    private Vec3 lastPos;
    private int stuck;
    private long nextTalk;
    private long lastOuch;
    @Nullable
    private UUID seller;
    private String sellerName = "";
    @Nullable
    private Sweet lastSweet;
    private long lastPrice;

    public Customer(EntityType<? extends Customer> type, Level level) {
        super(type, level);
        if (getNavigation() instanceof GroundPathNavigation ground) {
            ground.setCanOpenDoors(true);
            ground.setCanFloat(true);
        }
        setPersistenceRequired();
    }

    public Customer(Level level) {
        this(ModEntities.CUSTOMER.get(), level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return PathfinderMob.createMobAttributes()
                .add(Attributes.MOVEMENT_SPEED, 0.5)
                .add(Attributes.FOLLOW_RANGE, 64.0)
                .add(Attributes.MAX_HEALTH, 20.0);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(DATA_VILLAGER, new VillagerData(VillagerType.PLAINS, VillagerProfession.NONE, 1));
        entityData.define(DATA_ROLE, (byte) 0);
        entityData.define(DATA_STATE, (byte) 0);
        entityData.define(DATA_STATE_TIME, 0L);
        entityData.define(DATA_LOOKS, 0);
        entityData.define(DATA_CARRY, false);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new OpenDoorGoal(this, true));
    }

    // ------------------------------------------------------------------------------------------ setup

    /** Makes this customer someone of the file, sent to a shop. */
    public void setup(Role role, Cast.Profile profile, BlockPos register, Vec3 exit, long ticket) {
        entityData.set(DATA_ROLE, (byte) role.ordinal());
        this.profileName = profile.name;
        this.character = profile.character;
        this.register = register.immutable();
        this.facing = Shop.facing(level(), register);
        this.exit = exit;
        this.ticket = ticket;
        VillagerType type = BuiltInRegistries.VILLAGER_TYPE.get(rl(profile.biome));
        VillagerProfession job = BuiltInRegistries.VILLAGER_PROFESSION.get(rl(profile.job));
        setVillagerData(new VillagerData(type, job, 1 + random.nextInt(3)));
        entityData.set(DATA_LOOKS, Look.mask(profile.accessories) | roleLooks(role));
        setCustomName(Component.literal(profile.name).withStyle(nameColor(role)));
        setCustomNameVisible(true);
        Cast.Request request = Cast.get().request(profile, random);
        requestPhrase = request.phrase();
        requestSweet = request.sweet() == null ? -1 : request.sweet().ordinal();
        if (role == Role.RICH) {
            requestPhrase = line("richiesta");
            requestSweet = -1;
        }
        inLine = role == Role.NORMAL || role == Role.SICK || role == Role.RICH;
        setState(role == Role.RIVAL ? State.VENDOR : State.ARRIVE);
    }

    /** The rival stands behind his stall. */
    public void setupVendor(UUID stall, Vec3 home) {
        this.stall = stall;
        this.home = home;
    }

    private static ResourceLocation rl(String s) {
        ResourceLocation r = ResourceLocation.tryParse(s);
        return r == null ? new ResourceLocation("none") : r;
    }

    private static int roleLooks(Role role) {
        return switch (role) {
            case INSPECTOR -> Look.mask(Look.FEDORA, Look.COAT, Look.GLASSES);
            case THIEF -> Look.mask(Look.MASK, Look.BEANIE, Look.STRIPES);
            case RICH -> Look.mask(Look.TOP_HAT, Look.MONOCLE, Look.TUXEDO, Look.GOLD_CHAIN, Look.MOUSTACHE);
            case RIVAL -> Look.mask(Look.BOATER, Look.APRON, Look.MOUSTACHE);
            case SICK -> Look.mask(Look.SCARF, Look.THERMOMETER);
            default -> 0;
        };
    }

    private static ChatFormatting nameColor(Role role) {
        return switch (role) {
            case INSPECTOR -> ChatFormatting.GRAY;
            case THIEF -> ChatFormatting.DARK_GRAY;
            case RICH -> ChatFormatting.GOLD;
            case RIVAL -> ChatFormatting.LIGHT_PURPLE;
            default -> ChatFormatting.WHITE;
        };
    }

    // ------------------------------------------------------------------------------------------ state

    public Role role() {
        byte r = entityData.get(DATA_ROLE);
        return r >= 0 && r < Role.values().length ? Role.values()[r] : Role.NORMAL;
    }

    public State state() {
        byte s = entityData.get(DATA_STATE);
        return s >= 0 && s < State.values().length ? State.values()[s] : State.ARRIVE;
    }

    public long stateTime() {
        return entityData.get(DATA_STATE_TIME);
    }

    public int stateAge() {
        return (int) (level().getGameTime() - stateTime());
    }

    public float stateAge(float partial) {
        return level().getGameTime() - stateTime() + partial;
    }

    public int looks() {
        return entityData.get(DATA_LOOKS);
    }

    public boolean has(Look look) {
        return (looks() & look.bit()) != 0;
    }

    public boolean carrying() {
        return entityData.get(DATA_CARRY);
    }

    public boolean isSickLook() {
        State s = state();
        return role() == Role.SICK && (s == State.SICK || s == State.FAINTED);
    }

    public boolean isFainted() {
        return state() == State.FAINTED;
    }

    public void setState(State state) {
        entityData.set(DATA_STATE, (byte) state.ordinal());
        entityData.set(DATA_STATE_TIME, level().getGameTime());
        phase = 0;
        stuck = 0;
        lastPos = null;
        refreshDimensions();
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (DATA_STATE.equals(key)) {
            refreshDimensions();
            if (level().isClientSide) {
                DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientHooks.onCustomerState(this));
            }
        }
    }

    @Override
    public EntityDimensions getDimensions(Pose pose) {
        return state() == State.FAINTED ? EntityDimensions.scalable(1.6F, 0.6F) : super.getDimensions(pose);
    }

    @Override
    public VillagerData getVillagerData() {
        return entityData.get(DATA_VILLAGER);
    }

    @Override
    public void setVillagerData(VillagerData data) {
        entityData.set(DATA_VILLAGER, data);
    }

    public String profileName() {
        return profileName;
    }

    public @Nullable BlockPos register() {
        return register;
    }

    public boolean inLine() {
        return inLine;
    }

    public @Nullable UUID stall() {
        return stall;
    }

    // ------------------------------------------------------------------------------------------ talking

    /** A line of this customer (their own, or their character's), with the names put in. */
    public String line(String key) {
        Cast cast = Cast.get();
        Cast.Profile p = cast.byName(profileName);
        String s = p != null ? cast.line(p, key, random) : cast.characterLine(character, key, random);
        return Cast.fill(s, profileName, lastSweet, lastPrice, sellerName, shopName());
    }

    public static String shopName() {
        Cast.Profile rival = Cast.get().special("rivale");
        return rival != null && rival.shop != null ? rival.shop : "DOLCI DI GIGI";
    }

    public void say(String text, int ticks, int style) {
        if (text != null && !text.isBlank() && !level().isClientSide) {
            Net.toTrackingAndSelf(this, new Net.Bubble(getId(), text, ticks, style));
        }
    }

    public void sayLater(int delay, String text, int ticks, int style) {
        Later.run(delay, () -> {
            if (isAlive()) {
                say(text, ticks, style);
            }
        });
    }

    private int requestStyle() {
        return role() == Role.RICH ? BubbleStyle.RICH : BubbleStyle.NORMAL;
    }

    // ------------------------------------------------------------------------------------------ selling

    /** Can a sweet be sold to this customer right now? */
    public boolean canBuy() {
        State s = state();
        return s != State.BUY && s != State.EFFECT && !Sales.busy(this) && Effects.get(this) == null;
    }

    public void onSaleStart(Player seller) {
        this.seller = seller.getUUID();
        this.sellerName = seller.getName().getString();
        setState(State.BUY);
    }

    public @Nullable UUID seller() {
        return seller;
    }

    /** How much this customer pays for a sweet. */
    public long payment(Sweet sweet, int price) {
        lastPrice = price;
        if (role() == Role.RICH) {
            return 100L * (1 + random.nextInt(3));
        }
        if ("elegante".equals(character)) {
            return (price / 10 + 1) * 10L;
        }
        return price;
    }

    /** What the customer says after eating: happy, wrong sweet, or (the rich one) paying. */
    public String reaction(Sweet sweet) {
        lastSweet = sweet;
        purchases++;
        if (role() == Role.RICH) {
            return line("paga");
        }
        boolean right = requestSweet < 0 || requestSweet == sweet.ordinal();
        return line(right ? "contento" : "sbagliato");
    }

    public int bubbleStyle() {
        return switch (role()) {
            case RICH -> BubbleStyle.RICH;
            case THIEF -> BubbleStyle.THIEF;
            case INSPECTOR -> BubbleStyle.OFFICIAL;
            case RIVAL -> BubbleStyle.SHOUT;
            default -> BubbleStyle.NORMAL;
        };
    }

    public void onEffectStart(Sweet sweet) {
        inLine = false;
        lastSweet = sweet;
        setState(State.EFFECT);
    }

    public void onEffectEnd(Sweet sweet) {
        if (!isAlive()) {
            return;
        }
        switch (role()) {
            case RICH -> {
                if (purchases < RICH_PURCHASES) {
                    inLine = true;
                    requested = false;
                    requestPhrase = line("richiesta");
                    requestSweet = -1;
                    setState(State.ARRIVE);
                } else {
                    setState(State.LEAVE);
                    say(line("addio"), 80, BubbleStyle.RICH);
                    playSound(ModSounds.FANFARE.get(), 1.0F, 1.0F);
                }
            }
            case RIVAL -> setState(State.VENDOR);
            case THIEF -> {
                if (carrying()) {
                    fleeFrom(threat());
                } else {
                    setState(State.LEAVE);
                }
            }
            case INSPECTOR -> setState(State.INSPECT);
            case SICK -> {
                setState(State.LEAVE);
                say(line("grazie"), 80, BubbleStyle.NORMAL);
            }
            default -> {
                setState(State.LEAVE);
                sayLater(10, line("addio"), 60, BubbleStyle.NORMAL);
            }
        }
    }

    // ------------------------------------------------------------------------------------------ AI

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (Effects.get(this) != null) {
            return;
        }
        if (Sales.busy(this)) {
            getNavigation().stop();
            return;
        }
        switch (state()) {
            case ARRIVE -> arrive();
            case WAIT -> waitInLine();
            case BUY, EFFECT -> {
                // the sale or the sweet is over (for example after a reload): go
                if (stateAge() > 60) {
                    onEffectEnd(lastSweet == null ? Sweet.JUMP : lastSweet);
                }
            }
            case LEAVE -> leave();
            case SICK -> feelSick();
            case FAINTED -> getNavigation().stop();
            case WAKE -> {
                getNavigation().stop();
                if (stateAge() == 3) {
                    say(line("grazie"), 80, BubbleStyle.NORMAL);
                }
                if (stateAge() >= 50) {
                    setState(State.LEAVE);
                }
            }
            case INSPECT -> inspect();
            case GRAB -> grab();
            case FLEE -> flee();
            case TAUNT -> taunt();
            case VENDOR -> vend();
        }
    }

    private void arrive() {
        if (register == null) {
            setState(State.LEAVE);
            return;
        }
        Role role = role();
        boolean cuts = role == Role.THIEF || role == Role.INSPECTOR;
        if (tickCount % 10 == 0 || stateAge() < 2) {
            index = cuts ? 0 : queueIndex();
        }
        if (!greeted && distanceToSqr(Vec3.atCenterOf(register)) < 7 * 7) {
            greeted = true;
            boolean special = role == Role.INSPECTOR || role == Role.THIEF || role == Role.RICH;
            say(line(special ? "arrivo" : "saluto"), 60, bubbleStyle());
            if (role == Role.RICH) {
                playSound(ModSounds.FANFARE.get(), 1.0F, 1.0F);
            }
        }
        Vec3 spot = Shop.queueSpot(level(), register, facing, index);
        if (walkTo(spot, role == Role.THIEF ? 0.75 : WALK, true)) {
            setState(role == Role.THIEF ? State.GRAB : role == Role.INSPECTOR ? State.INSPECT : State.WAIT);
        }
    }

    private void waitInLine() {
        getNavigation().stop();
        lookAtRegister();
        if (tickCount % 10 == 0) {
            int i = queueIndex();
            if (i != index) {
                index = i;
                setState(State.ARRIVE);
                return;
            }
        }
        long now = level().getGameTime();
        if (index == 0 && !requested) {
            requested = true;
            say(requestPhrase, 160, requestStyle());
            nextTalk = now + 500 + random.nextInt(300);
        } else if (now >= nextTalk) {
            nextTalk = now + 450 + random.nextInt(500);
            if (index == 0) {
                say(requestPhrase, 120, requestStyle());
            } else {
                say(line("attesa"), 80, BubbleStyle.NORMAL);
            }
        }
        if (role() == Role.SICK && stateAge() > 80) {
            setState(State.SICK);
        }
    }

    private void feelSick() {
        getNavigation().stop();
        int age = stateAge();
        if (age == 1) {
            say(line("male"), 80, BubbleStyle.SICK);
            playSound(ModSounds.STOMACH.get(), 1.0F, 1.0F);
        }
        if (age == 55) {
            say(line("male"), 70, BubbleStyle.SICK);
        }
        if (age >= 110) {
            inLine = false;
            setState(State.FAINTED);
            say(line("svenuto"), 60, BubbleStyle.SICK);
            playSound(ModSounds.FAINT.get(), 1.0F, 1.0F);
        }
    }

    private void leave() {
        inLine = false;
        if (exit == null) {
            vanish();
            return;
        }
        if (walkTo(exit, role() == Role.THIEF ? RUN : WALK, false) || stuck >= 120) {
            vanish();
        }
    }

    private void inspect() {
        if (register == null) {
            setState(State.LEAVE);
            return;
        }
        ServerLevel level = (ServerLevel) level();
        long now = level.getGameTime();
        if (!inspected) {
            inspected = true;
            furniture.clear();
            furniture.addAll(Shop.furniture(level, register));
            furnitureIndex = 0;
            door = Shop.door(level, register);
            doorOut = door == null ? null : Shop.doorOut(level, door, register);
        }
        if (furnitureIndex < furniture.size()) {
            BlockPos p = furniture.get(furnitureIndex);
            if (level.getBlockState(p).isAir()) {
                furnitureIndex++;
                phase = 0;
                return;
            }
            if (phase == 0) {
                Vec3 stand = Shop.standNear(level, p, position());
                if (stand == null || walkTo(stand, WALK, true)) {
                    phase = 1;
                    phaseTime = now;
                    say(line("ispeziona"), 60, BubbleStyle.OFFICIAL);
                }
                return;
            }
            getNavigation().stop();
            getLookControl().setLookAt(p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5);
            long t = now - phaseTime;
            if (t == 25) {
                playSound(SoundEvents.BOOK_PAGE_TURN, 1.0F, 1.0F);
            }
            if (t == 45) {
                Seal.notice(level, p, position());
                say(line("sigillo"), 40, BubbleStyle.OFFICIAL);
            }
            if (t >= 70) {
                furnitureIndex++;
                phase = 0;
            }
            return;
        }
        if (door != null && doorOut != null && !doorSealed && level.getBlockState(door).getBlock() instanceof DoorBlock) {
            Vec3 outside = Vec3.atBottomCenterOf(door.relative(doorOut, 2));
            if (phase == 0) {
                if (walkTo(outside, WALK, true)) {
                    phase = 1;
                    phaseTime = now;
                }
                return;
            }
            getNavigation().stop();
            getLookControl().setLookAt(door.getX() + 0.5, door.getY() + 1.0, door.getZ() + 0.5);
            long t = now - phaseTime;
            BlockState doorState = level.getBlockState(door);
            if (t == 8 && doorState.getBlock() instanceof DoorBlock d && d.isOpen(doorState)) {
                d.setOpen(this, level, doorState, door, false);
            }
            if (t == 20) {
                Seal.tape(level, door, doorOut);
                say(line("chiusura"), 100, BubbleStyle.OFFICIAL);
            }
            if (t >= 90) {
                doorSealed = true;
                setState(State.LEAVE);
                sayLater(5, line("addio"), 60, BubbleStyle.OFFICIAL);
            }
            return;
        }
        say(line("chiusura"), 100, BubbleStyle.OFFICIAL);
        setState(State.LEAVE);
    }

    private void grab() {
        getNavigation().stop();
        if (register == null) {
            setState(State.LEAVE);
            return;
        }
        getLookControl().setLookAt(register.getX() + 0.5, register.getY() + 0.4, register.getZ() + 0.5);
        int age = stateAge();
        if (age == 1) {
            say(line("furto"), 60, BubbleStyle.THIEF);
        }
        if (age == 16) {
            BlockState s = level().getBlockState(register);
            if (!s.is(ModBlocks.CASH_REGISTER.get())) {
                say("Ma... la cassa dov'è?!", 60, BubbleStyle.THIEF);
                setState(State.LEAVE);
                return;
            }
            if (Seal.sealed(level(), register)) {
                Seal.tearAll(level(), register);
            }
            BlockEntity be = level().getBlockEntity(register);
            stolen = be != null ? be.saveWithoutMetadata() : new CompoundTag();
            stolenState = s;
            level().removeBlock(register, false);
            entityData.set(DATA_CARRY, true);
            playSound(ModSounds.REGISTER_DRAWER.get(), 1.0F, 1.2F);
            ((ServerLevel) level()).sendParticles(ParticleTypes.POOF, register.getX() + 0.5, register.getY() + 0.4, register.getZ() + 0.5,
                    8, 0.2, 0.2, 0.2, 0.02);
        }
        if (age >= 26) {
            fleeFrom(threat());
            say(line("fuga"), 60, BubbleStyle.THIEF);
            playSound(ModSounds.WHISTLE.get(), 0.6F, 1.0F);
        }
    }

    private Vec3 threat() {
        Player p = level().getNearestPlayer(this, 40);
        return p != null ? p.position() : register != null ? Vec3.atBottomCenterOf(register) : position();
    }

    private void fleeFrom(Vec3 threat) {
        fleeTarget = register == null ? position() : Shop.fleePoint(level(), register, position(), threat, random);
        setState(State.FLEE);
    }

    private void flee() {
        if (fleeTarget == null) {
            fleeTarget = position();
        }
        if (walkTo(fleeTarget, carrying() ? CARRY : RUN, false)) {
            setState(State.TAUNT);
        } else if (stuck >= 60) {
            fleeFrom(threat());
        }
    }

    private void taunt() {
        getNavigation().stop();
        Player near = level().getNearestPlayer(this, 24);
        if (near != null) {
            getLookControl().setLookAt(near, 30.0F, 30.0F);
        }
        long now = level().getGameTime();
        if (now >= nextTalk) {
            nextTalk = now + 90 + random.nextInt(60);
            say(line("sfotto"), 60, BubbleStyle.THIEF);
        }
        Player close = level().getNearestPlayer(this, 8);
        if (close != null && !close.isSpectator() && stateAge() > 10) {
            fleeFrom(close.position());
            say(line("fuga"), 50, BubbleStyle.THIEF);
        }
    }

    /** Somebody hit the thief: he drops the register. */
    private void caught() {
        if (stolen == null || stolenState == null) {
            return;
        }
        ItemStack stack = new ItemStack(ModItems.CASH_REGISTER.get());
        BlockItem.setBlockEntityData(stack, ModBlockEntities.CASH_REGISTER.get(), stolen.copy());
        ItemEntity item = new ItemEntity(level(), getX(), getY() + 2.0, getZ(), stack);
        item.setDeltaMovement((random.nextDouble() - 0.5) * 0.1, 0.25, (random.nextDouble() - 0.5) * 0.1);
        item.setDefaultPickUpDelay();
        level().addFreshEntity(item);
        stolen = null;
        stolenState = null;
        entityData.set(DATA_CARRY, false);
        say(line("preso"), 70, BubbleStyle.THIEF);
        playSound(ModSounds.REGISTER_CHING.get(), 1.0F, 0.8F);
        setState(State.LEAVE);
    }

    /** The register goes back where it was (when the director resets the scene). */
    public void returnLoot() {
        if (stolen == null || stolenState == null || register == null) {
            return;
        }
        Level level = level();
        if (level.getBlockState(register).canBeReplaced()) {
            level.setBlock(register, stolenState, 3);
            BlockEntity be = level.getBlockEntity(register);
            if (be != null) {
                be.load(stolen);
                be.setChanged();
                level.sendBlockUpdated(register, stolenState, stolenState, 3);
            }
        } else {
            ItemStack stack = new ItemStack(ModItems.CASH_REGISTER.get());
            BlockItem.setBlockEntityData(stack, ModBlockEntities.CASH_REGISTER.get(), stolen.copy());
            level.addFreshEntity(new ItemEntity(level, register.getX() + 0.5, register.getY() + 1.0, register.getZ() + 0.5, stack));
        }
        stolen = null;
        stolenState = null;
        entityData.set(DATA_CARRY, false);
    }

    private void vend() {
        if (home != null && distanceToSqr(home) > 1.2) {
            walkTo(home, WALK, true);
            return;
        }
        getNavigation().stop();
        Player near = level().getNearestPlayer(this, 20);
        if (near != null) {
            getLookControl().setLookAt(near, 30.0F, 30.0F);
        }
        long now = level().getGameTime();
        if (!requested) {
            requested = true;
            say(line("apertura"), 100, BubbleStyle.SHOUT);
            nextTalk = now + 160;
        } else if (now >= nextTalk) {
            nextTalk = now + 160 + random.nextInt(140);
            say(line("richiamo"), 90, BubbleStyle.SHOUT);
        }
        if (tickCount % 40 == 0 && stall != null && ((ServerLevel) level()).getEntity(stall) == null) {
            setState(State.LEAVE);
        }
    }

    /** Walks towards a point; true when there. If stuck for five seconds it either pops there or gives up. */
    private boolean walkTo(Vec3 target, double speed, boolean popIfStuck) {
        double dx = target.x - getX();
        double dz = target.z - getZ();
        double d2 = dx * dx + dz * dz;
        if (d2 < 0.5 * 0.5 && Math.abs(target.y - getY()) < 1.3) {
            getNavigation().stop();
            stuck = 0;
            return true;
        }
        if (getNavigation().isDone() && d2 < 1.6 * 1.6 && Math.abs(target.y - getY()) < 0.6) {
            // the last steps straight to the exact spot: a path can end on the block next to it, and then the
            // customer would stand there until the stuck check made him pop into place
            getMoveControl().setWantedPosition(target.x, target.y, target.z, speed);
        } else if ((getNavigation().isDone() && tickCount % 5 == 0) || tickCount % 40 == 0) {
            // accuracy 0: the path goes to the target block itself, not just next to it
            Path path = getNavigation().createPath(BlockPos.containing(target), 0);
            getNavigation().moveTo(path, speed);
        }
        if (tickCount % 20 == 0) {
            if (lastPos != null && position().distanceToSqr(lastPos) < 0.05) {
                stuck += 20;
            } else {
                stuck = 0;
            }
            lastPos = position();
        }
        if (popIfStuck && stuck >= 100) {
            poofTo(target);
            stuck = 0;
            return true;
        }
        return false;
    }

    private void poofTo(Vec3 target) {
        ServerLevel level = (ServerLevel) level();
        level.sendParticles(ParticleTypes.POOF, getX(), getY() + 1.0, getZ(), 10, 0.3, 0.5, 0.3, 0.02);
        teleportTo(target.x, target.y, target.z);
        getNavigation().stop();
        level.sendParticles(ParticleTypes.POOF, target.x, target.y + 1.0, target.z, 10, 0.3, 0.5, 0.3, 0.02);
        level.playSound(null, target.x, target.y, target.z, ModSounds.POOF.get(), SoundSource.NEUTRAL, 0.5F, 1.0F);
    }

    /** Goes away in a puff (gives the register back first, if he still has it). */
    public void vanish() {
        returnLoot();
        if (level() instanceof ServerLevel level) {
            level.sendParticles(ParticleTypes.POOF, getX(), getY() + 1.0, getZ(), 14, 0.3, 0.6, 0.3, 0.02);
            level.playSound(null, getX(), getY(), getZ(), ModSounds.POOF.get(), SoundSource.NEUTRAL, 0.6F, 1.0F);
        }
        Effects.forget(this);
        discard();
    }

    private void lookAtRegister() {
        if (register != null) {
            getLookControl().setLookAt(register.getX() + 0.5, register.getY() + 0.5, register.getZ() + 0.5);
            double dx = register.getX() + 0.5 - getX();
            double dz = register.getZ() + 0.5 - getZ();
            float yaw = (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90.0F;
            setYRot(Mth.approachDegrees(getYRot(), yaw, 10.0F));
            yBodyRot = getYRot();
        }
    }

    /** Place in the line: how many of the same shop's line came before. */
    private int queueIndex() {
        if (register == null) {
            return 0;
        }
        BlockPos reg = register;
        int i = 0;
        for (Customer c : level().getEntitiesOfClass(Customer.class, new AABB(reg).inflate(48),
                c -> c != this && c.isAlive() && c.inLine && reg.equals(c.register))) {
            if (c.ticket < ticket || (c.ticket == ticket && c.getId() < getId())) {
                i++;
            }
        }
        return i;
    }

    // ------------------------------------------------------------------------------------------ vanilla

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (stack.getItem() instanceof SweetItem) {
            return Sales.trySell(player, this, stack) ? InteractionResult.sidedSuccess(level().isClientSide) : InteractionResult.PASS;
        }
        // whatever is in the hand (a sweet sells, see above): in a scene nobody checks their hands first
        if (hand != InteractionHand.MAIN_HAND) {
            return InteractionResult.PASS;
        }
        if (!level().isClientSide) {
            switch (state()) {
                case FAINTED -> setState(State.WAKE);
                case WAIT, ARRIVE -> say(requestPhrase, 120, requestStyle());
                case VENDOR -> say(line("richiamo"), 80, BubbleStyle.SHOUT);
                case TAUNT, FLEE -> say(line("sfotto"), 60, BubbleStyle.THIEF);
                default -> {
                }
            }
        }
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return super.hurt(source, amount);
        }
        if (!level().isClientSide && source.getEntity() instanceof Player) {
            if (role() == Role.THIEF && carrying()) {
                caught();
            } else {
                long now = level().getGameTime();
                if (now - lastOuch > 40) {
                    lastOuch = now;
                    say(line("ahia"), 40, BubbleStyle.NORMAL);
                    playSound(SoundEvents.VILLAGER_HURT, 1.0F, getVoicePitch());
                }
            }
        }
        return false;
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) {
            clientParticles();
        }
    }

    private void clientParticles() {
        Role role = role();
        if (role == Role.RICH && tickCount % 3 == 0) {
            level().addParticle(new DustParticleOptions(new Vector3f(1.0F, 0.83F, 0.25F), 0.8F),
                    getRandomX(0.6), getY() + random.nextDouble() * 1.9, getRandomZ(0.6), 0, 0.02, 0);
        }
        if (isSickLook() && tickCount % 4 == 0) {
            level().addParticle(new DustParticleOptions(new Vector3f(0.45F, 0.75F, 0.15F), 1.0F),
                    getRandomX(0.8), getY() + 0.3 + random.nextDouble() * 1.4, getRandomZ(0.8), 0, 0.03, 0);
        }
        if (isFainted() && tickCount % 3 == 0) {
            float a = tickCount * 0.25F;
            level().addParticle(ParticleTypes.ENCHANTED_HIT, getX() + Mth.cos(a) * 0.5, getY() + 0.8, getZ() + Mth.sin(a) * 0.5, 0, 0, 0);
        }
    }

    @Override
    protected @Nullable SoundEvent getAmbientSound() {
        return isFainted() ? null : SoundEvents.VILLAGER_AMBIENT;
    }

    @Override
    public int getAmbientSoundInterval() {
        return 300;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.VILLAGER_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.VILLAGER_DEATH;
    }

    @Override
    public float getVoicePitch() {
        return Effects.is(this, Sweet.TINY) ? 1.9F : super.getVoicePitch();
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    @Override
    public boolean canBeLeashed(Player player) {
        return false;
    }

    // ------------------------------------------------------------------------------------------ save

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        VillagerData.CODEC.encodeStart(NbtOps.INSTANCE, getVillagerData()).result().ifPresent(t -> tag.put("VillagerData", t));
        tag.putByte("Role", (byte) role().ordinal());
        tag.putByte("State", (byte) state().ordinal());
        tag.putInt("StateAge", Math.max(0, stateAge()));
        tag.putInt("Looks", looks());
        tag.putString("Profile", profileName);
        tag.putString("Character", character);
        tag.putLong("Ticket", ticket);
        if (register != null) {
            tag.put("Register", NbtUtils.writeBlockPos(register));
        }
        tag.putByte("Facing", (byte) facing.get3DDataValue());
        if (exit != null) {
            tag.putDouble("ExitX", exit.x);
            tag.putDouble("ExitY", exit.y);
            tag.putDouble("ExitZ", exit.z);
        }
        if (home != null) {
            tag.putDouble("HomeX", home.x);
            tag.putDouble("HomeY", home.y);
            tag.putDouble("HomeZ", home.z);
        }
        tag.putString("Request", requestPhrase);
        tag.putInt("RequestSweet", requestSweet);
        tag.putBoolean("InLine", inLine);
        tag.putBoolean("Greeted", greeted);
        tag.putInt("Purchases", purchases);
        if (stolen != null && stolenState != null) {
            tag.put("Stolen", stolen);
            tag.put("StolenState", NbtUtils.writeBlockState(stolenState));
        }
        if (stall != null) {
            tag.putUUID("Stall", stall);
        }
        tag.putBoolean("DoorSealed", doorSealed);
        tag.putInt("FurnitureIndex", furnitureIndex);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("VillagerData", Tag.TAG_COMPOUND)) {
            VillagerData.CODEC.parse(NbtOps.INSTANCE, tag.get("VillagerData")).result().ifPresent(this::setVillagerData);
        }
        entityData.set(DATA_ROLE, tag.getByte("Role"));
        entityData.set(DATA_STATE, tag.getByte("State"));
        entityData.set(DATA_STATE_TIME, level().getGameTime() - tag.getInt("StateAge"));
        entityData.set(DATA_LOOKS, tag.getInt("Looks"));
        profileName = tag.getString("Profile");
        character = tag.getString("Character");
        ticket = tag.getLong("Ticket");
        register = tag.contains("Register") ? NbtUtils.readBlockPos(tag.getCompound("Register")) : null;
        facing = Direction.from3DDataValue(tag.getByte("Facing"));
        exit = tag.contains("ExitX") ? new Vec3(tag.getDouble("ExitX"), tag.getDouble("ExitY"), tag.getDouble("ExitZ")) : null;
        home = tag.contains("HomeX") ? new Vec3(tag.getDouble("HomeX"), tag.getDouble("HomeY"), tag.getDouble("HomeZ")) : null;
        requestPhrase = tag.getString("Request");
        requestSweet = tag.getInt("RequestSweet");
        inLine = tag.getBoolean("InLine");
        greeted = tag.getBoolean("Greeted");
        purchases = tag.getInt("Purchases");
        if (tag.contains("Stolen") && tag.contains("StolenState")) {
            stolen = tag.getCompound("Stolen");
            stolenState = NbtUtils.readBlockState(level().holderLookup(Registries.BLOCK), tag.getCompound("StolenState"));
            entityData.set(DATA_CARRY, true);
        }
        stall = tag.hasUUID("Stall") ? tag.getUUID("Stall") : null;
        doorSealed = tag.getBoolean("DoorSealed");
        furnitureIndex = tag.getInt("FurnitureIndex");
        if (state() == State.INSPECT) {
            inspected = false;
            int keep = furnitureIndex;
            Later.run(1, () -> furnitureIndex = keep);
        }
    }
}
