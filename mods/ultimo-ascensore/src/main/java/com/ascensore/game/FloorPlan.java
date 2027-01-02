package com.ascensore.game;

import com.ascensore.world.Theme;
import java.util.List;

/**
 * What waits at one floor, decided before getting there.
 *
 * @param floor  the number over the doors
 * @param scene  its name (for the log and the commands)
 * @param margin ticks between the moment a monster shows itself and the last moment to pull the lever
 * @param parts  who comes
 * @param quiet  ticks after the last thing that happened before the lamps of the corridor start going off
 * @param special the rules of its own this floor has ("" = none): buio, statua, tredici, finta_hall
 * @param hands  the monster that finds the doors shut will try to open them
 */
public record FloorPlan(int floor, Theme theme, long seed, String scene, double margin, List<Part> parts, int quiet, String special, boolean hands) {
    /** Blocks per second of a monster that is in no hurry. */
    public static final double CREEP = 2.3;

    /** How somebody moves while it still looks human. */
    public enum Gait {
        SLOW(3.1),
        WALK(4.3),
        HURRY(5.0),
        RUN(5.9),
        LIMP(2.9);

        /** Blocks per second. */
        public final double speed;

        Gait(double speed) {
            this.speed = speed;
        }
    }

    /** What is special about how it arrives. */
    public enum Way {
        /** From the dark at the end, straight to the lift. */
        PLAIN,
        /** It stops halfway, looks back, then comes on. */
        HESITATE,
        /** It looks out of a side door first. */
        PEEK,
        /** It walks backwards. */
        BACKWARDS,
        /** It is afraid of what follows: it runs and looks back. */
        CHASED,
        /** A monster seen as such, standing in the light until it has seen you. */
        LURK,
        /** A monster seen as such, running from the first moment. */
        COME,
        /** A monster seen as such, that walks slowly and then runs all at once. */
        CREEP,
        /** It bursts out of a side door. */
        BURST,
        /** It moves only when nobody looks at it. */
        STATUE;

        /** Who comes like this looks like a person until it turns. */
        public boolean hides() {
            return this == PLAIN || this == HESITATE || this == PEEK || this == BACKWARDS || this == CHASED;
        }
    }

    /**
     * One of those who come.
     *
     * @param kind  the monster it is ("" = a person)
     * @param skin  its face
     * @param z     blocks from the doors when they open
     * @param lane  blocks from the middle of the corridor
     * @param delay ticks from the opening of the doors before it moves
     * @param speed blocks per second of a monster once it runs (0 = its own)
     * @param turn  blocks from the doors where it shows what it is (0 = as the margin says)
     */
    public record Part(String kind, String skin, double z, double lane, int delay, Gait gait, Way way, double speed, double turn, int tells) {
        public boolean monster() {
            return !this.kind.isEmpty();
        }

        /** Ticks after the opening of the doors at which a person is through them. */
        public double arrives() {
            double speed = this.way == Way.CHASED ? Math.max(this.gait.speed, 6.4) : this.gait.speed;
            return this.delay + (this.way == Way.HESITATE ? 44 : 0) + (this.way == Way.PEEK ? 40 : 0) + (this.z + 1.1) / speed * 20.0;
        }

        /** And the one at which a monster shows what it is. */
        public double shows() {
            return switch (this.way) {
                case COME -> Math.max(14.0, this.delay);
                case LURK, BURST, STATUE -> this.delay;
                case CREEP -> this.delay + Math.max(0.0, this.z - this.turn) / CREEP * 20.0;
                case HESITATE -> this.delay + 44.0 + Math.max(0.0, this.z - this.turn) / this.gait.speed * 20.0;
                case PEEK -> this.delay + 40.0 + Math.max(0.0, this.z - this.turn) / this.gait.speed * 20.0;
                default -> this.delay + Math.max(0.0, this.z - this.turn) / this.gait.speed * 20.0;
            };
        }
    }

    public int monsters() {
        int n = 0;
        for (Part p : this.parts) {
            if (p.monster()) {
                n++;
            }
        }
        return n;
    }

    public int people() {
        return this.parts.size() - this.monsters();
    }

    /** The monsters, by name, for the log. */
    public String kinds() {
        StringBuilder b = new StringBuilder();
        for (Part p : this.parts) {
            if (p.monster()) {
                b.append(b.isEmpty() ? "" : ", ").append(p.kind());
            }
        }
        return b.toString();
    }

    /** Ticks from the opening of the doors to the moment somebody careful pulls the lever. */
    public double lasts() {
        double out = 40.0;
        boolean monster = false;
        for (Part p : this.parts) {
            if (p.way() == Way.STATUE) {
                out = Math.max(out, 60.0);
            } else if (p.monster()) {
                monster = true;
                out = Math.max(out, p.shows() + 16.0);
            } else {
                out = Math.max(out, p.arrives() + 14.0);
            }
        }
        return monster ? out : out + 14.0;
    }
}
