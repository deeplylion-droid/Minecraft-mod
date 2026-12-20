package com.claudetto.brain;

import com.claudetto.body.Body;
import com.claudetto.body.Task;
import com.claudetto.body.Things;
import com.claudetto.bot.Bots;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * What he "sees" of the game, as short Italian text: himself, his bag, the players, the creatures and the notable
 * blocks around him, with distances and directions from where he looks. Built on the server thread.
 */
final class GameState {
    private GameState() {}

    static String describe(ServerPlayer bot) {
        StringBuilder sb = new StringBuilder();
        ServerLevel level = (ServerLevel) bot.level();
        long day = level.getOverworldClockTime() % 24000;
        sb.append("Ora: ").append(dayTime(day)).append(" | meteo: ").append(level.isThundering() ? "temporale" : level.isRaining() ? "pioggia" : "sereno")
                .append(" | dimensione: ").append(level.dimension().identifier().getPath())
                .append(" | difficoltà: ").append(level.getDifficulty().getSerializedName()).append('\n');
        BlockPos pos = bot.blockPosition();
        sb.append("Tu: ").append(pos.getX()).append(' ').append(pos.getY()).append(' ').append(pos.getZ())
                .append(", guardi verso ").append(bot.getDirection().getName())
                .append(", vita ").append(half(bot.getHealth())).append('/').append(half(bot.getMaxHealth()))
                .append(", fame ").append(bot.getFoodData().getFoodLevel()).append("/20")
                .append(", armatura ").append(bot.getArmorValue())
                .append(", livello ").append(bot.experienceLevel);
        if (bot.isInWater()) sb.append(", sei in acqua");
        if (bot.isOnFire()) sb.append(", STAI BRUCIANDO");
        if (bot.getAirSupply() < bot.getMaxAirSupply() / 2) sb.append(", ti manca l'aria");
        sb.append('\n');
        ItemStack hand = bot.getMainHandItem();
        sb.append("In mano: ").append(hand.isEmpty() ? "niente" : name(hand)).append('\n');
        List<String> worn = new ArrayList<>();
        for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
            ItemStack s = bot.getItemBySlot(slot);
            if (!s.isEmpty()) worn.add(name(s));
        }
        if (!worn.isEmpty()) sb.append("Addosso: ").append(String.join(", ", worn)).append('\n');
        String effects = effects(bot);
        if (!effects.isEmpty()) sb.append("Effetti: ").append(effects).append('\n');
        Body body = Bots.body();
        Task task = body != null ? body.task() : null;
        sb.append("Stai facendo: ").append(task != null ? task.describe() : "niente").append('\n');
        sb.append("Inventario: ").append(inventory(bot, 24)).append('\n');

        // Players, nearest first
        List<ServerPlayer> players = new ArrayList<>(level.getServer().getPlayerList().getPlayers());
        players.removeIf(p -> p == bot || Bots.isBot(p) || p.isSpectator());
        players.sort(Comparator.comparingDouble(p -> p.level() == level ? p.distanceToSqr(bot) : Double.MAX_VALUE));
        if (players.isEmpty()) {
            sb.append("Giocatori: nessun altro in partita\n");
        } else {
            sb.append("Giocatori:\n");
            for (ServerPlayer p : players) {
                sb.append("- ").append(p.getPlainTextName());
                if (p.level() != level) {
                    sb.append(": in un'altra dimensione (").append(p.level().dimension().identifier().getPath()).append(")\n");
                    continue;
                }
                double d = p.distanceTo(bot);
                sb.append(": ").append(distance(d)).append(' ').append(direction(bot, p.position()))
                        .append(", vita ").append(half(p.getHealth())).append('/').append(half(p.getMaxHealth()));
                ItemStack ph = p.getMainHandItem();
                if (!ph.isEmpty()) sb.append(", in mano ").append(name(ph));
                if (p.isCrouching()) sb.append(", accovacciato");
                if (p.isSleeping()) sb.append(", dorme");
                if (d < 32 && looksAt(p, bot)) sb.append(", ti sta guardando");
                sb.append('\n');
            }
        }

        // Creatures within 20 blocks, grouped by kind
        Map<String, double[]> creatures = new LinkedHashMap<>();
        List<Entity> near = level.getEntities(bot, bot.getBoundingBox().inflate(20, 10, 20), e -> e instanceof LivingEntity && !(e instanceof Player) && e.isAlive());
        near.sort(Comparator.comparingDouble(e -> e.distanceToSqr(bot)));
        for (Entity e : near) {
            String kind = e.getType().getDescription().getString() + (e instanceof Enemy ? " (ostile)" : "");
            double[] c = creatures.computeIfAbsent(kind + "|" + direction(bot, e.position()), k -> new double[]{0, e.distanceTo(bot)});
            c[0]++;
        }
        if (!creatures.isEmpty()) {
            sb.append("Creature vicine: ");
            List<String> parts = new ArrayList<>();
            int n = 0;
            for (Map.Entry<String, double[]> en : creatures.entrySet()) {
                if (n++ >= 10) break;
                String[] kd = en.getKey().split("\\|");
                parts.add((int) en.getValue()[0] + " " + kd[0] + " " + distance(en.getValue()[1]) + " " + kd[1]);
            }
            sb.append(String.join("; ", parts)).append('\n');
        }
        long items = level.getEntitiesOfClass(ItemEntity.class, bot.getBoundingBox().inflate(8)).size();
        if (items > 0) sb.append("Oggetti per terra vicino: ").append(items).append('\n');
        String blocks = notableBlocks(level, bot, 12);
        if (!blocks.isEmpty()) sb.append("Blocchi vicini: ").append(blocks).append('\n');
        return sb.toString();
    }

    static String inventory(ServerPlayer bot, int max) {
        Map<String, Integer> counts = new LinkedHashMap<>();
        Inventory inv = bot.getInventory();
        for (int i = 0; i < 36; i++) {
            ItemStack s = inv.getItem(i);
            if (!s.isEmpty()) counts.merge(name(s), s.getCount(), Integer::sum);
        }
        ItemStack off = bot.getOffhandItem();
        if (!off.isEmpty()) counts.merge(name(off) + " (mano sinistra)", off.getCount(), Integer::sum);
        if (counts.isEmpty()) return "vuoto";
        List<String> parts = new ArrayList<>();
        for (Map.Entry<String, Integer> e : counts.entrySet()) {
            if (parts.size() >= max) {
                parts.add("e altro");
                break;
            }
            parts.add(e.getValue() + " " + e.getKey());
        }
        return String.join(", ", parts);
    }

    /** Item name the way he can use it in the tools: "Tronco di quercia [oak_log]". */
    static String name(ItemStack s) {
        String n = s.getHoverName().getString();
        return n + " [" + Things.id(s) + "]";
    }

    /** Ores, chests, beds, crafting tables, furnaces, water, lava, trees: the nearest of each, within r blocks. */
    static String notableBlocks(ServerLevel level, ServerPlayer bot, int r) {
        Map<String, BlockPos> nearest = new LinkedHashMap<>();
        Map<String, Double> best = new LinkedHashMap<>();
        BlockPos c = bot.blockPosition();
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        for (int dy = -6; dy <= 6; dy++) {
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    m.set(c.getX() + dx, c.getY() + dy, c.getZ() + dz);
                    BlockState s = level.getBlockState(m);
                    if (s.isAir()) continue;
                    String what = notable(s);
                    if (what == null) continue;
                    double d = dx * dx + dy * dy + dz * dz;
                    if (d < best.getOrDefault(what, Double.MAX_VALUE)) {
                        best.put(what, d);
                        nearest.put(what, m.immutable());
                    }
                }
            }
        }
        List<String> parts = new ArrayList<>();
        for (Map.Entry<String, BlockPos> e : nearest.entrySet()) {
            Vec3 at = Vec3.atCenterOf(e.getValue());
            parts.add(e.getKey() + " " + distance(Math.sqrt(best.get(e.getKey()))) + " " + direction(bot, at));
        }
        return String.join("; ", parts);
    }

    private static String notable(BlockState s) {
        if (s.is(BlockTags.LOGS)) return "alberi [" + BuiltInRegistries.BLOCK.getKey(s.getBlock()).getPath() + "]";
        if (s.is(net.minecraft.tags.BlockItemTags.COAL_ORES.block())) return "carbone";
        if (s.is(BlockTags.IRON_ORES)) return "ferro";
        if (s.is(BlockTags.COPPER_ORES)) return "rame";
        if (s.is(BlockTags.GOLD_ORES)) return "oro";
        if (s.is(net.minecraft.tags.BlockItemTags.DIAMOND_ORES.block())) return "DIAMANTI";
        if (s.is(net.minecraft.tags.BlockItemTags.REDSTONE_ORES.block())) return "redstone";
        if (s.is(net.minecraft.tags.BlockItemTags.LAPIS_ORES.block())) return "lapislazzuli";
        if (s.is(net.minecraft.tags.BlockItemTags.EMERALD_ORES.block())) return "smeraldi";
        if (s.is(Blocks.CHEST) || s.is(Blocks.BARREL) || s.is(Blocks.TRAPPED_CHEST)) return "baule";
        if (s.is(BlockTags.BEDS)) return "letto";
        if (s.is(Blocks.CRAFTING_TABLE)) return "banco da lavoro";
        if (s.is(Blocks.FURNACE) || s.is(Blocks.BLAST_FURNACE) || s.is(Blocks.SMOKER)) return "fornace";
        if (s.is(Blocks.LAVA)) return "LAVA";
        if (s.is(Blocks.WATER)) return "acqua";
        if (s.is(Blocks.NETHER_PORTAL)) return "portale del Nether";
        if (s.is(Blocks.END_PORTAL_FRAME)) return "portale dell'End";
        if (s.is(Blocks.SPAWNER)) return "generatore di mostri";
        return null;
    }

    static String effects(LivingEntity e) {
        List<String> parts = new ArrayList<>();
        e.getActiveEffects().forEach(fx -> parts.add(fx.getEffect().value().getDisplayName().getString()));
        return String.join(", ", parts);
    }

    static String distance(double d) {
        if (d < 2) return "accanto a te";
        return "a " + Math.round(d) + " blocchi";
    }

    /** davanti / dietro / a destra / a sinistra (and sopra / sotto) from where he is looking. */
    static String direction(ServerPlayer bot, Vec3 target) {
        Vec3 eye = bot.getEyePosition();
        double dx = target.x - eye.x, dz = target.z - eye.z, dy = target.y - bot.getY();
        float yaw = (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90f;
        float rel = Mth.wrapDegrees(yaw - bot.getYRot());
        String side = Math.abs(rel) < 45 ? "davanti" : Math.abs(rel) > 135 ? "dietro" : rel > 0 ? "a destra" : "a sinistra";
        if (dy > 3) side += ", sopra";
        else if (dy < -3) side += ", sotto";
        return "(" + side + ")";
    }

    private static boolean looksAt(Player p, Entity bot) {
        Vec3 look = p.getViewVector(1f);
        Vec3 to = bot.getEyePosition().subtract(p.getEyePosition()).normalize();
        return look.dot(to) > 0.97;
    }

    private static String dayTime(long t) {
        if (t < 1000) return "alba";
        if (t < 6000) return "mattina";
        if (t < 11000) return "pomeriggio";
        if (t < 13000) return "tramonto";
        if (t < 23000) return "notte";
        return "alba";
    }

    static String half(float health) {
        float h = Math.round(health * 2) / 2f;
        return h == Math.floor(h) ? String.valueOf((int) h) : String.format(Locale.ROOT, "%.1f", h);
    }
}
