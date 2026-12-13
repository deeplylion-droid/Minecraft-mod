package com.letale.mob;

import com.letale.ModSounds;
import com.letale.data.ModData;
import com.letale.entity.WebBall;
import com.letale.item.ModItems;
import com.letale.mixin.MobAccessor;
import java.util.EnumSet;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import net.minecraft.world.entity.monster.spider.Spider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** A spider spits a ball of web at a player a few blocks away: who is hit is stuck in a cobweb. */
public class WebShotGoal extends Goal {
    public static final double MIN = 4.0;
    public static final double MAX = 14.0;
    public static final int WINDUP = 10;

    private final Spider mob;
    private long next;
    private int windup;
    private boolean done;

    public WebShotGoal(Spider mob) {
        this.mob = mob;
        this.setFlags(EnumSet.of(Goal.Flag.LOOK));
    }

    public static void addTo(Spider spider) {
        GoalSelector goals = ((MobAccessor) spider).letale$goals();
        for (WrappedGoal g : goals.getAvailableGoals()) {
            if (g.getGoal() instanceof WebShotGoal) {
                return;
            }
        }
        goals.addGoal(2, new WebShotGoal(spider));
    }

    @Override
    public boolean canUse() {
        LivingEntity t = this.mob.getTarget();
        if (!(t instanceof Player) || ModData.spiderling(this.mob) || this.mob.level().getGameTime() < this.next) {
            return false;
        }
        double d = this.mob.distanceTo(t);
        return d >= MIN && d <= MAX && this.mob.getSensing().hasLineOfSight(t);
    }

    @Override
    public boolean canContinueToUse() {
        return !this.done && this.mob.getTarget() != null && this.mob.getTarget().isAlive();
    }

    @Override
    public void start() {
        this.windup = WINDUP;
        this.done = false;
    }

    @Override
    public void stop() {
        this.next = this.mob.level().getGameTime() + 90 + this.mob.getRandom().nextInt(70);
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void tick() {
        LivingEntity t = this.mob.getTarget();
        if (t == null || !(this.mob.level() instanceof ServerLevel level)) {
            this.done = true;
            return;
        }
        this.mob.getLookControl().setLookAt(t, 40.0F, 40.0F);
        if (--this.windup > 0) {
            return;
        }
        WebBall ball = new WebBall(level, this.mob, new ItemStack(ModItems.WEB_BALL));
        ball.setPos(this.mob.getX(), this.mob.getY() + this.mob.getBbHeight() * 0.6, this.mob.getZ());
        double dx = t.getX() - ball.getX();
        double dy = t.getY(0.5) - ball.getY();
        double dz = t.getZ() - ball.getZ();
        double flat = Math.sqrt(dx * dx + dz * dz);
        ball.shoot(dx, dy + flat * 0.1, dz, 1.15F, 2.5F);
        level.addFreshEntity(ball);
        level.playSound(null, this.mob.getX(), this.mob.getY(), this.mob.getZ(), ModSounds.WEB_SHOT, SoundSource.HOSTILE, 1.0F, 1.0F);
        this.done = true;
    }
}
