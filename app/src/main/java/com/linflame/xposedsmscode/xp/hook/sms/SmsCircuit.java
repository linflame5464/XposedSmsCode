package com.linflame.xposedsmscode.xp.hook.sms;

import com.linflame.xposedsmscode.xp.hook.code.ParseResult;

/** Per-source, elapsed-time circuit. Unrelated broadcasts and stale completions cannot reset it. */
final class SmsCircuit {
    static final long COOLDOWN_MS = 10 * 60_000L;
    private int failures;
    private long retryAt;

    synchronized boolean allows(long now) {
        return now >= retryAt;
    }

    synchronized boolean record(ParseResult result, long now) {
        if (!allows(now) || result == ParseResult.SKIPPED) return false;
        if (result != ParseResult.FAILED) {
            failures = 0;
        } else if (++failures >= 3) {
            failures = 0;
            retryAt = now + COOLDOWN_MS;
            return true;
        }
        return false;
    }
}
