package com.linflame.xposedsmscode.xp.hook.mms;

/** A partial preview may help identify a duplicate, but is never proof for a destructive action. */
final class MmsPolicy {
    enum Origin { SMS, OTHER, UNKNOWN }
    record Decision(boolean read, boolean delete) {}

    private MmsPolicy() {}

    static boolean corresponds(String preview, String body) {
        if (preview == null || body == null) return false;
        String shown = preview.trim().replaceAll("^(?:…|\\.\\.\\.)+|(?:…|\\.\\.\\.)+$", "").trim();
        return shown.length() >= 6 && body.contains(shown);
    }

    static Decision decide(Origin origin, String text, String body, long when, long now,
                           boolean block, boolean read, boolean delete) {
        if (origin == Origin.UNKNOWN || (origin == Origin.SMS && block)
                || text == null || text.isEmpty() || !text.equals(body)
                || when <= 0 || when > now || now - when > 10_000L) {
            return new Decision(false, false);
        }
        // Only the explicit delete switch authorizes deletion, never the block switch.
        return new Decision(read, delete && origin == Origin.OTHER);
    }
}
