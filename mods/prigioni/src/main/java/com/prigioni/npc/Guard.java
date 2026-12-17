package com.prigioni.npc;

import com.prigioni.ModSounds;
import com.prigioni.data.ModData;
import com.prigioni.data.Side;
import com.prigioni.defense.Guns;
import com.prigioni.prison.Arrests;
import com.prigioni.prison.Places;
import com.prigioni.prison.PrisonData;
import com.prigioni.prison.Prisons;
import com.prigioni.util.Talk;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * A guard of a prison. Normal guards stand at their posts and: search the newcomers, chase and cuff the
 * escapees, knock the rioters back into their cells, fight the bandits. Armed guards stay on the walls and
 * towers and shoot bandits and intruders of the other prison (they do not deal with riots).
 */
public class Guard extends Npc {
    private static final EntityDataAccessor<Boolean> DATA_ARMED = SynchedEntityData.defineId(Guard.class, EntityDataSerializers.BOOLEAN);

    public static final double WALK = 0.8;
    public static final double RUN = 1.45;
    public static final double CHASE_RANGE = 48.0;
    public static final double SHOOT_RANGE = 36.0;
    public static final int SHOT_EVERY = 26;

    private int post = -1;
    private @Nullable LivingEntity target;
    private int task;
    private int nextLook;
    private int searchTicks;
    private int shotCooldown;

    public Guard(EntityType<? extends Guard> type, Level level) {
        super(type, level);
    }

    public static net.minecraft.world.entity.ai.attributes.AttributeSupplier.Builder attributes() {
        return npcAttributes().add(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH, 30.0)
                .add(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR, 4.0)
                .add(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED, 0.32);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_ARMED, false);
    }

    public boolean armed() {
        return this.entityData.get(DATA_ARMED);
    }

    public void setArmed(boolean armed) {
        this.entityData.set(DATA_ARMED, armed);
        this.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(armed ? com.prigioni.item.ModItems.RIFLE : com.prigioni.item.ModItems.BATON));
        this.setDropChance(EquipmentSlot.MAINHAND, 0.0F);
    }

    public void setPost(int post) {
        this.post = post;
    }

    // ------------------------------------------------------------------ the brain

    @Override
    protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        MinecraftServer server = level.getServer();
        if (this.isStunned()) {
            this.getNavigation().stop();
            this.setAction(SLEEP);
            return;
        }
        if (this.action() == SLEEP) {
            this.setAction(NONE);
        }
        if (this.shotCooldown > 0) {
            this.shotCooldown--;
        }
        if (this.armed()) {
            this.armedStep(level, server);
        } else {
            this.guardStep(level, server);
        }
    }

    private void guardStep(ServerLevel level, MinecraftServer server) {
        if (this.tickCount % 10 == 0 || this.target != null && !this.target.isAlive()) {
            this.choose(level, server);
        }
        LivingEntity t = this.target;
        if (t != null) {
            switch (this.task) {
                case 1, 2, 4 -> {
                    // chase and hit
                    this.walkTo(t.position(), RUN, 0);
                    if (this.distanceToSqr(t) < 4.0 && this.tickCount % 14 == 0) {
                        this.hit(level, t);
                    }
                }
                case 3 -> {
                    // the search of a newcomer: up to him, then two seconds patting him down
                    if (this.distanceToSqr(t) > 2.6) {
                        this.walkTo(t.position(), WALK, 200);
                        this.searchTicks = 0;
                    } else {
                        this.getNavigation().stop();
                        this.face(t.position());
                        this.setAction(SEARCH);
                        if (this.searchTicks++ == 0) {
                            level.playSound(null, t.getX(), t.getY(), t.getZ(), ModSounds.SEARCH, SoundSource.NEUTRAL, 0.8F, 1.0F);
                        }
                        if (this.searchTicks > 44 && t instanceof Prisoner p) {
                            p.searched(level, this);
                            this.target = null;
                            this.setAction(NONE);
                        }
                    }
                }
                default -> this.target = null;
            }
            return;
        }
        this.atPost(level, server);
    }

    /** What to do now: rioters first, then escapees and players on the run, newcomers to search, bandits. */
    private void choose(ServerLevel level, MinecraftServer server) {
        Side side = this.side();
        LivingEntity best = null;
        int bestTask = 0;
        double bd = CHASE_RANGE * CHASE_RANGE;
        List<LivingEntity> near = level.getEntitiesOfClass(LivingEntity.class, this.getBoundingBox().inflate(CHASE_RANGE));
        for (LivingEntity e : near) {
            int task = 0;
            if (e instanceof Prisoner p && p.side() == side && !p.isStunned()) {
                if (p.state() == Prisoner.State.RIOT) {
                    task = 1;
                } else if (p.state() == Prisoner.State.ESCAPING) {
                    task = 2;
                } else if (p.waitingForSearch()) {
                    task = 3;
                }
            } else if (e instanceof Player pl && ModData.prisonerSide(pl) == side && ModData.onTheRun(pl) && !ModData.stunned(pl)) {
                task = 2;
            } else if (e instanceof Bandit) {
                task = 4;
            }
            if (task == 0) {
                continue;
            }
            // priority: riot and escape before the search; nearer first
            double d = e.distanceToSqr(this) * (task == 3 ? 4.0 : 1.0);
            if (task == 3 && Prisons.searchTaken(e, this)) {
                continue;
            }
            if (d < bd) {
                bd = d;
                best = e;
                bestTask = task;
            }
        }
        if (best != null && bestTask == 3) {
            Prisons.takeSearch(best, this);
        }
        this.target = best;
        this.task = bestTask;
    }

    private void hit(ServerLevel level, LivingEntity t) {
        this.swing(InteractionHand.MAIN_HAND, net.minecraft.world.item.component.SwingAnimation.DEFAULT, true);
        this.restartAction(PUNCH);
        level.playSound(null, t.getX(), t.getY(), t.getZ(), ModSounds.BATON, SoundSource.NEUTRAL, 1.0F, 0.9F + this.random.nextFloat() * 0.2F);
        if (t instanceof Prisoner p) {
            p.knockOut(100);
            if (this.task == 2) {
                // an escapee: straight into the cuffs
                p.cuff(this);
                Talk.bubble(level, this, "prigioni.talk.guard_caught", 50, 1);
            }
            this.target = null;
        } else if (t instanceof ServerPlayer sp) {
            Arrests.stunPlayer(sp, 80);
            Arrests.cuffPlayer(sp, this);
            this.target = null;
        } else {
            var src = level.damageSources().mobAttack(this);
            t.hurtServer(level, src, 5.0F);
            t.knockback(0.5, this.getX() - t.getX(), this.getZ() - t.getZ(), src, 5.0F);
        }
    }

    private void atPost(ServerLevel level, MinecraftServer server) {
        BlockPos at = this.postPos(server);
        if (at == null) {
            this.getNavigation().stop();
            return;
        }
        Vec3 spot = Vec3.atBottomCenterOf(at);
        if (this.position().distanceToSqr(spot) > 1.0) {
            this.walkTo(spot, WALK, 300);
            return;
        }
        if (this.tickCount >= this.nextLook) {
            this.nextLook = this.tickCount + 40 + this.random.nextInt(80);
            this.faceYaw(this.getYRot() + (this.random.nextFloat() - 0.5F) * 140.0F);
        }
    }

    private @Nullable BlockPos postPos(MinecraftServer server) {
        List<BlockPos> posts = Places.guardPosts(server, this.side(), this.armed());
        if (posts.isEmpty()) {
            return Places.gate(server, this.side()) == null ? null : BlockPos.containing(Places.gate(server, this.side()));
        }
        if (this.post < 0 || this.post >= posts.size()) {
            this.post = Prisons.freePost(server, this.side(), this.armed(), this);
        }
        return posts.get(Math.floorMod(this.post, posts.size()));
    }

    public int post() {
        return this.post;
    }

    private void armedStep(ServerLevel level, MinecraftServer server) {
        if (this.tickCount % 10 == 0) {
            this.target = Guns.findTarget(level, this, this.side(), SHOOT_RANGE, false);
        }
        LivingEntity t = this.target;
        if (t != null && t.isAlive()) {
            this.getNavigation().stop();
            this.face(t.getEyePosition());
            this.setAction(AIM);
            if (this.shotCooldown <= 0) {
                this.shotCooldown = SHOT_EVERY;
                Guns.npcShot(level, this, t, 6.0F);
            }
            return;
        }
        if (this.action() == AIM) {
            this.setAction(NONE);
        }
        this.atPost(level, server);
    }

    // ------------------------------------------------------------------ damage

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        Entity by = source.getEntity();
        if (by instanceof Player p && ModData.directorSide(p) == this.side() && !p.isCreative()) {
            // your own guard: no
            return false;
        }
        if (by instanceof Prisoner || by instanceof Bandit) {
            damage *= 0.6F;
        }
        return super.hurtServer(level, source, damage);
    }

    @Override
    public void die(DamageSource source) {
        if (this.level() instanceof ServerLevel sl) {
            Prisons.guardDown(sl.getServer(), this.side(), this);
        }
        super.die(source);
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput out) {
        super.addAdditionalSaveData(out);
        out.putBoolean("Armed", this.armed());
        out.putInt("Post", this.post);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput in) {
        super.readAdditionalSaveData(in);
        this.setArmed(in.getBooleanOr("Armed", false));
        this.post = in.getIntOr("Post", -1);
    }

    /** Back to a post (after a rebuild the posts change). */
    public void resetPost() {
        this.post = -1;
        this.target = null;
    }

    @SuppressWarnings("unused")
    private PrisonData data(MinecraftServer server) {
        return PrisonData.get(server);
    }
}
