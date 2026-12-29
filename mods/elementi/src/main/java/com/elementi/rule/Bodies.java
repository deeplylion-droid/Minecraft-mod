package com.elementi.rule;

import com.elementi.Elementi;
import com.elementi.ModDamage;
import com.elementi.ModParticles;
import com.elementi.ModSounds;
import com.elementi.config.Settings;
import com.elementi.data.Gauge;
import com.elementi.data.Look;
import com.elementi.data.ModData;
import com.elementi.element.Element;
import com.elementi.game.Match;
import com.elementi.game.MatchData;
import com.elementi.game.Member;
import com.elementi.net.Fx;
import com.elementi.power.Powers;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

/**
 * What the elements do to who has them, all the time: the gifts (fire does not burn, air does not fall...) and the prices
 * (rain on fire, the Nether on water, thunder's friends, what gas cannot hold).
 */
public final class Bodies {
    private Bodies() {
    }

    /** What the server remembers of a player between one tick and the next (not saved). */
    private static final class State {
        /** Fire's warmth and water's dampness, 100 = all; thunder's charge and gas's pressure, 100 = here it comes. */
        float warmth = 100.0F;
        float damp = 100.0F;
        float charge;
        float pressure;
        /** How fast the pressure grows this time. */
        float hurry = 1.0F;
        int hurt;
        int safeFall;
        int pain;
        int peg;
        int shower;
        boolean sunk;
        int wet;
    }

    private static final Map<UUID, State> STATES = new HashMap<>();
    /** Mobs and friends thrown in the air by a friend of theirs do not get hurt when they land. */
    private static final int LANDED = 6;

    // ---- how fast the bars move, per tick
    private static final float WATER_COOLS = 5.0F;
    private static final float RAIN_COOLS = 1.25F;
    private static final float WARMS = 2.0F;
    /** Thunder shocks who is this near (blocks), and everybody in the same water. */
    private static final double SHOCK_NEAR = 1.7;
    private static final double SHOCK_WATER = 6.0;
    /** Who is this near when one escapes. */
    private static final double SMELL = 6.0;
    private static final double WAKES = 24.0;

    public static void init() {
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> {
            if (source.is(DamageTypeTags.IS_FALL) && entity instanceof ServerPlayer p && STATES.get(p.getUUID()) instanceof State s && s.safeFall > 0) {
                return false;
            }
            if (!(entity instanceof ServerPlayer p)) {
                return true;
            }
            Element e = Rules.active(p);
            if (e == null || !Settings.get().gift(e)) {
                return true;
            }
            return switch (e) {
                case FUOCO -> !source.is(DamageTypeTags.IS_FIRE);
                case ARIA -> !source.is(DamageTypeTags.IS_FALL);
                case FULMINE -> !source.is(DamageTypeTags.IS_LIGHTNING);
                default -> true;
            };
        });
        ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, base, taken, blocked) -> {
            if (source.getDirectEntity() instanceof ServerPlayer p && source.getEntity() == p && entity != p && Rules.is(p, Element.FUOCO)
                    && Settings.get().gift(Element.FUOCO) && !(entity instanceof Player) && source.is(net.minecraft.world.damagesource.DamageTypes.PLAYER_ATTACK)) {
                entity.igniteForSeconds(4.0F);
            }
        });
    }

    private static State state(Player p) {
        return STATES.computeIfAbsent(p.getUUID(), id -> new State());
    }

    public static void reset() {
        STATES.clear();
    }

    public static void forget(ServerPlayer p) {
        STATES.remove(p.getUUID());
    }

    // ------------------------------------------------------------------ becoming an element

    /** He is this element from now on (null = nobody special). */
    public static void become(ServerPlayer p, @Nullable Element e) {
        float part = p.getHealth() / Math.max(1.0F, p.getMaxHealth());
        ModData.setElement(p, e);
        STATES.put(p.getUUID(), new State());
        ModData.set(p, Look.NONE);
        ModData.set(p, Gauge.NONE);
        for (MobEffectInstance effect : List.copyOf(p.getActiveEffects())) {
            if (ours(effect)) {
                p.removeEffect(effect.getEffect());
            }
        }
        refresh(p);
        if (p.isAlive()) {
            p.setHealth(Math.max(1.0F, part * p.getMaxHealth()));
        }
    }

    /** The effects given by the mod have no icon and no swirls: that is how they are told from a potion's. */
    private static boolean ours(MobEffectInstance e) {
        return !e.showIcon() && !e.isVisible() && (e.is(MobEffects.FIRE_RESISTANCE) || e.is(MobEffects.CONDUIT_POWER) || e.is(MobEffects.DOLPHINS_GRACE));
    }

    /** The attributes of his element (again after a death, or when the file changes). */
    public static void refresh(ServerPlayer p) {
        Element e = MatchData.get(p.level().getServer()).playing() ? ModData.element(p) : null;
        Settings s = Settings.get();
        boolean gift = e != null && s.gift(e);
        boolean price = e != null && s.price(e);
        modifier(p, Attributes.MAX_HEALTH, "terra_vita", e == Element.TERRA && gift ? s.n("terra_cuori") * 2.0 : 0.0, AttributeModifier.Operation.ADD_VALUE);
        modifier(p, Attributes.MAX_HEALTH, "aria_vita", e == Element.ARIA && price ? s.n("aria_vita") - 1.0 : 0.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        modifier(p, Attributes.FALL_DAMAGE_MULTIPLIER, "aria_caduta", e == Element.ARIA && gift ? -1.0 : 0.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        modifier(p, Attributes.MOVEMENT_SPEED, "fulmine_velocita", e == Element.FULMINE && gift ? 0.3 : 0.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        modifier(p, Attributes.SUBMERGED_MINING_SPEED, "acqua_scavo", e == Element.ACQUA && gift ? 0.8 : 0.0, AttributeModifier.Operation.ADD_VALUE);
        modifier(p, Attributes.WATER_MOVEMENT_EFFICIENCY, "acqua_nuoto", e == Element.ACQUA && gift ? 1.0 : 0.0, AttributeModifier.Operation.ADD_VALUE);
        if (p.getHealth() > p.getMaxHealth()) {
            p.setHealth(p.getMaxHealth());
        }
    }

    private static void modifier(ServerPlayer p, Holder<Attribute> attribute, String name, double amount, AttributeModifier.Operation op) {
        AttributeInstance a = p.getAttribute(attribute);
        if (a == null) {
            return;
        }
        var id = Elementi.id(name);
        AttributeModifier now = a.getModifier(id);
        if (amount == 0.0) {
            if (now != null) {
                a.removeModifier(id);
            }
        } else if (now == null || now.amount() != amount) {
            a.addOrUpdateTransientModifier(new AttributeModifier(id, amount, op));
        }
    }

    // ------------------------------------------------------------------ every tick

    public static void tick(MinecraftServer server, MatchData d) {
        for (ServerPlayer p : List.copyOf(server.getPlayerList().getPlayers())) {
            State s = STATES.get(p.getUUID());
            Element e = ModData.element(p);
            if (e == null && s == null) {
                continue;
            }
            if (s == null) {
                s = state(p);
            }
            if (s.safeFall > 0 && (--s.safeFall == 0 || p.onGround() && s.safeFall > LANDED && p.getDeltaMovement().y <= 0.0)) {
                s.safeFall = Math.min(s.safeFall, LANDED);
            }
            s.pain = Math.max(0, s.pain - 1);
            s.peg = Math.max(0, s.peg - 1);
            s.shower = Math.max(0, s.shower - 1);
            s.wet = Math.max(0, s.wet - 1);
            int bar = -1;
            if (e != null && d.playing() && !d.paused && p.isAlive() && !p.isSpectator()) {
                if (server.getTickCount() % 20 == 0) {
                    refresh(p);
                }
                bar = switch (e) {
                    case FUOCO -> fire(p, s);
                    case ACQUA -> water(p, s);
                    case TERRA -> earth(p, s);
                    case ARIA -> -1;
                    case FULMINE -> thunder(p, s, d);
                    case PUZZA -> gas(p, s, d);
                };
            }
            ModData.set(p, new Look(s.pain > 0, s.peg > 0, e == Element.FULMINE && s.charge >= 100.0F && Rules.pays(p, Element.FULMINE)));
            Gauge g = ModData.gauge(p);
            if (g.bar() != bar) {
                ModData.set(p, g.bar(bar));
            }
        }
    }

    private static int fire(ServerPlayer p, State s) {
        ServerLevel level = p.level();
        if (Settings.get().gift(Element.FUOCO)) {
            hidden(p, MobEffects.FIRE_RESISTANCE);
            if (p.getRemainingFireTicks() > 0) {
                p.clearFire();
            }
        }
        if (!Rules.pays(p, Element.FUOCO)) {
            s.warmth = 100.0F;
            return -1;
        }
        boolean water = p.isInWater() || s.wet > 0;
        boolean rain = !water && p.isInWaterOrRain();
        s.warmth = Math.clamp(s.warmth + (water ? -WATER_COOLS : rain ? -RAIN_COOLS : WARMS), 0.0F, 100.0F);
        if ((water || rain) && p.tickCount % 3 == 0) {
            particles(p, ModParticles.STEAM, 1, 0.3, 0.5, 0.02);
        }
        if (water && p.tickCount % 24 == 0) {
            sound(p, ModSounds.STEAM, 0.7F, 0.95F + p.getRandom().nextFloat() * 0.15F);
        }
        if (s.warmth <= 0.0F && (water || rain)) {
            if (--s.hurt <= 0) {
                s.hurt = water ? 20 : 40;
                pay(p, s, Element.FUOCO, ModDamage.STEAM, Settings.get().f("pioggia_danno"), ModSounds.STEAM);
            }
        } else {
            s.hurt = 0;
        }
        return s.warmth >= 100.0F ? -1 : Math.round(s.warmth);
    }

    private static boolean dries(ServerPlayer p) {
        return p.level().dimension() == Level.NETHER;
    }

    private static int water(ServerPlayer p, State s) {
        if (Settings.get().gift(Element.ACQUA)) {
            if (p.isInWater()) {
                hidden(p, MobEffects.CONDUIT_POWER);
                hidden(p, MobEffects.DOLPHINS_GRACE);
            } else {
                for (Holder<MobEffect> h : List.of(MobEffects.CONDUIT_POWER, MobEffects.DOLPHINS_GRACE)) {
                    if (p.getEffect(h) instanceof MobEffectInstance i && ours(i)) {
                        p.removeEffect(h);
                    }
                }
            }
            p.setAirSupply(p.getMaxAirSupply());
        }
        if (!Rules.pays(p, Element.ACQUA)) {
            s.damp = 100.0F;
            return -1;
        }
        boolean dry = dries(p) && s.shower <= 0 && !p.isInWater();
        int seconds = Math.max(1, (int) Settings.get().n("nether_secondi"));
        s.damp = Math.clamp(s.damp + (dry ? -100.0F / (seconds * 20.0F) : 4.0F), 0.0F, 100.0F);
        if (s.damp <= 0.0F) {
            if (p.tickCount % 10 == 0) {
                particles(p, ModParticles.STEAM, 1, 0.3, 0.5, 0.01);
            }
            if (--s.hurt <= 0) {
                s.hurt = 40;
                pay(p, s, Element.ACQUA, ModDamage.DRY, Settings.get().f("nether_danno"), ModSounds.DRY);
            }
        } else {
            s.hurt = 0;
        }
        return s.damp >= 100.0F && !dry ? -1 : Math.round(s.damp);
    }

    private static int earth(ServerPlayer p, State s) {
        if (!Rules.pays(p, Element.TERRA)) {
            return -1;
        }
        boolean under = p.isEyeInFluid(FluidTags.WATER);
        if (under && !s.sunk) {
            s.sunk = true;
            s.pain = 30;
            Fx.to(p, Fx.PRICE, Element.TERRA.ordinal(), 0, "");
            sound(p, ModSounds.SINK, 1.0F, 1.0F);
        } else if (!p.isInWater()) {
            s.sunk = false;
        }
        return -1;
    }

    private static int thunder(ServerPlayer p, State s, MatchData d) {
        if (p.getRemainingFireTicks() > 0 && Settings.get().gift(Element.FULMINE) && p.level().isThundering() && p.level().canSeeSky(p.blockPosition())) {
            p.clearFire();
        }
        if (!Rules.pays(p, Element.FULMINE)) {
            s.charge = 0.0F;
            return -1;
        }
        s.charge = Math.min(100.0F, s.charge + 100.0F / Math.max(1.0F, Settings.get().f("scossa_secondi") * 20.0F));
        if (s.charge >= 100.0F) {
            ServerPlayer near = null;
            boolean water = p.isInWater();
            for (ServerPlayer q : p.level().players()) {
                if (q != p && q.isAlive() && !q.isSpectator() && d.member(q.getUUID()) != null
                        && (q.distanceToSqr(p) < SHOCK_NEAR * SHOCK_NEAR || water && q.isInWater() && q.distanceToSqr(p) < SHOCK_WATER * SHOCK_WATER)) {
                    near = q;
                    break;
                }
            }
            if (near != null) {
                shock(p, s, d, water && near.isInWater());
            }
        }
        return Math.round(s.charge);
    }

    /** Thunder touched somebody: he gets it, and in the water everybody does. */
    private static void shock(ServerPlayer p, State s, MatchData d, boolean water) {
        s.charge = 0.0F;
        ServerLevel level = p.level();
        double reach = water ? SHOCK_WATER : SHOCK_NEAR;
        float damage = Settings.get().f("scossa_danno") * (water ? 1.5F : 1.0F);
        for (ServerPlayer q : List.copyOf(level.players())) {
            if (q == p || !q.isAlive() || q.isSpectator() || d.member(q.getUUID()) == null || q.distanceToSqr(p) > reach * reach || water && !q.isInWater()) {
                continue;
            }
            ModDamage.hurt(level, q, ModDamage.source(level, ModDamage.SHOCK, p), q.isInWaterOrRain() && !water ? damage * 1.5F : damage);
            q.push((q.getX() - p.getX()) * 0.5, 0.25, (q.getZ() - p.getZ()) * 0.5);
            sync(q);
            Fx.show(level, Fx.ARC, p, p.position().add(0, 1.0, 0), q.position().add(0, 1.0, 0), 0.5);
            Fx.on(level, Fx.SHOCK, q, 1.0);
            Fx.to(q, Fx.FRIEND, Element.FULMINE.ordinal(), 0, p.getGameProfile().name());
        }
        Fx.on(level, Fx.SHOCK, p, 0.6);
        sound(p, ModSounds.SHOCK, 1.0F, 1.0F);
        Member m = d.member(p.getUUID());
        if (m != null) {
            m.pain += damage;
        }
        Fx.to(p, Fx.PRICE, Element.FULMINE.ordinal(), 0, "");
    }

    private static int gas(ServerPlayer p, State s, MatchData d) {
        if (Settings.get().gift(Element.PUZZA)) {
            for (Holder<MobEffect> h : List.of(MobEffects.POISON, MobEffects.NAUSEA, MobEffects.HUNGER)) {
                if (p.hasEffect(h)) {
                    p.removeEffect(h);
                }
            }
        }
        // the friends near him wear the peg
        if (p.tickCount % 10 == 0) {
            for (ServerPlayer q : p.level().players()) {
                if (q != p && q.isAlive() && !q.isSpectator() && d.member(q.getUUID()) != null && ModData.element(q) != Element.PUZZA && q.distanceToSqr(p) < 16.0) {
                    peg(q, 30);
                }
            }
        }
        if (!Rules.pays(p, Element.PUZZA)) {
            s.pressure = 0.0F;
            return -1;
        }
        s.pressure += s.hurry * 100.0F / Math.max(1.0F, Settings.get().f("gas_secondi") * 20.0F);
        if (s.pressure >= 100.0F) {
            escaped(p, s);
        }
        return Math.min(100, Math.round(s.pressure));
    }

    /** He could not hold it. */
    private static void escaped(ServerPlayer p, State s) {
        ServerLevel level = p.level();
        relief(p);
        level.playSound(null, p.getX(), p.getY() + 0.8, p.getZ(), ModSounds.ESCAPED, SoundSource.PLAYERS, 2.0F, 0.95F + p.getRandom().nextFloat() * 0.1F);
        Fx.on(level, Fx.FART, p, 1.0);
        Fx.to(p, Fx.PRICE, Element.PUZZA.ordinal(), 0, "");
        MatchData d = MatchData.get(level.getServer());
        Member m = d.member(p.getUUID());
        if (m != null) {
            m.pain += 1.0F;
        }
        for (ServerPlayer q : level.players()) {
            if (q != p && q.isAlive() && !q.isSpectator() && ModData.element(q) != Element.PUZZA && q.distanceToSqr(p) < SMELL * SMELL) {
                stink(q, p, 100);
            }
        }
        // and everything that sleeps around him hears it
        for (Mob mob : level.getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(WAKES, 12.0, WAKES), x -> x instanceof Enemy && x.isAlive() && x.getTarget() == null)) {
            ServerPlayer victim = null;
            double best = Double.MAX_VALUE;
            for (ServerPlayer q : level.players()) {
                if (Match.canPlay(q) && q.isAlive() && mob.canAttack(q) && q.distanceToSqr(mob) < best) {
                    best = q.distanceToSqr(mob);
                    victim = q;
                }
            }
            if (victim != null && best < (WAKES + 12.0) * (WAKES + 12.0)) {
                mob.setTarget(victim);
            }
        }
        DragonFart.smelled(p);
    }

    /** The pressure goes down (a power of his does it). */
    public static void relief(ServerPlayer p) {
        State s = state(p);
        s.pressure = 0.0F;
        s.hurry = 0.75F + p.getRandom().nextFloat() * 0.7F;
    }

    // ------------------------------------------------------------------ what the powers do to somebody

    /** A friend in the smell: nausea, the peg, and he says so. */
    public static void stink(ServerPlayer q, @Nullable Entity by, int ticks) {
        boolean already = q.hasEffect(MobEffects.NAUSEA);
        q.addEffect(new MobEffectInstance(MobEffects.NAUSEA, ticks, 0, false, false, true));
        peg(q, ticks);
        if (!already) {
            sound(q, ModSounds.RETCH, 0.9F, 0.9F + q.getRandom().nextFloat() * 0.25F);
            if (by instanceof ServerPlayer p) {
                Fx.to(q, Fx.FRIEND, Element.PUZZA.ordinal(), 0, p.getGameProfile().name());
            }
        }
    }

    public static void peg(ServerPlayer q, int ticks) {
        State s = state(q);
        s.peg = Math.max(s.peg, ticks);
    }

    /** Fire under the wave or the shower of a friend. */
    public static void soak(ServerPlayer q, int ticks) {
        state(q).wet = Math.max(state(q).wet, ticks);
    }

    /** Water on his own head: no longer dry. */
    public static void shower(ServerPlayer p) {
        State s = state(p);
        s.shower = 40;
        s.damp = 100.0F;
    }

    /** Tells everybody how it moves now (a player moves himself: his client must be told). */
    public static void sync(Entity e) {
        e.needsSync = true;
        if (e instanceof ServerPlayer p) {
            p.connection.send(new ClientboundSetEntityMotionPacket(p));
        }
    }

    /** No fall damage until he lands (or for this long). */
    public static void safe(Entity e, int ticks) {
        e.resetFallDistance();
        if (e instanceof ServerPlayer p) {
            State s = state(p);
            s.safeFall = Math.max(s.safeFall, ticks);
        }
    }

    /** Struck by a real lightning: thunder likes it. */
    public static boolean struck(ServerPlayer p) {
        if (!Rules.is(p, Element.FULMINE) || !Settings.get().gift(Element.FULMINE)) {
            return false;
        }
        p.heal(8.0F);
        Powers.ready(p);
        Fx.on(p.level(), Fx.SHOCK, p, 1.4);
        return true;
    }

    /** Air jumped again in mid-air. */
    public static void airJump(ServerPlayer p) {
        if (!Rules.is(p, Element.ARIA) || !Settings.get().gift(Element.ARIA) || !p.isAlive()) {
            return;
        }
        p.resetFallDistance();
        sound(p, ModSounds.AIR_JUMP, 0.8F, 0.95F + p.getRandom().nextFloat() * 0.15F);
        Fx.on(p.level(), Fx.AIR_JUMP, p, 1.0);
    }

    /** The undead take gas for one of theirs, unless he starts it. */
    public static boolean oneOfThem(LivingEntity mob, LivingEntity target) {
        return target instanceof ServerPlayer p && mob instanceof Mob && mob.is(EntityTypeTags.ZOMBIES) && Rules.is(p, Element.PUZZA)
                && Settings.get().gift(Element.PUZZA) && mob.getLastHurtByMob() != p;
    }

    // ------------------------------------------------------------------ small things

    private static void pay(ServerPlayer p, State s, Element e, ResourceKey<DamageType> type, float damage, SoundEvent sound) {
        s.pain = 24;
        if (damage <= 0.0F) {
            return;
        }
        ServerLevel level = p.level();
        ModDamage.hurt(level, p, ModDamage.source(level, type), damage);
        sound(p, sound, 0.9F, 1.0F);
        Fx.to(p, Fx.PRICE, e.ordinal(), 0, "");
        Member m = MatchData.get(level.getServer()).member(p.getUUID());
        if (m != null) {
            m.pain += damage;
        }
    }

    private static void hidden(ServerPlayer p, Holder<MobEffect> effect) {
        MobEffectInstance now = p.getEffect(effect);
        if (now == null || now.getDuration() >= 0 && now.getDuration() < 60) {
            p.addEffect(new MobEffectInstance(effect, 260, 0, true, false, false));
        }
    }

    public static void sound(Entity at, SoundEvent sound, float volume, float pitch) {
        at.level().playSound(null, at.getX(), at.getY() + 0.9, at.getZ(), sound, SoundSource.PLAYERS, volume, pitch);
    }

    /** Particles round somebody, not in front of his own eyes. */
    private static void particles(ServerPlayer p, ParticleOptions what, int n, double wide, double high, double speed) {
        for (ServerPlayer q : p.level().players()) {
            if (q != p && q.distanceToSqr(p) < 48.0 * 48.0) {
                p.level().sendParticles(q, what, false, false, p.getX(), p.getY() + 1.1, p.getZ(), n, wide, high, wide, speed);
            }
        }
    }
}
