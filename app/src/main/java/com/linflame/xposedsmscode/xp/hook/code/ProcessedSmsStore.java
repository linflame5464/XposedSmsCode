package com.linflame.xposedsmscode.xp.hook.code;

import android.content.Context;
import android.text.TextUtils;

import com.linflame.xposedsmscode.common.utils.XLog;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 已处理短信的持久化指纹。
 *
 * <p>短信在 raw 表重放时 PDU 时间戳不变，因此使用
 * “发送方 + PDU 时间 + 正文 + 验证码”的哈希作为指纹。
 * 解析成功后先查指纹；已经处理过的短信不再触发通知、记录和自动输入。
 * 指纹文件放在电话进程自己的 files 目录，避免依赖模块 App 的进程状态。</p>
 */
public final class ProcessedSmsStore {

    private static final String FILE_NAME = "processed_sms_fingerprints";
    private static final long MAX_AGE_MS = 7L * 24 * 60 * 60 * 1000;
    private static final int MAX_ENTRIES = 2000;

    private static final Object LOCK = new Object();
    private static final Map<String, Long> ENTRIES = new LinkedHashMap<>();
    private static File sFile;
    private static boolean sLoaded;

    private ProcessedSmsStore() {
    }

    public static String fingerprint(String sender, long smsTimestamp, String body, String code,
            int subId) {
        String raw = String.valueOf(sender) + "\n"
                + smsTimestamp + "\n"
                + String.valueOf(body) + "\n"
                + String.valueOf(code) + "\n"
                + subId;
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(raw.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder(hash.length * 2);
            for (byte b : hash) {
                sb.append(String.format("%02x", b & 0xff));
            }
            return sb.toString();
        } catch (Throwable t) {
            return Integer.toHexString(raw.hashCode());
        }
    }

    public static boolean isProcessed(Context context, String fingerprint) {
        if (TextUtils.isEmpty(fingerprint)) return false;
        synchronized (LOCK) {
            load(context);
            return ENTRIES.containsKey(fingerprint);
        }
    }

    /**
     * 原子地检查并标记：返回 true 表示这是首次处理。
     */
    public static boolean markIfNew(Context context, String fingerprint, long smsTimestamp) {
        if (TextUtils.isEmpty(fingerprint)) return true;
        synchronized (LOCK) {
            load(context);
            if (ENTRIES.containsKey(fingerprint)) return false;
            ENTRIES.put(fingerprint, smsTimestamp > 0 ? smsTimestamp : System.currentTimeMillis());
            prune();
            save();
            return true;
        }
    }

    public static void markProcessed(Context context, String fingerprint, long smsTimestamp) {
        if (TextUtils.isEmpty(fingerprint)) return;
        synchronized (LOCK) {
            load(context);
            ENTRIES.put(fingerprint, smsTimestamp > 0 ? smsTimestamp : System.currentTimeMillis());
            prune();
            save();
        }
    }

    private static void load(Context context) {
        if (sLoaded) return;
        if (context == null) return;
        sFile = getFile(context);
        sLoaded = true;
        if (sFile == null || !sFile.exists()) return;
        BufferedReader reader = null;
        try {
            reader = new BufferedReader(new InputStreamReader(
                    new FileInputStream(sFile), StandardCharsets.UTF_8));
            String line;
            long cutoff = System.currentTimeMillis() - MAX_AGE_MS;
            while ((line = reader.readLine()) != null) {
                int split = line.indexOf('\t');
                if (split <= 0) continue;
                try {
                    long time = Long.parseLong(line.substring(0, split));
                    if (time < cutoff) continue;
                    ENTRIES.put(line.substring(split + 1), time);
                } catch (Throwable ignored) {
                }
            }
            prune();
        } catch (Throwable t) {
            XLog.w("Load processed SMS fingerprints failed: %s", t.getMessage());
        } finally {
            if (reader != null) {
                try {
                    reader.close();
                } catch (Throwable ignored) {
                }
            }
        }
    }

    private static void prune() {
        long cutoff = System.currentTimeMillis() - MAX_AGE_MS;
        Iterator<Map.Entry<String, Long>> iterator = ENTRIES.entrySet().iterator();
        while (iterator.hasNext()) {
            if (iterator.next().getValue() < cutoff) iterator.remove();
        }
        while (ENTRIES.size() > MAX_ENTRIES) {
            Iterator<Map.Entry<String, Long>> it = ENTRIES.entrySet().iterator();
            if (!it.hasNext()) break;
            it.next();
            it.remove();
        }
    }

    private static void save() {
        if (sFile == null) return;
        File parent = sFile.getParentFile();
        if (parent == null) return;
        if (!parent.exists()) parent.mkdirs();
        File tmp = new File(parent, sFile.getName() + ".tmp");
        OutputStreamWriter writer = null;
        try {
            writer = new OutputStreamWriter(new FileOutputStream(tmp), StandardCharsets.UTF_8);
            for (Map.Entry<String, Long> entry : ENTRIES.entrySet()) {
                writer.write(entry.getValue() + "\t" + entry.getKey() + "\n");
            }
            writer.flush();
            writer.close();
            writer = null;
            if (!tmp.renameTo(sFile)) {
                // Some ROMs refuse rename over an existing file; replace it manually.
                if (sFile.exists() && !sFile.delete()) {
                    XLog.w("Delete old processed SMS fingerprint file failed");
                }
                if (!tmp.renameTo(sFile)) {
                    XLog.w("Rename processed SMS fingerprint file failed");
                }
            }
        } catch (Throwable t) {
            XLog.w("Save processed SMS fingerprints failed: %s", t.getMessage());
        } finally {
            if (writer != null) {
                try {
                    writer.close();
                } catch (Throwable ignored) {
                }
            }
        }
    }

    private static File getFile(Context context) {
        if (context == null) return null;
        try {
            File dir = context.getFilesDir();
            if (dir == null) return null;
            if (!dir.exists()) dir.mkdirs();
            return new File(dir, FILE_NAME);
        } catch (Throwable t) {
            return null;
        }
    }
}
