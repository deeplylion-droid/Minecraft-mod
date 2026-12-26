package com.troll.creature;

import com.troll.data.ModData;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** The creature's body in numbers, the same on both sides: hitbox, eyes, where the mouth is. */
public final class CreatureBody {
    private CreatureBody() {
    }

    /** The shark's hitbox for its length (the tail and the snout stick out of it). */
    private static final float WIDE = 0.34F;
    private static final float TALL = 0.29F;
    private static final float WIDEST = 3.0F;

    public static boolean is(Entity e) {
        return e instanceof Player && e.hasAttached(ModData.CREATURE);
    }

    public static CreatureFile.Stage stage(Entity e) {
        Creature c = e.getAttached(ModData.CREATURE);
        return CreatureFile.of(e.level()).stage(c == null ? 0 : c.stage());
    }

    public static EntityDimensions dimensions(CreatureFile f, float length) {
        EntityType<?> type = f.lookType();
        if (type == null) {
            float w = Mth.clamp(length * WIDE, 0.45F, WIDEST);
            float h = Mth.clamp(length * TALL, 0.4F, WIDEST);
            return EntityDimensions.scalable(w, h).withEyeHeight(h * 0.64F);
        }
        EntityDimensions d = type.getDimensions();
        float s = scale(f, length);
        return EntityDimensions.scalable(Math.min(d.width() * s, 4.0F), Math.min(d.height() * s, 6.0F)).withEyeHeight(Math.min(d.eyeHeight() * s, 5.6F));
    }

    /** How many times bigger than itself another animal is drawn to be this long. */
    public static float scale(CreatureFile f, float length) {
        EntityType<?> type = f.lookType();
        if (type == null) {
            return 1.0F;
        }
        EntityDimensions d = type.getDimensions();
        // animals are longer than their hitbox is wide
        return length / Math.max(0.2F, Math.max(d.width() * 1.5F, d.height()));
    }

    /** The middle of the body. */
    public static Vec3 middle(Entity e) {
        return e.position().add(0.0, e.getBbHeight() * 0.5, 0.0);
    }

    /** Where the mouth is: ahead of the middle, where it is looking. */
    public static Vec3 mouth(Entity e) {
        return middle(e).add(e.getLookAngle().scale(stage(e).length() * 0.42F));
    }

    /** Does it swim by itself here (a water animal in the water)? */
    public static boolean swims(Entity e) {
        return e.isInWater() && CreatureFile.of(e.level()).water;
    }
}
