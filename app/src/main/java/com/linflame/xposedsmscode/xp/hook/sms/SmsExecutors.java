package com.linflame.xposedsmscode.xp.hook.sms;

import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 短信处理共享线程池。
 *
 * <p>旧实现每条短信都 {@code newSingleThreadScheduledExecutor()} 且从不 shutdown，
 * 会在电话进程里累积线程。这里改成全进程共享、守护线程，避免泄漏。</p>
 */
public final class SmsExecutors {

    private static final ScheduledExecutorService EXECUTOR =
            Executors.newScheduledThreadPool(2, new ThreadFactory() {
                private final AtomicInteger index = new AtomicInteger();

                @Override
                public Thread newThread(Runnable r) {
                    Thread t = new Thread(r, "xsmscode-sms-" + index.incrementAndGet());
                    t.setDaemon(true);
                    return t;
                }
            });

    private SmsExecutors() {
    }

    public static ScheduledExecutorService get() {
        return EXECUTOR;
    }
}
