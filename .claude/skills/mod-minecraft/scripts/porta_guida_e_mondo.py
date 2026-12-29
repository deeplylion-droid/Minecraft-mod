#!/usr/bin/env python3
"""Copies the icon guide to the dragon and the fast world from mods/soldi into another Fabric 26.3 mod.

    python3 porta_guida_e_mondo.py <mod folder> <package> <mod id> <main class> <logger field> <world id> "<World name>"
    e.g. porta_guida_e_mondo.py mods/elementi com.elementi elementi Elementi LOG elementi_veloce "Elementi Veloce"

It writes: guide/ and world/ (server), client/guide/GuideClient, the five mixins of the world and the dragon, the accessor
of the boss bars, the two textures, the data files (world preset, noise settings, ruined portal and its chest, the tag that
shows the world type), the mixins in the two json files, the names in the lang files. Files that already exist are left alone.

Still by hand (it prints them): the three packets in Net (copied into guide/GuideNet, already registered by GuideNet.init()),
the rule <mod id>:guide in server/ModRules.GUIDE, ModSounds.VICTORY, and the calls in the main and client classes.
"""
import json, pathlib, re, shutil, sys

mod, pkg, mid, main, log, wid, wname = sys.argv[1:8]
R = pathlib.Path(__file__).resolve().parents[4]
S = R / 'mods/soldi'
M = R / mod
P = pkg.replace('.', '/')
done, kept = [], []


def text(t):
    t = t.replace('com.soldi.Soldi', pkg + '.' + main).replace('com.soldi', pkg)
    t = t.replace('Soldi.LOG', main + '.' + log).replace('Soldi Veloce', wname).replace('soldi_veloce', wid)
    t = re.sub(r'\bSoldi\.', main + '.', t)
    t = t.replace('soldi$', mid + '$').replace('soldi:', mid + ':')
    t = t.replace('Net.GuideState', 'GuideNet.GuideState').replace('Net.Celebrate', 'GuideNet.Celebrate').replace('Net.Target', 'GuideNet.Target')
    t = t.replace('import %s.net.Net;' % pkg, 'import %s.guide.GuideNet;' % pkg)
    return t


def world_command(t):
    """mondo and vai <place> as a method that adds them to the mod's command, with plain Italian texts."""
    t = t.replace('soldi.command.', 'x.command.').replace('import com.soldi.server.SoldiCommand;\n', '')
    a, b = t.index('    public static void init() {'), t.index('    private static int world(')
    t = t[:a] + '''    /** Adds "mondo" and "vai" to the mod's command. */
    public static void add(com.mojang.brigadier.builder.LiteralArgumentBuilder<CommandSourceStack> root) {
        root.then(Commands.literal("mondo").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                        .executes(c -> world(c.getSource())))
                .then(Commands.literal("vai").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                        .then(Commands.argument("dove", StringArgumentType.word()).suggests(PLACE_NAMES)
                                .executes(c -> go(c.getSource(), StringArgumentType.getString(c, "dove")))));
    }

''' + t[b:]
    for key, words in (('unknown_place', 'Posto sconosciuto: villaggio, portale, fortezza, roccaforte, end.'),
                       ('nowhere', 'Questo posto non c\'è (ancora) in questo mondo.'),
                       ('normal_world', 'Questo è un mondo normale: i posti del mondo veloce non ci sono.'),
                       ('world', 'Mondo ' + wname + ':')):
        t = t.replace('Component.translatable("x.command.%s")' % key, 'Component.literal("%s")' % words)
    assert 'x.command.' not in t
    # nobody should land on the rim of the End portal, with the lava one step away
    old = 'if (!floor.getCollisionShape(level, below).isEmpty() && floor.getFluidState().isEmpty() && free(level, feet)'
    assert old in t
    t = t.replace(old, 'if (floor.isFaceSturdy(level, below, Direction.UP) && floor.getFluidState().isEmpty() && !burning(level, feet) && free(level, feet)')
    t = t.replace('    private static boolean free(ServerLevel level', '''    /** Lava one step away: nobody should land there. */
    private static boolean burning(ServerLevel level, BlockPos feet) {
        for (BlockPos p : BlockPos.betweenClosed(feet.offset(-1, -1, -1), feet.offset(1, 1, 1))) {
            if (level.getFluidState(p).is(FluidTags.LAVA)) {
                return true;
            }
        }
        return false;
    }

    private static boolean free(ServerLevel level''')
    t = t.replace('import net.minecraft.core.BlockPos;\n', 'import net.minecraft.core.BlockPos;\nimport net.minecraft.core.Direction;\n')
    t = t.replace('import net.minecraft.tags.BlockTags;\n', 'import net.minecraft.tags.BlockTags;\nimport net.minecraft.tags.FluidTags;\n')
    return re.sub(r'/\*\* /soldi mondo .*?\*/', '/** mondo (where the fast world put things) and vai <place> (for the videos and the tests). */', t)


def put(src, dst):
    dst.parent.mkdir(parents=True, exist_ok=True)
    if dst.exists():
        kept.append(str(dst.relative_to(M)))
        return
    if src.suffix in ('.java', '.json'):
        t = src.read_text(encoding='utf-8')
        dst.write_text(text(world_command(t) if src.name == 'WorldCommand.java' else t), encoding='utf-8')
    else:
        shutil.copy(src, dst)
    done.append(str(dst.relative_to(M)))


J = S / 'src/main/java/com/soldi'
C = S / 'src/client/java/com/soldi/client'
mj, cj = M / 'src/main/java' / P, M / 'src/client/java' / P / 'client'
for f in ('guide/Guide', 'guide/Journey', 'guide/Route', 'guide/Step', 'world/FastWorld', 'world/Plan', 'world/WorldCommand'):
    put(J / (f + '.java'), mj / (f + '.java'))
MIX = ['ChunkGeneratorMixin', 'EnderDragonFightMixin', 'EnderEyeItemMixin', 'PortalRoomMixin', 'ServerPlayerAccessor']
for f in MIX:
    put(J / 'mixin' / (f + '.java'), mj / 'mixin' / (f + '.java'))
put(C / 'guide/GuideClient.java', cj / 'guide/GuideClient.java')
put(C / 'mixin/BossHealthOverlayAccessor.java', cj / 'mixin/BossHealthOverlayAccessor.java')

# the packets, on their own
net = (J / 'net/Net.java').read_text(encoding='utf-8')
part = net[net.index('    // ------------------------------------------------------------------ the guide') + 0:]
part = part[part.index('    /** A place of the current step'):]
end = part.index('Celebrate::new);')
end = part.index('    }\n', part.index('return TYPE;', end) + 5) + 6
part = part[:end]
part = part[:part.rindex('        }\n') + 10] + '    }\n'
g = mj / 'guide/GuideNet.java'
if not g.exists():
    g.write_text('''package %s.guide;

import %s.%s;
import io.netty.buffer.ByteBuf;
import java.util.List;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** The packets of the guide. */
public final class GuideNet {
    private GuideNet() {
    }

    public static void init() {
        PayloadTypeRegistry.clientboundPlay().register(GuideState.TYPE, GuideState.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(Celebrate.TYPE, Celebrate.CODEC);
    }

%s}
''' % (pkg, pkg, main, text(part).replace('GuideNet.', '')), encoding='utf-8')
    done.append(str(g.relative_to(M)))
gf = mj / 'guide/Guide.java'
t = gf.read_text(encoding='utf-8').replace('import %s.guide.GuideNet;\n' % pkg, '')
gf.write_text(t, encoding='utf-8')

A, D = S / 'src/main/resources/assets/soldi', S / 'src/main/resources/data'
for f in ('check.png', 'compass_arrow.png'):
    put(A / 'textures/gui' / f, M / 'src/main/resources/assets' / mid / 'textures/gui' / f)
md = M / 'src/main/resources/data'
put(D / 'soldi/worldgen/world_preset/soldi_veloce.json', md / mid / 'worldgen/world_preset' / (wid + '.json'))
put(D / 'soldi/worldgen/noise_settings/soldi_veloce.json', md / mid / 'worldgen/noise_settings' / (wid + '.json'))
put(D / 'soldi/worldgen/structure/ruined_portal.json', md / mid / 'worldgen/structure/ruined_portal.json')
put(D / 'soldi/loot_table/chests/ruined_portal.json', md / mid / 'loot_table/chests/ruined_portal.json')
put(D / 'minecraft/tags/worldgen/world_preset/normal.json', md / 'minecraft/tags/worldgen/world_preset/normal.json')

for path, key, names in ((M / 'src/main/resources' / (mid + '.mixins.json'), 'mixins', MIX),
                         (M / 'src/client/resources' / (mid + '.client.mixins.json'), 'client', ['BossHealthOverlayAccessor'])):
    if path.exists():
        j = json.loads(path.read_text(encoding='utf-8'))
        j[key] = sorted(set(j.get(key, [])) | set(names))
        path.write_text(json.dumps(j, indent=2, ensure_ascii=False) + '\n', encoding='utf-8')
        done.append(str(path.relative_to(M)))
for lang, rule in (('it_it', '%s: guida a icone verso il drago'), ('en_us', '%s: icon guide to the dragon')):
    p = M / 'src/main/resources/assets' / mid / 'lang' / (lang + '.json')
    if p.exists():
        s = p.read_text(encoding='utf-8')
        add = [(k, v) for k, v in (('generator.%s.%s' % (mid, wid), wname), ('gamerule.%s.guide' % mid, rule % main)) if '"%s"' % k not in s]
        if add:
            body = s.rstrip()
            assert body.endswith('}')
            body = body[:-1].rstrip()
            s = body + ''.join(',\n  %s: %s' % (json.dumps(k), json.dumps(v, ensure_ascii=False)) for k, v in add) + '\n}\n'
            json.loads(s)
            p.write_text(s, encoding='utf-8')
            done.append(str(p.relative_to(M)))

print('written:', *done, sep='\n  ')
if kept:
    print('already there, left alone:', *kept, sep='\n  ')
print('''
by hand:
  main class:   GuideNet.init(); Guide.init(); FastWorld.init(); WorldCommand.add(root) in the mod's command
  ModRules:     GameRule<Boolean> GUIDE        ModSounds: VICTORY
  on join:      Guide.sendTo(player)           start of the challenge: Guide.reset(server)
  client:       receivers GuideNet.GuideState -> GuideClient.receive, GuideNet.Celebrate -> GuideClient.celebrate(route, step)
                GuideClient.reset() on disconnect, tick(mc) every tick, hud(g, delta) and celebration(g, delta) in the HUD,
                submit(context) in LevelRenderEvents.COLLECT_SUBMITS''')
