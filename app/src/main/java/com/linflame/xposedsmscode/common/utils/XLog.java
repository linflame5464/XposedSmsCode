package com.linflame.xposedsmscode.common.utils;

import android.util.Log;

import com.linflame.xposedsmscode.BuildConfig;

import java.io.File;
import java.io.FileOutputStream;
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
     * 对自己的 files 目录（radio_data_file）有写权限，SELinux 也允许；
     * App 读不到（目录 0770 radio + 该 SELinux 类型），所以导出走 `su -c cat`，
     * 见 {@link LogExporter}。</p>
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
    private static final SimpleDateFormat FILE_TIME =
            new SimpleDateFormat("MM-dd HH:mm:ss.SSS", Locale.US);

    private static volatile int sLogLevel = BuildConfig.LOG_LEVEL;
    /** 文件日志常开；只有目录不可用时才临时关闭，隔一段时间自动重试。 */
    private static volatile boolean sFileLogEnabled = true;
    private static volatile boolean sFileLogBroken = false;
    private static volatile long sFileLogRetryAt = 0L;
    private static final long FILE_RETRY_INTERVAL_MS = 60_000L;

    private XLog() {
    }

    private static void log(int priority, String message, Object... args) {
        message = String.format(message, args);

        if (args.length > 0 && args[args.length - 1] instanceof Throwable) {
            Throwable throwable = (Throwable) args[args.length - 1];
            message += '\n' + Log.getStackTraceString(throwable);
        }

        // logcat 只写达到当前级别的，避免刷屏
        if (priority >= sLogLevel) {
            Log.println(priority, LOG_TAG, message);
        }

        // 文件日志不受级别限制：排查时最需要的就是 DEBUG 细节。
        // 注意：不再同时写 LSPosed-Bridge，LSPosed 面板只保留 hook 生命周期的必要信息。
        writeToFile(priority, message);
    }

    private static void writeToFile(int priority, String message) {
        if (!sFileLogEnabled) return;
        if (sFileLogBroken) {
            // 目录可能是开机早期还没就绪，隔一分钟再试一次，不要永久放弃
            if (System.currentTimeMillis() < sFileLogRetryAt) return;
            sFileLogBroken = false;
        }

        synchronized (FILE_LOCK) {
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

                boolean isNew = !file.exists();
                StringBuilder sb = new StringBuilder(message.length() + 32);
                sb.append(FILE_TIME.format(new Date()))
                        .append(' ')
                        .append(priorityChar(priority))
                        .append(' ')
                        .append(message)
                        .append('\n');

                FileOutputStream fos = new FileOutputStream(file, true);
                try {
                    fos.write(sb.toString().getBytes(StandardCharsets.UTF_8));
                } finally {
                    fos.close();
                }

                if (isNew) {
                    // 电话进程是文件属主，可以改权限；App 需要读得到
                    //noinspection ResultOfMethodCallIgnored
                    file.setReadable(true, false);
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
            //noinspection ResultOfMethodCallIgnored
            to.setReadable(true, false);
        }

        // 3. 当前文件 -> .1
        File backup = new File(dir, LOG_FILE_NAME + ".1");
        //noinspection ResultOfMethodCallIgnored
        file.renameTo(backup);
        //noinspection ResultOfMethodCallIgnored
        backup.setReadable(true, false);

        // 4. 顺带清理超期的历史文件（日志停了也不会一直留着）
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
            if (!name.startsWith(LOG_FILE_NAME + ".")) continue;
            if (f.lastModified() < cutoff) {
                //noinspection ResultOfMethodCallIgnored
                f.delete();
            }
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

    /**
     * 供 App 导出日志：返回日志文件（可能不存在）。
     */
    public static File getLogFile() {
        return new File(new File(LOG_DIR_PATH), LOG_FILE_NAME);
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
