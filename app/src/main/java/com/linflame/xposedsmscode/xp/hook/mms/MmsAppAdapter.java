package com.linflame.xposedsmscode.xp.hook.mms;

import android.app.Notification;
import android.content.Context;

/**
 * 不同厂商「短信」App 的差异适配：怎么读原始正文、怎么标记已读。
 * 目前有 OPPO/一加/realme 与 小米/Redmi/POCO 两套实现。
 */
public interface MmsAppAdapter {

    /** 当前设备上的 com.android.mms 是否属于这个适配器 */
    boolean matches();

    /** 通知对应的原始消息正文（读不到返回 null，调用方回退到通知文本） */
    String readOriginalBody(Context context, Notification notification, String tag);

    /** 标记已读；返回 true 表示这条通知应当被压掉 */
    boolean markRead(Context context, Notification notification, String tag);

    /** 删除这条服务号消息（普通短信不经过这里）；返回 true 表示已删除 */
    boolean deleteMessage(Context context, Notification notification, String tag);
}
