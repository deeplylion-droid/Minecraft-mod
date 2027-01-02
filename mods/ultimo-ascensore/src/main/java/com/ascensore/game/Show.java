package com.ascensore.game;

import com.ascensore.ModEntities;
import com.ascensore.lift.Layout;
import com.ascensore.people.Kind;
import com.ascensore.people.Persona;
import com.ascensore.people.Skins;
import com.ascensore.world.Corridor;
import com.ascensore.world.Theme;
import com.ascensore.world.Tower;
import java.util.List;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.phys.AABB;
import org.jspecify.annotations.Nullable;

/** One monster in the light of the hall, doing one thing over and over: to look at it with no lift running (/ascensore prova mostra). */
public final class Show {
    private Show() {
    }

    private static final double FAR = 20.0;
    private static @Nullable Persona body;
    private static boolean lit;

    public static void init() {
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (body == null) {
                return;
            }
            if (body.isRemoved() || Run.get() != null) {
                body.discard();
                body = null;
                lit = false;
                return;
            }
            Kind k = Kind.byId(body.kind());
            if (k != null && (body.act() == Persona.RUSH || body.act() == Persona.CREEP)) {
                double z = body.getZ() - k.speed() / 20.0;
                body.setPos(body.getX(), body.getY(), z < 3.0 ? FAR : z);
            }
        });
    }

    /** An error in Italian, or null. */
    public static @Nullable String start(ServerLevel level, String kind, int act) {
        if (Run.get() != null) {
            return "Prima ferma l'ascensore: /ascensore ferma";
        }
        if (!lit) {
            lit = true;
            Tower.force(level, true);
            Tower.cabin(level);
            Corridor.applyAll(level, Corridor.paint(Theme.HALL, 1L, 0.0));
        }
        for (Persona p : level.getEntitiesOfClass(Persona.class, new AABB(-20.0, 50.0, -20.0, 20.0, 90.0, 70.0))) {
            p.discard();
        }
        Persona p = ModEntities.PERSONA.create(level, EntitySpawnReason.COMMAND);
        if (p == null) {
            return "Non riesco a crearlo.";
        }
        List<String> faces = Skins.bag(RandomSource.create());
        p.who(kind, faces.isEmpty() ? "" : faces.getFirst(), 0);
        boolean runs = act == Persona.RUSH || act == Persona.CREEP;
        boolean hangs = p.hangs();
        p.setPos(Layout.MID, Layout.FLOOR + (hangs ? 4.0 : 0.0), runs ? FAR : 8.0);
        p.setYRot(180.0F);
        p.act(act);
        level.addFreshEntity(p);
        body = p;
        return null;
    }
}
