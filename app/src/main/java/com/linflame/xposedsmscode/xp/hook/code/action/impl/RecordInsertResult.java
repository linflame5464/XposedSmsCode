package com.linflame.xposedsmscode.xp.hook.code.action.impl;

import java.nio.file.AccessDeniedException;

/** 新旧 Provider 的回执。未知回执不能当作成功，也不能盲目再写一份。 */
enum RecordInsertResult {
    SAVED, FAILED, UNCONFIRMED;

    static RecordInsertResult check(String collection, String result) {
        if (result == null) return FAILED;
        String legacy = "sms_msg/";
        String prefix = result.startsWith(legacy) ? legacy : collection + "/";
        if (!result.startsWith(prefix)) return UNCONFIRMED;
        String id = result.substring(prefix.length());
        if ("-1".equals(id)) return FAILED;
        try {
            long row = Long.parseLong(id);
            return row > 0 && Long.toString(row).equals(id) ? SAVED : UNCONFIRMED;
        } catch (NumberFormatException ignored) {
            return UNCONFIRMED;
        }
    }

    static boolean canUseFallback(Throwable error) {
        // 跨进程调用可能包装权限异常；异常链异常过长或循环时也不降级。
        for (int depth = 0; error != null && depth < 16; depth++) {
            if (error instanceof SecurityException || error instanceof AccessDeniedException) return false;
            error = error.getCause();
        }
        return error == null;
    }
}
