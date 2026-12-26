package com.ondate.abyss;

import com.ondate.ModSounds;
import com.ondate.Ondate;
import com.ondate.data.ModData;
import com.ondate.entity.Anglerfish;
import com.ondate.entity.ColossalSquid;
import com.ondate.entity.DeepCreature;
import com.ondate.game.Quakes;
import com.ondate.scenario.AbyssSpec;
import com.ondate.scenario.Scenario;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.util.ProblemReporter;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** One creature around the house: it circles in the dark, aims at a window, rams it, swims off, and comes again. */
public final class SeaMonster {
    private static final int CIRCLE = 0;
    private static final int AIM = 1;
    private static final int RAM = 2;
    private static final int BACK = 3;
    private static final int HUNT = 4;
    private static final int HOLD = 5;
    private static final int LEAVE = 6;
    private static final int SLAM = 7;
    private static final int PRESS = 8;
    private static final String[] NAMES = {"circle", "aim", "ram", "back", "hunt", "hold", "leave", "slam", "press"};
    /** Blocks from the middle of the body to the tip of the snout, for the sea species of Ancient Creature (their box is shorter). */
    private static final Map<String, Float> SNOUTS = Map.of("ancientcreature:megalodon", 2.45F, "ancientcreature:mosasaurus", 3.05F,
            "ancientcreature:plesiosaurus", 3.35F, "ancientcreature:dunkleosteus", 1.9F,
            // (their spines, and the trident in the hand)
            "minecraft:guardian", 0.75F, "minecraft:elder_guardian", 1.76F, "minecraft:drowned", 0.7F);
    /** Ticks the arms of the squid stay around the house. */
    private static final int HOLD_TICKS = 150;

    final Mob mob;
    final ModData.Raid info;
    float speed = 1.0F;
    private int mode = CIRCLE;
    private int ticks;
    private int patience;
    private double angle;
    private double lift;
    private Vec3 velocity = Vec3.ZERO;
    private @Nullable BlockPos spot;
    private Direction side = Direction.NORTH;
    private boolean announced;
    private int bitten;
    private float pain;
    /** Its id, or its species where one entity is many. */
    private final String kind;
    /** The last run, straight and on time: from, to, and in how many ticks. */
    private Vec3 runFrom = Vec3.ZERO;
    private Vec3 runTo = Vec3.ZERO;
    private int runSince;
    private int runFor;
    /** The squid: hugs since its last slam. */
    private boolean hugged;
    /** How long it keeps its snout on the glass. */
    private int stay;
    /** It goes off in a cloud of ink. */
    private boolean ink;

    SeaMonster(Mob mob, ModData.Raid info) {
        this.mob = mob;
        this.info = info;
        this.patience = 30 + mob.getRandom().nextInt(60);
        this.lift = (mob.getRandom().nextDouble() - 0.4) * 5.0;
        this.kind = kind(mob);
    }

    private static String kind(Mob mob) {
        Identifier id = BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType());
        if (id.getNamespace().equals("ancientcreature") && mob.level() instanceof ServerLevel level) {
            try {
                TagValueOutput out = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, level.registryAccess());
                mob.saveWithoutId(out);
                String species = out.buildResult().getStringOr("Species", "");
                if (!species.isEmpty()) {
                    return species.contains(":") ? species : "ancientcreature:" + species;
                }
            } catch (RuntimeException e) {
                Ondate.LOG.debug("Ondate: no species for {}", id, e);
            }
        }
        return id.toString();
    }

    /** How far from the glass its middle must stop, so that its snout touches it and does not go through. */
    private double reach(@Nullable AbyssSpec a) {
        if (this.mob instanceof DeepCreature c) {
            return c.reach();
        }
        double half = this.mob.getBbWidth() * 0.5 + 0.05;
        Float told = a == null ? null : a.snouts().get(this.kind);
        if (told == null && a != null) {
            told = a.snouts().get(this.kind.substring(this.kind.indexOf(':') + 1));
        }
        if (told == null) {
            told = SNOUTS.get(this.kind);
        }
        if (told != null) {
            return Math.max(told * this.mob.getScale(), this.mob.getBbWidth() * 0.3) + 0.05;
        }
        // the animals of the game fit in their box; those of the mods are often longer
        return this.kind.startsWith("minecraft:") ? half : half * 1.35;
    }

    boolean leaving() {
        return this.mode == LEAVE;
    }

    void leave() {
        if (this.mode != LEAVE) {
            this.to(LEAVE);
            this.play(DeepCreature.NONE);
        }
    }

    private void to(int mode) {
        if (Ondate.DEBUG && (this.info.boss() || this.mob instanceof ColossalSquid || mode == RAM || mode == PRESS)) {
            Ondate.LOG.info("[sea] {} {} -> {} at {} (glass {} {})", this.kind, NAMES[this.mode], NAMES[mode], this.mob.blockPosition().toShortString(),
                    this.spot == null ? "-" : this.spot.toShortString(), this.side);
        }
        this.mode = mode;
        this.ticks = 0;
        this.announced = false;
        if (this.mob instanceof ColossalSquid c) {
            if (mode == AIM) {
                c.pane(this.spot, this.side);
            } else if (mode == CIRCLE || mode == HUNT || mode == LEAVE) {
                c.pane(null, this.side);
            }
        }
    }

    private void play(int action) {
        if (this.mob instanceof DeepCreature c) {
            c.act(action);
        }
    }

    /** Pain makes it let go of the house. */
    void hurt(float taken, @Nullable Entity by) {
        this.pain += taken;
        if (taken >= 4.0F && !this.info.boss() && !(this.mob instanceof ColossalSquid) && (this.mode == AIM || this.mode == RAM || this.mode == PRESS)) {
            // driven off before it hits the glass
            this.to(BACK);
        }
        if (this.mode == SLAM && this.pain > this.mob.getMaxHealth() * 0.10F && this.ticks < 4) {
            this.to(BACK);
        }
        if (this.mode == HOLD && this.pain > this.mob.getMaxHealth() * 0.08F && this.ticks > 20) {
            this.play(DeepCreature.INK);
            this.to(BACK);
            this.ink = true;
        }
    }

    private double length() {
        return Math.max(this.mob.getBbWidth(), 0.6) * (this.mob instanceof DeepCreature ? 1.7 : 1.4);
    }

    private Vec3 middle() {
        return this.mob.position().add(0.0, this.mob.getBbHeight() * 0.5, 0.0);
    }

    void tick(ServerLevel level, AbyssData d, Scenario sc, List<ServerPlayer> fighters) {
        this.ticks++;
        if (this.bitten > 0) {
            this.bitten--;
        }
        if (this.mode == LEAVE) {
            // the house sinks away from them
            this.velocity = this.velocity.scale(0.9).add(0.0, 0.055, 0.0);
            this.mob.noPhysics = true;
            this.swim(this.velocity, 6.0F);
            if (this.ticks > 60 || this.mob.getY() > d.deep.getY() + 60) {
                this.mob.discard();
            }
            return;
        }
        Hull hull = Abyss.hull(d);
        Vec3 house = Platforms.centre(d.deep, d.width).add(0.0, d.height * 0.4, 0.0);
        ServerPlayer prey = this.info.breakSpeed() > 0.0F || this.info.boss() ? this.prey(level, d, hull, fighters) : null;
        if (prey != null && this.mode != HOLD && this.mode != RAM && this.mode != SLAM && this.mode != PRESS) {
            if (this.mode != HUNT) {
                this.to(HUNT);
            }
            this.hunt(level, prey);
            return;
        }
        if (this.mode == HUNT) {
            this.to(BACK);
        }
        switch (this.mode) {
            case AIM -> this.aim(level, d, sc.abyss(), hull);
            case RAM -> this.ram(level, d, sc.abyss(), hull);
            case BACK -> this.back(level, d, house);
            case HOLD -> this.hold(level, d, sc.abyss(), hull);
            case SLAM -> this.slam(level, d, sc.abyss(), hull);
            case PRESS -> this.press(sc.abyss());
            default -> this.circle(level, d, hull, house);
        }
    }

    /** A player it can reach: in the water, in sight, not too far. */
    private @Nullable ServerPlayer prey(ServerLevel level, AbyssData d, Hull hull, List<ServerPlayer> fighters) {
        ServerPlayer best = null;
        double bestD = this.mode == HUNT ? 18.0 : 12.0;
        Vec3 eye = this.middle();
        for (ServerPlayer p : fighters) {
            if (p.level() != level || !p.isInWater()) {
                continue;
            }
            double dist = p.distanceTo(this.mob);
            if (dist < bestD && level.clip(new ClipContext(eye, p.getEyePosition(), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this.mob)).getType() == HitResult.Type.MISS) {
                bestD = dist;
                best = p;
            }
        }
        return best;
    }

    private void hunt(ServerLevel level, ServerPlayer prey) {
        Vec3 aim = prey.position().add(0.0, prey.getBbHeight() * 0.5, 0.0);
        this.go(aim, 0.34 * this.speed, 14.0F);
        double reach = 0.9 + this.mob.getBbWidth() * 0.5 + prey.getBbWidth() * 0.5;
        if (this.middle().distanceTo(aim) < reach + 1.2 && !this.announced) {
            this.play(DeepCreature.BITE);
            this.announced = true;
        }
        if (this.bitten <= 0 && (this.mob.getBoundingBox().inflate(0.35).intersects(prey.getBoundingBox()) || this.middle().distanceTo(aim) < reach)) {
            this.bitten = 24;
            this.announced = false;
            this.mob.swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT, false);
            boolean own = this.mob.getAttributes().hasAttribute(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE)
                    && this.mob.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE) > 0.0;
            if (own) {
                this.mob.doHurtTarget(level, prey);
            } else {
                prey.hurtServer(level, level.damageSources().mobAttack(this.mob), this.info.attack());
            }
            level.sendParticles(ParticleTypes.BUBBLE, aim.x, aim.y, aim.z, 14, 0.3, 0.3, 0.3, 0.1);
        }
    }

    /** Around the house, at the edge of the light; then it picks a window. */
    private void circle(ServerLevel level, AbyssData d, Hull hull, Vec3 house) {
        Vec3 now = this.middle().subtract(house);
        if (this.ticks == 1) {
            this.angle = Math.atan2(now.z, now.x);
        }
        double r = d.width * 0.5 + 4.5 + this.length() * 0.8;
        boolean way = (this.mob.getId() & 1) == 0;
        this.angle += (way ? 1 : -1) * 0.18 * this.speed / Math.max(3.0, r) * 1.6;
        Vec3 goal = house.add(Math.cos(this.angle + (way ? 0.35 : -0.35)) * r, this.lift + Math.sin(this.ticks * 0.03) * 1.2, Math.sin(this.angle + (way ? 0.35 : -0.35)) * r);
        this.go(goal, 0.2 * this.speed, 7.0F);
        if (this.info.breakSpeed() <= 0.0F) {
            return;
        }
        if (this.ticks > this.patience) {
            if (this.choose(level, d, hull)) {
                this.to(AIM);
            } else {
                this.ticks = 2;
            }
        }
    }

    /** The window it will go for: one it can see from here, better if already cracked, better near. */
    private boolean choose(ServerLevel level, AbyssData d, Hull hull) {
        List<BlockPos> shell = hull.shell(true);
        if (shell.isEmpty()) {
            shell = hull.shell(false);
        }
        if (shell.isEmpty()) {
            return false;
        }
        AbyssSpec a = com.ondate.scenario.Scenarios.get(d.scenario) == null ? null : com.ondate.scenario.Scenarios.get(d.scenario).abyss();
        RandomSource r = this.mob.getRandom();
        Vec3 from = this.middle();
        BlockPos best = null;
        Direction bestSide = Direction.NORTH;
        double bestScore = Double.MAX_VALUE;
        for (int i = 0; i < 40; i++) {
            BlockPos p = shell.get(r.nextInt(shell.size()));
            Direction s = hull.seaSide(p);
            if (s == null || s == Direction.DOWN) {
                continue;
            }
            Vec3 face = face(p, s);
            Vec3 to = from.subtract(face);
            if (to.x * s.getStepX() + to.y * s.getStepY() + to.z * s.getStepZ() < 0.5) {
                // on the other side of the house
                continue;
            }
            BlockState st = level.getBlockState(p);
            double score = face.distanceTo(from) + r.nextDouble() * 4.0;
            if (a != null) {
                score += a.isResistant(st) ? 100.0 : a.isFragile(st) ? 0.0 : 12.0;
            }
            AbyssData.Crack c = d.cracks.get(p);
            if (c != null) {
                score -= 5.0 * c.progress;
            }
            if (s.getAxis().isVertical() && !(this.mob instanceof DeepCreature) && !this.kind.startsWith("minecraft:")) {
                // the animals of other mods are mostly drawn level, wherever they look: over a roof they would bite the water
                score += 60.0;
            }
            if (this.mob instanceof ColossalSquid) {
                if (s.getAxis().isVertical()) {
                    // its arms want a wall
                    continue;
                }
                // its beak in front of who is inside
                score += 2.0 * Math.abs(p.getY() - (d.deep.getY() + 2));
            }
            if (score < bestScore) {
                bestScore = score;
                best = p;
                bestSide = s;
            }
        }
        if (best == null) {
            return false;
        }
        this.spot = best;
        this.side = bestSide;
        return true;
    }

    private static Vec3 face(BlockPos p, Direction s) {
        return new Vec3(p.getX() + 0.5 + s.getStepX() * 0.5, p.getY() + 0.5 + s.getStepY() * 0.5, p.getZ() + 0.5 + s.getStepZ() * 0.5);
    }

    private static Vec3 out(Direction s, double by) {
        return new Vec3(s.getStepX() * by, s.getStepY() * by, s.getStepZ() * by);
    }

    /** In front of the window, a run-up away, looking at it. */
    private void aim(ServerLevel level, AbyssData d, AbyssSpec a, Hull hull) {
        if (this.spot == null || Hull.open(level.getBlockState(this.spot))) {
            this.to(CIRCLE);
            return;
        }
        ColossalSquid squid = this.mob instanceof ColossalSquid c ? c : null;
        // the squid: a hug, then its tentacles from afar, then again
        boolean slam = squid != null && this.hugged && this.side.getAxis().isHorizontal();
        Vec3 face = face(this.spot, this.side);
        Vec3 start = face.add(out(this.side, slam ? squid.slamReach() : this.reach(a) + 2.5 + this.length() * (squid != null ? 1.2 : 0.8)));
        double far = this.middle().distanceTo(start);
        this.go(start, 0.27 * this.speed, 9.0F);
        if (far < (slam ? 0.7 : 1.6 + this.length() * 0.2)) {
            this.look(face, 12.0F);
            this.velocity = this.velocity.scale(0.8);
            if (!this.announced) {
                this.announced = true;
                this.ticks = 0;
                if (this.mob instanceof Anglerfish && this.mob.getRandom().nextFloat() < 0.35F) {
                    // it shows its lamp to whoever looks out
                    this.play(DeepCreature.LURE);
                    this.ticks = -28;
                }
            } else if (this.ticks > 14) {
                this.hugged = !slam;
                this.pain = 0.0F;
                this.to(slam ? SLAM : RAM);
            }
        } else if (this.ticks > 200) {
            // it cannot get there
            this.to(CIRCLE);
            this.patience = 20;
        }
    }

    /** Against the glass: it gathers speed, then the last blocks are swum straight, to be there on the very tick of the blow. */
    private void ram(ServerLevel level, AbyssData d, AbyssSpec a, Hull hull) {
        if (this.spot == null) {
            this.to(BACK);
            return;
        }
        boolean squid = this.mob instanceof ColossalSquid;
        Vec3 face = face(this.spot, this.side);
        Vec3 goal = face.add(out(this.side, this.reach(a)));
        double left = this.middle().distanceTo(goal);
        double v = (squid ? 0.42 : 0.6) * Mth.clamp(this.speed, 0.4F, 1.6F);
        if (!this.announced) {
            int action = squid ? DeepCreature.HUG : this.mob.getRandom().nextBoolean() ? DeepCreature.BITE : DeepCreature.BUTT;
            int wait = squid ? 8 : this.mob instanceof DeepCreature ? DeepCreature.blowTick(action) : 5;
            if (left <= v * wait + 0.3) {
                this.announced = true;
                this.runFrom = this.middle();
                this.runTo = goal;
                this.runSince = this.ticks;
                this.runFor = wait;
                this.play(action);
                this.mob.swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT, false);
            } else {
                this.go(goal, v, 20.0F);
                if (this.ticks > 60) {
                    this.to(BACK);
                }
                return;
            }
        }
        double t = Mth.clamp((this.ticks - this.runSince + 1) / (double) this.runFor, 0.0, 1.0);
        this.velocity = this.runFrom.lerp(this.runTo, t).subtract(this.middle());
        this.move(this.velocity);
        this.look(face, 25.0F);
        if (t < 1.0) {
            return;
        }
        if (this.middle().distanceTo(goal) > 1.5 + this.mob.getBbWidth() * 0.5) {
            // something was in the way
            this.play(DeepCreature.NONE);
            this.to(BACK);
        } else if (squid) {
            this.pain = 0.0F;
            this.to(HOLD);
            this.blow(level, d, a, hull, 0.6F, 2.5);
        } else {
            this.blow(level, d, a, hull, this.info.breakSpeed(), this.mob.getBbWidth() * 0.6);
            this.to(PRESS);
            this.stay = (this.mob instanceof DeepCreature ? 20 : 12) + this.mob.getRandom().nextInt(16);
        }
    }

    /** Its snout on the glass, for a moment: it looks in, and who is inside sees what it is. */
    private void press(AbyssSpec a) {
        if (this.spot == null || this.ticks > this.stay) {
            this.velocity = out(this.side, 0.3);
            this.to(BACK);
            return;
        }
        Vec3 face = face(this.spot, this.side);
        Vec3 goal = face.add(out(this.side, this.reach(a) + 0.06 + 0.05 * Math.sin(this.ticks * 0.35)));
        this.velocity = goal.subtract(this.middle()).scale(0.4);
        this.move(this.velocity);
        this.look(face, 20.0F);
    }

    /** The squid from afar: its two long tentacles coil back and slam on the glass together. */
    private void slam(ServerLevel level, AbyssData d, AbyssSpec a, Hull hull) {
        if (this.spot == null || !(this.mob instanceof ColossalSquid squid)) {
            this.to(BACK);
            return;
        }
        Vec3 face = face(this.spot, this.side);
        this.velocity = face.add(out(this.side, squid.slamReach())).subtract(this.middle()).scale(0.25);
        this.move(this.velocity);
        this.look(face, 25.0F);
        if (this.ticks == 1) {
            this.play(DeepCreature.SLAM);
        }
        if (this.ticks == 1 + DeepCreature.blowTick(DeepCreature.SLAM)) {
            BlockPos aimed = this.spot;
            double apart = ColossalSquid.CLUB_SIDE / 16.0 * squid.getScale();
            Vec3 clubs = face.add(0.0, ColossalSquid.CLUB_UP / 16.0 * squid.getScale(), 0.0);
            Direction along = this.side.getClockWise();
            for (int k = -1; k <= 1; k += 2) {
                BlockPos hit = nearest(hull, clubs.add(out(along, apart * k)), 3.2);
                if (hit != null) {
                    this.spot = hit;
                    this.blow(level, d, a, hull, this.info.breakSpeed() * 0.55F, 1.6);
                }
            }
            this.spot = aimed;
        }
        if (this.ticks >= 32) {
            this.to(BACK);
        }
    }

    /** The block of the hull nearest to a point, not too far. */
    private static @Nullable BlockPos nearest(Hull hull, Vec3 at, double within) {
        BlockPos best = null;
        double bestD = within * within;
        for (BlockPos p : hull.shell(true)) {
            double dist = Vec3.atCenterOf(p).distanceToSqr(at);
            if (dist < bestD) {
                bestD = dist;
                best = p;
            }
        }
        return best;
    }

    /** The blow: the window it aimed at, and for the big ones the blocks around it too. */
    private void blow(ServerLevel level, AbyssData d, AbyssSpec a, Hull hull, float hurt, double radius) {
        if (this.spot == null) {
            return;
        }
        Abyss.strike(level, d, a, this.spot, hurt);
        if (radius > 1.0) {
            List<BlockPos> near = new ArrayList<>();
            for (BlockPos p : hull.shell(true)) {
                if (!p.equals(this.spot) && p.distSqr(this.spot) <= radius * radius) {
                    near.add(p);
                }
            }
            java.util.Collections.shuffle(near, new java.util.Random(level.getRandom().nextLong()));
            for (int i = 0; i < Math.min(near.size(), (int) Math.ceil(radius)); i++) {
                Abyss.strike(level, d, a, near.get(i), hurt * 0.55F);
            }
        }
        Vec3 at = face(this.spot, this.side);
        double size = Math.max(this.mob.getBbWidth(), this.mob.getBbHeight());
        level.playSound(null, at.x, at.y, at.z, ModSounds.ABYSS_HIT, net.minecraft.sounds.SoundSource.HOSTILE, (float) Mth.clamp(0.8 + size * 0.4, 0.8, 3.0),
                (float) Mth.clamp(1.35 - size * 0.12, 0.55, 1.3));
        level.sendParticles(ParticleTypes.BUBBLE, at.x, at.y, at.z, (int) (10 + size * 6), 0.3 + size * 0.15, 0.3 + size * 0.15, 0.3 + size * 0.15, 0.15);
        Quakes.rumble(level, at.x, at.y, at.z, 40.0, (float) Mth.clamp(0.1 + size * 0.09, 0.12, 0.9), size > 3.0 ? 12 : 6);
    }

    /** Away for a moment, before the next time. */
    private void back(ServerLevel level, AbyssData d, Vec3 house) {
        if (this.ink && this.mob instanceof ColossalSquid c && this.ticks >= 5 && this.ticks <= 9) {
            this.squirt(level, c);
        }
        if (this.mob instanceof ColossalSquid c && this.spot != null && c.paneDistance() < c.clear() && this.ticks < 80) {
            // backwards, the mantle first, looking at the glass: if it turned here its limbs would sweep through the room
            double v = this.ink ? 0.6 : 0.35;
            this.velocity = this.velocity.scale(0.8).add(out(this.side, v * 0.2));
            this.move(this.velocity);
            this.look(this.middle().subtract(out(this.side, 8.0)), 20.0F);
            return;
        }
        this.ink = false;
        Vec3 away = this.middle().subtract(house);
        Vec3 flat = new Vec3(away.x, away.y * 0.3, away.z);
        flat = flat.lengthSqr() < 0.01 ? out(this.side, 1.0) : flat.normalize();
        this.go(house.add(flat.scale(d.width * 0.5 + 9.0 + this.length())), 0.26 * this.speed, 8.0F);
        if (this.ticks > 45 + (this.mob.getId() * 7 & 31)) {
            this.to(CIRCLE);
            this.patience = 25 + this.mob.getRandom().nextInt(this.info.boss() ? 40 : 80);
            this.lift = (this.mob.getRandom().nextDouble() - 0.4) * 5.0;
        }
    }

    /** The ink, from the siphon under the beak, between it and the glass. */
    private void squirt(ServerLevel level, ColossalSquid c) {
        double k = c.getScale() / 16.0;
        Vec3 ahead = Vec3.directionFromRotation(c.getXRot(), c.getYRot());
        Vec3 up = Vec3.directionFromRotation(c.getXRot() - 90.0F, c.getYRot());
        Vec3 from = this.middle().add(ahead.scale(12.8 * k)).subtract(up.scale(14.6 * k));
        Vec3 dir = ahead.scale(0.97).subtract(up.scale(0.24));
        for (int i = 0; i < 5; i++) {
            Vec3 at = from.add(dir.scale(i * 0.9 * k * 6.0));
            double wide = (0.12 + i * 0.16) * k * 7.0;
            level.sendParticles(ParticleTypes.SQUID_INK, true, false, at.x, at.y, at.z, 7 + i * 3, wide, wide, wide, 0.06);
        }
    }

    /** The squid: its arms around the house, squeezing. */
    private void hold(ServerLevel level, AbyssData d, AbyssSpec a, Hull hull) {
        if (this.spot == null) {
            this.to(BACK);
            return;
        }
        Vec3 face = face(this.spot, this.side);
        Vec3 goal = face.add(out(this.side, this.reach(a)));
        this.velocity = goal.subtract(this.middle()).scale(0.2);
        this.move(this.velocity);
        this.look(face, 20.0F);
        if (level.getGameTime() % ColossalSquid.GNAW_EVERY == ColossalSquid.GNAW_AT) {
            this.blow(level, d, a, hull, 0.4F * Math.max(0.5F, this.info.breakSpeed() * 0.5F), 2.0 + this.mob.getBbWidth() * 0.45);
        }
        if (this.ticks >= HOLD_TICKS) {
            // a last squeeze, and it lets go
            this.play(DeepCreature.NONE);
            this.blow(level, d, a, hull, this.info.breakSpeed() * 0.6F, 2.0 + this.mob.getBbWidth() * 0.4);
            this.to(BACK);
        }
    }

    // ------------------------------------------------------------------ swimming

    private void go(Vec3 goal, double want, float turn) {
        Vec3 to = goal.subtract(this.middle());
        double far = to.length();
        Vec3 dir = far < 1.0E-3 ? Vec3.ZERO : to.scale(1.0 / far);
        double v = Math.min(want, far * 0.35);
        this.velocity = this.velocity.scale(0.86).add(dir.scale(v * 0.14 + 0.004));
        if (this.velocity.length() > want) {
            this.velocity = this.velocity.normalize().scale(want);
        }
        this.swim(this.velocity, turn);
    }

    private void swim(Vec3 v, float turn) {
        this.move(v);
        if (v.lengthSqr() > 4.0E-4) {
            this.turn(v, turn);
        }
    }

    private void move(Vec3 v) {
        boolean wet = this.mob.level().getFluidState(BlockPos.containing(this.middle())).is(FluidTags.WATER);
        if (!wet && !this.mob.noPhysics) {
            // inside a room that is not full yet it falls like everything else
            v = new Vec3(v.x * 0.5, -0.35, v.z * 0.5);
        }
        this.mob.setDeltaMovement(v);
        this.mob.move(MoverType.SELF, v);
        this.mob.fallDistance = 0.0;
        this.mob.setSwimming(true);
        this.mob.setAirSupply(this.mob.getMaxAirSupply());
    }

    private void look(Vec3 at, float turn) {
        this.turn(at.subtract(this.middle()), turn);
    }

    private void turn(Vec3 dir, float turn) {
        double flat = Math.sqrt(dir.x * dir.x + dir.z * dir.z);
        if (flat > 1.0E-3) {
            float yaw = (float) (Mth.atan2(dir.z, dir.x) * Mth.RAD_TO_DEG) - 90.0F;
            this.mob.setYRot(Mth.approachDegrees(this.mob.getYRot(), yaw, turn));
        }
        float pitch = (float) -(Mth.atan2(dir.y, flat) * Mth.RAD_TO_DEG);
        this.mob.setXRot(Mth.approachDegrees(this.mob.getXRot(), Mth.clamp(pitch, -70.0F, 70.0F), turn * 0.7F));
        this.mob.yBodyRot = this.mob.getYRot();
        this.mob.yHeadRot = this.mob.getYRot();
    }

    @Override
    public String toString() {
        return String.format(java.util.Locale.ROOT, "%s %s hp %.0f at %.1f %.1f %.1f", this.mob.getType().toShortString(), NAMES[this.mode], this.mob.getHealth(),
                this.mob.getX(), this.mob.getY(), this.mob.getZ());
    }
}
