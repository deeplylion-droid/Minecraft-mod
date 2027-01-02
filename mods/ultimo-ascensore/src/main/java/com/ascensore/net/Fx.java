package com.ascensore.net;

/** The moments the server tells the clients about, in {@link Net.Event}. */
public final class Fx {
    private Fx() {
    }

    /** The title at the start: a = attempt. */
    public static final int INTRO = 1;
    /** Arrived at a floor: a = floor. */
    public static final int DING = 2;
    /** Somebody pulled the lever: a = 1 down (closing), 0 up; text = who. */
    public static final int LEVER = 3;
    /** The lever does not move now. */
    public static final int LOCKED = 4;
    /** The doors have met. */
    public static final int SLAM = 5;
    /** The lift starts moving: a = -1 down, 1 up. */
    public static final int DEPART = 6;
    /** A person got in: a = how many now. */
    public static final int SAVED = 7;
    /** A person was left outside: a = how many so far, b = 1 the lift goes back up. */
    public static final int LEFT = 8;
    /** A lamp of the corridor goes off: a = which. */
    public static final int LAMP = 9;
    /** You were left outside, or something took you: a = 1 taken. */
    public static final int OUTSIDE = 10;
    /** You are at the far end of the corridor: run! */
    public static final int RUN = 11;
    /** Everything starts again: a = attempt. */
    public static final int AGAIN = 12;
    /** The ground floor. */
    public static final int HALL = 13;
    /** Stopped by a command. */
    public static final int STOPPED = 14;
    /** a = 1 paused, 0 goes on. */
    public static final int PAUSED = 15;
    /** Everything shakes: a = how much (percent), b = ticks. */
    public static final int SHAKE = 16;
    /** The lamp of the lift flickers for a ticks. */
    public static final int FLICKER = 17;
    /** A line in the middle of the screen: text = translation key, a = ticks. */
    public static final int WHISPER = 18;
    /** Everybody on the lever: a = 1 it starts, 2 another pull, 0 it is over. */
    public static final int JAM = 19;
}
