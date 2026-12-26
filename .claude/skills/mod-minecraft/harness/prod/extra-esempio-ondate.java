package ctest;

import com.ondate.client.ClientGame;
import com.ondate.client.abyss.AbyssClient;
import com.ondate.entity.DeepCreature;
import com.ondate.net.Net;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** Commands of the test mod for the mod "Ondate": the dive as this client sees it, the cracks, the holes, the monsters. */
final class Extra {
    private Extra() {
    }

    static boolean run(Minecraft mc, String[] w, String line) {
        switch (w[0]) {
            case "abyss" -> {
                Net.AbyssState s = AbyssClient.state();
                Net.GameState g = ClientGame.state();
                if (s == null) {
                    CTest.log("abyss none");
                    return true;
                }
                Vec3 p = mc.player.position();
                CTest.log(String.format(Locale.ROOT, "abyss %s stop %d/%d depth %.0f left %.0f air %.0f leak %s closed %s cells %d water %.2f cracks %d holes %d mobs %d alive %d/%d you %d sea %s fps %d at %.2f %.2f %.2f inwater %s hp %.1f origin %s",
                        AbyssClient.phase(), s.stop() + 1, s.names().size(), AbyssClient.depth(0.0F), AbyssClient.remaining(0.0F) / 20.0F, AbyssClient.air(0.0F) / 20.0F, s.leaking(), s.closed(), s.cells(), s.water(),
                        AbyssClient.CRACKS.size(), AbyssClient.HOLES.size(), g == null ? -1 : g.left(), s.alive(), s.members(), s.you(), AbyssClient.inSea(), mc.getFps(), p.x, p.y, p.z,
                        mc.player.isInWater(), mc.player.getHealth(), s.origin().toShortString().replace(" ", "")));
                return true;
            }
            case "cracks" -> {
                StringBuilder sb = new StringBuilder("cracks");
                AbyssClient.CRACKS.forEach((pos, c) -> sb.append(String.format(Locale.ROOT, " %s=%.2f", pos.toShortString().replace(" ", ""), c.progress)));
                sb.append(" holes");
                AbyssClient.HOLES.forEach(h -> sb.append(' ').append(h.pos().toShortString().replace(" ", "")).append('>').append(h.into()));
                CTest.log(sb.toString());
                return true;
            }
            case "facecrack", "facehole" -> {
                BlockPos best = null;
                double bestD = Double.MAX_VALUE;
                Vec3 eye = mc.player.getEyePosition();
                for (BlockPos p : w[0].equals("facecrack") ? AbyssClient.CRACKS.keySet() : AbyssClient.HOLES.stream().map(AbyssClient.Hole::pos).toList()) {
                    double d = eye.distanceToSqr(Vec3.atCenterOf(p));
                    if (d < bestD) {
                        bestD = d;
                        best = p;
                    }
                }
                if (best != null) {
                    turn(mc, Vec3.atCenterOf(best));
                }
                CTest.log(w[0] + " " + (best == null ? "none" : best.toShortString() + String.format(Locale.ROOT, " dist %.2f", Math.sqrt(bestD))));
                return true;
            }
            case "facemon" -> {
                Entity best = null;
                double bestD = Double.MAX_VALUE;
                for (Entity e : mc.level.entitiesForRendering()) {
                    if (e instanceof Mob m && m.isAlive() && (w.length < 2 || e.getType().toString().contains(w[1])) && mc.player.distanceToSqr(e) < bestD) {
                        bestD = mc.player.distanceToSqr(e);
                        best = e;
                    }
                }
                if (best != null) {
                    turn(mc, best.getBoundingBox().getCenter());
                }
                CTest.log("facemon " + (best == null ? "none" : best.getType() + String.format(Locale.ROOT, " dist %.1f", Math.sqrt(bestD))));
                return true;
            }
            case "mobs" -> {
                StringBuilder sb = new StringBuilder("mobs");
                for (Entity e : mc.level.entitiesForRendering()) {
                    if (e instanceof LivingEntity l && !(e instanceof Player)) {
                        sb.append(String.format(Locale.ROOT, " %s hp %.0f act %s at %.1f %.1f %.1f dist %.1f scale %.1f;", e.getType().toString().replace("entity.", ""), l.getHealth(),
                                e instanceof DeepCreature d ? d.action() + "@" + (int) d.actionAge(0.0F) : "-", e.getX(), e.getY(), e.getZ(), e.distanceTo(mc.player), l.getScale()));
                    }
                }
                CTest.log(sb.toString());
                return true;
            }
            default -> {
                return false;
            }
        }
    }

    private static void turn(Minecraft mc, Vec3 at) {
        Vec3 d = at.subtract(mc.player.getEyePosition());
        float yaw = (float) (Math.atan2(d.z, d.x) * 57.29577951308232) - 90.0F;
        float pitch = (float) -(Math.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z)) * 57.29577951308232);
        mc.player.setYRot(yaw);
        mc.player.setXRot(pitch);
        mc.player.yRotO = yaw;
        mc.player.xRotO = pitch;
        mc.player.setYHeadRot(yaw);
    }
}
