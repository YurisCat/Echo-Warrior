package com.yuriscat.echowarrior.client.tuner;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

/** Exercise the Fabric disconnect ordering without opening Minecraft or a network connection. */
public final class TunerSessionTest {
    private static int checks;

    private static void check(boolean condition, String detail) {
        if (!condition) throw new AssertionError(detail);
        checks++;
    }

    private static void await(CountDownLatch latch) {
        try {
            if (!latch.await(5, TimeUnit.SECONDS)) throw new AssertionError("Session test stalled");
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            throw new AssertionError(interrupted);
        }
    }

    public static void main(String[] args) throws InterruptedException {
        var local = 100;
        var level = new AtomicInteger(local);
        var session = new TunerSession<String>(() -> level.set(local));
        // Two connections to the same server still have distinct handler identities.
        var first = new String("localhost");
        var next = new String("localhost");
        session.receive(first, () -> level.set(99));
        check(level.get() == local, "unsolicited data before play initialization");
        session.begin(first);
        session.receive(first, () -> level.set(2000));
        session.begin(first);
        check(level.get() == 2000, "login snapshot must survive duplicate initialization");
        session.end(first);
        session.receive(first, () -> level.set(3000));
        check(level.get() == local, "packet queued before disconnect restored remote data");
        session.begin(first);
        session.receive(first, () -> level.set(4000));
        session.begin(next);
        check(level.get() == local, "replacement must start clean even before old disconnect");
        session.receive(next, () -> level.set(5000));
        session.receive(first, () -> level.set(6000));
        session.end(first);
        check(level.get() == 5000, "old packet or disconnect overwrote the new connection");

        var inside = new CountDownLatch(1);
        var release = new CountDownLatch(1);
        var closing = new CountDownLatch(1);
        var error = new AtomicReference<Throwable>();
        var delivery = new Thread(() -> session.receive(next, () -> {
            inside.countDown();
            await(release);
            level.set(7000);
        }));
        var disconnect = new Thread(() -> {
            closing.countDown();
            session.end(next);
        });
        delivery.setUncaughtExceptionHandler((thread, cause) -> error.set(cause));
        disconnect.setUncaughtExceptionHandler((thread, cause) -> error.set(cause));
        delivery.start();
        await(inside);
        disconnect.start();
        try {
            await(closing);
            long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
            while (disconnect.isAlive() && disconnect.getState() != Thread.State.BLOCKED && System.nanoTime() < deadline)
                Thread.sleep(1);
            check(disconnect.getState() == Thread.State.BLOCKED, "disconnect must serialize with an in-flight snapshot");
        } finally {
            release.countDown();
        }
        delivery.join(5000);
        disconnect.join(5000);
        if (error.get() != null) throw new AssertionError(error.get());
        check(!delivery.isAlive() && !disconnect.isAlive(), "session lock did not release");
        check(level.get() == local, "disconnect must be the last cache update");
        session.receive(next, () -> level.set(8000));
        check(level.get() == local, "post-disconnect callback changed local values");
        System.out.println("TUNER SESSION PASSED checks=" + checks);
    }
}
