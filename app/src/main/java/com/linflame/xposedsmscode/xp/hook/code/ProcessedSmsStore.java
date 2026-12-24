package com.linflame.xposedsmscode.xp.hook.code;

import android.content.Context;

import com.linflame.xposedsmscode.core.log.XLog;
import com.linflame.xposedsmscode.xp.hook.sms.SmsExecutors;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Map;

/** Replay receipts: atomic in memory, coalesced on disk. No persisted message objects. */
public final class ProcessedSmsStore {
    private static final String FILE_NAME = "processed_sms_fingerprints";
    private static final ReceiptHistory HISTORY = new ReceiptHistory();
    private static File file;
    private static boolean pending;

    private ProcessedSmsStore() {}

    public static String fingerprint(String sender, long timestamp, String body, String code, int subscription) {
        // Keep compatibility with existing SHA-256 receipts. Never substitute a 32-bit hash.
        String raw = sender + "\n" + timestamp + "\n" + body + "\n" + code + "\n" + subscription;
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256").digest(raw.getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder(hash.length * 2);
            for (byte b : hash) {
                hex.append(Character.forDigit((b & 255) >>> 4, 16));
                hex.append(Character.forDigit(b & 15, 16));
            }
            return hex.toString();
        } catch (NoSuchAlgorithmException unavailable) {
            throw new IllegalStateException(unavailable);
        }
    }

    /** Called during phone initialization and lazily if the first message arrives earlier. */
    public static synchronized void initialize(Context context) {
        if (file != null || context == null) return;
        File dir = context.getFilesDir();
        if (dir == null) return;
        File target = new File(dir, FILE_NAME);
        try {
            boolean changed = HISTORY.load(target.toPath(), System.currentTimeMillis());
            file = target;
            if (changed) requestSave();
            SmsExecutors.maintenance(ProcessedSmsStore::expire, 24 * 60 * 60_000L);
        } catch (IOException | RuntimeException unavailable) {
            XLog.w("Replay history unavailable; retaining in-memory receipts only");
        }
    }

    public static synchronized boolean contains(Context context, String fingerprint) {
        initialize(context);
        if (HISTORY.prune(System.currentTimeMillis())) requestSave();
        return HISTORY.contains(fingerprint);
    }

    /** Called only after successful scheduling, within the pipeline's admission lock. */
    public static synchronized void remember(String fingerprint) {
        HISTORY.add(fingerprint, System.currentTimeMillis());
        requestSave();
    }

    private static synchronized void expire() {
        if (HISTORY.prune(System.currentTimeMillis())) requestSave();
        SmsExecutors.maintenance(ProcessedSmsStore::expire, 24 * 60 * 60_000L);
    }

    private static void requestSave() {
        if (pending || file == null) return;
        pending = true;
        try {
            SmsExecutors.maintenance(ProcessedSmsStore::save, 0);
        } catch (RuntimeException rejected) {
            pending = false;
        }
    }

    private static void save() {
        Map<String, Long> snapshot;
        synchronized (ProcessedSmsStore.class) {
            pending = false;
            snapshot = HISTORY.snapshot();
        }
        // Maintenance has one writer. Never hold the delivery lock during a disk rewrite.
        try {
            ReceiptHistory.save(file.toPath(), snapshot);
        } catch (IOException | RuntimeException ignored) {
            XLog.w("Cannot persist replay receipts; keeping previous file");
        }
    }
}
