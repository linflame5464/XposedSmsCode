package com.linflame.xposedsmscode.xp.hook.sms;

import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.FutureTask;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/** Wait only for read-only parsing. Queueing is included in the deadline. */
final class SmsParseWorker {
    private SmsParseWorker() {}

    static <T> T await(ThreadPoolExecutor pool, Callable<T> parser, long timeoutMs)
            throws ExecutionException, TimeoutException, InterruptedException {
        FutureTask<T> task = new FutureTask<>(parser);
        pool.execute(task);
        try {
            return task.get(timeoutMs, TimeUnit.MILLISECONDS);
        } catch (TimeoutException | InterruptedException ex) {
            task.cancel(true);
            pool.remove(task);
            if (ex instanceof InterruptedException) Thread.currentThread().interrupt();
            throw ex;
        }
    }
}
