package com.linflame.xposedsmscode.xp.hook.sms;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.UUID;
import java.util.function.BooleanSupplier;

/** Short-lived duplicate comparisons only. No message, sender, code or SIM number is saved. */
final class SmsReceiptWindow {
    enum Result { ACCEPTED, DUPLICATE, REJECTED }
    private static final long WINDOW_MS = 15_000L;
    private static final int LIMIT = 16;
    private final byte[] salt = UUID.randomUUID().toString().getBytes(StandardCharsets.UTF_8);
    private final ArrayDeque<Receipt> recent = new ArrayDeque<>();

    private record Receipt(long at, SmsEnvelope.Source source, Integer sub, Integer slot,
                           byte[] sender, byte[] body, byte[] code) {
        boolean differentCard(Receipt other) {
            if (known(sub) && known(other.sub)) return !sub.equals(other.sub);
            return known(slot) && known(other.slot) && !slot.equals(other.slot);
        }

        private static boolean known(Integer id) {
            return id != null && id >= 0 && id != Integer.MAX_VALUE;
        }
    }

    synchronized Result admit(long elapsed, SmsEnvelope.Source source, Integer sub, Integer slot,
                              String sender, String body, String code, boolean filterRepeated,
                              BooleanSupplier schedule) {
        recent.removeIf(previous -> elapsed - previous.at >= WINDOW_MS);
        Receipt current = new Receipt(elapsed, source, sub, slot, digest(sender), digest(body), digest(code));
        for (Receipt previous : recent) {
            if (current.differentCard(previous)) continue;
            boolean sameCode = Arrays.equals(previous.code, current.code);
            boolean sameSender = Arrays.equals(previous.sender, current.sender);
            boolean sameBody = Arrays.equals(previous.body, current.body);
            if (filterRepeated && (sameBody || (sameSender && sameCode))) return Result.DUPLICATE;
            if (source == previous.source) continue;
            // Vendor notifications can replace both the displayed sender and message text.
            if (sameBody && elapsed - previous.at <= 10_000L) return Result.DUPLICATE;
            if (sameCode && (source == SmsEnvelope.Source.MMS || previous.source == SmsEnvelope.Source.MMS
                    || sameSender)) return Result.DUPLICATE;
        }
        if (!schedule.getAsBoolean()) return Result.REJECTED;
        if (recent.size() >= LIMIT) recent.removeFirst();
        recent.addLast(current);
        return Result.ACCEPTED;
    }

    private byte[] digest(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            digest.update(salt);
            return digest.digest(value.getBytes(StandardCharsets.UTF_8));
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException(impossible);
        }
    }
}
