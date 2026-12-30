package com.canta.voice;

import com.canta.Canta;

/** The thread that listens: 48 kHz in, 16 kHz to {@link Singing}, and silence when nothing comes. */
final class Listener extends Thread {
    /** 20 ms at 48 kHz. */
    private static final int FRAME = 960;
    /** Not more than this waits to be heard (the game stopped for a while): the oldest is thrown away. */
    private static final int MOST = 25;

    private final Singing singing;
    private final java.util.ArrayDeque<short[]> waiting = new java.util.ArrayDeque<>();
    private final Down down = new Down();
    private boolean clear;
    private volatile boolean over;

    Listener(Singing singing) {
        super("Canta e Cammina: listening");
        this.setDaemon(true);
        this.setPriority(Thread.NORM_PRIORITY - 1);
        this.singing = singing;
    }

    void add(short[] samples) {
        synchronized (this.waiting) {
            this.waiting.addLast(samples);
            while (this.waiting.size() > MOST) {
                this.waiting.removeFirst();
            }
            this.waiting.notifyAll();
        }
    }

    void clear() {
        synchronized (this.waiting) {
            this.waiting.clear();
            this.clear = true;
        }
    }

    void end() {
        this.over = true;
        this.interrupt();
    }

    @Override
    public void run() {
        long quiet = System.nanoTime();
        while (!this.over) {
            try {
                short[] next;
                synchronized (this.waiting) {
                    if (this.waiting.isEmpty()) {
                        this.waiting.wait(20L);
                    }
                    next = this.waiting.pollFirst();
                    if (this.clear) {
                        this.clear = false;
                        this.singing.forget();
                        this.down.forget();
                    }
                }
                long now = System.nanoTime();
                if (next != null) {
                    quiet = now + 60_000_000L;
                    for (int at = 0; at + FRAME <= next.length; at += FRAME) {
                        this.singing.frame(this.down.sample(next, at, FRAME));
                    }
                } else if (now >= quiet) {
                    // nothing for a while: that is silence too, 20 ms of it
                    quiet = now + 20_000_000L;
                    this.singing.frame(null);
                }
            } catch (InterruptedException e) {
                // the server is closing
            } catch (RuntimeException e) {
                Canta.LOG.error("Listening stumbled", e);
            }
        }
    }
}
