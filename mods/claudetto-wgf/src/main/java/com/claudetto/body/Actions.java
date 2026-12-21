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

import java.util.Locale;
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

    public static @Nullable Entity nearestOf(ServerPlayer bot, EntityType<?> type, double range) {
        return bot.level().getEntitiesOfClass(Entity.class, bot.getBoundingBox().inflate(range), e -> e.getType() == type)
                .stream().min(java.util.Comparator.comparingDouble(e -> e.distanceToSqr(bot))).orElse(null);
    }
}
