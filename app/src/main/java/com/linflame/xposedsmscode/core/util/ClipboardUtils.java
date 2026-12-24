package com.linflame.xposedsmscode.core.util;

import com.linflame.xposedsmscode.core.log.XLog;

import android.content.ClipData;
import android.content.ClipDescription;
import android.content.ClipboardManager;
import android.content.Context;
import android.os.PersistableBundle;

public class ClipboardUtils {

    private ClipboardUtils() {
    }

    public static boolean copyToClipboard(Context context, String text) {
        ClipboardManager cm = (ClipboardManager) context.getSystemService(Context.CLIPBOARD_SERVICE);
        if (cm == null) {
            XLog.e("Copy failed, clipboard manager is null");
            return false;
        }
        ClipData clipData = ClipData.newPlainText("Copy text", text);
        PersistableBundle extras = new PersistableBundle();
        extras.putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true);
        clipData.getDescription().setExtras(extras);
        cm.setPrimaryClip(clipData);
        return true;
    }

}
