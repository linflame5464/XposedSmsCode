package com.linflame.xposedsmscode.core.log;

import android.util.Log;

import com.linflame.xposedsmscode.BuildConfig;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;


public class XLog {

    private static final String LOG_TAG = BuildConfig.LOG_TAG;

    /**
     * 文件日志目录。
     *
     * <p>放在电话进程**自己的数据目录**下：com.android.phone 以 uid radio 运行，
     * 只在进程私有目录记录诊断。导出由 {@link LogExporter} 发起，不开放文件权限。</p>
     */
    public static final String LOG_DIR_PATH =
            "/data/user_de/0/com.android.phone/files/xsmscode";
    public static final String LOG_FILE_NAME = "xsmscode.log";

    /** 单个文件上限，超过就轮转。 */
    private static final long MAX_FILE_BYTES = 1024 * 1024L; // 1 MB
    /** 保留的轮转文件数量（.1 ~ .N），加上当前文件总共 N+1 个。 */
    public static final int MAX_BACKUPS = 2;
    /** 轮转文件最长保留天数，超期的顺带删掉。 */
    private static final long MAX_BACKUP_AGE_MS = 7L * 24 * 3600 * 1000;

    private static final Object FILE_LOCK = new Object();
    private static volatile long generation;
    static final String RUNTIME = "@L1 ";
    static final String TRUNCATED = "...(日志过长，仅保留最近部分)...\n";
    private static final SimpleDateFormat FILE_TIME =
            new SimpleDateFormat("MM-dd HH:mm:ss.SSS", Locale.US);

    private static volatile int sLogLevel = BuildConfig.LOG_LEVEL;
    private static volatile boolean sFileLogBroken = false;
    private static volatile long sFileLogRetryAt = 0L;
    private static final long FILE_RETRY_INTERVAL_MS = 60_000L;

    private XLog() {
    }

    private static void log(int priority, String message, Object... args) {
        if (priority < sLogLevel) return;
        try {
            message = format(message, args);
            Log.println(priority, LOG_TAG, message);
            writeToFile(priority, RUNTIME + message.replace('\n', ' ').replace('\r', ' '),
                    System.currentTimeMillis(), generation);
        } catch (RuntimeException ignored) {
            // Diagnostic formatting must never break system delivery.
        }
    }

    static String format(String message, Object... args) {
        if (args.length == 0) return message;
        // Any Throwable, including non-final formatting arguments, can leak SQL or input text.
        Object[] safe = args.clone();
        for (int i = 0; i < safe.length; i++) {
            if (safe[i] instanceof Throwable failure) safe[i] = failure.getClass().getSimpleName();
        }
        String text = String.format(Locale.ROOT, message, safe);
        if (args[args.length - 1] instanceof Throwable && !text.contains((String) safe[safe.length - 1])) {
            text += " (" + safe[safe.length - 1] + ")";
        }
        return text;
    }

    static long generation() { return generation; }

    /** Per-attempt timings belong only in the private file, not in logcat. */
    static void writeTrace(long epoch, long started, String snapshot) {
        if (sLogLevel <= Log.INFO) writeToFile(Log.INFO, snapshot, started, epoch);
    }

    private static void writeToFile(int priority, String message, long timestamp, long epoch) {
        if (sFileLogBroken) {
            // 目录可能是开机早期还没就绪，隔一分钟再试一次，不要永久放弃
            if (System.currentTimeMillis() < sFileLogRetryAt) return;
            sFileLogBroken = false;
        }

        synchronized (FILE_LOCK) {
            if (epoch != generation) return; // Clear also invalidates pending action snapshots.
            try {
                File dir = new File(LOG_DIR_PATH);
                if (!dir.isDirectory() && !dir.mkdirs() && !dir.isDirectory()) {
                    // 没有权限创建（例如 App 进程），稍后再试
                    sFileLogBroken = true;
                    sFileLogRetryAt = System.currentTimeMillis() + FILE_RETRY_INTERVAL_MS;
                    return;
                }

                File file = new File(dir, LOG_FILE_NAME);
                if (file.length() > MAX_FILE_BYTES) {
                    rotate(file);
                }

                StringBuilder sb = new StringBuilder(message.length() + 32);
                sb.append(FILE_TIME.format(new Date(timestamp)))
                        .append(' ')
                        .append(priorityChar(priority))
                        .append(' ')
                        .append(message)
                        .append('\n');

                try (FileOutputStream fos = new FileOutputStream(file, true)) {
                    fos.write(sb.toString().getBytes(StandardCharsets.UTF_8));
                }

            } catch (Throwable t) {
                sFileLogBroken = true;
                sFileLogRetryAt = System.currentTimeMillis() + FILE_RETRY_INTERVAL_MS;
            }
        }
    }

    /**
     * 轮转并清理旧日志：最多保留 {@link #MAX_BACKUPS} 份历史文件，
     * 同时把超过 {@link #MAX_BACKUP_AGE_MS} 的旧文件删掉，避免无限增长。
     */
    private static void rotate(File file) {
        File dir = file.getParentFile();

        // 1. 先删掉最旧的一份，给后移腾位置
        //noinspection ResultOfMethodCallIgnored
        new File(dir, LOG_FILE_NAME + "." + MAX_BACKUPS).delete();

        // 2. .i -> .(i+1)，从大到小搬，避免覆盖
        for (int i = MAX_BACKUPS - 1; i >= 1; i--) {
            File from = new File(dir, LOG_FILE_NAME + "." + i);
            if (!from.isFile()) continue;
            File to = new File(dir, LOG_FILE_NAME + "." + (i + 1));
            //noinspection ResultOfMethodCallIgnored
            from.renameTo(to);
        }

        // 3. 当前文件 -> .1
        File backup = new File(dir, LOG_FILE_NAME + ".1");
        //noinspection ResultOfMethodCallIgnored
        file.renameTo(backup);

        // 4. 轮转时顺带清理超期的历史文件。
        pruneOldBackups(dir);
    }

    /**
     * 删除超过保留期的轮转文件。
     */
    private static void pruneOldBackups(File dir) {
        File[] files = dir.listFiles();
        if (files == null) return;
        long cutoff = System.currentTimeMillis() - MAX_BACKUP_AGE_MS;
        for (File f : files) {
            if (f == null || !f.isFile()) continue;
            String name = f.getName();
            if (!isLogName(name) || name.equals(LOG_FILE_NAME)) continue;
            if (f.lastModified() < cutoff) {
                //noinspection ResultOfMethodCallIgnored
                f.delete();
            }
        }
    }

    static boolean isLogName(String name) {
        if (LOG_FILE_NAME.equals(name)) return true;
        for (int i = 1; i <= MAX_BACKUPS; i++) {
            if ((LOG_FILE_NAME + "." + i).equals(name)) return true;
        }
        return false;
    }

    public static String readForExport() {
        synchronized (FILE_LOCK) {
            return readTail(new File(LOG_DIR_PATH), LogExportProtocol.MAX_EXPORT_CHARS);
        }
    }

    /** Read newest first, preserving complete UTF-8 lines and the original order across rotations. */
    static String readTail(File dir, int limit) {
        StringBuilder text = new StringBuilder();
        int budget = limit - TRUNCATED.length();
        for (int i = 0; i <= MAX_BACKUPS; i++) {
            File file = new File(dir, i == 0 ? LOG_FILE_NAME : LOG_FILE_NAME + "." + i);
            if (!file.isFile() || file.length() == 0) continue;
            if (budget <= 0) return TRUNCATED + text;
            try (RandomAccessFile in = new RandomAccessFile(file, "r")) {
                // At most three UTF-8 bytes per UTF-16 unit, plus the preceding byte.
                long size = in.length();
                long offset = Math.max(0, size - budget * 3L - 1);
                in.seek(offset);
                byte[] bytes = new byte[(int) (size - offset)];
                in.readFully(bytes);
                int first = 0;
                if (offset > 0) {
                    while (first < bytes.length && bytes[first++] != '\n') { /* partial line */ }
                }
                String part = new String(bytes, first, bytes.length - first, StandardCharsets.UTF_8);
                if (!part.isEmpty() && !part.endsWith("\n")) part += '\n';
                boolean cut = part.length() > budget;
                if (cut) part = part.substring(part.indexOf('\n', part.length() - budget - 1) + 1);
                text.insert(0, part);
                if (cut || offset > 0) return TRUNCATED + text;
                budget -= part.length();
            } catch (IOException | SecurityException unreadable) {
                return TRUNCATED + text;
            }
        }
        return text.toString();
    }

    public static boolean clearFiles() {
        synchronized (FILE_LOCK) {
            generation++;
            File dir = new File(LOG_DIR_PATH);
            if (!dir.exists()) return true;
            File[] files = dir.listFiles();
            if (files == null) return false;
            boolean ok = true;
            for (File file : files) {
                if (isLogName(file.getName()) && file.isFile() && !file.delete()) ok = false;
            }
            return ok;
        }
    }

    private static char priorityChar(int priority) {
        switch (priority) {
            case Log.VERBOSE:
                return 'V';
            case Log.DEBUG:
                return 'D';
            case Log.INFO:
                return 'I';
            case Log.WARN:
                return 'W';
            case Log.ERROR:
                return 'E';
            default:
                return '?';
        }
    }

    public static void v(String message, Object... args) {
        log(Log.VERBOSE, message, args);
    }

    public static void d(String message, Object... args) {
        log(Log.DEBUG, message, args);
    }

    public static void i(String message, Object... args) {
        log(Log.INFO, message, args);
    }

    public static void w(String message, Object... args) {
        log(Log.WARN, message, args);
    }

    public static void e(String message, Object... args) {
        log(Log.ERROR, message, args);
    }

    public static void setLogLevel(int logLevel) {
        sLogLevel = logLevel;
    }
}
