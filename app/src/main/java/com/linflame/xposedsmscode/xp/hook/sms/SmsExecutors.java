package com.linflame.xposedsmscode.xp.hook.sms;

import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ScheduledThreadPoolExecutor;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/** Keep slow actions, housekeeping and callers waiting on parsing out of the parsing pool. */
public final class SmsExecutors {
    private SmsExecutors() {}

    static final ThreadPoolExecutor PARSERS = bounded("parse", 2, 4);
    static final ScheduledThreadPoolExecutor ACTIONS = scheduled("action", 2);
    private static final ThreadPoolExecutor BRIDGE = bounded("bridge", 1, 8);
    private static final ScheduledThreadPoolExecutor MAINTENANCE = scheduled("maintenance", 1);

    public static void bridge(Runnable task) {
        BRIDGE.execute(task);
    }

    public static void maintenance(Runnable task, long delayMs) {
        MAINTENANCE.schedule(task, delayMs, TimeUnit.MILLISECONDS);
    }

    private static ThreadPoolExecutor bounded(String name, int threads, int capacity) {
        ThreadPoolExecutor pool = new ThreadPoolExecutor(threads, threads, 30, TimeUnit.SECONDS,
                new ArrayBlockingQueue<>(capacity), factory(name), new ThreadPoolExecutor.AbortPolicy());
        pool.allowCoreThreadTimeOut(true);
        return pool;
    }

    private static ScheduledThreadPoolExecutor scheduled(String name, int threads) {
        ScheduledThreadPoolExecutor pool = new ScheduledThreadPoolExecutor(threads, factory(name));
        pool.setRemoveOnCancelPolicy(true);
        return pool;
    }

    private static ThreadFactory factory(String name) {
        AtomicInteger count = new AtomicInteger();
        return task -> {
            Thread thread = new Thread(task, "xsmscode-" + name + "-" + count.incrementAndGet());
            thread.setDaemon(true);
            return thread;
        };
    }
}
