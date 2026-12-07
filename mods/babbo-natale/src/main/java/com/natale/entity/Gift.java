package com.natale.entity;

import com.natale.ModDamage;
import com.natale.gift.GiftLoot;
import com.natale.role.ModData;
import com.natale.sound.ModSounds;
import com.natale.util.Fx;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * A wrapped gift on the ground. Right click (or a punch) opens it: confetti and something useful (see
 * GiftLoot); a naughty elf finds coal. Santa cannot open the gifts from his own sack. A gift bomb (dropped
 * by the Giant Reindeer) ticks for {@link #FUSE} ticks and then blows up: open it in time to defuse it.
 */
public class Gift extends Entity {
    public static final int WRAPS = 6;
    public static final int FUSE = 70;
    public static final int LIFE = 12000;

    private static final EntityDataAccessor<Integer> DATA_WRAP = SynchedEntityData.defineId(Gift.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_BOMB = SynchedEntityData.defineId(Gift.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> DATA_FUSE = SynchedEntityData.defineId(Gift.class, EntityDataSerializers.INT);

    private @Nullable UUID santa;
    private boolean landed;
    /** Gifts under the Christmas tree of the fast world wait until somebody opens them. */
    private boolean forever;
    private @Nullable Entity bomber;

    public Gift(EntityType<? extends Gift> type, Level level) {
        super(type, level);
    }

    /** A gift thrown from Santa's sack. */
    public static Gift thrown(ServerLevel level, Player santa) {
        Gift g = new Gift(ModEntities.GIFT, level);
        g.setPos(santa.getEyePosition().add(santa.getLookAngle().scale(0.6)).add(0.0, -0.3, 0.0));
        g.setYRot(santa.getYRot());
        g.santa = santa.getUUID();
        g.entityData.set(DATA_WRAP, level.getRandom().nextInt(WRAPS));
        return g;
    }

    /** A gift that just appears (commands, the Christmas tree): anybody can open it. */
    public static Gift dropped(ServerLevel level, Vec3 at) {
        Gift g = new Gift(ModEntities.GIFT, level);
        g.setPos(at);
        g.setYRot(level.getRandom().nextFloat() * 360.0F);
        g.entityData.set(DATA_WRAP, level.getRandom().nextInt(WRAPS));
        return g;
    }

    /** A ticking gift bomb dropped by the Giant Reindeer. */
    public static Gift bomb(ServerLevel level, Vec3 at, Vec3 velocity, @Nullable Entity bomber) {
        Gift g = new Gift(ModEntities.GIFT, level);
        g.setPos(at);
        g.setDeltaMovement(velocity);
        g.setYRot(level.getRandom().nextFloat() * 360.0F);
        g.entityData.set(DATA_WRAP, level.getRandom().nextInt(WRAPS));
        g.entityData.set(DATA_BOMB, true);
        g.entityData.set(DATA_FUSE, FUSE);
        g.bomber = bomber;
        return g;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_WRAP, 0);
        builder.define(DATA_BOMB, false);
        builder.define(DATA_FUSE, 0);
    }

    /** A bomb with a longer fuse (the Giant Reindeer's are thrown from far away: the fuse burns in the air too). */
    public Gift withFuse(int ticks) {
        this.entityData.set(DATA_FUSE, ticks);
        return this;
    }

    public Gift forever() {
        this.forever = true;
        return this;
    }

    public int wrap() {
        return this.entityData.get(DATA_WRAP);
    }

    public boolean isBomb() {
        return this.entityData.get(DATA_BOMB);
    }

    public int fuse() {
        return this.entityData.get(DATA_FUSE);
    }

    public boolean landed() {
        return this.onGround();
    }

    @Override
    protected double getDefaultGravity() {
        return 0.04;
    }

    /** For the renderer (client only): the spin in the air and how far the box is tipped over (0-1). */
    public float spin;
    public float spinO;
    public float tilt;
    public float tiltO;

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide()) {
            this.spinO = this.spin;
            this.tiltO = this.tilt;
            if (this.onGround()) {
                this.tilt = Math.max(0.0F, this.tilt - 0.34F);
            } else {
                this.spin += 17.0F;
                this.tilt = Math.min(1.0F, this.tilt + 0.25F);
            }
        }
        this.applyGravity();
        Vec3 before = this.getDeltaMovement();
        this.move(MoverType.SELF, before);
        Vec3 v = this.getDeltaMovement();
        if (this.onGround()) {
            if (before.y < -0.2) {
                // a little bounce
                v = new Vec3(v.x * 0.6, -before.y * 0.3, v.z * 0.6);
            } else {
                v = v.multiply(0.6, 0.0, 0.6);
            }
            if (!this.landed && !this.level().isClientSide()) {
                this.level().playSound(null, this.getX(), this.getY(), this.getZ(), ModSounds.GIFT_LAND, SoundSource.NEUTRAL, 0.7F, 0.9F + this.random.nextFloat() * 0.2F);
            }
            this.landed = true;
        } else {
            v = v.scale(0.98);
        }
        this.setDeltaMovement(v);
        if (this.level() instanceof ServerLevel level) {
            if (this.isBomb()) {
                int fuse = this.fuse() - 1;
                this.entityData.set(DATA_FUSE, fuse);
                int every = fuse > 30 ? 10 : fuse > 12 ? 5 : 2;
                if (fuse % every == 0) {
                    level.playSound(null, this.getX(), this.getY(), this.getZ(), ModSounds.GIFT_TICK, SoundSource.HOSTILE, 1.0F, 1.0F + (FUSE - fuse) * 0.006F);
                }
                if (fuse <= 0) {
                    this.explode(level);
                }
            } else if (!this.forever && this.tickCount > LIFE) {
                this.discard();
            }
            if (this.getY() < level.getMinY() - 16) {
                this.discard();
            }
        }
    }

    private void explode(ServerLevel level) {
        Vec3 at = this.position().add(0.0, 0.3, 0.0);
        DamageSource source = level.damageSources().source(ModDamage.GIFT_BOMB, this, this.bomber);
        Blast.blast(level, at, 3.8, 9.0F, 1.1, 1.0F, source, this.bomber);
        level.playSound(null, at.x, at.y, at.z, ModSounds.BAUBLE_EXPLODE, SoundSource.HOSTILE, 2.0F, 0.75F);
        Fx.send(level, Fx.GIFT_BOOM, null, null, at, this.wrap(), 96.0);
        this.discard();
    }

    @Override
    public boolean isPickable() {
        return true;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand, Vec3 location) {
        if (player instanceof ServerPlayer p && this.isAlive()) {
            this.open(p);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        if (!this.isAlive()) {
            return false;
        }
        if (source.getEntity() instanceof ServerPlayer p && source.getDirectEntity() == p) {
            if (this.isBomb()) {
                this.explode(level);
            } else {
                this.open(p);
            }
            return true;
        }
        if (this.isBomb() && source.is(net.minecraft.tags.DamageTypeTags.IS_EXPLOSION)) {
            this.explode(level);
            return true;
        }
        return false;
    }

    private void open(ServerPlayer player) {
        ServerLevel level = player.level();
        if (this.isBomb()) {
            this.drop(level, GiftLoot.bomb(this.random));
            player.sendOverlayMessage(Component.translatable("natale.gift.defused").withStyle(ChatFormatting.GREEN));
            level.playSound(null, this.getX(), this.getY(), this.getZ(), ModSounds.GIFT_OPEN, SoundSource.PLAYERS, 1.0F, 1.0F);
            Fx.send(level, Fx.CONFETTI, this, player, this.position(), this.wrap(), 64.0);
            this.discard();
            return;
        }
        if (this.santa != null && this.santa.equals(player.getUUID()) && !player.isCreative()) {
            player.sendOverlayMessage(Component.translatable("natale.gift.not_for_santa").withStyle(ChatFormatting.GOLD));
            return;
        }
        if (ModData.naughty(player)) {
            this.drop(level, List.of(new ItemStack(Items.COAL, 1 + this.random.nextInt(3))));
            player.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 40, 0));
            level.playSound(null, this.getX(), this.getY(), this.getZ(), ModSounds.GIFT_COAL, SoundSource.PLAYERS, 1.2F, 1.0F);
            Fx.send(level, Fx.COAL, this, player, this.position(), 0.0F, 64.0);
            level.getServer().getPlayerList().broadcastSystemMessage(
                    Component.translatable("natale.gift.coal_all", player.getDisplayName()).withStyle(ChatFormatting.DARK_GRAY), false);
            this.discard();
            return;
        }
        List<ItemStack> loot = GiftLoot.roll(level.getServer(), this.random);
        this.drop(level, loot);
        level.playSound(null, this.getX(), this.getY(), this.getZ(), ModSounds.GIFT_OPEN, SoundSource.PLAYERS, 1.0F, 1.0F);
        Fx.send(level, Fx.CONFETTI, this, player, this.position(), this.wrap(), 64.0);
        Component what = loot.get(0).getHoverName();
        player.sendOverlayMessage(Component.translatable("natale.gift.found", loot.get(0).getCount(), what).withStyle(ChatFormatting.GREEN));
        this.discard();
    }

    private void drop(ServerLevel level, List<ItemStack> stacks) {
        for (ItemStack s : stacks) {
            ItemEntity item = new ItemEntity(level, this.getX(), this.getY() + 0.4, this.getZ(), s,
                    (this.random.nextDouble() - 0.5) * 0.15, 0.25, (this.random.nextDouble() - 0.5) * 0.15);
            item.setDefaultPickUpDelay();
            level.addFreshEntity(item);
        }
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        this.entityData.set(DATA_WRAP, input.getIntOr("Wrap", 0));
        this.entityData.set(DATA_BOMB, input.getBooleanOr("Bomb", false));
        this.entityData.set(DATA_FUSE, input.getIntOr("Fuse", FUSE));
        this.santa = input.read("Santa", UUIDUtil.CODEC).orElse(null);
        this.forever = input.getBooleanOr("Forever", false);
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        output.putInt("Wrap", this.wrap());
        output.putBoolean("Bomb", this.isBomb());
        output.putInt("Fuse", this.fuse());
        Optional.ofNullable(this.santa).ifPresent(u -> output.store("Santa", UUIDUtil.CODEC, u));
        output.putBoolean("Forever", this.forever);
    }
}
