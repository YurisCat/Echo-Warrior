package com.yuriscat.echowarrior.client.tuner;

import java.util.Objects;

/** Fabric may disconnect on the network thread while an earlier play packet waits on the client thread. */
public final class TunerSession<H> {
    private final Runnable clear;
    private H active;

    public TunerSession(Runnable clear) { this.clear = Objects.requireNonNull(clear); }

    // Bind at INIT, before the first server snapshot can arrive. JOIN must not clear that snapshot.
    public synchronized void begin(H handler) {
        Objects.requireNonNull(handler);
        if (active == handler) return;
        active = handler;
        clear.run();
    }

    public synchronized void end(H handler) {
        if (active != handler || active == null) return;
        active = null;
        clear.run();
    }

    public synchronized void receive(H handler, Runnable apply) {
        if (active != null && active == handler) apply.run();
    }
}
