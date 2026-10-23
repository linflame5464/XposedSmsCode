package com.linflame.xposedsmscode.common.utils;

import android.content.Context;
import com.linflame.xposedsmscode.common.constant.PrefConst;

public final class SPUtils {
    private SPUtils() {}

    public static String getSMSCodeKeywords(Context context) {
        return PreferencesUtils.getString(context,
                PrefConst.KEY_SMSCODE_KEYWORDS, PrefConst.SMSCODE_KEYWORDS_DEFAULT);
    }
}