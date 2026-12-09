package com.dolci.registry;

import com.dolci.DolciMod;
import com.dolci.deco.CandyMachineBlockEntity;
import com.dolci.deco.ShopSignBlockEntity;
import com.dolci.deco.ShowcaseBlockEntity;
import com.dolci.shop.CashRegisterBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModBlockEntities {
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, DolciMod.MODID);

    public static final RegistryObject<BlockEntityType<CashRegisterBlockEntity>> CASH_REGISTER = BLOCK_ENTITIES.register("cash_register",
            () -> BlockEntityType.Builder.of(CashRegisterBlockEntity::new, ModBlocks.CASH_REGISTER.get()).build(null));
    public static final RegistryObject<BlockEntityType<ShowcaseBlockEntity>> SHOWCASE = BLOCK_ENTITIES.register("showcase",
            () -> BlockEntityType.Builder.of(ShowcaseBlockEntity::new, ModBlocks.SHOWCASE.get()).build(null));
    public static final RegistryObject<BlockEntityType<CandyMachineBlockEntity>> CANDY_MACHINE = BLOCK_ENTITIES.register("cotton_candy_machine",
            () -> BlockEntityType.Builder.of(CandyMachineBlockEntity::new, ModBlocks.CANDY_MACHINE.get()).build(null));
    public static final RegistryObject<BlockEntityType<ShopSignBlockEntity>> SHOP_SIGN = BLOCK_ENTITIES.register("shop_sign",
            () -> BlockEntityType.Builder.of(ShopSignBlockEntity::new, ModBlocks.SHOP_SIGN.get()).build(null));

    private ModBlockEntities() {
    }
}
