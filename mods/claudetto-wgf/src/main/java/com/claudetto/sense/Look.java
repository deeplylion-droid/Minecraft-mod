package com.claudetto.sense;

import com.claudetto.body.Things;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.context.ContextMap;
import net.minecraft.world.Container;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.equine.AbstractHorse;
import net.minecraft.world.entity.animal.sheep.Sheep;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.npc.villager.AbstractVillager;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.VehicleEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.display.FurnaceRecipeDisplay;
import net.minecraft.world.item.crafting.display.RecipeDisplay;
import net.minecraft.world.item.crafting.display.ShapedCraftingRecipeDisplay;
import net.minecraft.world.item.crafting.display.ShapelessCraftingRecipeDisplay;
import net.minecraft.world.item.crafting.display.SlotDisplay;
import net.minecraft.world.item.crafting.display.SlotDisplayContext;
import net.minecraft.world.item.crafting.display.SmithingRecipeDisplay;
import net.minecraft.world.item.crafting.display.StonecutterRecipeDisplay;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.function.Predicate;

/**
 * His eyes, for the general tools: a map of the blocks around a point (layer by layer, with the real coordinates), one
 * block in detail (its state, what is inside, what is written on it), the nearest blocks of a kind, the creatures
 * around, and what an item is and how it is made with the recipes of this world (the mods' ones too). With these he
 * works out by himself what to do; the actions (break, place, use...) are in the body.
 */
public final class Look {
    private Look() {}

    // ---- a map of the area

    private static final String LETTERS = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789$%&*+=<>^";

    /**
     * The blocks around {@code center}, one horizontal layer at a time from the top: rows are z from north (top) to
     * south, columns are x from west (left) to east; a letter per kind of block (the legend at the end).
     */
    public static String area(ServerPlayer bot, @Nullable BlockPos center, int radius, int below, int above) {
        ServerLevel level = (ServerLevel) bot.level();
        BlockPos c = center != null ? center : bot.blockPosition();
        int r = Math.max(1, Math.min(8, radius));
        int lo = Math.max(level.getMinY(), c.getY() - Math.max(0, Math.min(8, below)));
        int hi = Math.min(level.getMaxY(), c.getY() + Math.max(0, Math.min(8, above)));
        Map<String, Character> legend = new LinkedHashMap<>();
        List<String> special = new ArrayList<>();
        BlockPos feet = bot.blockPosition();
        StringBuilder sb = new StringBuilder();
        sb.append("Zona intorno a ").append(c.getX()).append(' ').append(c.getY()).append(' ').append(c.getZ())
                .append(": ogni riga è una z (nord in alto, sud in basso), ogni colonna una x da ovest (").append(c.getX() - r)
                .append(") a est (").append(c.getX() + r).append("). Strati dall'alto in basso.\n");
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        for (int y = hi; y >= lo; y--) {
            sb.append("y=").append(y);
            if (y == feet.getY()) sb.append(" (dove hai i piedi)");
            if (y == feet.getY() + 1) sb.append(" (la tua testa)");
            sb.append('\n');
            for (int z = c.getZ() - r; z <= c.getZ() + r; z++) {
                sb.append(String.format(Locale.ROOT, "%6d ", z));
                for (int x = c.getX() - r; x <= c.getX() + r; x++) {
                    m.set(x, y, z);
                    if (level.getChunkSource().getChunkNow(x >> 4, z >> 4) == null) {
                        sb.append('?');
                        continue;
                    }
                    if (x == feet.getX() && z == feet.getZ() && (y == feet.getY() || y == feet.getY() + 1)) {
                        sb.append('@');
                        continue;
                    }
                    BlockState s = level.getBlockState(m);
                    sb.append(symbol(s, legend));
                    if (special.size() < 16) {
                        String note = note(level, m, s);
                        if (note != null) special.add(note);
                    }
                }
                sb.append('\n');
            }
        }
        sb.append("Legenda: . = aria, ~ = acqua, ! = lava, @ = tu, ? = non caricato");
        for (Map.Entry<String, Character> e : legend.entrySet()) sb.append(", ").append(e.getValue()).append(" = ").append(e.getKey());
        sb.append('\n');
        if (!special.isEmpty()) sb.append("Cose particolari: ").append(String.join("; ", special)).append('\n');
        String who = creaturesIn(level, bot, new AABB(c.getX() - r, lo, c.getZ() - r, c.getX() + r + 1, hi + 1, c.getZ() + r + 1));
        if (!who.isEmpty()) sb.append("Nella zona: ").append(who).append('\n');
        return sb.toString();
    }

    private static char symbol(BlockState s, Map<String, Character> legend) {
        if (s.isAir()) return '.';
        if (s.getBlock() instanceof LiquidBlock) {
            FluidState f = s.getFluidState();
            return f.is(net.minecraft.tags.FluidTags.LAVA) ? '!' : '~';
        }
        String id = id(s.getBlock());
        Character ch = legend.get(id);
        if (ch == null) {
            ch = legend.size() < LETTERS.length() ? LETTERS.charAt(legend.size()) : '#';
            legend.put(id, ch);
        }
        return ch;
    }

    /** One short line for blocks whose state matters (containers, doors, crops, beds, furnaces, signs, spawners). */
    private static @Nullable String note(ServerLevel level, BlockPos pos, BlockState s) {
        Block b = s.getBlock();
        String at = " a " + pos.getX() + " " + pos.getY() + " " + pos.getZ();
        if (b instanceof CropBlock crop) {
            return id(b) + at + (crop.isMaxAge(s) ? " (maturo)" : " (cresce: " + crop.getAge(s) + " su " + crop.getMaxAge() + ")");
        }
        String open = prop(s, "open");
        if (open != null && (s.is(BlockTags.DOORS) || s.is(BlockTags.TRAPDOORS) || s.is(BlockTags.FENCE_GATES))) {
            if (s.is(BlockTags.DOORS) && "upper".equals(prop(s, "half"))) return null;
            return id(b) + at + ("true".equals(open) ? " (aperta)" : " (chiusa)");
        }
        if (s.is(BlockTags.BEDS)) return "head".equals(prop(s, "part")) ? id(b) + at : null;
        BlockEntity be = level.getBlockEntity(pos);
        if (be instanceof SignBlockEntity sign) {
            String text = signText(sign);
            return id(b) + at + (text.isEmpty() ? "" : " (c'è scritto: " + text + ")");
        }
        if (s.is(net.minecraft.world.level.block.Blocks.SPAWNER)) return "generatore di mostri" + at;
        Container c = container(level, pos, s);
        if (c != null) {
            if (be instanceof RandomizableContainer rc && rc.getLootTable() != null) return id(b) + at + " (mai aperto: dentro c'è un bottino)";
            int n = 0;
            for (int i = 0; i < c.getContainerSize(); i++) n += c.getItem(i).getCount();
            String lit = prop(s, "lit");
            return id(b) + at + " (" + (n == 0 ? "vuoto" : n + " oggetti dentro") + ("true".equals(lit) ? ", acceso" : "") + ")";
        }
        return null;
    }

    // ---- one block

    public static String block(ServerPlayer bot, BlockPos pos) {
        ServerLevel level = (ServerLevel) bot.level();
        if (level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4) == null) return "Quel punto è troppo lontano: non è caricato.";
        BlockState s = level.getBlockState(pos);
        StringBuilder sb = new StringBuilder();
        sb.append(pos.getX()).append(' ').append(pos.getY()).append(' ').append(pos.getZ()).append(": ");
        if (s.isAir()) {
            sb.append("aria (vuoto).");
        } else {
            sb.append(s.getBlock().getName().getString()).append(" [").append(id(s.getBlock())).append(']');
            String props = s.getValues().map(Object::toString).reduce((a, b) -> a + ", " + b).orElse("");
            if (!props.isEmpty()) sb.append(" (").append(props).append(')');
            sb.append(".");
            FluidState f = s.getFluidState();
            if (!f.isEmpty() && !(s.getBlock() instanceof LiquidBlock)) sb.append(" Ha dentro dell'acqua.");
            float hardness = s.getDestroySpeed(level, pos);
            if (hardness < 0) sb.append(" Non si può rompere.");
            else sb.append(" Si rompe ").append(tool(s)).append(hardness == 0 ? " (subito)." : ".");
            if (s.getBlock() instanceof CropBlock crop) {
                sb.append(crop.isMaxAge(s) ? " È maturo: si può raccogliere." : " Cresce: " + crop.getAge(s) + " su " + crop.getMaxAge() + ".");
            }
        }
        BlockEntity be = level.getBlockEntity(pos);
        if (be instanceof SignBlockEntity sign) {
            String text = signText(sign);
            sb.append(text.isEmpty() ? " Il cartello è vuoto." : " C'è scritto: " + text + ".");
        }
        Container c = container(level, pos, s);
        if (c != null) {
            if (be instanceof RandomizableContainer rc && rc.getLootTable() != null) {
                sb.append(" Non è mai stato aperto: dentro c'è un bottino, si vede quando lo apri (contenitore, azione prendi o guarda).");
            } else {
                sb.append(" Dentro (").append(c.getContainerSize()).append(" posti): ").append(contents(c, level, pos, s)).append('.');
            }
        }
        int light = level.getMaxLocalRawBrightness(pos.above());
        sb.append(" Luce sopra: ").append(light).append('.');
        double d = bot.getEyePosition().distanceTo(Vec3.atCenterOf(pos));
        sb.append(" Distanza dai tuoi occhi: ").append(String.format(Locale.ROOT, "%.1f", d)).append(" blocchi");
        sb.append(d <= 4.5 ? (canSee(bot, pos) ? " (lo raggiungi e lo vedi)." : " (vicino, ma c'è qualcosa in mezzo).") : " (devi avvicinarti).");
        return sb.toString();
    }

    private static String tool(BlockState s) {
        String with;
        if (s.is(BlockTags.MINEABLE_WITH_PICKAXE)) with = "col piccone";
        else if (s.is(BlockTags.MINEABLE_WITH_AXE)) with = "con l'ascia";
        else if (s.is(BlockTags.MINEABLE_WITH_SHOVEL)) with = "con la pala";
        else if (s.is(BlockTags.MINEABLE_WITH_HOE)) with = "con la zappa";
        else with = "a mano";
        if (s.requiresCorrectToolForDrops()) {
            if (s.is(BlockTags.NEEDS_DIAMOND_TOOL)) with += " di diamante o netherite (se no non lascia niente)";
            else if (s.is(BlockTags.NEEDS_IRON_TOOL)) with += " di ferro o meglio (se no non lascia niente)";
            else if (s.is(BlockTags.NEEDS_STONE_TOOL)) with += " di pietra o meglio (se no non lascia niente)";
            else with += " (se no non lascia niente)";
        }
        return with;
    }

    /** The container at a block: both halves of a double chest; null if it is not one. */
    public static @Nullable Container container(ServerLevel level, BlockPos pos, BlockState s) {
        if (s.getBlock() instanceof ChestBlock chest) {
            Container both = ChestBlock.getContainer(chest, s, level, pos, true);
            if (both != null) return both;
        }
        return level.getBlockEntity(pos) instanceof Container c ? c : null;
    }

    /** "12 Cobblestone [cobblestone], 3 Bread [bread]" (a furnace says what is cooking, the fuel and what is ready). */
    public static String contents(Container c, ServerLevel level, BlockPos pos, BlockState s) {
        if (c instanceof net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity) {
            boolean lit = "true".equals(prop(s, "lit"));
            boolean input = !c.getItem(0).isEmpty(), fuel = !c.getItem(1).isEmpty();
            return "da cuocere: " + stack(c.getItem(0)) + "; combustibile: " + stack(c.getItem(1)) + "; pronto: " + stack(c.getItem(2))
                    + (lit ? (input ? "; sta cuocendo" : "; acceso, ma non c'è niente da cuocere")
                       : input && fuel ? "; si sta accendendo" : input ? "; spento (manca il combustibile)" : "; spento");
        }
        Map<String, Integer> counts = new LinkedHashMap<>();
        for (int i = 0; i < c.getContainerSize(); i++) {
            ItemStack st = c.getItem(i);
            if (!st.isEmpty()) counts.merge(name(st), st.getCount(), Integer::sum);
        }
        if (counts.isEmpty()) return "vuoto";
        List<String> parts = new ArrayList<>();
        counts.forEach((k, v) -> parts.add(v + " " + k));
        return String.join(", ", parts);
    }

    private static String stack(ItemStack st) {
        return st.isEmpty() ? "niente" : st.getCount() + " " + name(st);
    }

    private static String signText(SignBlockEntity sign) {
        List<String> lines = new ArrayList<>();
        for (var slot : new net.minecraft.world.level.block.entity.SignTextSlot[]{net.minecraft.world.level.block.entity.SignTextSlot.FRONT,
                net.minecraft.world.level.block.entity.SignTextSlot.BACK}) {
            for (Component line : sign.getText(slot).getMessages(false)) {
                String l = line.getString().trim();
                if (!l.isEmpty()) lines.add(l);
            }
        }
        return String.join(" / ", lines);
    }

    static boolean canSee(ServerPlayer bot, BlockPos pos) {
        Vec3 eye = bot.getEyePosition();
        HitResult hit = bot.level().clip(new ClipContext(eye, Vec3.atCenterOf(pos), ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, bot));
        return hit.getType() == HitResult.Type.MISS || hit instanceof BlockHitResult bh && bh.getBlockPos().equals(pos);
    }

    // ---- the nearest blocks of a kind

    /** Diamonds, emeralds and ancient debris only when they can be seen (next to air or water): no X-ray. */
    private static boolean precious(BlockState s) {
        return s.is(net.minecraft.tags.BlockItemTags.DIAMOND_ORES.block()) || s.is(net.minecraft.tags.BlockItemTags.EMERALD_ORES.block())
                || s.is(net.minecraft.world.level.block.Blocks.ANCIENT_DEBRIS);
    }

    public static String find(ServerPlayer bot, String what, int radius, int count) {
        ServerLevel level = (ServerLevel) bot.level();
        Predicate<BlockState> match = Things.blocks(what);
        if (match == null) {
            return "Non so che blocco sia \"" + what + "\": usa un id di Minecraft (chest, crafting_table, iron_ore, oak_log...), "
                    + "un #tag (#minecraft:beds) o una parola (legno, pietra, ferro, baule, letto, fornace, acqua, lava...).";
        }
        int r = Math.max(4, Math.min(48, radius));
        int n = Math.max(1, Math.min(12, count));
        BlockPos c = bot.blockPosition();
        int yLo = Math.max(level.getMinY(), c.getY() - Math.max(16, r / 2)), yHi = Math.min(level.getMaxY(), c.getY() + Math.max(16, r / 2));
        record Hit(BlockPos pos, double d, boolean hidden) {}
        List<Hit> hits = new ArrayList<>();
        int hiddenPrecious = 0;
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        for (int cx = (c.getX() - r) >> 4; cx <= (c.getX() + r) >> 4; cx++) {
            for (int cz = (c.getZ() - r) >> 4; cz <= (c.getZ() + r) >> 4; cz++) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(cx, cz);
                if (chunk == null) continue;
                LevelChunkSection[] sections = chunk.getSections();
                for (int i = 0; i < sections.length; i++) {
                    LevelChunkSection sec = sections[i];
                    int sy = chunk.getSectionYFromSectionIndex(i) << 4;
                    if (sec == null || sec.hasOnlyAir() || sy + 15 < yLo || sy > yHi || !sec.maybeHas(match)) continue;
                    for (int y = 0; y < 16; y++) {
                        int wy = sy + y;
                        if (wy < yLo || wy > yHi) continue;
                        for (int z = 0; z < 16; z++) {
                            for (int x = 0; x < 16; x++) {
                                BlockState s = sec.getBlockState(x, y, z);
                                if (!match.test(s)) continue;
                                int wx = (cx << 4) + x, wz = (cz << 4) + z;
                                double d = Math.sqrt(c.distSqr(m.set(wx, wy, wz)));
                                if (d > r) continue;
                                boolean hidden = !exposed(level, m);
                                if (hidden && precious(s)) {
                                    hiddenPrecious++;
                                    continue;
                                }
                                hits.add(new Hit(m.immutable(), d, hidden));
                            }
                        }
                    }
                }
            }
        }
        if (hits.isEmpty()) {
            return "Non vedo " + what + " fino a " + r + " blocchi" + (hiddenPrecious > 0 ? " (non vedi attraverso la roccia: quelli si trovano scavando)." : ".");
        }
        hits.sort(Comparator.comparingDouble(Hit::d));
        StringBuilder sb = new StringBuilder();
        sb.append(hits.size() == 1 ? "Ne vedo uno: " : "Ne vedo " + hits.size() + ", i più vicini: ");
        List<String> parts = new ArrayList<>();
        for (int i = 0; i < Math.min(n, hits.size()); i++) {
            Hit h = hits.get(i);
            BlockState s = level.getBlockState(h.pos());
            String dy = h.pos().getY() > c.getY() + 1 ? ", " + (h.pos().getY() - c.getY()) + " più in alto"
                    : h.pos().getY() < c.getY() - 1 ? ", " + (c.getY() - h.pos().getY()) + " più in basso" : "";
            parts.add(id(s.getBlock()) + " a " + h.pos().getX() + " " + h.pos().getY() + " " + h.pos().getZ() + " (" + Math.round(h.d()) + " blocchi, "
                    + Senses.compass(h.pos().getX() + 0.5 - bot.getX(), h.pos().getZ() + 0.5 - bot.getZ()) + dy + (h.hidden() ? ", dentro la roccia" : "") + ")");
        }
        sb.append(String.join("; ", parts)).append('.');
        return sb.toString();
    }

    private static boolean exposed(ServerLevel level, BlockPos pos) {
        for (Direction d : Direction.values()) {
            BlockState n = level.getBlockState(pos.relative(d));
            if (n.isAir() || !n.getFluidState().isEmpty() || !n.canOcclude()) return true;
        }
        return false;
    }

    // ---- the creatures around

    public static String creatures(ServerPlayer bot, int radius, String filter) {
        ServerLevel level = (ServerLevel) bot.level();
        int r = Math.max(2, Math.min(32, radius));
        String f = filter == null ? "" : filter.trim().toLowerCase(Locale.ROOT);
        net.minecraft.world.entity.EntityType<?> type = f.isEmpty() ? null : Things.entity(f);
        List<Entity> list = level.getEntities((Entity) null, bot.getBoundingBox().inflate(r), e -> e != bot && e.isAlive()
                && (e instanceof LivingEntity || e instanceof ItemEntity || e instanceof VehicleEntity)
                && (f.isEmpty() || type != null && e.getType() == type || e.getName().getString().toLowerCase(Locale.ROOT).contains(f)));
        if (list.isEmpty()) return f.isEmpty() ? "Non c'è nessuno fino a " + r + " blocchi." : "Non vedo " + filter + " fino a " + r + " blocchi.";
        list.sort(Comparator.comparingDouble(e -> e.distanceToSqr(bot)));
        List<String> lines = new ArrayList<>();
        Map<String, Integer> items = new LinkedHashMap<>();
        for (Entity e : list) {
            if (e instanceof ItemEntity it) {
                items.merge(name(it.getItem()), it.getItem().getCount(), Integer::sum);
                continue;
            }
            if (lines.size() >= 20) continue;
            lines.add(describe(level, bot, e));
        }
        StringBuilder sb = new StringBuilder();
        if (!lines.isEmpty()) sb.append(String.join("\n", lines));
        if (!items.isEmpty()) {
            List<String> parts = new ArrayList<>();
            items.forEach((k, v) -> parts.add(v + " " + k));
            if (!sb.isEmpty()) sb.append('\n');
            sb.append("Oggetti per terra: ").append(String.join(", ", parts));
        }
        return sb.toString();
    }

    private static String describe(ServerLevel level, ServerPlayer bot, Entity e) {
        StringBuilder sb = new StringBuilder("- ");
        String type = BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).getPath();
        String name = e.getName().getString();
        sb.append(e instanceof Player ? name + " (giocatore)" : e.hasCustomName() ? name + " [" + type + "]" : name + " [" + type + "]");
        sb.append(" a ").append(Math.round(Math.floor(e.getX()))).append(' ').append(Math.round(Math.floor(e.getY()))).append(' ')
                .append(Math.round(Math.floor(e.getZ())));
        sb.append(" (").append(Math.round(e.distanceTo(bot))).append(" blocchi, ").append(Senses.compass(e.getX() - bot.getX(), e.getZ() - bot.getZ())).append(')');
        if (e instanceof LivingEntity le) {
            sb.append(", vita ").append(Math.round(le.getHealth())).append('/').append(Math.round(le.getMaxHealth()));
            ItemStack hand = le.getMainHandItem();
            if (!hand.isEmpty()) sb.append(", in mano ").append(name(hand));
            int armor = (int) Math.round(le.getAttributeValue(Attributes.ARMOR));
            if (armor > 0) sb.append(", armatura ").append(armor);
        }
        if (e instanceof AgeableMob am && am.isBaby()) sb.append(", cucciolo");
        if (e instanceof net.minecraft.world.entity.animal.Animal a && a.isInLove()) sb.append(", innamorato");
        if (e instanceof TamableAnimal t && t.isTame()) sb.append(t.isOrderedToSit() ? ", addomesticato e seduto" : ", addomesticato");
        if (e instanceof AbstractHorse h && h.isTamed()) sb.append(", domato");
        if (e instanceof OwnableEntity o && o.getOwner() != null) sb.append(" (di ").append(o.getOwner().getName().getString()).append(')');
        if (e instanceof Sheep sh) sb.append(", lana ").append(sh.getColor().getName()).append(sh.isSheared() ? " (tosata)" : "");
        if (e instanceof Mob mob && mob.getTarget() != null) sb.append(", punta ").append(mob.getTarget() == bot ? "te" : mob.getTarget().getName().getString());
        if (e instanceof Mob mob && mob.isLeashed()) sb.append(", al guinzaglio");
        if (e.isVehicle()) sb.append(", ci sta sopra ").append(e.getFirstPassenger() != null ? e.getFirstPassenger().getName().getString() : "qualcuno");
        if (e instanceof Villager v) {
            var data = v.getVillagerData();
            String job = data.profession().unwrapKey().map(k -> k.identifier().getPath()).orElse("?");
            sb.append(", mestiere ").append(job).append(" (livello ").append(data.level()).append(')');
        }
        if (e instanceof AbstractVillager trader && !(e instanceof Villager v && v.isBaby()) && e.distanceTo(bot) <= 10) {
            String offers = offers(trader);
            if (!offers.isEmpty()) sb.append("\n  vende: ").append(offers);
        }
        return sb.toString();
    }

    private static String offers(AbstractVillager trader) {
        if (trader instanceof Villager v) {
            String job = v.getVillagerData().profession().unwrapKey().map(k -> k.identifier().getPath()).orElse("none");
            if (job.equals("none") || job.equals("nitwit")) return "";
        }
        MerchantOffers offers;
        try {
            offers = trader.getOffers();
        } catch (RuntimeException ex) {
            return "";
        }
        List<String> parts = new ArrayList<>();
        for (int i = 0; i < offers.size() && i < 12; i++) {
            MerchantOffer o = offers.get(i);
            StringBuilder sb = new StringBuilder();
            sb.append(i + 1).append(") ").append(o.getCostA().getCount()).append(' ').append(Things.id(o.getCostA()));
            if (!o.getCostB().isEmpty()) sb.append(" + ").append(o.getCostB().getCount()).append(' ').append(Things.id(o.getCostB()));
            sb.append(" → ").append(o.getResult().getCount()).append(' ').append(Things.id(o.getResult()));
            if (o.isOutOfStock()) sb.append(" (esaurito)");
            parts.add(sb.toString());
        }
        return String.join("; ", parts);
    }

    private static String creaturesIn(ServerLevel level, ServerPlayer bot, AABB box) {
        List<String> parts = new ArrayList<>();
        for (Entity e : level.getEntities((Entity) null, box, e -> e != bot && e.isAlive() && (e instanceof LivingEntity || e instanceof ItemEntity))) {
            if (parts.size() >= 10) break;
            String n = e instanceof ItemEntity it ? it.getItem().getCount() + " " + Things.id(it.getItem()) + " per terra" : e.getName().getString();
            parts.add(n + " a " + (int) Math.floor(e.getX()) + " " + (int) Math.floor(e.getY()) + " " + (int) Math.floor(e.getZ()));
        }
        return String.join("; ", parts);
    }

    // ---- an item: what it is, how it is made, what it is for

    public static String item(ServerPlayer bot, String what) {
        ServerLevel level = (ServerLevel) bot.level();
        Item item;
        ItemStack sample;
        String w = what == null ? "" : what.trim();
        if (w.isEmpty() || w.equalsIgnoreCase("mano") || w.equalsIgnoreCase("in mano")) {
            sample = bot.getMainHandItem();
            if (sample.isEmpty()) return "Non hai niente in mano.";
            item = sample.getItem();
        } else {
            item = Things.item(w);
            if (item == null || item == Items.AIR) item = byName(w);
            if (item == null || item == Items.AIR) return "Non conosco l'oggetto \"" + what + "\": usa il suo id (es. iron_pickaxe, bread, oak_planks; per le mod con il namespace, es. naufraghi:coconut).";
            ItemStack mine = findStack(bot, item);
            sample = mine != null ? mine : new ItemStack(item);
        }
        StringBuilder sb = new StringBuilder();
        sb.append(sample.getHoverName().getString()).append(" [").append(Things.id(sample)).append("]");
        int have = 0;
        for (int i = 0; i < bot.getInventory().getContainerSize(); i++) {
            ItemStack st = bot.getInventory().getItem(i);
            if (st.is(item)) have += st.getCount();
        }
        sb.append(have > 0 ? ": ne hai " + have + "." : ": non ne hai.");
        sb.append(" Si impila fino a ").append(sample.getMaxStackSize()).append('.');
        if (sample.isDamageableItem()) sb.append(" Durata ").append(sample.getMaxDamage() - sample.getDamageValue()).append('/').append(sample.getMaxDamage()).append('.');
        var food = sample.get(DataComponents.FOOD);
        if (food != null) sb.append(" Si mangia: ").append(food.nutrition()).append(" di fame, saturazione ").append(String.format(Locale.ROOT, "%.1f", food.saturation())).append('.');
        if (sample.has(DataComponents.COOKING_FUEL)) sb.append(" Brucia nella fornace.");
        double[] attack = {0, 0, 0};
        sample.forEachModifier(EquipmentSlot.MAINHAND, (attr, mod) -> {
            if (attr.is(Attributes.ATTACK_DAMAGE)) attack[0] += mod.amount();
            if (attr.is(Attributes.ATTACK_SPEED)) attack[1] += mod.amount();
        });
        var eq = sample.get(DataComponents.EQUIPPABLE);
        if (eq != null) {
            sample.forEachModifier(eq.slot(), (attr, mod) -> {
                if (attr.is(Attributes.ARMOR)) attack[2] += mod.amount();
            });
            sb.append(" Si indossa (").append(eq.slot().getName()).append(")").append(attack[2] > 0 ? ", armatura " + Math.round(attack[2]) : "").append('.');
        }
        if (attack[0] > 0) sb.append(" Danno ").append(String.format(Locale.ROOT, "%.1f", 1 + attack[0])).append('.');
        if (sample.has(DataComponents.TOOL)) sb.append(" È un attrezzo per scavare.");
        var lore = sample.get(DataComponents.LORE);
        if (lore != null && !lore.lines().isEmpty()) {
            sb.append(" Descrizione: ").append(String.join(" ", lore.lines().stream().map(Component::getString).toList())).append('.');
        }
        var enchants = sample.getEnchantments();
        if (!enchants.isEmpty()) {
            List<String> names = new ArrayList<>();
            for (var entry : enchants.entrySet()) {
                names.add(net.minecraft.world.item.enchantment.Enchantment.getFullname(entry.getKey(), entry.getIntValue()).getString());
            }
            sb.append(" Incantesimi: ").append(String.join(", ", names)).append('.');
        }
        sb.append('\n').append(recipes(level, bot, item));
        return sb.toString();
    }

    private static @Nullable ItemStack findStack(ServerPlayer bot, Item item) {
        for (int i = 0; i < bot.getInventory().getContainerSize(); i++) {
            ItemStack st = bot.getInventory().getItem(i);
            if (st.is(item)) return st;
        }
        return null;
    }

    /** An item by its name as written in the game (English on the server, or the mod's name), when the id is not known. */
    private static @Nullable Item byName(String name) {
        String n = name.trim().toLowerCase(Locale.ROOT);
        Item partial = null;
        for (Item it : BuiltInRegistries.ITEM) {
            String shown = new ItemStack(it).getHoverName().getString().toLowerCase(Locale.ROOT);
            if (shown.equals(n)) return it;
            if (partial == null && shown.contains(n)) partial = it;
        }
        return partial;
    }

    private static String recipes(ServerLevel level, ServerPlayer bot, Item item) {
        ContextMap context = SlotDisplayContext.fromLevel(level);
        List<String> makes = new ArrayList<>();
        Map<String, Boolean> usedFor = new LinkedHashMap<>();
        for (RecipeHolder<?> holder : level.getServer().getRecipeManager().getRecipes()) {
            Recipe<?> recipe = holder.value();
            for (RecipeDisplay d : recipe.display()) {
                ItemStack result;
                try {
                    result = d.result().resolveForFirstStack(context);
                } catch (RuntimeException ex) {
                    continue;
                }
                if (result.is(item) && makes.size() < 4) {
                    String text = recipeText(d, context, result);
                    if (text != null && !makes.contains(text)) makes.add(text);
                } else if (!result.isEmpty() && usedFor.size() < 10 && uses(d, context, item)) {
                    usedFor.put(Things.id(result), true);
                }
            }
        }
        StringBuilder sb = new StringBuilder();
        if (makes.isEmpty()) sb.append("Non si fa con nessuna ricetta (si trova, si raccoglie o si ottiene in un altro modo).");
        else sb.append("Come si fa:\n").append(String.join("\n", makes));
        if (!usedFor.isEmpty()) sb.append("\nServe per fare: ").append(String.join(", ", usedFor.keySet())).append('.');
        return sb.toString();
    }

    private static @Nullable String recipeText(RecipeDisplay d, ContextMap context, ItemStack result) {
        String out = result.getCount() + " " + Things.id(result);
        String station = station(d, context);
        if (d instanceof ShapedCraftingRecipeDisplay sh) {
            Map<String, Character> keys = new LinkedHashMap<>();
            StringBuilder grid = new StringBuilder();
            for (int row = 0; row < sh.height(); row++) {
                if (row > 0) grid.append(" / ");
                for (int col = 0; col < sh.width(); col++) {
                    String ing = slot(sh.ingredients().get(row * sh.width() + col), context);
                    if (ing.isEmpty()) {
                        grid.append('_');
                        continue;
                    }
                    Character k = keys.get(ing);
                    if (k == null) {
                        k = LETTERS.charAt(keys.size());
                        keys.put(ing, k);
                    }
                    grid.append(k);
                }
            }
            List<String> legend = new ArrayList<>();
            keys.forEach((ing, k) -> legend.add(k + " = " + ing));
            return "- " + out + " al " + station + ", con la forma " + grid + " (_ = vuoto; " + String.join(", ", legend) + ")"
                    + (sh.width() <= 2 && sh.height() <= 2 ? " (sta anche nel 2x2 dell'inventario)" : "");
        }
        if (d instanceof ShapelessCraftingRecipeDisplay sl) {
            Map<String, Integer> counts = new LinkedHashMap<>();
            for (SlotDisplay s : sl.ingredients()) counts.merge(slot(s, context), 1, Integer::sum);
            List<String> parts = new ArrayList<>();
            counts.forEach((k, v) -> parts.add(v + " " + k));
            return "- " + out + " al " + station + ", in qualsiasi ordine: " + String.join(" + ", parts)
                    + (sl.ingredients().size() <= 4 ? " (sta anche nel 2x2 dell'inventario)" : "");
        }
        if (d instanceof FurnaceRecipeDisplay fu) {
            return "- " + out + " cuocendo " + slot(fu.ingredient(), context) + " nel " + station + " (" + Math.round(fu.duration() / 20f) + " secondi)";
        }
        if (d instanceof StonecutterRecipeDisplay st) return "- " + out + " dal " + station + " con " + slot(st.input(), context);
        if (d instanceof SmithingRecipeDisplay sm) {
            return "- " + out + " al " + station + ": " + slot(sm.template(), context) + " + " + slot(sm.base(), context) + " + " + slot(sm.addition(), context);
        }
        return "- " + out + " al " + station;
    }

    private static String station(RecipeDisplay d, ContextMap context) {
        try {
            ItemStack st = d.craftingStation().resolveForFirstStack(context);
            return st.isEmpty() ? "banco da lavoro" : Things.id(st);
        } catch (RuntimeException ex) {
            return "banco da lavoro";
        }
    }

    /** One ingredient: an item, or up to three alternatives ("oak_planks o spruce_planks o ..."). */
    private static String slot(SlotDisplay s, ContextMap context) {
        List<ItemStack> options;
        try {
            options = s.resolveForStacks(context);
        } catch (RuntimeException ex) {
            return "?";
        }
        if (options.isEmpty()) return "";
        if (s instanceof SlotDisplay.TagSlotDisplay tag && tag.tag() instanceof net.minecraft.core.HolderSet.Named<Item> named) {
            return "#" + named.key().location();
        }
        List<String> names = new ArrayList<>();
        for (ItemStack st : options) {
            String n = Things.id(st);
            if (!names.contains(n)) names.add(n);
            if (names.size() == 3) break;
        }
        return String.join(" o ", names) + (options.size() > 3 ? " o altro" : "");
    }

    private static boolean uses(RecipeDisplay d, ContextMap context, Item item) {
        List<SlotDisplay> slots = new ArrayList<>();
        if (d instanceof ShapedCraftingRecipeDisplay sh) slots.addAll(sh.ingredients());
        else if (d instanceof ShapelessCraftingRecipeDisplay sl) slots.addAll(sl.ingredients());
        else if (d instanceof FurnaceRecipeDisplay fu) slots.add(fu.ingredient());
        else if (d instanceof StonecutterRecipeDisplay st) slots.add(st.input());
        else if (d instanceof SmithingRecipeDisplay sm) {
            slots.add(sm.base());
            slots.add(sm.addition());
        }
        for (SlotDisplay s : slots) {
            try {
                for (ItemStack st : s.resolveForStacks(context)) if (st.is(item)) return true;
            } catch (RuntimeException ignored) {
                // a display that cannot be shown here
            }
        }
        return false;
    }

    // ---- small things

    static String id(Block b) {
        Identifier id = BuiltInRegistries.BLOCK.getKey(b);
        return "minecraft".equals(id.getNamespace()) ? id.getPath() : id.toString();
    }

    static String name(ItemStack s) {
        return s.getHoverName().getString() + " [" + Things.id(s) + "]";
    }

    static @Nullable String prop(BlockState s, String name) {
        for (var p : s.getProperties()) {
            if (p.getName().equals(name)) return String.valueOf(s.getValue(p)).toLowerCase(Locale.ROOT);
        }
        return null;
    }

    @SuppressWarnings("unused")
    private static Optional<TagKey<Block>> tag(String spec) {
        Identifier id = Identifier.tryParse(spec);
        return id == null ? Optional.empty() : Optional.of(TagKey.create(net.minecraft.core.registries.Registries.BLOCK, id));
    }
}
