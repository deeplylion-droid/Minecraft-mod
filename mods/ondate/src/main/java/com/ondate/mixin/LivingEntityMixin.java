package com.ondate.mixin;

import com.ondate.ai.Horde;
import com.ondate.ai.Raider;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * Two limits on the damage. A boss with more life than Minecraft allows (1024) takes proportionally less damage.
 * The explosion of a creature of the waves (a creeper) never takes more than {@link #MAX_BLAST} from a player at
 * once: whoever dies watches until the end, and a creeper at point blank would kill a player with full life.
 */
@Mixin(LivingEntity.class)
abstract class LivingEntityMixin {
    private static final float MAX_BLAST = 18.0F;

    @ModifyVariable(method = "hurtServer", at = @At("HEAD"), argsOnly = true)
    private float ondate$limits(float damage, ServerLevel level, DamageSource source, float original) {
        LivingEntity self = (LivingEntity) (Object) this;
        Raider r = Horde.get(self);
        if (r != null && r.info.toughness() > 0.0F && r.info.toughness() < 1.0F) {
            return damage * r.info.toughness();
        }
        if (self instanceof Player && damage > MAX_BLAST && source.is(DamageTypeTags.IS_EXPLOSION)) {
            Entity by = source.getEntity() != null ? source.getEntity() : source.getDirectEntity();
            if (by != null && Horde.isRaider(by)) {
                return MAX_BLAST;
            }
        }
        return damage;
    }
}
