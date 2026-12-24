package com.linflame.xposedsmscode.xp.hook.sms;

import android.content.SharedPreferences;

import com.linflame.xposedsmscode.core.prefs.XSPUtils;

/**
 * 只做“要不要进入处理链”的快速判断，不碰数据库、不做解析。
 * 任何异常都不应该在这里发生；调用方仍需 fail-open。
 */
public final class SmsRouter {

    private SmsRouter() {
    }

    public static boolean shouldProcess(SmsEnvelope envelope, SharedPreferences sp) {
        if (envelope == null || sp == null) return false;
        if (envelope.getSource() == SmsEnvelope.Source.INTENT && !envelope.isDeliverAction()) {
            return false;
        }
        if (envelope.getSource() == SmsEnvelope.Source.PARTS && !XSPUtils.blockSmsEnabled(sp)) {
            return false;
        }
        return XSPUtils.isEnabled(sp);
    }
}
