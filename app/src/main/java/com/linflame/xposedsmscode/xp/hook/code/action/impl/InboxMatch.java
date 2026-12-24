package com.linflame.xposedsmscode.xp.hook.code.action.impl;

/** Exact parameters only. A missing subscription must never become a wildcard. */
final class InboxMatch {
    static final String WHERE = "type=1 AND sub_id=? AND date>=? AND date<=? AND address=? AND body=?";
    private static final long MAX_DELAY_MS = 10_000L;

    private InboxMatch() {}

    static boolean unique(long firstId, boolean hasAnother) {
        return firstId > 0 && !hasAnother;
    }

    static String[] selection(long received, long now, Integer sub, String sender, String body) {
        if (received <= 0 || now < received || now - received > MAX_DELAY_MS
                || sub == null || sub < 0 || sub == Integer.MAX_VALUE || sender == null || sender.isEmpty()
                || body == null || body.isEmpty()) return null;
        return new String[]{sub.toString(), Long.toString(received), Long.toString(now), sender, body};
    }
}
