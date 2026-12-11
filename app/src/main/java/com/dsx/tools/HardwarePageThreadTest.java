package com.dsx.tools;

import com.dsx.ui.views.HardwareView;
import javafx.application.Platform;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

/**
 * The hardware page takes its samples on the monitor's own thread, and every one of them has to be applied on the FX
 * thread. Before this the page applied them where they arrived, threw IllegalStateException once a second, logged it
 * as a warning and kept showing dashes: the window looked normal and displayed nothing.
 *
 * <p>Two things are checked, and both are the failure the page had: a sample delivered from another thread is applied
 * on the FX thread, and a sample that cannot be applied reaches the page as a failure instead of being swallowed.
 */
public final class HardwarePageThreadTest {

    public static void main(String[] args) throws Exception {
        CountDownLatch started = new CountDownLatch(1);
        Platform.startup(started::countDown);
        if (!started.await(30, TimeUnit.SECONDS)) {
            System.out.println("FAIL: the JavaFX toolkit did not start");
            System.exit(1);
        }
        int fail = 0;

        // 1. a sample that arrives on a background thread is applied on the FX thread.
        AtomicReference<Thread> appliedOn = new AtomicReference<>();
        CountDownLatch applied = new CountDownLatch(1);
        Thread sampler = new Thread(() -> HardwareView.deliver(s -> {
            appliedOn.set(Thread.currentThread());
            applied.countDown();
        }, null, e -> applied.countDown()), "ryxo-hwmon");
        sampler.start();
        if (!applied.await(20, TimeUnit.SECONDS)) {
            System.out.println("FAIL: the sample never reached the page");
            fail++;
        } else if (appliedOn.get() == null || !"JavaFX Application Thread".equals(appliedOn.get().getName())) {
            System.out.println("FAIL: the sample was applied on " + appliedOn.get() + ", not on the FX thread");
            fail++;
        } else {
            System.out.println("PASS: a sample from " + sampler.getName() + " is applied on the FX thread");
        }

        // 2. a sample that cannot be applied is reported, not swallowed.
        AtomicBoolean reported = new AtomicBoolean();
        AtomicReference<Throwable> reason = new AtomicReference<>();
        CountDownLatch done = new CountDownLatch(1);
        Thread bad = new Thread(() -> HardwareView.deliver(s -> {
            throw new IllegalStateException("this sample cannot be drawn");
        }, null, e -> { reason.set(e); reported.set(true); done.countDown(); }), "ryxo-hwmon");
        bad.start();
        if (!done.await(20, TimeUnit.SECONDS)) {
            System.out.println("FAIL: a sample that threw was swallowed");
            fail++;
        } else if (!reported.get() || reason.get() == null) {
            System.out.println("FAIL: the failure did not reach the page");
            fail++;
        } else {
            System.out.println("PASS: a sample that threw reaches the page as " + reason.get().getMessage());
        }

        System.out.println(fail == 0 ? "HardwarePageThreadTest: 2 pass, 0 fail" : "HardwarePageThreadTest: " + fail + " fail");
        Platform.exit();
        System.exit(fail == 0 ? 0 : 1);
    }
}
