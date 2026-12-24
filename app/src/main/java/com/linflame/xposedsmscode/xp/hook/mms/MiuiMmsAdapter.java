package com.linflame.xposedsmscode.xp.hook.mms;

import android.app.Notification;
import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.net.Uri;
import android.text.TextUtils;
import android.util.Log;

import java.io.File;
import java.util.Locale;

/**
 * 小米 / Redmi / POCO 的「短信」：
 * 系统库和 bugle 库双写。只修改已经核实的单条记录，不重置整个类别或两张卡的角标。
 */
public final class MiuiMmsAdapter implements MmsAppAdapter {

    private static final String BUGLE_DB = "databases/bugle";

    private final LogSink log;

    public MiuiMmsAdapter(LogSink log) {
        this.log = log;
    }

    @Override
    public boolean matches() {
        try {
            String maker = android.os.Build.MANUFACTURER;
            String brand = android.os.Build.BRAND;
            String all = ((maker == null ? "" : maker) + " " + (brand == null ? "" : brand))
                    .toLowerCase(Locale.ROOT);
            return all.contains("xiaomi") || all.contains("redmi") || all.contains("poco");
        } catch (Throwable t) {
            return false;
        }
    }

    @Override
    public Original readOriginal(Context context, Notification notification, String tag) {
        long smsId = parseSmsId(notification);
        if (smsId <= 0) {
            return null;
        }
        File dbFile = new File(context.getDataDir(), BUGLE_DB);
        if (!dbFile.exists()) {
            return null;
        }
        SQLiteDatabase db = null;
        Cursor cursor = null;
        try {
            db = SQLiteDatabase.openDatabase(dbFile.getPath(), null, SQLiteDatabase.OPEN_READONLY);
            cursor = db.rawQuery("SELECT body FROM messages WHERE _id=?",
                    new String[]{String.valueOf(smsId)});
            if (cursor.moveToFirst()) {
                String body = cursor.getString(0);
                return TextUtils.isEmpty(body) ? null : new Original(smsId, body);
            }
        } catch (Throwable t) {
            log.log(Log.WARN, "Failed to read MIUI message body");
        } finally {
            if (cursor != null) {
                cursor.close();
            }
            if (db != null) {
                try {
                    db.close();
                } catch (Throwable ignored) {
                }
            }
        }
        return null;
    }

    @Override
    public boolean markRead(Context context, Original original, String tag) {
        long smsId = original.id();
        if (smsId <= 0) return false;

        // 1. 系统短信库
        try {
            ContentValues values = new ContentValues();
            values.put("read", 1);
            values.put("seen", 1);
            context.getContentResolver().update(
                    Uri.parse("content://sms/" + smsId), values, "body=? AND type=1", new String[]{original.body()});
        } catch (Throwable t) {
            log.log(Log.WARN, "Failed to mark sms provider read");
        }

        // 2. MIUI 自己的 bugle 库
        File dbFile = new File(context.getDataDir(), BUGLE_DB);
        if (!dbFile.exists()) {
            return false;
        }
        SQLiteDatabase db = null;
        try {
            db = SQLiteDatabase.openDatabase(dbFile.getPath(), null, SQLiteDatabase.OPEN_READWRITE);
            ContentValues read = new ContentValues();
            read.put("read", 1);
            return db.update("messages", read, "_id=? AND body=?",
                    new String[]{String.valueOf(smsId), original.body()}) == 1;
        } catch (Throwable t) {
            log.log(Log.WARN, "Failed to mark MIUI message read");
            return false;
        } finally {
            if (db != null) {
                try {
                    db.close();
                } catch (Throwable ignored) {
                }
            }
        }
    }

    @Override
    public boolean deleteMessage(Context context, Original original, String tag) {
        // 小米没有服务号通道，普通短信的删除由电话进程的 OperateSmsAction 负责
        return false;
    }
    private long parseSmsId(Notification notification) {
        if (notification == null || notification.extras == null) {
            return -1L;
        }
        String uri = notification.extras.getString("vc_copy_msg_uri");
        if (uri == null || !uri.startsWith("content://sms/")) {
            return -1L;
        }
        try {
            return Long.parseLong(uri.substring("content://sms/".length()).trim());
        } catch (Throwable t) {
            return -1L;
        }
    }

}
