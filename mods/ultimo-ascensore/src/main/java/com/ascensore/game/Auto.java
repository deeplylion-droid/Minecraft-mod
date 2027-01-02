package com.ascensore.game;

import com.ascensore.lift.Phase;

/** A careful player who holds the lever by himself: for the tests, and to let the lift go while filming it. */
public final class Auto {
    /** Ticks between seeing something and the hand on the lever. */
    private final int slowest;
    private final int quickest;
    private int wait = -1;
    private int alone;

    public Auto(int quickest, int slowest) {
        this.quickest = quickest;
        this.slowest = Math.max(quickest, slowest);
    }

    void tick(Run run) {
        if (run.jammed()) {
            // everybody holds the lever: five pulls a second each
            for (int i = run.hands(); i > 0 && run.jammed(); i--) {
                if (run.random(4) == 0) {
                    run.lever(null);
                }
            }
            return;
        }
        if (run.phase() != Phase.FLOOR || run.openFor() < 0 || !run.doorOpen()) {
            this.wait = -1;
            this.alone = 0;
            return;
        }
        boolean bad = run.lampsOff() > 1;
        boolean somebody = false;
        for (Actor a : run.actors()) {
            if (a.revealed() && a.stage != Actor.Stage.WAIT && a.stage != Actor.Stage.LURK && a.stage != Actor.Stage.CREEP && a.stage != Actor.Stage.STATUE) {
                bad = true;
            }
            somebody |= a.outside() && a.stage != Actor.Stage.STATUE && !(a.monster() && a.stage == Actor.Stage.WAIT && run.openFor() > 110);
        }
        this.alone = somebody ? 0 : this.alone + 1;
        if ((bad || this.alone > 24 && run.openFor() > 60) && this.wait < 0) {
            this.wait = this.quickest + run.random(this.slowest - this.quickest + 1);
        }
        if (this.wait >= 0 && this.wait-- == 0) {
            run.lever(null);
        }
    }
}
