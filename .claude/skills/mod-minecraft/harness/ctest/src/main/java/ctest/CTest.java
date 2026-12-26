package ctest;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Test driver for Minecraft 26.3 clients (test only, never shipped). It logs what the client sees,
 * with lines starting with "[ctest]" (screens and their buttons, chat, action bar, status), and runs
 * the requests a driver script writes into ftest_cmd.txt in the game directory, one per line:
 *
 *   cmd <command without />          run a command as this player
 *   look <yaw> <pitch>               turn the camera
 *   face <player>                    look at a player
 *   faceat <x> <y> <z>               look at a point
 *   facetype <text>                  look at the nearest entity whose type contains the text
 *   faceblock <text> [r] [part]      look at the nearest block whose id contains the text (part: top/low/high)
 *   findblock <text> [r]             log the blocks whose id contains the text
 *   orbit <player> <angle> <dist> <height>
 *                                    teleport (needs op) to dist blocks from the player, angle 0 =
 *                                    right behind them, and look at them
 *   cam fp|back|front                camera mode
 *   shot <name>                      screenshot (run/screenshots/<name>.png)
 *   burst <name> <count> <every>     screenshots every <every> ticks, exactly
 *   hud on|off                       F1
 *   screen                           describe the open screen and where its buttons are
 *   close                            close the open screen
 *   status                           one "st" line: position, speed, health, XP, effects, players
 *   ent <text>                       position, health (living ones) and size of every entity whose type contains the text
 *   track <ticks>                    log height and vertical speed every tick for a while
 *   particles                        how many particles there are
 *   join <address>                   (out of a world, after a disconnection) connect to a server again
 *
 * Add the commands your mod needs in run() (the mod's classes are on the classpath when the driver
 * is built with -PmodJar=...).
 */
public class CTest implements ClientModInitializer {
    private static final Path CMD = Path.of("ftest_cmd.txt");
    private String lastScreen = "";
    private int ticks;
    private int track;
    private final Map<Integer, String> planned = new HashMap<>();

    static void log(String message) {
        System.out.println("[ctest] " + message);
    }

    static void shot(Minecraft mc, String name) {
        Screenshot.grab(mc.gameDirectory, name + ".png", mc.gameRenderer.mainRenderTarget(), 1, c -> log("screenshot " + name));
    }

    private static Player find(Minecraft mc, String name) {
        for (Player p : mc.level.players()) {
            if (p.getGameProfile().name().equals(name)) {
                return p;
            }
        }
        return null;
    }

    private static void look(Minecraft mc, float yaw, float pitch) {
        mc.player.setYRot(yaw);
        mc.player.setXRot(pitch);
        mc.player.yRotO = yaw;
        mc.player.xRotO = pitch;
    }

    private static float[] angles(Vec3 from, Vec3 to) {
        Vec3 d = to.subtract(from);
        float yaw = (float) (Math.atan2(-d.x, d.z) * 180.0 / Math.PI);
        float pitch = (float) (-Math.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z)) * 180.0 / Math.PI);
        return new float[]{yaw, pitch};
    }

    private void describe(Minecraft mc, Screen screen) {
        StringBuilder sb = new StringBuilder("screen " + screen.getClass().getSimpleName() + " gui " + screen.width + "x" + screen.height
                + " scale " + mc.getWindow().getGuiScale());
        for (GuiEventListener l : screen.children()) {
            if (l instanceof AbstractWidget w) {
                sb.append(String.format(Locale.ROOT, " | button '%s' %d %d %d %d", w.getMessage().getString(), w.getX(), w.getY(), w.getWidth(), w.getHeight()));
            }
        }
        log(sb.toString());
    }

    private void run(Minecraft mc, String line) {
        line = line.trim();
        if (line.isEmpty()) {
            return;
        }
        log("do: " + line);
        String[] w = line.split(" ");
        try {
            switch (w[0]) {
                case "cmd" -> mc.player.connection.sendCommand(line.substring(4));
                case "look" -> look(mc, Float.parseFloat(w[1]), Float.parseFloat(w[2]));
                case "face" -> {
                    Player p = find(mc, w[1]);
                    if (p != null) {
                        float[] a = angles(mc.player.getEyePosition(), p.position().add(0, p.getBbHeight() * 0.6, 0));
                        look(mc, a[0], a[1]);
                    } else {
                        log("cannot see " + w[1]);
                    }
                }
                case "faceat" -> {
                    float[] a = angles(mc.player.getEyePosition(), new Vec3(Double.parseDouble(w[1]), Double.parseDouble(w[2]), Double.parseDouble(w[3])));
                    look(mc, a[0], a[1]);
                }
                case "faceblock" -> {
                    // faceblock <text> [radius] [part]: look at the nearest block whose id contains the text;
                    // part = "top" aims at the upper face, "low"/"high" at the lower or upper quarter of the block
                    int r = w.length > 2 ? Integer.parseInt(w[2]) : 12;
                    String part = w.length > 3 ? w[3] : "centre";
                    net.minecraft.core.BlockPos me = mc.player.blockPosition();
                    net.minecraft.core.BlockPos best = null;
                    double bestD = Double.MAX_VALUE;
                    for (net.minecraft.core.BlockPos q : net.minecraft.core.BlockPos.betweenClosed(me.offset(-r, -r, -r), me.offset(r, r, r))) {
                        String id = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(mc.level.getBlockState(q).getBlock()).toString();
                        if (id.contains(w[1])) {
                            double d = new Vec3(q.getX() + 0.5, q.getY() + 0.5, q.getZ() + 0.5).distanceToSqr(mc.player.getEyePosition());
                            if (d < bestD) {
                                bestD = d;
                                best = q.immutable();
                            }
                        }
                    }
                    if (best != null) {
                        // aim inside the block's real shape (a keypad is a small plate on one side of its cell)
                        net.minecraft.world.phys.shapes.VoxelShape shape = mc.level.getBlockState(best).getShape(mc.level, best);
                        net.minecraft.world.phys.AABB box = shape.isEmpty() ? new net.minecraft.world.phys.AABB(0, 0, 0, 1, 1, 1) : shape.bounds();
                        double y = switch (part) {
                            case "top" -> best.getY() + box.maxY;
                            case "low" -> best.getY() + box.minY + (box.maxY - box.minY) * 0.25;
                            case "high" -> best.getY() + box.minY + (box.maxY - box.minY) * 0.75;
                            default -> best.getY() + (box.minY + box.maxY) * 0.5;
                        };
                        double cx = best.getX() + (box.minX + box.maxX) * 0.5;
                        double cz = best.getZ() + (box.minZ + box.maxZ) * 0.5;
                        float[] a = angles(mc.player.getEyePosition(), new Vec3(cx, y, cz));
                        look(mc, a[0], a[1]);
                        log(String.format(Locale.ROOT, "faceblock %s at %d %d %d dist %.2f", w[1], best.getX(), best.getY(), best.getZ(), Math.sqrt(bestD)));
                    } else {
                        log("faceblock none " + w[1]);
                    }
                }
                case "findblock" -> {
                    // findblock <text> [radius]: log every block whose id contains the text (at most 40)
                    int r = w.length > 2 ? Integer.parseInt(w[2]) : 16;
                    net.minecraft.core.BlockPos me = mc.player.blockPosition();
                    int n = 0;
                    for (net.minecraft.core.BlockPos q : net.minecraft.core.BlockPos.betweenClosed(me.offset(-r, -r, -r), me.offset(r, r, r))) {
                        net.minecraft.world.level.block.state.BlockState st = mc.level.getBlockState(q);
                        String id = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(st.getBlock()).toString();
                        if (id.contains(w[1]) && n++ < 40) {
                            log(String.format(Locale.ROOT, "block %s at %d %d %d %s", id, q.getX(), q.getY(), q.getZ(), st));
                        }
                    }
                    log("findblock " + w[1] + " count " + n);
                }
                case "facetype" -> {
                    Entity best = null;
                    for (Entity e : mc.level.entitiesForRendering()) {
                        if (e.getType().toString().contains(w[1]) && (best == null || e.distanceTo(mc.player) < best.distanceTo(mc.player))) {
                            best = e;
                        }
                    }
                    if (best != null) {
                        float[] a = angles(mc.player.getEyePosition(), best.position().add(0, best.getBbHeight() * 0.5, 0));
                        look(mc, a[0], a[1]);
                        log("facing " + best.getType() + " at " + best.blockPosition());
                    } else {
                        log("no " + w[1]);
                    }
                }
                case "orbit" -> {
                    Player p = find(mc, w[1]);
                    if (p == null) {
                        log("cannot see " + w[1]);
                        break;
                    }
                    Vec3 c = p.position().add(0.0, 1.0, 0.0);
                    double angle = Math.toRadians(Double.parseDouble(w[2]));
                    Vec3 behind = Vec3.directionFromRotation(0.0F, p.yBodyRot).scale(-1.0);
                    Vec3 dir = new Vec3(behind.x * Math.cos(angle) - behind.z * Math.sin(angle), 0.0, behind.x * Math.sin(angle) + behind.z * Math.cos(angle));
                    Vec3 eye = c.add(dir.scale(Double.parseDouble(w[3]))).add(0.0, Double.parseDouble(w[4]), 0.0);
                    float[] a = angles(eye, c);
                    mc.player.connection.sendCommand(String.format(Locale.ROOT, "tp @s %.3f %.3f %.3f %.2f %.2f",
                            eye.x, eye.y - mc.player.getEyeHeight(), eye.z, a[0], a[1]));
                }
                case "orbitent" -> {
                    // orbitent <type> <angle> <distance> <height> [aim height]: around the nearest creature of that type, by its body
                    // (0 = behind it, 180 = in front), looking at the point [aim height] above its feet (default: half its height)
                    Entity best = null;
                    for (Entity e : mc.level.entitiesForRendering()) {
                        if (e != mc.player && e.getType().toString().contains(w[1]) && (best == null || e.distanceTo(mc.player) < best.distanceTo(mc.player))) {
                            best = e;
                        }
                    }
                    if (best == null) {
                        log("no " + w[1]);
                        break;
                    }
                    float body = best instanceof LivingEntity le ? le.yBodyRot : best.getYRot();
                    double aim = w.length > 5 ? Double.parseDouble(w[5]) : best.getBbHeight() * 0.5;
                    Vec3 c = best.position().add(0.0, aim, 0.0);
                    double angle = Math.toRadians(Double.parseDouble(w[2]));
                    Vec3 behind = Vec3.directionFromRotation(0.0F, body).scale(-1.0);
                    Vec3 dir = new Vec3(behind.x * Math.cos(angle) - behind.z * Math.sin(angle), 0.0, behind.x * Math.sin(angle) + behind.z * Math.cos(angle));
                    Vec3 eye = c.add(dir.scale(Double.parseDouble(w[3]))).add(0.0, Double.parseDouble(w[4]), 0.0);
                    float[] a = angles(eye, c);
                    mc.player.connection.sendCommand(String.format(Locale.ROOT, "tp @s %.3f %.3f %.3f %.2f %.2f",
                            eye.x, eye.y - mc.player.getEyeHeight(), eye.z, a[0], a[1]));
                    log(String.format(Locale.ROOT, "orbiting %s (body %.1f) from %.1f %.1f %.1f", best.getType(), body, eye.x, eye.y, eye.z));
                }
                case "cam" -> mc.options.setCameraType(switch (w[1]) {
                    case "front" -> CameraType.THIRD_PERSON_FRONT;
                    case "back" -> CameraType.THIRD_PERSON_BACK;
                    default -> CameraType.FIRST_PERSON;
                });
                case "shot" -> shot(mc, w[1]);
                case "burst" -> {
                    int count = Integer.parseInt(w[2]);
                    int every = Integer.parseInt(w[3]);
                    for (int i = 0; i < count; i++) {
                        this.planned.put(this.ticks + 1 + i * every, w[1] + "_" + String.format(Locale.ROOT, "%02d", i + 1));
                    }
                }
                case "hud" -> {
                    if (mc.gui.hud.isHidden() != w[1].equals("off")) {
                        mc.gui.hud.toggle();
                    }
                }
                case "screen" -> {
                    if (mc.gui.screen() != null) {
                        this.describe(mc, mc.gui.screen());
                    } else {
                        log("screen none");
                    }
                }
                case "close" -> mc.gui.setScreen(null);
                case "status" -> this.status(mc);
                case "ent" -> {
                    for (Entity e : mc.level.entitiesForRendering()) {
                        if (e.getType().toString().contains(w[1])) {
                            String hp = e instanceof LivingEntity le ? String.format(Locale.ROOT, "%.2f", le.getHealth()) : "-";
                            log(String.format(Locale.ROOT, "ent %s id %d at %.2f %.2f %.2f dist %.2f hp %s alive %s size %.2f height %.2f name %s", e.getType(), e.getId(),
                                    e.getX(), e.getY(), e.getZ(), e.distanceTo(mc.player), hp, e.isAlive(), e.getBbWidth(), e.getBbHeight(),
                                    e.hasCustomName() ? e.getCustomName().getString().replace(' ', '_') : "-"));
                        }
                    }
                }
                case "track" -> this.track = Integer.parseInt(w[1]);
                case "particles" -> log("particles " + mc.particleEngine.countParticles());
                case "heights" -> {
                    // heights <radius> <step>: how flat the ground is around the player (loaded chunks only);
                    // percentiles, so a tree or two does not count
                    int r = Integer.parseInt(w[1]);
                    int step = Integer.parseInt(w[2]);
                    int px = net.minecraft.util.Mth.floor(mc.player.getX());
                    int pz = net.minecraft.util.Mth.floor(mc.player.getZ());
                    java.util.List<Integer> hs = new java.util.ArrayList<>();
                    int wet = 0;
                    for (int dx = -r; dx <= r; dx += step) {
                        for (int dz = -r; dz <= r; dz += step) {
                            int x = px + dx;
                            int z = pz + dz;
                            if (!mc.level.hasChunk(x >> 4, z >> 4)) {
                                continue;
                            }
                            int h = mc.level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, x, z);
                            if (!mc.level.getFluidState(new net.minecraft.core.BlockPos(x, h - 1, z)).isEmpty()) {
                                wet++;
                            }
                            hs.add(h);
                        }
                    }
                    java.util.Collections.sort(hs);
                    int n = hs.size();
                    if (n == 0) {
                        log("heights at " + px + " " + pz + " none");
                        break;
                    }
                    log(String.format(Locale.ROOT, "heights at %d %d p10 %d p50 %d p90 %d n %d wet %d", px, pz, hs.get(n / 10), hs.get(n / 2),
                            hs.get(Math.min(n - 1, n * 9 / 10)), n, wet));
                }
                case "clearchat" -> mc.gui.hud.getChat().clearMessages(false);
                case "items" -> {
                    // items [text]: what is in the inventory (slot, id, count)
                    StringBuilder sb = new StringBuilder("items");
                    for (int i = 0; i < mc.player.getInventory().getContainerSize(); i++) {
                        net.minecraft.world.item.ItemStack st = mc.player.getInventory().getItem(i);
                        String id = st.isEmpty() ? "" : net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(st.getItem()).toString();
                        if (!st.isEmpty() && (w.length < 2 || id.contains(w[1]))) {
                            sb.append(" | ").append(i).append(' ').append(id).append(" x").append(st.getCount());
                        }
                    }
                    log(sb.toString());
                }
                default -> {
                    if (!Extra.run(mc, w, line)) {
                        log("unknown: " + line);
                    }
                }
            }
        } catch (Exception e) {
            log("failed: " + line + " " + e);
        }
    }

    private void status(Minecraft mc) {
        StringBuilder sb = new StringBuilder(String.format(Locale.ROOT, "st pos %.2f %.2f %.2f vel %.3f %.3f %.3f ground %s hp %.2f xp %d",
                mc.player.getX(), mc.player.getY(), mc.player.getZ(), mc.player.getDeltaMovement().x, mc.player.getDeltaMovement().y,
                mc.player.getDeltaMovement().z, mc.player.onGround(), mc.player.getHealth(), mc.player.experienceLevel));
        mc.player.getActiveEffects().forEach(e -> sb.append(" effect ").append(e.getEffect().getRegisteredName()));
        int remotes = 0;
        for (int i = 0; i < mc.player.getInventory().getContainerSize(); i++) {
            net.minecraft.world.item.ItemStack st = mc.player.getInventory().getItem(i);
            if (!st.isEmpty() && net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(st.getItem()).getPath().equals("telecomando")) {
                remotes += st.getCount();
            }
        }
        sb.append(" remote ").append(remotes).append(" mode ").append(mc.gameMode == null ? "?" : mc.gameMode.getPlayerMode().getName());
        for (Player p : mc.level.players()) {
            sb.append(String.format(Locale.ROOT, " | %s hp %.1f at %.1f %.1f %.1f", p.getGameProfile().name(), p.getHealth(), p.getX(), p.getY(), p.getZ()));
        }
        log(sb.toString());
    }

    @Override
    public void onInitializeClient() {
        log("loaded");
        // chat and action bar: command results, death messages, the mod's own messages
        ClientReceiveMessageEvents.GAME.register((message, overlay) -> log((overlay ? "overlay " : "chat ") + message.getString()));
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            Screen screen = mc.gui.screen();
            String name = screen == null ? "none" : screen.getClass().getSimpleName();
            if (!name.equals(this.lastScreen)) {
                this.lastScreen = name;
                if (screen != null) {
                    this.describe(mc, screen);
                } else {
                    log("screen none");
                }
            }
            if (mc.player == null || mc.level == null) {
                // out of a world (the server restarted): "join <address>" connects again
                if (Files.exists(CMD) && mc.gui.screen() != null && !(mc.gui.screen() instanceof net.minecraft.client.gui.screens.ConnectScreen)) {
                    try {
                        List<String> lines = Files.readAllLines(CMD);
                        if (!lines.isEmpty() && lines.get(0).startsWith("join ")) {
                            Files.delete(CMD);
                            String address = lines.get(0).substring(5).trim();
                            log("do: " + lines.get(0));
                            net.minecraft.client.gui.screens.ConnectScreen.startConnecting(mc.gui.screen(), mc,
                                    net.minecraft.client.multiplayer.resolver.ServerAddress.parseString(address),
                                    new net.minecraft.client.multiplayer.ServerData("test", address, net.minecraft.client.multiplayer.ServerData.Type.OTHER),
                                    false, null);
                        }
                    } catch (Exception e) {
                        log("join: " + e);
                    }
                }
                return;
            }
            // the window of a headless client never has the focus
            mc.options.pauseOnLostFocus = false;
            this.ticks++;
            String plannedShot = this.planned.remove(this.ticks);
            if (plannedShot != null) {
                shot(mc, plannedShot);
            }
            if (this.track > 0) {
                this.track--;
                log(String.format(Locale.ROOT, "track y %.3f vy %.3f ground %s", mc.player.getY(), mc.player.getDeltaMovement().y, mc.player.onGround()));
            }
            if (Files.exists(CMD)) {
                try {
                    List<String> lines = Files.readAllLines(CMD);
                    Files.delete(CMD);
                    for (String l : lines) {
                        this.run(mc, l);
                    }
                } catch (Exception e) {
                    log("cmd file: " + e);
                }
            }
        });
    }
}
