package com.ascensore.game;

import com.ascensore.game.FloorPlan.Gait;
import com.ascensore.game.FloorPlan.Part;
import com.ascensore.game.FloorPlan.Way;
import com.ascensore.lift.Layout;
import com.ascensore.people.Kind;
import com.ascensore.people.Persona;
import com.ascensore.world.Corridor;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** The mind of one of those who come: where it goes, when it turns, what it does when the doors shut in its face. */
public final class Actor {
    public enum Stage {
        WAIT, PEEK, COME, HESITATE, LURK, CREEP, STATUE, TURN, RUSH, AT_DOOR, BANG, BOARDING, ABOARD, GONE, INSIDE
    }

    public final Persona body;
    public final Part part;
    public final @Nullable Kind kind;
    public Stage stage = Stage.WAIT;
    /** Ticks since the stage began. */
    int age;
    private double x;
    private double z;
    /** Blocks per tick of a monster that runs. */
    private final double rush;
    private double turnAt;
    private final int side;
    /** When it showed itself, if it looked human before. */
    int turnedAt = -1;
    private boolean hesitated;
    /** Its place in the lift (-1 = none yet). */
    int place = -1;
    private int mood;
    /** Ticks after which it does something (a noise, a look). */
    private int next;

    Actor(Persona body, Part part, @Nullable Kind kind) {
        this.body = body;
        this.part = part;
        this.kind = kind;
        this.rush = (part.speed() > 0.0 ? part.speed() : kind != null ? kind.speed() : 5.0) / 20.0;
        this.turnAt = part.turn();
        this.z = part.z();
        boolean closet = part.way() == Way.PEEK || part.way() == Way.BURST;
        this.side = part.lane() >= 0.0 ? 1 : -1;
        this.x = closet ? Layout.MID + this.side * (Layout.HALL_HALF + 1.7) : Layout.MID + part.lane();
        this.place(closet ? (this.side > 0 ? 90.0F : -90.0F) : 180.0F);
        if (kind != null && !kind.disguised() && (part.way() == Way.LURK || part.way() == Way.COME || part.way() == Way.CREEP || part.way() == Way.STATUE)) {
            body.act(Persona.STARE);
        }
        if (!closet && part.way() != Way.LURK && part.way() != Way.STATUE && part.delay() > 0) {
            // beyond the end of the corridor until its moment comes
            body.setPos(this.x, Layout.FLOOR, Layout.HALL_TO + 9.0);
        }
        this.next = 20 + body.getRandom().nextInt(60);
    }

    public boolean monster() {
        return this.kind != null;
    }

    /** Seen for what it is. */
    public boolean revealed() {
        return this.monster() && this.body.revealed();
    }

    public double z() {
        return this.z;
    }

    public double x() {
        return this.x;
    }

    public boolean aboard() {
        return this.stage == Stage.BOARDING || this.stage == Stage.ABOARD;
    }

    public boolean outside() {
        return !this.aboard() && this.stage != Stage.GONE && this.stage != Stage.INSIDE;
    }

    void stage(Stage s) {
        if (this.stage != s) {
            this.stage = s;
            this.age = 0;
        }
    }

    private void place(float yaw) {
        this.body.setPos(this.x, Layout.FLOOR, this.z);
        this.body.setYRot(yaw);
    }

    /** In the hand of the arm. */
    void lift(double x, double y, double z) {
        this.stage = Stage.GONE;
        this.x = x;
        this.z = z;
        this.body.act(Persona.HELD);
        this.body.look(0.0F, 0.0F);
        this.body.setPos(x, y, z);
        this.body.setYRot(0.0F);
    }

    /** It has let him go: back to his place. */
    void free() {
        this.place(0.0F);
        this.stage(Stage.BOARDING);
    }

    /** Away from a point of the cabin, as far as {@code room}: there is something there. */
    void shy(double cx, double cz, double room) {
        double dx = this.x - cx;
        double dz = this.z - cz;
        double d = Math.sqrt(dx * dx + dz * dz);
        if (this.stage != Stage.ABOARD || d >= room) {
            return;
        }
        double k = Math.min(0.14, room - d);
        if (d < 0.05) {
            dx = 1.0;
            dz = 0.4;
            d = 1.08;
        }
        this.x = Mth.clamp(this.x + dx / d * k, -Layout.CABIN_HALF + 0.4, Layout.CABIN_HALF + 0.6);
        this.z = Mth.clamp(this.z + dz / d * k, Layout.CABIN_BACK + 0.4, Layout.CABIN_FRONT + 0.6);
        this.place(0.0F);
    }

    /** Everything is over: whoever moved goes back where he was. */
    void settle() {
        if (this.stage == Stage.ABOARD) {
            Vec3 p = Layout.place(this.place);
            if (Math.abs(p.x - this.x) + Math.abs(p.z - this.z) > 0.1) {
                this.stage(Stage.BOARDING);
            }
        }
    }

    /** Puts it somewhere at once (commands, the last scene). */
    void put(double x, double z, float yaw) {
        this.x = x;
        this.z = z;
        this.place(yaw);
    }

    // ------------------------------------------------------------------ every tick

    void tick(Run run) {
        this.age++;
        switch (this.stage) {
            case WAIT -> this.waiting(run);
            case PEEK -> this.peek(run);
            case COME, HESITATE -> this.come(run);
            case LURK -> this.lurk(run);
            case CREEP -> this.creep(run);
            case STATUE -> this.statue(run);
            case TURN -> {
                if (this.age >= this.kind.turning()) {
                    this.stage(Stage.RUSH);
                    this.body.act(Persona.RUSH);
                }
            }
            case RUSH -> this.rush(run);
            case AT_DOOR -> this.atDoor(run);
            case BANG -> this.bang(run);
            case BOARDING -> this.board(run);
            case ABOARD -> this.ride(run);
            case INSIDE -> this.hunt(run);
            default -> {
            }
        }
    }

    /** Without waiting for its moment. */
    void now() {
        this.stage(Stage.RUSH);
        this.body.act(Persona.RUSH);
    }

    /** Already at the doors. */
    void knock() {
        this.z = this.stop();
        this.x = Layout.MID;
        this.place(180.0F);
        this.stage(Stage.AT_DOOR);
        this.body.act(Persona.AT_DOOR);
    }

    private void waiting(Run run) {
        int t = run.openFor();
        if (t < 0) {
            return;
        }
        boolean hurry = run.closing() && (this.part.way() == Way.LURK || this.part.way() == Way.BURST || this.part.way() == Way.PEEK);
        if (t < this.part.delay() && !hurry) {
            return;
        }
        switch (this.part.way()) {
            case PEEK -> {
                Corridor.swing(run.level, this.side, (int) Math.round((this.part.z() - Layout.SIDE_FIRST) / Layout.SIDE_STEP), true);
                run.sound("maniglia", this.x, this.z, 1.0F, 1.0F);
                this.stage(Stage.PEEK);
                this.body.act(Persona.PEEK);
            }
            case BURST -> {
                Corridor.swing(run.level, this.side, (int) Math.round((this.part.z() - Layout.SIDE_FIRST) / Layout.SIDE_STEP), true);
                run.sound(this.monster() ? "botto" : "maniglia", this.x, this.z, 1.4F, 1.0F);
                if (this.monster()) {
                    this.stage(Stage.RUSH);
                    this.body.act(Persona.RUSH);
                    run.revealed(this);
                } else {
                    this.stage(Stage.COME);
                }
            }
            case LURK -> this.stage(Stage.LURK);
            case STATUE -> this.stage(Stage.STATUE);
            case CREEP -> {
                this.stage(Stage.CREEP);
                this.body.act(Persona.CREEP);
            }
            case COME -> {
                this.stage(Stage.RUSH);
                this.body.act(Persona.RUSH);
                run.revealed(this);
            }
            default -> this.stage(Stage.COME);
        }
    }

    private void peek(Run run) {
        // it leans out of the door, looks at the lift, goes back, comes out
        double out = Layout.HALL_HALF + 0.62;
        double in = Layout.HALL_HALF + 1.25;
        double k = this.age < 8 ? this.age / 8.0 : this.age < 26 ? 1.0 : this.age < 32 ? 1.0 - (this.age - 26) / 6.0 : 0.0;
        this.x = Layout.MID + this.side * Mth.lerp(k, in, out);
        this.place(180.0F);
        this.body.look(this.side * 10.0F, 0.0F);
        if (run.closing() && this.monster()) {
            this.turn(run);
        } else if (this.age >= 40) {
            this.stage(Stage.COME);
        }
    }

    private void lurk(Run run) {
        boolean near = false;
        for (ServerPlayer p : run.players()) {
            near |= p.getZ() > 2.0 && p.getZ() > this.z - 9.0;
        }
        if (this.age >= 1 || run.closing() || near) {
            this.turn(run);
        }
    }

    /** Slowly, as if it had all the time in the world. */
    private void creep(Run run) {
        if (this.age % 34 == 6 && !this.kind.onRun().isEmpty()) {
            run.sound(this.kind.onRun(), this.x, this.z, 0.9F, 0.75F);
        }
        if (this.z <= this.turnAt || run.closing()) {
            this.stage(Stage.RUSH);
            this.body.act(Persona.RUSH);
            run.revealed(this);
            return;
        }
        this.advance(run, FloorPlan.CREEP / 20.0, false, run.width(), false);
    }

    /** As long as somebody looks at it, it is only a mannequin. */
    private void statue(Run run) {
        if (run.sees(this.x, this.z)) {
            if (this.mood > 3) {
                // caught: it stops, and it was not there before
                run.sound("legno", this.x, this.z, 1.5F, 0.75F);
            }
            this.mood = 0;
            return;
        }
        double width = run.width();
        double stop = this.stop();
        if (width < run.passage() && this.z - this.rush <= stop && this.z > -0.2) {
            this.z = Math.max(stop, Math.min(this.z, stop + 0.6));
            this.x = Layout.MID;
            this.place(180.0F);
            return;
        }
        this.body.act(Persona.RUSH);
        this.mood++;
        if (this.mood % 7 == 2) {
            run.sound("passo_pesante", this.x, this.z, 1.0F, 1.3F);
        }
        this.advance(run, this.rush, false, width, false);
        if (this.z < -0.3) {
            run.breach(this);
        }
    }

    private void turn(Run run) {
        this.turnedAt = run.total();
        this.stage(Stage.TURN);
        this.body.act(Persona.TURN);
        this.body.look(0.0F, 0.0F);
        run.revealed(this);
    }

    /** Like a person: along the corridor, through the doors, to a place at the back. */
    private void come(Run run) {
        boolean closing = run.closing();
        if (this.monster() && (this.z <= this.turnAt || closing && this.z > 1.5)) {
            this.turn(run);
            return;
        }
        Gait gait = this.part.gait();
        double speed = gait.speed / 20.0;
        boolean afraid = run.danger(this);
        if (this.part.way() == Way.HESITATE && !this.hesitated && !afraid && !closing && this.z < this.part.z() * 0.62) {
            // it stops, looks behind, goes on
            if (this.stage != Stage.HESITATE) {
                this.stage(Stage.HESITATE);
                this.body.act(Persona.LOOK_BACK);
                this.body.look(150.0F * (this.body.getId() % 2 == 0 ? 1 : -1), 0.0F);
            }
            if (this.age < 44) {
                return;
            }
            this.hesitated = true;
            this.stage(Stage.COME);
            this.body.look(0.0F, 0.0F);
        }
        int act = gait == Gait.LIMP ? Persona.LIMP : gait == Gait.RUN ? Persona.RUN : Persona.WALK;
        if (afraid || closing && this.z < 11.0 || this.part.way() == Way.CHASED) {
            speed = Math.max(speed, gait == Gait.LIMP ? 4.2 / 20.0 : 6.4 / 20.0);
            act = gait == Gait.LIMP ? Persona.LIMP : Persona.RUN;
            if (this.part.way() == Way.CHASED || afraid) {
                // a look over the shoulder now and then
                boolean back = (this.age + this.body.getId() * 7) % 46 < 11;
                this.body.look(back ? 140.0F * (this.body.getId() % 2 == 0 ? 1 : -1) : 0.0F, 0.0F);
            }
        }
        boolean closet = Math.abs(this.x - Layout.MID) > Layout.HALL_HALF + 0.4;
        double width = run.width();
        if (!closet && this.z <= 1.05 && this.z > 0.35 && width < 0.8) {
            this.z = Math.max(this.z, 0.72);
            this.stage(Stage.BANG);
            this.body.act(Persona.BANG);
            this.body.look(0.0F, 0.0F);
            this.place(180.0F);
            return;
        }
        this.body.act(act);
        boolean backwards = this.part.way() == Way.BACKWARDS && !afraid && !closing && this.z > 6.0;
        this.advance(run, speed, closet, width, backwards);
        if (this.z < -1.1) {
            run.boarded(this);
        }
    }

    /** One step towards the lift. */
    private void advance(Run run, double speed, boolean closet, double width, boolean backwards) {
        double goal;
        if (closet) {
            goal = Layout.MID + this.side * 1.7;
        } else if (this.z > 7.0) {
            goal = Layout.MID + (this.part.way() == Way.PEEK || this.part.way() == Way.BURST ? this.side * 1.4 : this.part.lane());
        } else {
            double room = Math.max(0.0, width / 2.0 - 0.45);
            goal = Layout.MID + Mth.clamp(this.part.lane(), -Math.min(0.8, room), Math.min(0.8, room));
            if (!this.monster()) {
                // somebody stands in the doorway: on the other side of it
                for (ServerPlayer p : run.players()) {
                    if (p.level() == this.body.level() && !p.isSpectator() && p.getZ() > -1.7 && Math.abs(p.getZ() - this.z) < 2.4 && Math.abs(p.getX() - goal) < 0.75) {
                        goal = Layout.MID + (p.getX() > Layout.MID ? -1.0 : 1.0) * Math.min(0.9, room);
                    }
                }
            }
        }
        double dx = Mth.clamp(goal - this.x, -speed * 0.75, speed * 0.75);
        double dz = closet ? -speed * 0.15 : -Math.sqrt(Math.max(speed * speed * 0.35, speed * speed - dx * dx));
        this.x += dx;
        this.z += dz;
        float yaw = (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90.0F;
        this.place(backwards ? yaw + 180.0F : yaw);
    }

    private double stop() {
        return Layout.DOOR_THICK / 2.0 + this.kind.door() * 0.9375 / 16.0;
    }

    private void rush(Run run) {
        if (this.age % 14 == 1 && !this.kind.onRun().isEmpty()) {
            run.sound(this.kind.onRun(), this.x, this.z, 1.3F, 0.92F + this.body.getRandom().nextFloat() * 0.16F);
        }
        boolean closet = Math.abs(this.x - Layout.MID) > Layout.HALL_HALF + 0.4;
        double width = run.width();
        double stop = this.stop();
        if (!closet && this.z - this.rush <= stop && this.z > -0.2 && width < run.passage()) {
            this.z = Math.max(stop, Math.min(this.z, stop + 0.6));
            this.x = Layout.MID;
            this.place(180.0F);
            this.stage(Stage.AT_DOOR);
            this.body.act(Persona.AT_DOOR);
            run.atDoor(this);
            return;
        }
        this.advance(run, this.rush, closet, width, false);
        if (this.z < -0.3) {
            run.breach(this);
        }
    }

    private void atDoor(Run run) {
        if (run.width() >= run.passage() && !run.closing()) {
            this.stage(Stage.RUSH);
            this.body.act(Persona.RUSH);
            return;
        }
        if (this.age % 9 == 3) {
            run.sound(this.age % 27 == 3 ? "graffi" : "colpo_porta", this.x, 0.3, 1.5F, 0.85F + this.body.getRandom().nextFloat() * 0.3F);
            run.shake(0.35F, 6);
        }
    }

    private void bang(Run run) {
        if (run.width() >= 0.8) {
            this.stage(Stage.COME);
            return;
        }
        if (this.age % 11 == 2) {
            run.sound("colpo_porta", this.x, 0.3, 1.2F, 1.1F + this.body.getRandom().nextFloat() * 0.2F);
        }
        if (this.age == 4) {
            run.sound("paura", this.x, this.z, 1.4F, 1.0F);
        }
    }

    // ------------------------------------------------------------------ in the lift

    private void board(Run run) {
        Vec3 goal = Layout.place(this.place);
        double dx = goal.x - this.x;
        double dz = goal.z - this.z;
        double d = Math.sqrt(dx * dx + dz * dz);
        double speed = 3.6 / 20.0;
        boolean there = d <= speed * 1.2;
        if (there || this.age > 130) {
            if (there) {
                this.x = goal.x;
                this.z = goal.z;
            }
            this.stage(Stage.ABOARD);
            this.body.act(Persona.ABOARD);
            this.place(0.0F);
            return;
        }
        this.body.act(Persona.WALK);
        this.body.look(0.0F, 0.0F);
        // around the players who stand in between, not through them
        double ux = dx / d;
        double uz = dz / d;
        double push = 0.0;
        for (ServerPlayer p : run.within()) {
            double px = p.getX() - this.x;
            double pz = p.getZ() - this.z;
            double ahead = px * ux + pz * uz;
            double side = px * uz - pz * ux;
            if (ahead > -0.45 && ahead < 1.9 && Math.abs(side) < 0.9) {
                push += (side > 0.0 ? -1.0 : 1.0) * (0.9 - Math.abs(side)) * (ahead < 0.9 ? 2.8 : 1.5);
            }
        }
        double vx = ux + uz * push;
        double vz = uz - ux * push;
        double v = Math.sqrt(vx * vx + vz * vz);
        this.x = Mth.clamp(this.x + vx / v * speed, -Layout.CABIN_HALF + 0.4, Layout.CABIN_HALF + 0.6);
        this.z += vz / v * speed;
        this.place((float) (Mth.atan2(vz, vx) * Mth.RAD_TO_DEG) - 90.0F);
    }

    /** At its place: it looks at the doors, at who is near, at its feet; it cowers when something is coming, and makes room for the players who squeeze in. */
    private void ride(Run run) {
        if (run.quietTrip()) {
            Vec3 mine = Layout.place(this.place);
            boolean free = true;
            for (ServerPlayer p : run.within()) {
                this.shy(p.getX(), p.getZ(), 0.66);
                free &= Math.abs(p.getX() - mine.x) > 0.95 || Math.abs(p.getZ() - mine.z) > 0.95;
            }
            if (free) {
                this.settle();
                if (this.stage != Stage.ABOARD) {
                    return;
                }
            }
        }
        boolean afraid = run.fear();
        this.body.act(afraid ? Persona.AFRAID : Persona.ABOARD);
        if (--this.next > 0) {
            return;
        }
        this.next = afraid ? 14 + this.body.getRandom().nextInt(20) : 40 + this.body.getRandom().nextInt(110);
        int r = this.body.getRandom().nextInt(10);
        if (afraid || r < 4) {
            // the doors
            this.lookAt(Layout.MID, Layout.FLOOR + 1.5, 0.0);
        } else if (r < 7) {
            ServerPlayer p = run.nearest(this.x, this.z);
            if (p != null) {
                this.lookAt(p.getX(), p.getEyeY(), p.getZ());
            }
        } else if (r < 9) {
            this.body.look(this.body.getRandom().nextFloat() * 80.0F - 40.0F, this.body.getRandom().nextFloat() * 20.0F - 4.0F);
        } else {
            this.body.look(0.0F, 32.0F);
        }
    }

    private void lookAt(double tx, double ty, double tz) {
        double dx = tx - this.x;
        double dz = tz - this.z;
        float yaw = Mth.wrapDegrees((float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90.0F - this.body.getYRot());
        float pitch = (float) -(Mth.atan2(ty - Layout.FLOOR - 1.5, Math.sqrt(dx * dx + dz * dz)) * Mth.RAD_TO_DEG);
        this.body.look(Mth.clamp(yaw, -75.0F, 75.0F), pitch);
    }

    /** It got in: straight to somebody. */
    private void hunt(Run run) {
        ServerPlayer p = run.nearest(this.x, this.z);
        double tx = p == null ? Layout.MID : p.getX();
        double tz = p == null ? -5.0 : p.getZ();
        double dx = tx - this.x;
        double dz = tz - this.z;
        double d = Math.sqrt(dx * dx + dz * dz);
        if (d > 1.1) {
            double s = Math.min(this.rush, 0.34);
            this.x += dx / d * s;
            this.z += dz / d * s;
            this.place((float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90.0F);
        } else {
            this.body.act(Persona.STRIKE);
        }
    }

    /** Out on the ground floor. */
    void leave(double speed, int i) {
        double goal = Layout.MID + ((i % 3) - 1) * 0.55;
        if (this.z < -0.5) {
            double dx = goal - this.x;
            double dz = 1.0 - this.z;
            double d = Math.max(0.01, Math.sqrt(dx * dx + dz * dz));
            this.x += dx / d * speed;
            this.z += dz / d * speed;
            this.place((float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90.0F);
        } else {
            double spread = Layout.MID + ((i % 7) - 3) * 0.75 * Mth.clamp((this.z - 1.0) / 8.0, 0.0, 1.0) + (goal - Layout.MID) * 0.4;
            this.x += Mth.clamp(spread - this.x, -0.08, 0.08);
            this.z += speed;
            this.place(0.0F);
        }
        this.body.act(Persona.RUN);
        this.body.look(0.0F, 0.0F);
    }
}
