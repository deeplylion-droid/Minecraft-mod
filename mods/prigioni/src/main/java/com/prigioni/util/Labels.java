package com.prigioni.util;

import com.mojang.math.Transformation;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * Floating names made of vanilla text displays (the name of each prison over its gate, the super criminals' names
 * over their cells, the prices on the market's pedestals). Each one has the tag of what it belongs to, so a
 * rebuild removes its own and puts the new ones.
 */
public final class Labels {
    private Labels() {
    }

    public static final String TAG = "prigioni_label";

    public static Display.TextDisplay put(ServerLevel level, Vec3 at, Component text, String group, float scale, int background) {
        Display.TextDisplay d = net.minecraft.world.entity.EntityTypes.TEXT_DISPLAY.create(level, EntitySpawnReason.COMMAND);
        if (d == null) {
            return null;
        }
        d.setPos(at.x, at.y, at.z);
        d.setText(text);
        d.setBillboardConstraints(Display.BillboardConstraints.CENTER);
        d.setBackgroundColor(background);
        d.setLineWidth(240);
        d.setFlags(Display.TextDisplay.FLAG_SHADOW);
        d.setViewRange(1.5F);
        d.setTransformation(new Transformation(new Vector3f(), null, new Vector3f(scale, scale, scale), null));
        d.addTag(TAG);
        d.addTag(TAG + ":" + group);
        level.addFreshEntity(d);
        return d;
    }

    /** Removes the labels of a group in an area. */
    public static void clear(ServerLevel level, AABB area, String group) {
        List<Entity> gone = new ArrayList<>();
        for (Display.TextDisplay d : level.getEntitiesOfClass(Display.TextDisplay.class, area, e -> e.entityTags().contains(TAG + ":" + group))) {
            gone.add(d);
        }
        gone.forEach(Entity::discard);
    }

    public static List<Display.TextDisplay> find(ServerLevel level, AABB area, String group) {
        return level.getEntitiesOfClass(Display.TextDisplay.class, area, e -> e.entityTags().contains(TAG + ":" + group));
    }
}
