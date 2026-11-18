package com.linflame.xposedsmscode.common.utils;

/**
 * 日志导出协议：App 发请求广播 → 电话进程读自己的日志文件 → 广播回传内容。
 *
 * <p>之所以不用 root 直接读文件：日志落在 com.android.phone 的私有目录
 * （SELinux radio_data_file），App 读不到；走 su 又要求给 App 授权 root，
 * 而模块本身不需要 root 权限就能用。广播方案两边都不需要额外权限。</p>
 */
public final class LogExportProtocol {

    /** App -> 电话进程：请求导出。 */
    public static final String ACTION_REQUEST =
            "com.linflame.xposedsmscode.action.EXPORT_LOG";

    /** 电话进程 -> App：回传日志正文。 */
    public static final String ACTION_RESULT =
            "com.linflame.xposedsmscode.action.EXPORT_LOG_RESULT";

    /** App -> 电话进程：清空日志。 */
    public static final String ACTION_CLEAR =
            "com.linflame.xposedsmscode.action.CLEAR_LOG";

    /** 电话进程 -> App：清空完成。 */
    public static final String ACTION_CLEAR_RESULT =
            "com.linflame.xposedsmscode.action.CLEAR_LOG_RESULT";

    /** 清空结果（boolean）。 */
    public static final String EXTRA_OK = "ok";

    /** 回传的日志正文（最多约 400 KB，避免超过 Binder 事务上限）。 */
    public static final String EXTRA_TEXT = "log_text";

    /**
     * 单次回传的最大字符数。
     *
     * <p>Binder 事务上限是 1 MB，而字符串在 Binder 里按 UTF-16 传输，
     * 400 K 字符 ≈ 800 KB，已经很贴近上限（日志到 1 MB 轮转时就可能失败）。
     * 这里取 128 K 字符（≈256 KB），足够覆盖上千行，也留足余量。</p>
     */
    public static final int MAX_EXPORT_CHARS = 128 * 1024;

    private LogExportProtocol() {
    }
}
