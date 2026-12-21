package com.claudetto.body;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Predicate;

/**
 * The actions he can do, from words to tasks. Used by the brain's tools and by /claudetto fai, so both behave
 * the same. Every method returns a task to start, or the reason why not (in Italian, for the brain or the chat).
 */
public final class Actions {
    private Actions() {}

    public record Result(@Nullable Task task, String message) {
        static Result ok(Task t) {
            return new Result(t, t.describe());
        }

        static Result no(String why) {
            return new Result(null, why);
        }
    }

    public static @Nullable ServerPlayer player(ServerPlayer bot, String name) {
        if (name == null) return null;
        String n = name.trim();
        for (ServerPlayer p : bot.level().getServer().getPlayerList().getPlayers()) {
            if (p != bot && p.getPlainTextName().equalsIgnoreCase(n)) return p;
        }
        // A part of the name is enough ("red" for RedDrag0n_), if only one player matches
        ServerPlayer only = null;
        for (ServerPlayer p : bot.level().getServer().getPlayerList().getPlayers()) {
            if (p != bot && p.getPlainTextName().toLowerCase(Locale.ROOT).contains(n.toLowerCase(Locale.ROOT))) {
                if (only != null) return null;
                only = p;
            }
        }
        return only;
    }

    public static Result follow(ServerPlayer bot, String who, double distance) {
        ServerPlayer p = player(bot, who);
        if (p == null) return Result.no("Non c'è nessun giocatore che si chiama " + who + ".");
        return Result.ok(new FollowTask(p.getUUID(), p.getPlainTextName(), distance <= 0 ? 3 : distance));
    }

    public static Result goTo(ServerPlayer bot, int x, int y, int z) {
        return Result.ok(new GoToTask(new BlockPos(x, y, z), 1, x + " " + y + " " + z));
    }

    public static Result goToPlayer(ServerPlayer bot, String who) {
        ServerPlayer p = player(bot, who);
        if (p == null) return Result.no("Non c'è nessun giocatore che si chiama " + who + ".");
        return Result.ok(new GoToTask(p.blockPosition(), 2, p.getPlainTextName()));
    }

    public static Result gather(ServerPlayer bot, String what, int count) {
        Predicate<BlockState> blocks = Things.blocks(what);
        if (blocks == null) return Result.no("Non so cosa sia \"" + what + "\" (usa un id di Minecraft come oak_log, o legno, pietra, ferro...).");
        return Result.ok(new GatherTask(blocks, what, count <= 0 ? 8 : count));
    }

    public static Result fight(ServerPlayer bot, String what, int count) {
        String w = what == null ? "" : what.trim().toLowerCase(Locale.ROOT);
        if (w.isEmpty() || w.equals("mostri") || w.equals("mostro") || w.equals("monsters")) {
            return Result.ok(FightTask.monsters(count <= 0 ? 3 : count));
        }
        ServerPlayer p = player(bot, what);
        if (p != null) return Result.ok(FightTask.entity(p, p.getPlainTextName(), Math.max(1, Math.min(count <= 0 ? 1 : count, 5))));
        EntityType<?> type = Things.entity(w);
        if (type == null) return Result.no("Non so chi sia \"" + what + "\" (scrivi mostri, il nome di un giocatore o un mob come zombie, cow...).");
        return Result.ok(FightTask.kind(type, type.getDescription().getString(), count <= 0 ? 1 : count));
    }

    public static Result build(ServerPlayer bot, String shape, int size, String material) {
        BuildTask.Shape s = BuildTask.parse(shape);
        if (s == null) return Result.no("Forme che so fare: pilastro, muro, ponte, scala, casetta.");
        Predicate<ItemStack> mat = material == null || material.isBlank() || material.equalsIgnoreCase("qualsiasi")
                ? st -> true : Things.items(material);
        if (mat == null) return Result.no("Non so cosa sia il blocco \"" + material + "\".");
        String name = material == null || material.isBlank() ? "qualsiasi tipo" : material;
        return Result.ok(new BuildTask(s, bot, size <= 0 ? 5 : size, mat, name));
    }

    public static Result craft(ServerPlayer bot, String what, int count) {
        String w = what.trim().toLowerCase(java.util.Locale.ROOT);
        if (w.equals("assi") || w.equals("tavole") || w.equals("planks")) w = "oak_planks";
        Item item = Things.item(w);
        if (item == null) return Result.no("Non so cosa sia \"" + what + "\" (usa un id di Minecraft come crafting_table, stick, wooden_pickaxe...).");
        return Result.ok(new CraftTask(Things.woodVariants(item), what, count <= 0 ? 1 : count));
    }

    public static Result eat(ServerPlayer bot, @Nullable String what) {
        Predicate<ItemStack> food = what == null || what.isBlank() ? null : Things.items(what);
        return Result.ok(new EatTask(food));
    }

    public static Result give(ServerPlayer bot, String who, String what, int count) {
        return give(bot, who, what, count, false);
    }

    /** {@code later}: after another task of the same answer (craft, then give), so what he has now does not count yet. */
    public static Result give(ServerPlayer bot, String who, String what, int count, boolean later) {
        ServerPlayer p = player(bot, who);
        if (p == null) return Result.no("Non c'è nessun giocatore che si chiama " + who + ".");
        Predicate<ItemStack> items = Things.items(what);
        if (items == null) return Result.no("Non so cosa sia \"" + what + "\".");
        if (!later && Body.count(bot, items) == 0) return Result.no("Non ho " + what + " nell'inventario.");
        return Result.ok(new GiveTask(p.getUUID(), p.getPlainTextName(), items, what, count <= 0 ? 1 : count));
    }

    public static Result emote(ServerPlayer bot, String kind, @Nullable String at) {
        EmoteTask.Kind k = EmoteTask.parse(kind);
        if (k == null) return Result.no("Gesti che so fare: salta, accovacciati, gira, saluta, si, no, balla, guarda_su, inchino.");
        Player target = at == null || at.isBlank() ? null : player(bot, at);
        return Result.ok(new EmoteTask(k, target));
    }

    /**
     * Takes the others to a place (from "cerca", or coordinates): walks ahead and waits for them, and digs a staircase
     * when the place is under the ground and {@code dig} is true.
     */
    public static Result lead(ServerPlayer bot, @Nullable BlockPos target, String what, boolean dig, boolean wait) {
        if (target == null) return Result.no("Non so dove: prima cerca il posto con \"cerca\" (o dammi x, y, z).");
        double dx = target.getX() + 0.5 - bot.getX(), dz = target.getZ() + 0.5 - bot.getZ();
        double flat = Math.sqrt(dx * dx + dz * dz);
        if (flat > 1500) return Result.no("È troppo lontano per arrivarci a piedi (" + Math.round(flat) + " blocchi).");
        // Without a pickaxe it still starts: it only matters if the place is under the ground, and the task says so then
        return Result.ok(new LeadTask(target, what.isBlank() ? target.toShortString() : what, dig, wait));
    }

    public static Result collect(ServerPlayer bot) {
        return Result.ok(new CollectTask(10));
    }

    /** Puts an item in his hand (for example to show it, or to have a torch out). */
    public static String hold(ServerPlayer bot, String what) {
        Predicate<ItemStack> items = Things.items(what);
        if (items == null) return "Non so cosa sia \"" + what + "\".";
        return Body.hold(bot, items) ? "Adesso ho in mano " + bot.getMainHandItem().getHoverName().getString() + "."
                : "Non ho " + what + " nell'inventario.";
    }

    // ---- the small actions: with these the brain works things out by itself

    /** A direction in Italian or English (nord, sud, est, ovest, su/sopra, giu/sotto); null if empty or unknown. */
    public static net.minecraft.core.@Nullable Direction direction(@Nullable String word) {
        if (word == null) return null;
        return switch (word.trim().toLowerCase(Locale.ROOT)) {
            case "nord", "north", "n" -> net.minecraft.core.Direction.NORTH;
            case "sud", "south", "s" -> net.minecraft.core.Direction.SOUTH;
            case "est", "east", "e" -> net.minecraft.core.Direction.EAST;
            case "ovest", "west", "o", "w" -> net.minecraft.core.Direction.WEST;
            case "su", "sopra", "alto", "up", "top" -> net.minecraft.core.Direction.UP;
            case "giu", "giù", "sotto", "basso", "down", "bottom" -> net.minecraft.core.Direction.DOWN;
            default -> null;
        };
    }

    private static @Nullable String far(ServerPlayer bot, BlockPos pos) {
        if (Math.sqrt(bot.blockPosition().distSqr(pos)) > 64) return "È troppo lontano da te (" + Math.round(Math.sqrt(bot.blockPosition().distSqr(pos))) + " blocchi): vai prima più vicino.";
        return null;
    }

    public static Result breakAt(ServerPlayer bot, BlockPos pos, boolean collect) {
        String far = far(bot, pos);
        return far != null ? Result.no(far) : Result.ok(BlockTask.breakBlock(pos, collect));
    }

    public static Result placeAt(ServerPlayer bot, BlockPos pos, String what, String against, String facing) {
        String far = far(bot, pos);
        if (far != null) return Result.no(far);
        Predicate<ItemStack> items = Things.items(what);
        if (items == null) return Result.no("Non so cosa sia \"" + what + "\" (usa l'id: cobblestone, oak_planks, torch, crafting_table...).");
        if (Body.count(bot, items) == 0) return Result.no("Non ho " + what + " nell'inventario.");
        if (!against.isBlank() && direction(against) == null) return Result.no("Appoggio: sotto, sopra, nord, sud, est o ovest.");
        if (!facing.isBlank() && (direction(facing) == null || direction(facing).getAxis().isVertical())) return Result.no("Verso: nord, sud, est o ovest.");
        return Result.ok(BlockTask.place(pos, items, what, direction(against), direction(facing)));
    }

    public static Result useAt(ServerPlayer bot, BlockPos pos, String what, String face, boolean sneak) {
        String far = far(bot, pos);
        if (far != null) return Result.no(far);
        Predicate<ItemStack> items = null;
        if (what != null && !what.isBlank()) {
            items = Things.items(what);
            if (items == null) return Result.no("Non so cosa sia \"" + what + "\".");
            if (Body.count(bot, items) == 0) return Result.no("Non ho " + what + " nell'inventario.");
        }
        if (face != null && !face.isBlank() && direction(face) == null) return Result.no("Faccia: sopra, sotto, nord, sud, est o ovest.");
        return Result.ok(BlockTask.use(pos, items, what == null ? "" : what, direction(face), sneak));
    }

    public static Result containerAt(ServerPlayer bot, BlockPos pos, String action, String what, int count, boolean fuel) {
        String far = far(bot, pos);
        if (far != null) return Result.no(far);
        BlockTask.Box box = switch (action == null ? "" : action.trim().toLowerCase(Locale.ROOT)) {
            case "", "guarda", "apri", "vedi" -> BlockTask.Box.LOOK;
            case "prendi", "togli", "take" -> BlockTask.Box.TAKE;
            case "metti", "lascia", "put" -> BlockTask.Box.PUT;
            default -> null;
        };
        if (box == null) return Result.no("Azione: guarda, prendi o metti.");
        boolean all = what == null || what.isBlank() || what.equalsIgnoreCase("tutto");
        Predicate<ItemStack> items = all ? null : Things.items(what);
        if (!all && items == null) return Result.no("Non so cosa sia \"" + what + "\".");
        if (box == BlockTask.Box.PUT && items != null && Body.count(bot, items) == 0) return Result.no("Non ho " + what + " nell'inventario.");
        return Result.ok(BlockTask.container(pos, box, items, all ? "tutto" : what, count <= 0 ? 64 * 36 : count, fuel));
    }

    public static Result interactWith(ServerPlayer bot, String who, String what, boolean sneak) {
        if (who == null || who.isBlank()) return Result.no("Dimmi con chi (un giocatore, un nome o un tipo di creatura: cow, sheep, villager...).");
        EntityType<?> type = Things.entity(who);
        Predicate<ItemStack> items = null;
        if (what != null && !what.isBlank()) {
            items = Things.items(what);
            if (items == null) return Result.no("Non so cosa sia \"" + what + "\".");
            if (Body.count(bot, items) == 0) return Result.no("Non ho " + what + " nell'inventario.");
        }
        return Result.ok(EntityTask.interact(who, type, items, what == null ? "" : what, sneak));
    }

    /** A few hits on one creature or thing (not a fight to the death): also for what the mods take apart by hitting it. */
    public static Result hitEntity(ServerPlayer bot, String who, String what, int times, boolean sneak) {
        if (who == null || who.isBlank()) return Result.no("Dimmi chi o cosa colpire (un tipo, un nome o un giocatore).");
        EntityType<?> type = Things.entity(who);
        Predicate<ItemStack> items = null;
        if (what != null && !what.isBlank()) {
            items = Things.items(what);
            if (items == null) return Result.no("Non so cosa sia \"" + what + "\".");
            if (Body.count(bot, items) == 0) return Result.no("Non ho " + what + " nell'inventario.");
        }
        return Result.ok(EntityTask.hit(who, type, items, what == null ? "" : what, times <= 0 ? 1 : times, sneak));
    }

    /** The item used in the air (a right-click not on a block): thrown, shot, drunk, blown, a mod's gadget... */
    public static Result useItem(ServerPlayer bot, String what, String who, net.minecraft.world.phys.@Nullable Vec3 point, double seconds, boolean sneak) {
        Predicate<ItemStack> items;
        String name = what == null ? "" : what.trim();
        if (name.isEmpty() || name.equalsIgnoreCase("mano")) {
            ItemStack held = bot.getMainHandItem();
            if (held.isEmpty()) return Result.no("Non ho niente in mano: dimmi quale oggetto usare.");
            net.minecraft.world.item.Item it = held.getItem();
            items = s -> s.is(it);
            name = Things.id(held);
        } else {
            items = Things.items(name);
            if (items == null) return Result.no("Non so cosa sia \"" + name + "\".");
            if (Body.count(bot, items) == 0) return Result.no("Non ho " + name + " nell'inventario.");
        }
        EntityType<?> type = who == null || who.isBlank() ? null : Things.entity(who);
        return Result.ok(new UseItemTask(items, name, who == null ? "" : who, type, point, seconds, sneak));
    }

    public static Result tradeWith(ServerPlayer bot, String who, int offer, int times) {
        String w = who == null || who.isBlank() ? "villager" : who;
        EntityType<?> type = Things.entity(w);
        if (offer <= 0) return Result.no("Dimmi il numero dell'offerta (le vedi con \"creature\" vicino al villager).");
        return Result.ok(EntityTask.trade(w, type, offer, times <= 0 ? 1 : times));
    }

    public static Result throwItems(ServerPlayer bot, String what, int count, @Nullable BlockPos at) {
        Predicate<ItemStack> items = Things.items(what);
        if (items == null) return Result.no("Non so cosa sia \"" + what + "\".");
        if (Body.count(bot, items) == 0) return Result.no("Non ho " + what + " nell'inventario.");
        if (at != null) {
            String far = far(bot, at);
            if (far != null) return Result.no(far);
        }
        return Result.ok(new DropTask(items, what, count <= 0 ? 1 : count, at));
    }

    public static Result waitFor(int seconds) {
        return Result.ok(new WaitTask(seconds));
    }

    /**
     * A building drawn by the brain: layers from the bottom up, each a list of rows from north to south, each row a
     * character per block from west to east, starting at the north-west bottom corner {@code origin}; the legend says
     * which block every character is ('.' or a space: leave it as it is, '_': empty it).
     */
    public static Result blueprint(ServerPlayer bot, BlockPos origin, List<List<String>> layers, Map<String, String> legend, String name) {
        String far = far(bot, origin);
        if (far != null) return Result.no(far);
        if (layers.isEmpty()) return Result.no("Il disegno è vuoto: dammi almeno uno strato.");
        if (layers.size() > 24) return Result.no("Al massimo 24 strati.");
        Map<Character, net.minecraft.world.level.block.Block> blocks = new java.util.HashMap<>();
        for (Map.Entry<String, String> e : legend.entrySet()) {
            if (e.getKey().length() != 1) return Result.no("Nella legenda ogni chiave è un carattere solo (\"" + e.getKey() + "\" non va).");
            char ch = e.getKey().charAt(0);
            if (ch == '.' || ch == ' ' || ch == '_') continue;
            Item it = Things.item(e.getValue());
            if (it == null || !(it instanceof net.minecraft.world.item.BlockItem bi)) {
                return Result.no("\"" + e.getValue() + "\" (per '" + ch + "') non è un blocco che si può mettere: usa l'id di un blocco (cobblestone, oak_planks, glass...).");
            }
            blocks.put(ch, bi.getBlock());
        }
        List<BlueprintTask.Cell> cells = new java.util.ArrayList<>();
        for (int ly = 0; ly < layers.size(); ly++) {
            List<String> rows = layers.get(ly);
            if (rows.size() > 32) return Result.no("Al massimo 32 righe per strato.");
            for (int rz = 0; rz < rows.size(); rz++) {
                String row = rows.get(rz);
                if (row.length() > 32) return Result.no("Al massimo 32 caratteri per riga.");
                for (int cx = 0; cx < row.length(); cx++) {
                    char ch = row.charAt(cx);
                    if (ch == '.' || ch == ' ') continue;
                    BlockPos pos = origin.offset(cx, ly, rz);
                    if (ch == '_') {
                        cells.add(new BlueprintTask.Cell(pos, null));
                        continue;
                    }
                    var block = blocks.get(ch);
                    if (block == null) return Result.no("Il carattere '" + ch + "' (strato " + (ly + 1) + ", riga " + (rz + 1) + ") non è nella legenda.");
                    cells.add(new BlueprintTask.Cell(pos, block));
                }
            }
        }
        if (cells.isEmpty()) return Result.no("Il disegno non ha blocchi da mettere né da togliere.");
        if (cells.size() > 1024) return Result.no("Troppi blocchi (" + cells.size() + "): al massimo 1024 alla volta, fallo a pezzi.");
        return Result.ok(new BlueprintTask(name == null || name.isBlank() ? "il progetto" : name, cells));
    }

    public static @Nullable Entity nearestOf(ServerPlayer bot, EntityType<?> type, double range) {
        return bot.level().getEntitiesOfClass(Entity.class, bot.getBoundingBox().inflate(range), e -> e.getType() == type)
                .stream().min(java.util.Comparator.comparingDouble(e -> e.distanceToSqr(bot))).orElse(null);
    }
}
