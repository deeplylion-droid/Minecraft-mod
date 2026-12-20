package com.claudetto.body;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Prediction;
import net.minecraft.util.context.ContextMap;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.item.crafting.display.RecipeDisplay;
import net.minecraft.world.item.crafting.display.SlotDisplayContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Crafts with the ingredients in his bag, using the game's own recipes. Recipes that do not fit a 2x2 grid need a
 * crafting table within 6 blocks: if he has one in the bag he puts it down first.
 */
public final class CraftTask implements Task {
    /** What he may make: the item asked for first, then the same thing in other woods (birch planks instead of oak). */
    private final List<Item> items;
    private final String name;
    private final int wanted;
    private int made, ticks;
    /** What came out (birch planks when he was asked for oak planks and had birch logs). */
    private @Nullable String madeName;
    private @Nullable String outcome;
    private @Nullable List<RecipeHolder<CraftingRecipe>> recipes;

    public CraftTask(List<Item> items, String name, int wanted) {
        this.items = items;
        this.name = name;
        this.wanted = Math.max(1, Math.min(wanted, 64));
    }

    @Override
    public Status tick(Body b, ServerPlayer p) {
        ServerLevel level = (ServerLevel) p.level();
        if (recipes == null) {
            recipes = findRecipes(level);
            if (recipes.isEmpty()) {
                outcome = "Non conosco una ricetta per " + name + ".";
                return Status.FAILED;
            }
        }
        if (made >= wanted) {
            outcome = "Ho craftato " + made + " " + (madeName != null ? madeName : name) + ".";
            return Status.DONE;
        }
        if (++ticks % 6 != 0) return Status.RUNNING;
        String missing = null;
        String missingIngredient = null;
        for (RecipeHolder<CraftingRecipe> holder : recipes) {
            CraftingRecipe recipe = holder.value();
            int w = 2, h = 2;
            if (recipe instanceof ShapedRecipe shaped) {
                w = shaped.getWidth();
                h = shaped.getHeight();
            } else {
                int n = recipe.placementInfo().ingredients().size();
                if (n > 4) w = h = 3;
            }
            if ((w > 2 || h > 2) && !nearTable(level, p)) {
                if (!placeTable(level, p)) {
                    missing = "un banco da lavoro";
                    continue;
                }
            }
            String[] lacking = new String[1];
            Plan plan = plan(p, recipe, lacking);
            if (plan == null) {
                if (missingIngredient == null) missingIngredient = lacking[0];
                continue;
            }
            if (!recipe.matches(plan.input, level)) continue;
            ItemStack out = recipe.assemble(plan.input);
            if (out.isEmpty()) continue;
            NonNullList<ItemStack> remaining = recipe.getRemainingItems(plan.input);
            Inventory inv = p.getInventory();
            for (int slot : plan.slots) inv.getItem(slot).shrink(1);
            for (ItemStack r : remaining) give(p, r);
            made += out.getCount();
            madeName = Things.id(out);
            give(p, out);
            Body.swing(p);
            return Status.RUNNING;
        }
        if (made > 0) {
            outcome = "Ho craftato " + made + " " + (madeName != null ? madeName : name) + " (poi mi sono finiti gli ingredienti).";
            return Status.DONE;
        }
        if (missingIngredient != null) outcome = "Non posso craftare " + name + ": mi manca " + missingIngredient + ".";
        else if (missing != null) outcome = "Non posso craftare " + name + ": mi serve un banco da lavoro (qui vicino non c'è e non ne ho uno).";
        else outcome = "Non posso craftare " + name + ".";
        return Status.FAILED;
    }

    private List<RecipeHolder<CraftingRecipe>> findRecipes(ServerLevel level) {
        List<RecipeHolder<CraftingRecipe>> found = new ArrayList<>();
        ContextMap context = SlotDisplayContext.fromLevel(level);
        for (Item item : items) {
            for (RecipeHolder<?> holder : level.getServer().getRecipeManager().getRecipes()) {
                if (!(holder.value() instanceof CraftingRecipe recipe)) continue;
                for (RecipeDisplay display : recipe.display()) {
                    ItemStack result = display.result().resolveForFirstStack(context);
                    if (result.is(item)) {
                        @SuppressWarnings("unchecked")
                        RecipeHolder<CraftingRecipe> h = (RecipeHolder<CraftingRecipe>) holder;
                        found.add(h);
                        break;
                    }
                }
            }
        }
        return found;
    }

    private record Plan(CraftingInput input, int[] slots) {}

    /** Which bag slots go in which grid cell; null if something is missing. */
    private static @Nullable Plan plan(ServerPlayer p, CraftingRecipe recipe, String[] lacking) {
        List<Optional<Ingredient>> cells = new ArrayList<>();
        int w, h;
        if (recipe instanceof ShapedRecipe shaped) {
            w = shaped.getWidth();
            h = shaped.getHeight();
            cells.addAll(shaped.getIngredients());
        } else {
            List<Ingredient> ingredients = recipe.placementInfo().ingredients();
            int n = ingredients.size();
            w = n <= 1 ? 1 : n <= 4 ? 2 : 3;
            h = (n + w - 1) / w;
            for (Ingredient i : ingredients) cells.add(Optional.of(i));
            while (cells.size() < w * h) cells.add(Optional.empty());
        }
        Inventory inv = p.getInventory();
        int[] used = new int[inv.getContainerSize()];
        List<ItemStack> grid = new ArrayList<>();
        List<Integer> slots = new ArrayList<>();
        for (Optional<Ingredient> cell : cells) {
            if (cell.isEmpty()) {
                grid.add(ItemStack.EMPTY);
                continue;
            }
            int found = -1;
            for (int i = 0; i < 36; i++) {
                ItemStack s = inv.getItem(i);
                if (!s.isEmpty() && s.getCount() > used[i] && cell.get().test(s)) {
                    found = i;
                    break;
                }
            }
            if (found < 0) {
                lacking[0] = describe(cell.get());
                return null;
            }
            used[found]++;
            slots.add(found);
            grid.add(inv.getItem(found).copyWithCount(1));
        }
        return new Plan(CraftingInput.of(w, h, grid), slots.stream().mapToInt(Integer::intValue).toArray());
    }

    /** "oak_planks" or "oak_planks (o simili)" for an ingredient that takes many items. */
    private static String describe(Ingredient ingredient) {
        List<String> ids = ingredient.items().limit(2).map(h -> Things.id(new ItemStack(h.value()))).toList();
        if (ids.isEmpty()) return "un ingrediente";
        return ids.size() > 1 ? ids.get(0) + " (o simili)" : ids.get(0);
    }

    private static void give(ServerPlayer p, ItemStack stack) {
        if (stack.isEmpty()) return;
        if (!p.getInventory().add(stack) && !stack.isEmpty()) p.drop(stack, false, Prediction.SERVER_ONLY);
    }

    private static boolean nearTable(ServerLevel level, ServerPlayer p) {
        BlockPos c = p.blockPosition();
        for (BlockPos pos : BlockPos.betweenClosed(c.offset(-6, -3, -6), c.offset(6, 3, 6))) {
            if (level.getBlockState(pos).is(Blocks.CRAFTING_TABLE)) return true;
        }
        return false;
    }

    /** Puts down a crafting table from the bag, on the ground in front of him. */
    private static boolean placeTable(ServerLevel level, ServerPlayer p) {
        if (!Body.hold(p, s -> s.is(Items.CRAFTING_TABLE))) return false;
        Direction f = p.getDirection();
        for (BlockPos spot : new BlockPos[]{p.blockPosition().relative(f), p.blockPosition().relative(f.getClockWise()),
                p.blockPosition().relative(f.getCounterClockWise()), p.blockPosition().relative(f.getOpposite())}) {
            BlockPos below = spot.below();
            if (!level.getBlockState(spot).canBeReplaced() || !level.getBlockState(below).isFaceSturdy(level, below, Direction.UP)) continue;
            BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(below).add(0, 0.5, 0), Direction.UP, below, false);
            if (p.gameMode.useItemOn(p, level, p.getMainHandItem(), InteractionHand.MAIN_HAND, hit).consumesAction()) {
                Body.swing(p);
                return level.getBlockState(spot).is(Blocks.CRAFTING_TABLE);
            }
        }
        return false;
    }

    @Override
    public @Nullable String outcome() {
        return outcome;
    }

    @Override
    public String describe() {
        return "sto craftando " + name;
    }
}
