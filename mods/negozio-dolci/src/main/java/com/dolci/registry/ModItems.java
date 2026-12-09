package com.dolci.registry;

import com.dolci.DolciMod;
import com.dolci.director.DirectorRemoteItem;
import com.dolci.money.BanknoteItem;
import com.dolci.sweet.Sweet;
import com.dolci.sweet.SweetItem;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModItems {
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, DolciMod.MODID);
    public static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, DolciMod.MODID);

    public static final Map<Sweet, RegistryObject<Item>> SWEETS = new EnumMap<>(Sweet.class);

    static {
        for (Sweet sweet : Sweet.values()) {
            SWEETS.put(sweet, ITEMS.register(sweet.itemId, () -> new SweetItem(sweet, new Item.Properties().stacksTo(64))));
        }
    }

    public static final RegistryObject<Item> BANKNOTE_1 = ITEMS.register("banknote_1", () -> new BanknoteItem(1, new Item.Properties()));
    public static final RegistryObject<Item> BANKNOTE_10 = ITEMS.register("banknote_10", () -> new BanknoteItem(10, new Item.Properties()));
    public static final RegistryObject<Item> BANKNOTE_100 = ITEMS.register("banknote_100",
            () -> new BanknoteItem(100, new Item.Properties().rarity(Rarity.UNCOMMON)));
    public static final RegistryObject<Item> DIRECTOR_REMOTE = ITEMS.register("director_remote",
            () -> new DirectorRemoteItem(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC)));

    public static final RegistryObject<Item> CASH_REGISTER = block("cash_register", ModBlocks.CASH_REGISTER);
    public static final RegistryObject<Item> SHOWCASE = block("showcase", ModBlocks.SHOWCASE);
    public static final RegistryObject<Item> CANDY_MACHINE = block("cotton_candy_machine", ModBlocks.CANDY_MACHINE);
    public static final RegistryObject<Item> SUGAR_SACK = block("sugar_sack", ModBlocks.SUGAR_SACK);
    public static final RegistryObject<Item> SHOP_SIGN = block("shop_sign", ModBlocks.SHOP_SIGN);

    public static final RegistryObject<CreativeModeTab> TAB = TABS.register("negozio", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.dolci"))
            .icon(() -> new ItemStack(SWEETS.get(Sweet.BALLOON).get()))
            .displayItems((params, output) -> {
                for (RegistryObject<Item> item : ITEMS.getEntries()) {
                    output.accept(item.get());
                }
            })
            .build());

    private static RegistryObject<Item> block(String name, RegistryObject<? extends net.minecraft.world.level.block.Block> block) {
        return ITEMS.register(name, () -> new BlockItem(block.get(), new Item.Properties()));
    }

    public static Item sweet(Sweet sweet) {
        return SWEETS.get(sweet).get();
    }

    private ModItems() {
    }
}
