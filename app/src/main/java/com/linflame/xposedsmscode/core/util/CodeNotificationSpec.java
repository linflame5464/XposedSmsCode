package com.linflame.xposedsmscode.core.util;

import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

/** 通知身份与保留时间。无需数据库主键，也不从发件人、正文或验证码派生。 */
public final class CodeNotificationSpec {

    private static final AtomicInteger LAST_ID = new AtomicInteger();

    public final int id;
    public final long timeoutMs;
    // 系统可能在进程重启后仍保留旧通知。额外区分通知 tag 和点击 Intent 的身份。
    public final String tag = "xsmscode:" + UUID.randomUUID();

    public static CodeNotificationSpec create(boolean autoCancel, int retentionSeconds) {
        return new CodeNotificationSpec(0, autoCancel ? retentionSeconds * 1000L : 0L);
    }

    /** 委托发送时沿用原始 ID；旧版电话进程可能传入未入库记录的 hashCode（0）。 */
    CodeNotificationSpec(int requestedId, long timeoutMs) {
        id = requestedId != 0 ? requestedId
                : LAST_ID.updateAndGet(last -> last == Integer.MAX_VALUE ? 1 : last + 1);
        this.timeoutMs = Math.max(0L, timeoutMs);
    }
}
