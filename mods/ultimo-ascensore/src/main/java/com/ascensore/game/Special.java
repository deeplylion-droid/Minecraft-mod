package com.ascensore.game;

import com.ascensore.Ascensore;
import com.ascensore.ModEntities;
import com.ascensore.lift.Layout;
import com.ascensore.lift.LiftState;
import com.ascensore.net.Fx;
import com.ascensore.net.Net;
import com.ascensore.people.Kind;
import com.ascensore.people.Persona;
import com.ascensore.world.Corridor;
import com.ascensore.world.Tower;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

/** Floors and trips with rules of their own, a handful in a whole descent: when everybody knows the game by heart, the game changes. */
abstract class Special {
    final Run run;
    /** Ticks since the lift left for this floor, or since the thing began. */
    int age;

    Special(Run run) {
        this.run = run;
    }

    /** What a floor asks for; null = a floor like the others. */
    static @Nullable Special floor(Run run, FloorPlan plan) {
        return switch (plan.special()) {
            case "buio" -> new Dark(run);
            case "statua" -> new Statue(run);
            case "tredici" -> new Thirteen(run);
            case "finta_hall" -> new FalseHall(run);
            default -> null;
        };
    }

    /** The same for a trip. */
    static @Nullable Special trip(Run run, String what) {
        return switch (what) {
            case "braccio" -> Kind.byId("braccio") == null ? null : new Arm(run);
            case "fermo" -> Kind.byId("faccione") == null ? null : new Stuck(run);
            default -> null;
        };
    }

    /** The corridor is ready behind the wall of the shaft. */
    void painted() {
    }

    /** At the floor: the doors are about to open. */
    void arrived() {
    }

    void tick() {
    }

    /** Everybody in the lift is afraid, whatever they see. */
    boolean fear() {
        return false;
    }

    /** The trip cannot end yet. */
    boolean keeps() {
        return false;
    }

    /** The number over the doors, if it lies (0 = it does not). */
    int number() {
        return 0;
    }

    /** Somebody hit it. */
    void hit(Persona body, ServerPlayer by) {
    }

    /** The floor or the trip is over, or the run is. */
    void over() {
    }

    // ------------------------------------------------------------------ one lamp

    /** All the lamps of the corridor are off but one, halfway: people come out of the black, cross the light, and are in the black again. */
    private static final class Dark extends Special {
        private final int lamp;
        private int blink;

        Dark(Run run) {
            super(run);
            this.lamp = 1 + run.random(2);
        }

        @Override
        void painted() {
            for (int i = 0; i < Layout.LAMPS; i++) {
                Corridor.lamp(this.run.level, i, i == this.lamp);
            }
        }

        @Override
        void tick() {
            if (this.run.openFor() < 0 || this.run.lampsOff() > 0) {
                return;
            }
            if (this.blink > 0) {
                if (--this.blink % 3 == 0) {
                    Corridor.lamp(this.run.level, this.lamp, this.blink % 6 == 0);
                }
            } else if (this.run.random(46) == 0) {
                this.blink = 6 * (1 + this.run.random(3)) + 1;
                this.run.sound("sfarfallio", Layout.MID, Layout.lampZ(this.lamp), 0.8F, 1.0F);
            }
        }
    }

    // ------------------------------------------------------------------ it moves when nobody looks

    /** A mannequin in the corridor. It is where it is as long as somebody looks at it; now and then the light goes off, and it is nearer. */
    private static final class Statue extends Special {
        private int next = 96;
        private int late;

        Statue(Run run) {
            super(run);
        }

        @Override
        void painted() {
            // it must be seen from the first moment, and its steps counted
            Corridor.bright(this.run.level);
        }

        @Override
        void tick() {
            if (this.run.openFor() < 0 || !this.run.doorOpen() && this.run.width() < 0.2) {
                return;
            }
            boolean somebody = false;
            for (Actor a : this.run.actors()) {
                somebody |= !a.monster() && a.outside();
            }
            if (!somebody) {
                this.late++;
            }
            if (--this.next <= 0) {
                // who waits for no reason is in the dark longer and longer
                this.run.blackout(11 + this.run.random(6) + Math.min(14, this.late / 14));
                this.next = Math.max(34, 78 + this.run.random(50) - this.late / 2);
            }
        }
    }

    // ------------------------------------------------------------------ the thirteenth floor

    /** Nine people who do not move, with the faces of who is in the lift, and one who walks between them. */
    private static final class Thirteen extends Special {
        Thirteen(Run run) {
            super(run);
        }

        @Override
        void painted() {
            // here every lamp works
            Corridor.bright(this.run.level);
        }

        @Override
        void arrived() {
            this.run.flicker(26);
        }

        @Override
        void tick() {
            if (this.run.openFor() == 20) {
                this.run.sound("ninna", Layout.MID, 20.0, 1.6F, 0.9F);
            }
        }

        @Override
        boolean fear() {
            return this.run.openFor() > 30;
        }
    }

    // ------------------------------------------------------------------ the ground floor, or so it says

    /** The number says 1, the hall is bright, and nobody in the lift wants to get out. */
    private static final class FalseHall extends Special {
        /** When the lights start going off, and how long that takes. */
        private static final int OFF_AT = 82;
        private static final int OFF_TIME = 34;
        private final List<BlockPos> lights = new ArrayList<>();
        private int dark;
        private boolean lies = true;

        FalseHall(Run run) {
            super(run);
        }

        @Override
        int number() {
            return this.lies ? 1 : 0;
        }

        @Override
        void painted() {
            for (int z = Layout.HALL_TO; z >= Layout.HALL_FROM; z--) {
                for (int x = -8; x <= 8; x++) {
                    for (int y = -1; y <= 6; y++) {
                        BlockPos p = new BlockPos(x, Layout.FLOOR + y, z);
                        if (this.run.level.getBlockState(p).getLightEmission() > 0) {
                            this.lights.add(p);
                        }
                    }
                }
            }
        }

        @Override
        void tick() {
            int t = this.run.openFor();
            if (t < OFF_AT || this.lights.isEmpty()) {
                return;
            }
            if (t == OFF_AT) {
                this.run.flicker(14);
            }
            int want = Math.min(this.lights.size(), this.lights.size() * (t - OFF_AT) / OFF_TIME);
            if (want > this.dark && (t - OFF_AT) % 6 == 0) {
                this.run.sound("luce_spenta", Layout.MID, this.lights.get(this.dark).getZ(), 1.8F, 0.8F);
            }
            while (this.dark < want) {
                BlockPos p = this.lights.get(this.dark++);
                BlockState s = this.run.level.getBlockState(p);
                this.run.level.setBlock(p, s.is(Blocks.SEA_LANTERN) ? Blocks.SMOOTH_QUARTZ.defaultBlockState() : Blocks.AIR.defaultBlockState(), com.ascensore.world.Canvas.QUIET);
            }
            if (this.lies && t >= OFF_AT + OFF_TIME - 8) {
                // the number remembers where they are
                this.lies = false;
                this.run.flicker(18);
                this.run.cabinSound("sfarfallio", -2.0, 1.0F);
                this.run.sync();
            }
        }

        @Override
        boolean fear() {
            return true;
        }
    }

    // ------------------------------------------------------------------ the arm

    /** Something walks on the roof; the hatch opens; an arm comes down and feels around for somebody to take. It does not like to be hit. */
    private static final class Arm extends Special {
        private static final int STEPS = 26;
        private static final int OPEN = 66;
        private static final int DOWN = 84;
        /** How long it holds whom it has got: the last moment to make it let go. */
        private static final int HOLD = 52;
        private static final int UP = 17;
        /** Blocks for each pixel of its model, as big as it is drawn. */
        private static final double PX = Persona.ARM * 0.9375 / 16.0;
        private static final double X = Tower.HATCH.getX() + 0.5;
        private static final double Z = Tower.HATCH.getZ() + 0.5;
        /** The height of the wrist while it goes up with him: ticks, pixels from the hatch (the animation "vai"). */
        private static final double[] RISE = {0.0, -12.2, 2.0, -14.4, 4.8, -14.3, 6.4, -5.0, 8.4, 12.0, 10.8, 30.0, 13.6, 38.0, 16.8, 40.0};
        private @Nullable Persona body;
        private final Kind kind = Kind.byId("braccio");
        private final Map<UUID, Integer> blows = new HashMap<>();
        private int hits;
        /** Ticks since it has got somebody; since it goes up with him; since it lets go and runs away. */
        private int holding = -1;
        private int rising = -1;
        private int gone = -1;
        private @Nullable Actor prey;
        private double fromX;
        private double fromZ;

        Arm(Run run) {
            super(run);
        }

        @Override
        boolean keeps() {
            return this.rising < UP + 14 && this.gone < 30;
        }

        @Override
        boolean fear() {
            return this.age > STEPS && this.rising < UP + 8 && this.gone < 24;
        }

        private double top() {
            return Layout.FLOOR + Layout.CABIN_HIGH;
        }

        @Override
        void tick() {
            this.age++;
            int t = this.age;
            if (t > OPEN && (this.gone >= 0 ? this.gone < 20 : this.rising < UP)) {
                for (Actor a : this.run.actors()) {
                    a.shy(X, Z, 1.6);
                }
            }
            if (this.gone >= 0) {
                this.flee();
            } else if (this.rising >= 0) {
                this.rise();
            } else if (t == STEPS || t == STEPS + 12 || t == STEPS + 22) {
                this.run.cabinSound("tetto", t == STEPS ? -4.0 : t == STEPS + 12 ? -6.0 : Z, 1.5F);
                this.run.shake(0.35F, 7);
            } else if (t == OPEN) {
                Tower.hatch(this.run.level, true);
                this.run.at("cigolio", X, this.top(), Z, 1.4F, 0.9F);
                this.run.flicker(18);
            } else if (t == DOWN) {
                this.appear();
            } else if (t > DOWN && this.body != null) {
                this.look(t - DOWN);
            }
        }

        private void appear() {
            this.body = ModEntities.PERSONA.create(this.run.level, EntitySpawnReason.EVENT);
            if (this.body == null) {
                this.gone = 30;
                return;
            }
            this.body.who("braccio", this.run.anyFace(), 0);
            this.body.setPos(X, this.top(), Z);
            this.body.act(Persona.TURN);
            this.run.level.addFreshEntity(this.body);
            for (String s : this.kind.onTurn()) {
                this.run.at(s, X, this.top() - 1.0, Z, 1.8F, 1.0F);
            }
            this.run.tellAll(Net.Event.of(Fx.JAM, 3));
        }

        /** It is down: it looks at them, then it gropes around with its fingers; then it has got somebody. */
        private void look(int t) {
            int turned = this.kind.turning();
            if (this.hits >= this.needed()) {
                this.beaten();
                return;
            }
            if (this.holding >= 0) {
                this.hold();
                return;
            }
            if (t == turned) {
                this.body.act(Persona.STARE);
            } else if (t > turned + 34 && (t - turned) % 4 == 0 && t < turned + Persona.SEEK) {
                // the fingers on the floor, on the wall
                this.run.at("graffi", X, Layout.FLOOR + 0.3, Z, 0.55F, 1.3F + 0.3F * this.run.level.getRandom().nextFloat());
            }
            if (t >= turned + Persona.SEEK) {
                this.holding = 0;
                this.prey = this.nearest();
                this.body.act(Persona.AT_DOOR);
                if (this.prey != null) {
                    this.fromX = this.prey.x();
                    this.fromZ = this.prey.z();
                    this.run.at("urlo_vittima", X, this.top() - 1.5, Z, 1.8F, 1.0F);
                    this.run.shake(0.45F, 8);
                    this.run.tellAll(Net.Event.of(Fx.JAM, 4));
                }
            }
        }

        private void hold() {
            int t = ++this.holding;
            // the same shaking as in the animation "porta"
            double w = 2.0 * Math.PI * t / 48.0;
            double fight = 0.5 + 0.5 * Math.sin(w);
            double x = 1.3 * Math.sin(3.0 * w) * fight + 0.5 * Math.sin(w);
            double y = -12.6 + 1.3 * Math.sin(2.0 * w + 0.5) + 0.5 * Math.sin(5.0 * w);
            double z = 0.9 * Math.cos(4.0 * w) * fight;
            this.carry(x, y, z, Math.min(1.0, t / 6.0));
            if (t % 16 == 3) {
                this.run.at(this.kind.onRun().isEmpty() ? "viscido" : this.kind.onRun(), X, this.top() - 2.0, Z, 1.0F, 0.9F + 0.2F * this.run.level.getRandom().nextFloat());
            }
            if (t >= HOLD) {
                this.rising = 0;
                this.body.act(Persona.RUSH);
                this.run.tellAll(Net.Event.of(Fx.JAM, 0));
                this.run.at("carne", X, this.top() - 1.5, Z, 1.5F, 0.9F);
                this.run.shake(0.5F, 10);
            }
        }

        /** Whom it holds, with the top of the head under its palm; {@code k} = how much of the way from his place to there. */
        private void carry(double x, double y, double z, double k) {
            if (this.prey != null) {
                double head = this.top() + (y - 4.0) * PX - 1.875;
                this.prey.lift(Mth.lerp(k, this.fromX, X - x * PX), Mth.lerp(k, Layout.FLOOR, head), Mth.lerp(k, this.fromZ, Z - z * PX));
            }
        }

        /** Nobody stopped it: it takes him up. */
        private void rise() {
            int t = ++this.rising;
            int i = 0;
            while (i + 5 < RISE.length && RISE[i + 2] < t) {
                i += 2;
            }
            double k = Mth.clamp((t - RISE[i]) / (RISE[i + 2] - RISE[i]), 0.0, 1.0);
            this.carry(0.0, Mth.lerp(k, RISE[i + 1], RISE[i + 3]), 0.0, 1.0);
            if (t == UP) {
                this.vanish();
                Ascensore.LOG.info("The arm goes up with {} ({} blows out of {})", this.prey == null ? "nobody" : this.prey.body.skin(), this.hits, this.needed());
                if (this.prey != null) {
                    this.run.lost(this.prey);
                    this.run.drop(this.prey);
                    this.prey = null;
                }
            } else if (t == UP + 5) {
                this.shut();
            }
        }

        /** Blows it takes before it gives up: five for each of them. */
        private int needed() {
            return 5 * Mth.clamp(this.run.players().size(), 1, 6);
        }

        @Override
        void hit(Persona who, ServerPlayer by) {
            if (who != this.body || this.gone >= 0 || this.rising >= 0 || this.age <= DOWN + 18 || this.age - this.blows.getOrDefault(by.getUUID(), -9) < 4) {
                return;
            }
            this.blows.put(by.getUUID(), this.age);
            this.hits++;
            this.run.at("carne", X, this.top() - 1.6, Z, 1.3F, 0.9F + 0.03F * Math.min(20, this.hits));
            this.run.level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.REDSTONE_BLOCK.defaultBlockState()), X, this.top() - 2.1, Z, 12, 0.2, 0.4, 0.2, 0.1);
            this.run.tellAll(Net.Event.of(Fx.JAM, 2));
        }

        private @Nullable Actor nearest() {
            Actor best = null;
            double d = 1.0E9;
            for (Actor a : this.run.actors()) {
                double e = a.stage == Actor.Stage.ABOARD ? (a.x() - X) * (a.x() - X) + (a.z() - Z) * (a.z() - Z) : 1.0E9;
                if (e < d) {
                    d = e;
                    best = a;
                }
            }
            return best;
        }

        private void beaten() {
            this.gone = 0;
            Ascensore.LOG.info("The arm gives up after {} blows{}", this.hits, this.prey == null ? "" : ", and lets go of whom it had got");
            this.run.at("strillo", X, this.top() - 1.0, Z, 1.6F, 0.8F);
            this.run.tellAll(Net.Event.of(Fx.JAM, 0));
            if (this.prey != null) {
                this.prey.free();
                this.prey = null;
                this.run.tellAll(new Net.Event(Fx.WHISPER, 50, 0, "ascensore.arm.freed"));
            }
            // both hands for what it came for: now it only wants to get away
            this.body.act(Persona.STARE);
        }

        private void flee() {
            int t = ++this.gone;
            if (this.body != null) {
                this.body.setPos(X, this.top() + 5.8 * Math.min(1.0, t / 8.0), Z);
                if (t > 8) {
                    this.vanish();
                }
            }
            if (t == 12) {
                this.shut();
            }
        }

        private void vanish() {
            if (this.body != null) {
                this.body.discard();
                this.body = null;
            }
        }

        private void shut() {
            Tower.hatch(this.run.level, false);
            this.run.at("botto", X, this.top(), Z, 1.0F, 1.3F);
            for (Actor a : this.run.actors()) {
                a.settle();
            }
        }

        @Override
        void over() {
            this.vanish();
            Tower.hatch(this.run.level, false);
            for (Actor a : this.run.actors()) {
                a.settle();
            }
        }
    }

    // ------------------------------------------------------------------ between two floors

    /** A jolt, the light goes off, silence. Then something outside looks for the gap between the doors. */
    private static final class Stuck extends Special {
        private static final int STOP = 40;
        private @Nullable Actor face;
        private boolean done;

        Stuck(Run run) {
            super(run);
        }

        @Override
        boolean keeps() {
            return !this.done;
        }

        @Override
        boolean fear() {
            return this.age > STOP && !this.done;
        }

        @Override
        void tick() {
            this.age++;
            int t = this.age - STOP;
            if (this.done || t < 0) {
                return;
            }
            if (t == 0) {
                this.run.stuck();
            } else if (t == 46 || t == 58) {
                this.run.cabinSound("tetto", -3.0, 1.2F);
                this.run.shake(0.25F, 6);
            } else if (t == 84) {
                this.face = this.run.appear("faccione");
                this.run.sound("respiro", Layout.MID, 0.6, 1.8F, 0.8F);
            } else if (t == 118) {
                this.run.jam(this.face);
            } else if (t > 118 && !this.run.jammed() && this.run.width() <= 0.0) {
                this.done = true;
                if (this.face != null) {
                    this.run.drop(this.face);
                }
                this.run.free();
            }
        }
    }
}
