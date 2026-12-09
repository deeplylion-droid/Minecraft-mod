package com.dolci.registry;

import com.dolci.DolciMod;
import com.dolci.deco.CandyMachineBlock;
import com.dolci.deco.ShopSignBlock;
import com.dolci.deco.ShowcaseBlock;
import com.dolci.deco.SugarSackBlock;
import com.dolci.shop.CashRegisterBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModBlocks {
    public static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, DolciMod.MODID);

    /** The cash register: it keeps the total and shows it on its little sign. Scenes start from here. */
    public static final RegistryObject<Block> CASH_REGISTER = BLOCKS.register("cash_register",
            () -> new CashRegisterBlock(BlockBehaviour.Properties.of().mapColor(MapColor.GOLD).strength(1.5F, 6.0F)
                    .sound(SoundType.METAL).noOcclusion()));
    /** A glass showcase with two shelves of sweets. */
    public static final RegistryObject<Block> SHOWCASE = BLOCKS.register("showcase",
            () -> new ShowcaseBlock(BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(1.0F)
                    .sound(SoundType.GLASS).noOcclusion()));
    /** The cotton candy machine: sugar in, spinning, cotton candy out. */
    public static final RegistryObject<Block> CANDY_MACHINE = BLOCKS.register("cotton_candy_machine",
            () -> new CandyMachineBlock(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_PINK).strength(1.5F)
                    .sound(SoundType.METAL).noOcclusion().lightLevel(s -> s.getValue(CandyMachineBlock.RUNNING) ? 7 : 0)));
    /** Sacks of sugar, up to three on one block. */
    public static final RegistryObject<Block> SUGAR_SACK = BLOCKS.register("sugar_sack",
            () -> new SugarSackBlock(BlockBehaviour.Properties.of().mapColor(MapColor.SAND).strength(0.6F)
                    .sound(SoundType.WOOL).noOcclusion()));
    /** The shop sign with the name chosen by the players. */
    public static final RegistryObject<Block> SHOP_SIGN = BLOCKS.register("shop_sign",
            () -> new ShopSignBlock(BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(1.0F)
                    .sound(SoundType.WOOD).noOcclusion().noCollission()));

    private ModBlocks() {
    }
}
