package com.naufraghi.escape;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.naufraghi.entity.Pirate;
import com.naufraghi.entity.PirateCannon;
import com.naufraghi.layout.PirateLayout;
import com.naufraghi.layout.TempleLayout;
import com.naufraghi.layout.LighthouseLayout;
import com.naufraghi.layout.HideoutLayout;
import com.naufraghi.world.Islands;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** {@code /naufraghi pirati ...}, {@code /naufraghi fuga ...}, {@code /naufraghi tempio}: for the tests and the shooting. */
public final class EscapeCommands {
    private EscapeCommands() {
    }

    private static final String[] STEPS = {"bombola", "reliquia", "tesoro", "pirati", "scoglio", "elica", "carbone", "vapore", "faro", "parti"};

    public static void add(LiteralArgumentBuilder<CommandSourceStack> root) {
        root.then(Commands.literal("pirati")
                .executes(c -> say(c.getSource(), Pirates.status(c.getSource().getServer().overworld())))
                // the sails on the horizon now
                .then(Commands.literal("arrivo").executes(c -> {
                    ServerLevel level = c.getSource().getServer().overworld();
                    EscapeData d = EscapeData.get(level.getServer());
                    if (d.pirates >= Pirates.SAILING && d.pirates <= Pirates.GOING_DOWN) {
                        return fail(c.getSource(), "I pirati ci sono già: " + Pirates.status(level));
                    }
                    return Pirates.start(level, d) ? say(c.getSource(), "Vele nere all'orizzonte: " + Pirates.status(level))
                            : fail(c.getSource(), "Nessun posto dove gettare l'ancora vicino al campo");
                }))
                // tomorrow morning, as when the treasure is found
                .then(Commands.literal("domani").executes(c -> {
                    ServerLevel level = c.getSource().getServer().overworld();
                    Pirates.schedule(level, EscapeData.get(level.getServer()), 1);
                    return say(c.getSource(), "I pirati arrivano domani mattina");
                }))
                // straight to anchor (from the horizon)
                .then(Commands.literal("ancora").executes(c -> {
                    ServerLevel level = c.getSource().getServer().overworld();
                    EscapeData d = EscapeData.get(level.getServer());
                    if (d.pirates != Pirates.SAILING) {
                        return fail(c.getSource(), "Prima /naufraghi pirati arrivo");
                    }
                    d.pirateStart = level.getGameTime() - Pirates.SAIL_TICKS + 1;
                    d.setDirty();
                    return say(c.getSource(), "Gettano l'ancora appena i chunk sono caricati");
                }))
                // the captain falls (in 5 seconds the ship goes down)
                .then(Commands.literal("affonda").executes(c -> {
                    ServerLevel level = c.getSource().getServer().overworld();
                    EscapeData d = EscapeData.get(level.getServer());
                    if (d.pirates == Pirates.ANCHORED) {
                        Pirates.captainDied(level, d);
                    }
                    if (d.pirates != Pirates.SINKING) {
                        return fail(c.getSource(), "La nave pirata non è all'ancora");
                    }
                    d.fuseAt = level.getGameTime() + 100;
                    d.setDirty();
                    return say(c.getSource(), "La nave pirata va giù tra 5 secondi");
                }))
                // on board: on deck at the top of the ladder
                .then(Commands.literal("vai").executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    EscapeData d = EscapeData.get(c.getSource().getServer());
                    Vec3 at = Pirates.centre(d, PirateLayout.BOARDING[0]);
                    if (at == null || d.pirates != Pirates.ANCHORED && d.pirates != Pirates.SINKING && d.pirates != Pirates.SUNK) {
                        return fail(c.getSource(), "La nave pirata non c'è");
                    }
                    if (d.pirates == Pirates.SUNK) {
                        at = Pirates.centre(d, new int[]{(int) Pirates.MODEL_POINT[0], PirateLayout.WATERLINE + 4, PirateLayout.CENTRE_Z});
                    }
                    // the centre of a cell is at its floor: the feet go on the planks, not half a block into them
                    p.teleportTo(at.x, at.y + 0.02, at.z);
                    return 1;
                }))
                // a cell of the ship (for the tests): capitano, porta, barili, baule, campana, manifesto
                .then(Commands.literal("a").then(Commands.argument("posto", StringArgumentType.word())
                        .suggests((c, b) -> SharedSuggestionProvider.suggest(new String[]{"capitano", "porta", "barili", "baule", "campana", "manifesto",
                                "timone", "coffa"}, b))
                        .executes(c -> {
                            ServerPlayer p = c.getSource().getPlayerOrException();
                            EscapeData d = EscapeData.get(c.getSource().getServer());
                            int[] cell = switch (StringArgumentType.getString(c, "posto")) {
                                case "capitano" -> PirateLayout.CAPTAIN[0];
                                case "porta" -> new int[]{PirateLayout.POWDER_DOOR[0][0] + 1, PirateLayout.POWDER_DOOR[0][1], PirateLayout.POWDER_DOOR[0][2]};
                                case "barili" -> new int[]{PirateLayout.KEGS[0][0] + 1, PirateLayout.KEGS[0][1], PirateLayout.KEGS[0][2] + 1};
                                case "baule" -> new int[]{PirateLayout.CAPTAIN_CHEST[0][0] + 1, PirateLayout.CAPTAIN_CHEST[0][1], PirateLayout.CAPTAIN_CHEST[0][2] - 1};
                                case "campana" -> new int[]{PirateLayout.BELL[0][0] - 1, PirateLayout.BELL[0][1], PirateLayout.BELL[0][2]};
                                case "manifesto" -> new int[]{PirateLayout.POSTER_FRAME[0][0], PirateLayout.POSTER_FRAME[0][1] - 1, PirateLayout.POSTER_FRAME[0][2] + 2};
                                case "timone" -> new int[]{PirateLayout.HELM[0][0] - 1, PirateLayout.HELM[0][1], PirateLayout.HELM[0][2]};
                                case "coffa" -> PirateLayout.CROWS_NEST[0];
                                default -> null;
                            };
                            Vec3 at = cell == null ? null : Pirates.centre(d, cell);
                            if (at == null) {
                                return fail(c.getSource(), "Posto sconosciuto, o la nave pirata non c'è");
                            }
                            String posto = StringArgumentType.getString(c, "posto");
                            int[] look = switch (posto) {
                                case "porta" -> PirateLayout.POWDER_DOOR[0];
                                case "barili" -> PirateLayout.KEGS[0];
                                case "baule" -> PirateLayout.CAPTAIN_CHEST[0];
                                case "campana" -> PirateLayout.BELL[0];
                                case "manifesto" -> PirateLayout.POSTER_FRAME[0];
                                case "timone" -> PirateLayout.HELM[0];
                                default -> null;
                            };
                            Vec3 target = look == null ? null : Pirates.centre(d, look);
                            double[] s = target == null ? null : com.naufraghi.wreck.Wreck.standNear((ServerLevel) p.level(), BlockPos.containing(target));
                            if (s != null) {
                                p.teleportTo((ServerLevel) p.level(), s[0], s[1], s[2], java.util.Set.of(), (float) s[3], (float) s[4], true);
                                return say(c.getSource(), "Accanto a " + BlockPos.containing(target).toShortString() + ";" + com.naufraghi.wreck.Wreck.aimText(s));
                            }
                            p.teleportTo(at.x, at.y + 0.02, at.z);
                            return 1;
                        })))
                // where the places are (for the tests)
                .then(Commands.literal("dove").executes(c -> {
                    EscapeData d = EscapeData.get(c.getSource().getServer());
                    StringBuilder sb = new StringBuilder();
                    String[] names = {"porta", "barile", "barile", "baule"};
                    int[][] cells = {PirateLayout.POWDER_DOOR[0], PirateLayout.KEGS[0], PirateLayout.KEGS[1], PirateLayout.CAPTAIN_CHEST[0]};
                    for (int i = 0; i < cells.length; i++) {
                        Vec3 at = Pirates.centre(d, cells[i]);
                        if (at == null) {
                            return fail(c.getSource(), "La nave pirata non c'è");
                        }
                        BlockPos b = BlockPos.containing(at);
                        sb.append(names[i]).append(": ").append(b.getX()).append(" ").append(b.getY()).append(" ").append(b.getZ()).append("; ");
                    }
                    return say(c.getSource(), sb.toString().trim());
                }))
                // everything off (pirates, guns, the phase); the blocks stay as they are
                .then(Commands.literal("via").executes(c -> {
                    ServerLevel level = c.getSource().getServer().overworld();
                    EscapeData d = EscapeData.get(level.getServer());
                    AABB box = Pirates.box(d);
                    int n = 0;
                    if (box != null) {
                        for (Entity e : level.getEntities((Entity) null, box.inflate(16), e -> e instanceof Pirate || e instanceof PirateCannon)) {
                            e.discard();
                            n++;
                        }
                    }
                    // an anchored ship goes too, blocks and all (before, its hull stayed in the sea without anyone aboard)
                    if (box != null && Pirates.shipInWorld(d) && Pirates.origin(d) != null) {
                        for (Entity e : level.getEntities((Entity) null, box.inflate(4), e -> e instanceof net.minecraft.world.entity.decoration.ItemFrame)) {
                            e.discard();
                        }
                        Pirates.clearBlocks(level, Pirates.origin(d), Pirates.rotation(d));
                    }
                    d.pirates = Pirates.NONE;
                    d.captain = null;
                    d.crew.clear();
                    d.setDirty();
                    Pirates.send(level.getServer(), d);
                    int removed = n;
                    return say(c.getSource(), "Pirati tolti (" + removed + ")");
                })));
        root.then(Commands.literal("fuga")
                .executes(c -> status(c.getSource()))
                .then(Commands.literal("azzera").executes(c -> {
                    EscapeData d = EscapeData.get(c.getSource().getServer());
                    d.tank = d.relic = d.hideout = d.piratesBeaten = d.reef = d.blade = d.steam = d.departed = false;
                    d.coal = 0;
                    d.steamAt = EscapeData.NONE;
                    d.departedAt = EscapeData.NONE;
                    d.setDirty();
                    return say(c.getSource(), "Fuga azzerata");
                }))
                .then(Commands.argument("passo", StringArgumentType.word())
                        .suggests((c, b) -> SharedSuggestionProvider.suggest(STEPS, b))
                        .executes(c -> step(c.getSource(), StringArgumentType.getString(c, "passo")))));
        // the lighthouse: on its gallery, by the lamp, at the coal shed, at its door
        String noLight = "Il faro non c'è ancora (la sua isola non è costruita)";
        root.then(Commands.literal("faro")
                .executes(c -> building(c.getSource(), Islands.Kind.LIGHTHOUSE, LighthouseLayout.GALLERY[0], noLight))
                .then(Commands.literal("lampada").executes(c -> beside(c.getSource(), Islands.Kind.LIGHTHOUSE, LighthouseLayout.LAMP[0], noLight)))
                .then(Commands.literal("carbone").executes(c -> beside(c.getSource(), Islands.Kind.LIGHTHOUSE, LighthouseLayout.COAL_BARRELS[4], noLight)))
                .then(Commands.literal("porta").executes(c -> building(c.getSource(), Islands.Kind.LIGHTHOUSE,
                        new int[]{LighthouseLayout.DOOR[0][0], LighthouseLayout.DOOR[0][1], LighthouseLayout.DOOR[0][2] + 1}, noLight)))
                .then(Commands.literal("dove").executes(c -> {
                    where(c.getSource(), Islands.Kind.LIGHTHOUSE, "lampada", LighthouseLayout.LAMP);
                    where(c.getSource(), Islands.Kind.LIGHTHOUSE, "baule", LighthouseLayout.CHEST);
                    return where(c.getSource(), Islands.Kind.LIGHTHOUSE, "carbone", LighthouseLayout.COAL_BARRELS);
                })));
        // the pirates' hideout behind the waterfall
        String noHide = "Il covo non c'è ancora (la giungla non è costruita)";
        root.then(Commands.literal("covo")
                .executes(c -> building(c.getSource(), Islands.Kind.JUNGLE, HideoutLayout.INSIDE[0], noHide))
                .then(Commands.literal("tesoro").executes(c -> beside(c.getSource(), Islands.Kind.JUNGLE, HideoutLayout.TREASURE[0], noHide)))
                .then(Commands.literal("dove").executes(c -> {
                    where(c.getSource(), Islands.Kind.JUNGLE, "tesoro", HideoutLayout.TREASURE);
                    where(c.getSource(), Islands.Kind.JUNGLE, "ritratto", HideoutLayout.PORTRAIT_FRAME);
                    return where(c.getSource(), Islands.Kind.JUNGLE, "carta", HideoutLayout.MAP_FRAME);
                })));
        String noGraveyard = "Il cimitero di navi non c'è ancora";
        root.then(Commands.literal("cimitero")
                .then(Commands.literal("lama").executes(c -> beside(c.getSource(), Islands.Kind.GRAVEYARD,
                        com.naufraghi.layout.GraveyardLayout.STEAMER_BLADE[0], noGraveyard)))
                .then(Commands.literal("dove").executes(c -> where(c.getSource(), Islands.Kind.GRAVEYARD, "lama",
                        com.naufraghi.layout.GraveyardLayout.STEAMER_BLADE))));
        root.then(Commands.literal("tempio")
                .executes(c -> temple(c.getSource(), TempleLayout.ENTRY[0], 0.0))
                .then(Commands.literal("dove").executes(c -> {
                    where(c.getSource(), Islands.Kind.ATOLL, "nicchie", TempleLayout.SOCKETS);
                    where(c.getSource(), Islands.Kind.ATOLL, "porta", TempleLayout.SEAL[4]);
                    return where(c.getSource(), Islands.Kind.ATOLL, "altare", TempleLayout.PEDESTAL);
                }))
                .then(Commands.literal("nicchia").then(Commands.argument("n", com.mojang.brigadier.arguments.IntegerArgumentType.integer(1, 3))
                        .executes(c -> beside(c.getSource(), Islands.Kind.ATOLL,
                                TempleLayout.SOCKETS[com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(c, "n") - 1],
                                "Il tempio non c'è ancora (l'atollo non è costruito)"))))
                .then(Commands.literal("dentro").executes(c -> temple(c.getSource(), TempleLayout.RELIC_VIEW[0], 0.0)))
                .then(Commands.literal("sopra").executes(c -> temple(c.getSource(), TempleLayout.GUARD[0], 0.0))));
    }

    private static int building(CommandSourceStack source, Islands.Kind kind, int[] cell, String missing) {
        ServerPlayer p;
        try {
            p = source.getPlayerOrException();
        } catch (com.mojang.brigadier.exceptions.CommandSyntaxException e) {
            return 0;
        }
        BlockPos at = Islands.get(source.getServer()).building(kind, 0, cell[0], cell[1], cell[2]);
        if (at == null) {
            return fail(source, missing);
        }
        p.teleportTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
        return say(source, "Qui: " + at.toShortString());
    }

    /** Next to a cell of a building (a free place from which it can be clicked), looking at it. */
    private static int beside(CommandSourceStack source, Islands.Kind kind, int[] cell, String missing) {
        ServerPlayer p;
        try {
            p = source.getPlayerOrException();
        } catch (com.mojang.brigadier.exceptions.CommandSyntaxException e) {
            return 0;
        }
        BlockPos at = Islands.get(source.getServer()).building(kind, 0, cell[0], cell[1], cell[2]);
        if (at == null) {
            return fail(source, missing);
        }
        double[] s = com.naufraghi.wreck.Wreck.standNear((ServerLevel) p.level(), at);
        if (s == null) {
            return fail(source, "Nessun posto libero accanto a " + at.toShortString());
        }
        p.teleportTo((ServerLevel) p.level(), s[0], s[1], s[2], java.util.Set.of(), (float) s[3], (float) s[4], true);
        return say(source, "Accanto a " + at.toShortString() + ";" + com.naufraghi.wreck.Wreck.aimText(s));
    }

    /** Where a cell of a building is (for the tests: the coal barrels, the lamp, the treasure). */
    private static int where(CommandSourceStack source, Islands.Kind kind, String name, int[]... cells) {
        StringBuilder sb = new StringBuilder(name).append(":");
        for (int[] cell : cells) {
            BlockPos at = Islands.get(source.getServer()).building(kind, 0, cell[0], cell[1], cell[2]);
            if (at == null) {
                return fail(source, name + ": non c'è");
            }
            sb.append(" ").append(at.getX()).append(" ").append(at.getY()).append(" ").append(at.getZ()).append(";");
        }
        return say(source, sb.toString());
    }

    private static int temple(CommandSourceStack source, int[] cell, double up) {
        ServerPlayer p;
        try {
            p = source.getPlayerOrException();
        } catch (com.mojang.brigadier.exceptions.CommandSyntaxException e) {
            return 0;
        }
        BlockPos at = Islands.get(source.getServer()).building(Islands.Kind.ATOLL, 0, cell[0], cell[1], cell[2]);
        if (at == null) {
            return fail(source, "Il tempio non c'è ancora (l'atollo non è costruito)");
        }
        p.teleportTo(at.getX() + 0.5, at.getY() + up, at.getZ() + 0.5);
        return 1;
    }

    private static int step(CommandSourceStack source, String step) {
        ServerLevel level = source.getServer().overworld();
        EscapeData d = EscapeData.get(source.getServer());
        switch (step) {
            case "bombola" -> d.tank = true;
            case "reliquia" -> d.relic = true;
            case "tesoro" -> {
                d.hideout = true;
                if (d.pirates == Pirates.NONE) {
                    Pirates.schedule(level, d, 1);
                }
            }
            case "pirati" -> d.piratesBeaten = true;
            case "scoglio" -> Reef.blow(level, d);
            case "elica" -> d.blade = true;
            case "carbone" -> Engine.fill(level, d);
            case "vapore" -> {
                d.coal = Engine.COAL_NEEDED;
                d.steamAt = level.getGameTime() - Engine.PRESSURE_TICKS;
                d.steam = true;
            }
            case "faro" -> {
                d.lamp = d.lamp == EscapeData.NONE ? BlockPos.ZERO.asLong() : d.lamp;
                d.lampUntil = level.getGameTime() + Lighthouse.ticksToMorning(level);
                d.lampEver = true;
            }
            case "parti" -> {
                Escape.depart(level, d);
                return say(source, "Si parte!");
            }
            default -> {
                return fail(source, "I passi sono: " + String.join(", ", STEPS));
            }
        }
        d.setDirty();
        return status(source);
    }

    private static int status(CommandSourceStack source) {
        ServerLevel level = source.getServer().overworld();
        EscapeData d = EscapeData.get(source.getServer());
        String missing = Engine.missing(level, d);
        return say(source, "bombola " + d.tank + ", reliquia " + d.relic + ", tesoro " + d.hideout + ", pirati " + d.pirates + "/" + d.piratesBeaten
                + ", scoglio " + d.reef + ", elica " + d.blade + ", carbone " + d.coal + "/" + Engine.COAL_NEEDED + ", pressione "
                + (d.steamAt == EscapeData.NONE ? "-" : Engine.pressure(level, d) + "%") + ", faro " + Lighthouse.burning(level) + ", notte "
                + Lighthouse.night(level) + ", partiti " + d.departed + ", manca: " + (missing == null ? "niente" : missing));
    }

    private static int say(CommandSourceStack source, String text) {
        source.sendSuccess(() -> Component.literal(text), false);
        return 1;
    }

    private static int fail(CommandSourceStack source, String text) {
        source.sendFailure(Component.literal(text));
        return 0;
    }
}
