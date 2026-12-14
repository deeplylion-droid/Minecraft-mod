package com.tsunami.entity;

import com.tsunami.ModSounds;
import com.tsunami.game.TsunamiData;
import com.tsunami.bunker.Upgrade;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * The elemental reactor in the core chamber: it hums and spins, and it powers the dome's shield (bought at
 * the console once the reactor is there). It cannot be hurt; a click tells how the dome is doing.
 */
public class Reactor extends Entity {
    public Reactor(EntityType<? extends Reactor> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level() instanceof ServerLevel level) {
            if (this.tickCount % 80 == 0) {
                level.playSound(null, this.getX(), this.getY() + 3.0, this.getZ(), ModSounds.REACTOR, SoundSource.BLOCKS, 1.2F, 1.0F);
            }
        } else if (this.random.nextInt(3) == 0) {
            this.level().addParticle(ParticleTypes.END_ROD, this.getX() + (this.random.nextDouble() - 0.5) * 2.0, this.getY() + 2.0 + this.random.nextDouble() * 3.0,
                    this.getZ() + (this.random.nextDouble() - 0.5) * 2.0, 0.0, 0.02, 0.0);
        }
    }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand, net.minecraft.world.phys.Vec3 location) {
        if (this.level() instanceof ServerLevel level) {
            TsunamiData d = TsunamiData.get(level.getServer());
            Component shield = Component.translatable(d.has(Upgrade.SCUDO) ? "tsunami.reactor.shield_on" : "tsunami.reactor.shield_off");
            player.sendOverlayMessage(Component.translatable("tsunami.reactor.status", Math.round(d.integrity), shield).withStyle(ChatFormatting.AQUA));
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        return false;
    }

    @Override
    public boolean isPickable() {
        return true;
    }

    @Override
    public boolean canBeCollidedWith(Entity other) {
        return true;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
    }
}
