package com.linflame.xposedsmscode.core.log;

import java.util.EnumMap;
import java.util.concurrent.Executor;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;

/** One delivery attempt. Never hold a message, context, caller-supplied string or exception. */
public final class SmsTrace {
    // These names are part of the persisted @T1 format. The app localizes them on export.
    public enum Source { SMS, PROVIDER, SERVICE }

    public enum Step {
        PARSE, DEDUP, DELIVERY, COPY, TOAST, NOTIFY, RECORD, INPUT, INBOX, CLEANUP, CIRCUIT
    }

    public enum Result {
        MATCH, NO_MATCH, TIMEOUT(true), PASS, BLOCK, FORWARDED, REPLAY, RECENT,
        CHANGED, UNCONFIRMED(true), BYPASS(true), COOLDOWN, REJECTED(true), FAIL_OPEN(true),
        PENDING, DISABLED, SKIPPED, FAILED(true), DENIED(true), UNAVAILABLE(true),
        COPIED, REQUESTED, INPUT_REQUESTED, LOCKED, EXCLUDED, UNKNOWN_APP(true), CHECK_FAILED(true),
        APP, PHONE, FALLBACK(true), DUPLICATE, SAVED, DEFERRED(true), NOT_SAVED(true),
        UNKNOWN_WRITE(true), NO_ROW, READ, DELETED, READ_DELETED, DELETE_FAILED(true);

        final boolean warning;
        Result() { this(false); }
        Result(boolean warning) { this.warning = warning; }
    }

    static final String PREFIX = "@T1 ";
    record Mark(Result result, long ms) {}

    // A new random token per attempt, unrelated to the replay fingerprint or any user data.
    private final String token = Long.toHexString(ThreadLocalRandom.current().nextLong());
    private final long generation = XLog.generation();
    private final long started = System.currentTimeMillis();
    private final long startNanos = System.nanoTime();
    private final EnumMap<Step, Mark> steps = new EnumMap<>(Step.class);
    private final Source source;
    private final Executor writer;
    private boolean published;
    private boolean queued;

    /** writer is the phone's single maintenance worker, not the delivery or UI thread. */
    public SmsTrace(Source source, Executor writer) {
        this.source = source;
        this.writer = writer;
    }

    public synchronized void mark(Step step, Result result) {
        steps.put(step, new Mark(result, TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startNanos)));
        if (published) schedule();
    }

    /** Don't wait for delayed actions. Late results update this attempt, not the next one. */
    public synchronized void publish() {
        published = true;
        schedule();
    }

    private void schedule() {
        if (queued) return;
        queued = true;
        try {
            writer.execute(this::flush);
        } catch (RuntimeException ignored) {
            queued = false; // Diagnostics must not change the disposition of a message.
        }
    }

    private void flush() {
        String line;
        synchronized (this) {
            queued = false;
            line = snapshot();
        }
        XLog.writeTrace(generation, started, line);
    }

    // Each snapshot stands alone even if rotation or the Binder limit cuts off earlier ones.
    synchronized String snapshot() {
        StringBuilder row = new StringBuilder(PREFIX).append(token).append(' ').append(started)
                .append(' ').append(source.name());
        steps.forEach((step, mark) -> row.append(' ').append(step.name()).append(':')
                .append(mark.result.name()).append(':').append(mark.ms));
        return row.toString();
    }
}
