package com.tsunami.bunker;

import com.tsunami.ModSounds;
import com.tsunami.block.ModBlocks;
import com.tsunami.block.PlanterBlock;
import com.tsunami.data.ModData;
import com.tsunami.element.Element;
import com.tsunami.entity.ModEntities;
import com.tsunami.entity.Reactor;
import com.tsunami.game.Game;
import com.tsunami.game.Phase;
import com.tsunami.game.TsunamiData;
import com.tsunami.net.Net;
import com.tsunami.util.Fx;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/**
 * What the furniture of the rooms does when it is clicked: the medical pod heals, the kitchen feeds, the
 * potion machine protects from the next element, the radar tells what is coming, the forge, the lab, the
 * workshop and the terminal open their screens, the planter gives golden food, the pillars and the
 * generator say how they are doing.
 */
public final class Rooms {
    private Rooms() {
    }

    /** The pod heals the same player again only after this long. */
    public static final int POD_COOLDOWN = 1200;
    private static final Map<UUID, Long> POD = new HashMap<>();
    private static final int PERK_KITCHEN = 1;
    private static final int PERK_POTION = 2;
    private static final int PERK_GYM = 4;
    private static final int PERK_ARMOUR = 8;
    /** The regeneration tank of floor 5 heals the same player again after this long (much sooner than the pod). */
    public static final int TANK_COOLDOWN = 400;
    /** How long the gym's and the armour room's boosts of the round last. */
    public static final int PERK_TICKS = 3600;
    private static final Map<UUID, Long> TANK = new HashMap<>();

    public static void use(ServerPlayer p, BlockPos pos, BlockState state) {
        ServerLevel level = (ServerLevel) p.level();
        TsunamiData d = TsunamiData.get(level.getServer());
        Block b = state.getBlock();
        long now = level.getGameTime();
        if (b == ModBlocks.MED_POD) {
            Long last = POD.get(p.getUUID());
            if (last != null && now - last < POD_COOLDOWN) {
                p.sendOverlayMessage(Component.translatable("tsunami.room.pod_wait", (POD_COOLDOWN - (now - last)) / 20).withStyle(ChatFormatting.YELLOW));
                return;
            }
            POD.put(p.getUUID(), now);
            p.setHealth(p.getMaxHealth());
            p.removeEffect(MobEffects.POISON);
            p.removeEffect(MobEffects.WITHER);
            p.removeEffect(MobEffects.DARKNESS);
            p.clearFire();
            p.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 200, 1));
            p.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 1200, 1));
            level.playSound(null, pos, ModSounds.HEAL, SoundSource.BLOCKS, 1.0F, 1.0F);
            Fx.show(level, Fx.HEAL, p, null, p.getX(), p.getY(), p.getZ(), 0, 0, 0, 1.0F);
            p.sendOverlayMessage(Component.translatable("tsunami.room.pod").withStyle(ChatFormatting.GREEN));
        } else if (b == ModBlocks.KITCHEN) {
            if (!perk(p, d, PERK_KITCHEN)) {
                p.sendOverlayMessage(Component.translatable("tsunami.room.kitchen_done").withStyle(ChatFormatting.YELLOW));
                return;
            }
            give(p, new ItemStack(Items.COOKED_BEEF, 6));
            give(p, new ItemStack(Items.BREAD, 4));
            give(p, new ItemStack(Items.GOLDEN_CARROT, 2));
            level.playSound(null, pos, SoundEvents.SMOKER_SMOKE, SoundSource.BLOCKS, 1.0F, 1.0F);
            level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5, 4, 0.2, 0.1, 0.2, 0.01);
            p.sendOverlayMessage(Component.translatable("tsunami.room.kitchen").withStyle(ChatFormatting.GREEN));
        } else if (b == ModBlocks.POTIONS) {
            Element e = d.element();
            if (e == null) {
                return;
            }
            if (!perk(p, d, PERK_POTION)) {
                p.sendOverlayMessage(Component.translatable("tsunami.room.potion_done").withStyle(ChatFormatting.YELLOW));
                return;
            }
            protect(p, e);
            level.playSound(null, pos, SoundEvents.BREWING_STAND_BREW, SoundSource.BLOCKS, 1.0F, 1.0F);
            p.sendOverlayMessage(Component.translatable("tsunami.room.potion", e.title()).withStyle(ChatFormatting.LIGHT_PURPLE));
        } else if (b == ModBlocks.RADAR_TABLE) {
            radar(p, d, now);
        } else if (b == ModBlocks.FORGE) {
            open(p, Screens.FORGE);
        } else if (b == ModBlocks.LAB) {
            open(p, Screens.LAB);
        } else if (b == ModBlocks.WORKBENCH) {
            open(p, Screens.WORKSHOP);
        } else if (b == ModBlocks.TERMINAL) {
            open(p, Screens.TERMINAL);
        } else if (b == ModBlocks.PLANTER) {
            if (state.getValue(PlanterBlock.AGE) >= 3) {
                give(p, new ItemStack(Items.GOLDEN_CARROT, 3));
                if (level.getRandom().nextInt(3) == 0) {
                    give(p, new ItemStack(Items.GOLDEN_APPLE));
                }
                level.setBlock(pos, state.setValue(PlanterBlock.AGE, 0), Block.UPDATE_ALL);
                level.playSound(null, pos, SoundEvents.CROP_BREAK, SoundSource.BLOCKS, 1.0F, 1.0F);
            } else {
                p.sendOverlayMessage(Component.translatable("tsunami.room.planter", state.getValue(PlanterBlock.AGE), 3));
            }
        } else if (b == ModBlocks.WEAPON_RACK) {
            open(p, Screens.ARMORY);
        } else if (b == ModBlocks.WEIGHT_BENCH || b == ModBlocks.TREADMILL) {
            if (!perk(p, d, PERK_GYM)) {
                p.sendOverlayMessage(Component.translatable("tsunami.room.gym_done").withStyle(ChatFormatting.YELLOW));
                return;
            }
            // a training session: three minutes of strength and speed, on top of the gym's lasting boost
            p.addEffect(new MobEffectInstance(MobEffects.STRENGTH, PERK_TICKS, 1));
            p.addEffect(new MobEffectInstance(MobEffects.SPEED, PERK_TICKS, 1));
            p.addEffect(new MobEffectInstance(MobEffects.JUMP_BOOST, PERK_TICKS, 0));
            level.playSound(null, pos, SoundEvents.PLAYER_ATTACK_STRONG, SoundSource.BLOCKS, 1.0F, 0.7F);
            level.playSound(null, pos, ModSounds.ROOM_BOOST, SoundSource.BLOCKS, 1.0F, 1.0F);
            level.sendParticles(ParticleTypes.ANGRY_VILLAGER, p.getX(), p.getY() + 2.1, p.getZ(), 3, 0.3, 0.1, 0.3, 0.0);
            p.sendOverlayMessage(Component.translatable("tsunami.room.gym").withStyle(ChatFormatting.GREEN));
        } else if (b == ModBlocks.ARMOR_STAND) {
            if (!perk(p, d, PERK_ARMOUR)) {
                p.sendOverlayMessage(Component.translatable("tsunami.room.armour_done").withStyle(ChatFormatting.YELLOW));
                return;
            }
            // the armour of the round: a shell of energy that takes the blows first
            p.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, PERK_TICKS, 3));
            p.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, PERK_TICKS, 0));
            level.playSound(null, pos, SoundEvents.ARMOR_EQUIP_NETHERITE.value(), SoundSource.BLOCKS, 1.0F, 0.8F);
            level.playSound(null, pos, ModSounds.ROOM_BOOST, SoundSource.BLOCKS, 1.0F, 0.8F);
            Fx.show(level, Fx.HEAL, p, null, p.getX(), p.getY(), p.getZ(), 0, 0, 0, 1.0F);
            p.sendOverlayMessage(Component.translatable("tsunami.room.armour").withStyle(ChatFormatting.AQUA));
        } else if (b == ModBlocks.REGEN_TANK) {
            Long last = TANK.get(p.getUUID());
            if (last != null && now - last < TANK_COOLDOWN) {
                p.sendOverlayMessage(Component.translatable("tsunami.room.pod_wait", (TANK_COOLDOWN - (now - last)) / 20).withStyle(ChatFormatting.YELLOW));
                return;
            }
            TANK.put(p.getUUID(), now);
            p.setHealth(p.getMaxHealth());
            cleanse(p);
            p.clearFire();
            p.setAirSupply(p.getMaxAirSupply());
            p.getFoodData().eat(20, 1.0F);
            p.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 300, 2));
            p.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 2400, 3));
            level.playSound(null, pos, ModSounds.HEAL, SoundSource.BLOCKS, 1.0F, 0.8F);
            level.playSound(null, pos, SoundEvents.BUBBLE_COLUMN_UPWARDS_AMBIENT, SoundSource.BLOCKS, 1.0F, 1.0F);
            Fx.show(level, Fx.HEAL, p, null, p.getX(), p.getY(), p.getZ(), 0, 0, 0, 1.0F);
            p.sendOverlayMessage(Component.translatable("tsunami.room.tank").withStyle(ChatFormatting.GREEN));
        } else if (b == ModBlocks.AMPLIFIER) {
            p.sendOverlayMessage(Component.translatable("tsunami.room.amplifier", Math.round((Boosts.AMP_DAMAGE - 1.0F) * 100),
                    Math.round((Boosts.AMP_RADIUS - 1.0F) * 100)).withStyle(ChatFormatting.LIGHT_PURPLE));
            level.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.BLOCKS, 1.0F, 1.0F);
        } else if (b == ModBlocks.REFINERY) {
            p.sendOverlayMessage(Component.translatable("tsunami.room.refinery").withStyle(ChatFormatting.GOLD));
            level.playSound(null, pos, SoundEvents.BREWING_STAND_BREW, SoundSource.BLOCKS, 1.0F, 1.3F);
        } else if (b == ModBlocks.LASER_BATTERY) {
            p.sendOverlayMessage(Component.translatable("tsunami.room.battery", d.has(Upgrade.TORRETTE) ? 5 : 0,
                    Math.round(com.tsunami.entity.Turret.RANGE + Boosts.TURRET_RANGE)).withStyle(ChatFormatting.RED));
            level.playSound(null, pos, SoundEvents.BEACON_POWER_SELECT, SoundSource.BLOCKS, 0.8F, 1.6F);
        } else if (b == ModBlocks.FIELD_EMITTER) {
            p.sendOverlayMessage(Component.translatable("tsunami.room.stabiliser", Math.round(d.integrity)).withStyle(ChatFormatting.AQUA));
            level.playSound(null, pos, SoundEvents.BEACON_AMBIENT, SoundSource.BLOCKS, 1.0F, 1.4F);
        } else if (b == ModBlocks.CONDENSER) {
            p.sendOverlayMessage(Component.translatable("tsunami.room.pillars"));
        } else if (b == ModBlocks.GENERATOR) {
            p.sendOverlayMessage(Component.translatable("tsunami.room.generator", Math.round(d.integrity)));
        }
    }

    /** Takes away every harmful effect (the tank's wash). */
    private static void cleanse(ServerPlayer p) {
        java.util.List<net.minecraft.core.Holder<net.minecraft.world.effect.MobEffect>> bad = new java.util.ArrayList<>();
        for (MobEffectInstance i : p.getActiveEffects()) {
            if (i.getEffect().value().getCategory() == net.minecraft.world.effect.MobEffectCategory.HARMFUL) {
                bad.add(i.getEffect());
            }
        }
        for (net.minecraft.core.Holder<net.minecraft.world.effect.MobEffect> h : bad) {
            p.removeEffect(h);
        }
    }

    private static void open(ServerPlayer p, int screen) {
        Game.syncTeam(p.level().getServer());
        Net.send(p, new Net.OpenScreen(screen));
        p.level().playSound(null, p.blockPosition(), ModSounds.CONSOLE_OPEN, SoundSource.BLOCKS, 0.6F, 1.1F);
    }

    private static void give(ServerPlayer p, ItemStack stack) {
        if (!p.getInventory().add(stack)) {
            p.spawnAtLocation((net.minecraft.server.level.ServerLevel) p.level(), stack);
        }
    }

    /** One of each per round (the round = the number of tsunamis so far): true if it was still free. */
    private static boolean perk(ServerPlayer p, TsunamiData d, int bit) {
        Long v = p.getAttached(ModData.PERKS);
        long round = d.tsunamis + 1L;
        long bits = v != null && (v >> 8) == round ? v & 0xFF : 0L;
        if ((bits & bit) != 0) {
            return false;
        }
        p.setAttached(ModData.PERKS, (round << 8) | bits | bit);
        return true;
    }

    /** The potion machine's protection against an element (five minutes). */
    public static void protect(ServerPlayer p, Element e) {
        switch (e) {
            case ACQUA -> {
                p.addEffect(new MobEffectInstance(MobEffects.WATER_BREATHING, 6000, 0));
                p.addEffect(new MobEffectInstance(MobEffects.DOLPHINS_GRACE, 6000, 0));
            }
            case LAVA -> p.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 6000, 0));
            case ACIDO -> p.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 6000, 1));
            case NATURA -> {
                p.addEffect(new MobEffectInstance(MobEffects.STRENGTH, 6000, 0));
                p.addEffect(new MobEffectInstance(MobEffects.SPEED, 6000, 0));
            }
            case VUOTO -> {
                p.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 6000, 0));
                p.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 6000, 0));
            }
            case TEMPESTA -> {
                p.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 6000, 1));
                p.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 6000, 0));
            }
            case SABBIA -> {
                p.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 6000, 0));
                p.addEffect(new MobEffectInstance(MobEffects.SPEED, 6000, 1));
            }
            case ORO -> {
                p.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 6000, 0));
                p.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 6000, 0));
            }
            case GLITCH -> {
                p.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 6000, 0));
                p.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 6000, 0));
            }
        }
    }

    /** The radar table: what comes next and when. */
    private static void radar(ServerPlayer p, TsunamiData d, long now) {
        Element e = d.element();
        if (e == null) {
            p.sendOverlayMessage(Component.translatable("tsunami.radar.clear").withStyle(ChatFormatting.GREEN));
            return;
        }
        Component msg = switch (d.phase) {
            case CALM -> Component.translatable("tsunami.radar.calm", e.title(), Math.max(0L, (d.phaseEnd - now) / 20));
            case TITAN, WAVE -> Component.translatable("tsunami.radar.coming", e.title());
            case FLOOD, RECEDE -> Component.translatable("tsunami.radar.flood", e.title(), Math.round(d.integrity));
            case SIEGE -> Component.translatable("tsunami.radar.siege", com.tsunami.siege.Siege.alive());
            case BOSS -> Component.translatable("tsunami.radar.boss", e.title());
            default -> Component.translatable("tsunami.radar.clear");
        };
        p.sendOverlayMessage(msg);
        p.level().playSound(null, p.blockPosition(), SoundEvents.NOTE_BLOCK_BIT.value(), SoundSource.BLOCKS, 0.6F, 1.8F);
    }

    /** The condenser pillars: during a flood they draw essence out of it (every 3 seconds, per pillar room). */
    public static void condense(ServerLevel level, TsunamiData d, Element e) {
        if (d.phase != Phase.FLOOD || d.breachStart != 0L) {
            return;
        }
        int n = Boosts.essence(d, 1);
        d.bank[e.ordinal()] += n;
        d.earned[e.ordinal()] += n;
        d.changed();
        Game.syncTeam(level.getServer());
        BlockPos c = d.centre();
        for (int slot : Upgrade.PILASTRI.pads()) {
            BlockPos pad = RoomTemplates.padPos(c, d.facing, Upgrade.PILASTRI.floor, slot);
            level.sendParticles(new DustParticleOptions(e.colour, 1.5F), pad.getX() + 0.5, pad.getY() + 2.5, pad.getZ() + 0.5, 30, 2.5, 1.2, 2.5, 0.0);
            level.playSound(null, pad, SoundEvents.BEACON_AMBIENT, SoundSource.BLOCKS, 0.6F, 1.5F);
        }
        lightPillars(level, d, true);
    }

    /** The pillars glow while they work. */
    public static void lightPillars(ServerLevel level, TsunamiData d, boolean lit) {
        light(level, d, Upgrade.PILASTRI, ModBlocks.CONDENSER, lit);
    }

    /**
     * Switches the {@code lit} of every {@code block} of a room on or off, at the cells of the room's template
     * (both halves of the two-block ones are in the template).
     */
    public static void light(ServerLevel level, TsunamiData d, Upgrade u, Block block, boolean lit) {
        RoomTemplates.Template t = RoomTemplates.get(level.getServer(), u.id);
        if (t == null || !d.has(u)) {
            return;
        }
        BlockPos c = d.centre();
        for (int slot : u.pads()) {
            BlockPos pad = RoomTemplates.padPos(c, d.facing, u.floor, slot);
            net.minecraft.core.Direction out = Layout.dir(d.facing, slot);
            for (RoomTemplates.Cell cell : t.cells()) {
                if (!cell.state().is(block)) {
                    continue;
                }
                BlockPos q = pad.above().offset(Layout.templateOffset(out, cell.x(), cell.y(), cell.z()));
                BlockState s = level.getBlockState(q);
                if (s.is(block) && s.hasProperty(net.minecraft.world.level.block.state.properties.BlockStateProperties.LIT)
                        && s.getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.LIT) != lit) {
                    level.setBlock(q, s.setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.LIT, lit), Construction.FLAGS);
                }
            }
        }
    }

    /** The reactor comes up in the core chamber once its room is built. */
    public static void reactor(ServerLevel level, TsunamiData d) {
        BlockPos c = d.centre();
        int slot = Upgrade.REATTORE.pads()[0];
        BlockPos at = RoomTemplates.marker(level.getServer(), Upgrade.REATTORE, c, d.facing, slot, "reactor");
        if (at == null) {
            BlockPos pad = RoomTemplates.padPos(c, d.facing, Upgrade.REATTORE.floor, slot);
            at = pad.above();
        }
        if (!level.getEntitiesOfClass(Reactor.class, new AABB(at).inflate(4.0)).isEmpty()) {
            return;
        }
        // the room's back wall is 2.5 blocks behind the marker: half a block towards the shaft keeps it clear
        net.minecraft.core.Direction out = Layout.dir(d.facing, slot);
        Reactor r = ModEntities.REATTORE.create(level, EntitySpawnReason.EVENT);
        if (r != null) {
            r.snapTo(at.getX() + 0.5 - out.getStepX() * 0.5, at.getY(), at.getZ() + 0.5 - out.getStepZ() * 0.5,
                    out.toYRot() + 180.0F, 0.0F);
            level.addFreshEntity(r);
            level.playSound(null, at, ModSounds.REACTOR, SoundSource.BLOCKS, 2.0F, 0.7F);
            Fx.ring(level, at.getX() + 0.5, at.getY() + 0.2, at.getZ() + 0.5, 4.0F);
        }
    }

    /** The beds are there: everybody is told to sleep in them to come back in the bunker. */
    public static void bedsReady(ServerLevel level, TsunamiData d) {
        for (ServerPlayer p : level.getServer().getPlayerList().getPlayers()) {
            p.sendSystemMessage(Component.translatable("tsunami.room.beds").withStyle(ChatFormatting.AQUA));
        }
    }
}
