package com.linflame.xposedsmscode.xp.hook.sms;

/** Keep the guard until the original overload returns. Never retry an original that threw. */
public final class DispatchGuard {
    private final ThreadLocal<Boolean> entered = new ThreadLocal<>();

    @FunctionalInterface
    public interface Call {
        Object run() throws Throwable;
    }

    public Object run(Call outermost, Call original) throws Throwable {
        if (Boolean.TRUE.equals(entered.get())) return original.run();
        try {
            entered.set(Boolean.TRUE);
            return outermost.run();
        } finally {
            entered.remove();
        }
    }
}
