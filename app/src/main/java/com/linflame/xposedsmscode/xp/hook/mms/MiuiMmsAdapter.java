package com.linflame.xposedsmscode.xp.hook.mms;

import android.app.Notification;
import android.content.ContentValues;
import android.content.Context;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.net.Uri;
import android.text.TextUtils;
import android.util.Log;

import java.io.File;
import java.util.Locale;

/**
 * 小米 / Redmi / POCO 的「短信」：
 * 系统库 content://sms + 自己的 bugle 库双写；验证码还会归到一个
 * thread_id 为负的「大类」会话，红点状态存在自己的 SharedPreferences 与
 * 卡片队列（silent_notification_prefs）里。
 */
public final class MiuiMmsAdapter implements MmsAppAdapter {

    private static final String TAG = "XSmsCode-Mms";
    private static final String BUGLE_DB = "databases/bugle";
    private static final String MMS_PREFS = "com.android.mms_preferences";
    private static final String SILENT_PREFS = "silent_notification_prefs";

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
    public String readOriginalBody(Context context, Notification notification, String tag) {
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
                return TextUtils.isEmpty(body) ? null : body;
            }
        } catch (Throwable t) {
            log.log(Log.WARN, "Failed to read MIUI message body: " + t.getMessage());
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
    public boolean markRead(Context context, Notification notification, String tag) {
        long smsId = parseSmsId(notification);
        if (smsId <= 0) {
            String raw = notification != null && notification.extras != null
                    ? notification.extras.getString("vc_copy_msg_uri") : null;
            log.log(Log.WARN, "MIUI mark-read skipped: vc_copy_msg_uri=" + raw);
            return false;
        }

        // 1. 系统短信库
        try {
            ContentValues values = new ContentValues();
            values.put("read", 1);
            values.put("seen", 1);
            context.getContentResolver().update(
                    Uri.parse("content://sms/" + smsId), values, null, null);
        } catch (Throwable t) {
            log.log(Log.WARN, "Failed to mark sms provider read: " + t.getMessage());
        }

        // 2. MIUI 自己的 bugle 库
        File dbFile = new File(context.getDataDir(), BUGLE_DB);
        if (!dbFile.exists()) {
            return false;
        }
        SQLiteDatabase db = null;
        try {
            db = SQLiteDatabase.openDatabase(dbFile.getPath(), null, SQLiteDatabase.OPEN_READWRITE);
            long threadId = -1L;
            Cursor cursor = null;
            try {
                cursor = db.rawQuery("SELECT thread_id FROM messages WHERE _id=?",
                        new String[]{String.valueOf(smsId)});
                if (cursor.moveToFirst()) {
                    threadId = cursor.getLong(0);
                }
            } finally {
                if (cursor != null) {
                    cursor.close();
                }
            }
            db.beginTransactionNonExclusive();
            try {
                db.execSQL("UPDATE messages SET read=1 WHERE _id=?", new Object[]{smsId});
                if (threadId > 0) {
                    db.execSQL("UPDATE conversations SET unread_count=0, read=1 WHERE thread_id=?",
                            new Object[]{threadId});
                }
                // 验证码「大类」会话 thread_id 为负，它的未读不随消息已读自动清
                db.execSQL("UPDATE conversations SET unread_count=0, read=1 WHERE thread_id<0");
                db.setTransactionSuccessful();
            } finally {
                db.endTransaction();
            }
            // 对方 App 可能在我们之后又把大类未读/红点写回来，延迟再清
            scheduleCategoryClear(context);
            clearRedDot(context);
            log.log(Log.INFO, "Marked MIUI sms read, notification suppressed");
            return true;
        } catch (Throwable t) {
            log.log(Log.WARN, "Failed to mark MIUI message read: " + t.getMessage());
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
    public boolean deleteMessage(Context context, Notification notification, String tag) {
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

    private void scheduleCategoryClear(Context context) {
        new Thread(() -> {
            long[] delays = {1500L, 2500L};
            for (long delay : delays) {
                try {
                    Thread.sleep(delay);
                } catch (InterruptedException ignored) {
                    return;
                }
                clearCategoryUnread(context);
            }
        }, "xsmscode-miui-category").start();
    }

    private void clearCategoryUnread(Context context) {
        File dbFile = new File(context.getDataDir(), BUGLE_DB);
        if (!dbFile.exists()) {
            return;
        }
        SQLiteDatabase db = null;
        try {
            db = SQLiteDatabase.openDatabase(dbFile.getPath(), null, SQLiteDatabase.OPEN_READWRITE);
            db.execSQL("UPDATE conversations SET unread_count=0, read=1 WHERE thread_id<0");
            clearRedDot(context);
            log.log(Log.INFO, "Cleared MIUI category unread");
        } catch (Throwable t) {
            log.log(Log.WARN, "Failed to clear MIUI category unread: " + t.getMessage());
        } finally {
            if (db != null) {
                try {
                    db.close();
                } catch (Throwable ignored) {
                }
            }
        }
    }

    /** 小米「验证码」大类的红点：prefs 标记 + 卡片队列，都要清 */
    private void clearRedDot(Context context) {
        try {
            SharedPreferences sp = context.getSharedPreferences(MMS_PREFS, Context.MODE_PRIVATE);
            sp.edit()
                    .putInt("red_dot_conversation_0", 0)
                    .putInt("red_dot_conversation_1", 0)
                    .apply();
            try {
                SharedPreferences silent = context.getSharedPreferences(SILENT_PREFS, Context.MODE_PRIVATE);
                silent.edit()
                        .putString("deque_messages_card1", "[]")
                        .putString("deque_messages_card2", "[]")
                        .apply();
            } catch (Throwable ignored) {
            }
            log.log(Log.INFO, "Cleared MIUI red dot prefs");
        } catch (Throwable t) {
            log.log(Log.WARN, "Failed to clear MIUI red dot prefs: " + t.getMessage());
        }
    }
}
