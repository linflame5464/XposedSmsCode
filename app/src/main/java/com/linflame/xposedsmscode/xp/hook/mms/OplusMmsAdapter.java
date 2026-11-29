package com.linflame.xposedsmscode.xp.hook.mms;

import android.app.Notification;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.text.TextUtils;
import android.util.Log;

import java.io.File;
import java.util.Locale;

/**
 * OPPO / 一加 / realme 的「信息」：
 * 服务号/RCS 消息只写进自己的 bugle_db，不经过系统短信库；
 * 通知正文是系统提取后的文本，原始正文（带【公司名】前缀）在库里。
 */
public final class OplusMmsAdapter implements MmsAppAdapter {

    private static final String TAG = "XSmsCode-Mms";

    private final LogSink log;

    public OplusMmsAdapter(LogSink log) {
        this.log = log;
    }

    @Override
    public boolean matches() {
        try {
            String maker = android.os.Build.MANUFACTURER;
            if (maker == null) {
                return false;
            }
            maker = maker.toLowerCase(Locale.ROOT);
            return maker.contains("oneplus") || maker.contains("oppo")
                    || maker.contains("realme") || maker.contains("oplus");
        } catch (Throwable t) {
            return false;
        }
    }

    @Override
    public String readOriginalBody(Context context, Notification notification, String tag) {
        int conversationId = MmsUtils.parseConversationId(tag);
        if (conversationId <= 0) {
            return null;
        }
        File dbFile = new File(context.getDataDir(), "databases/bugle_db");
        if (!dbFile.exists()) {
            return null;
        }
        SQLiteDatabase db = null;
        Cursor cursor = null;
        try {
            db = SQLiteDatabase.openDatabase(
                    dbFile.getPath(), null, SQLiteDatabase.OPEN_READONLY);
            cursor = db.rawQuery(
                    "SELECT COALESCE(e.content, p.text) FROM messages m "
                            + "LEFT JOIN custom_messages_ext e ON e.messages_id=m._id "
                            + "LEFT JOIN parts p ON p.message_id=m._id "
                            + "WHERE m.conversation_id=? ORDER BY m._id DESC LIMIT 1",
                    new String[]{String.valueOf(conversationId)});
            if (cursor.moveToFirst()) {
                String body = cursor.getString(0);
                return TextUtils.isEmpty(body) ? null : body;
            }
        } catch (Throwable t) {
            log.log(Log.WARN, "Failed to read OPPO message body: " + t.getMessage());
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
        int conversationId = MmsUtils.parseConversationId(tag);
        if (conversationId <= 0) {
            return false;
        }
        File dbFile = new File(context.getDataDir(), "databases/bugle_db");
        if (!dbFile.exists()) {
            return false;
        }
        SQLiteDatabase db = null;
        try {
            db = SQLiteDatabase.openDatabase(
                    dbFile.getPath(), null, SQLiteDatabase.OPEN_READWRITE);
            db.beginTransactionNonExclusive();
            try {
                db.execSQL("UPDATE messages SET read=1, seen=1 WHERE conversation_id=?",
                        new Object[]{conversationId});
                db.execSQL("UPDATE conversations SET last_read_timestamp=? WHERE _id=?",
                        new Object[]{System.currentTimeMillis(), conversationId});
                db.setTransactionSuccessful();
            } finally {
                db.endTransaction();
            }
            log.log(Log.INFO, "Marked mms conversation " + conversationId
                    + " as read, notification suppressed");
            return true;
        } catch (Throwable t) {
            log.log(Log.WARN, "Failed to mark conversation read: " + t.getMessage());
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
        int conversationId = MmsUtils.parseConversationId(tag);
        if (conversationId <= 0) {
            return false;
        }
        File dbFile = new File(context.getDataDir(), "databases/bugle_db");
        if (!dbFile.exists()) {
            return false;
        }
        SQLiteDatabase db = null;
        try {
            db = SQLiteDatabase.openDatabase(dbFile.getPath(), null, SQLiteDatabase.OPEN_READWRITE);
            db.beginTransactionNonExclusive();
            try {
                long messageId = -1L;
                Cursor cursor = null;
                try {
                    cursor = db.rawQuery(
                            "SELECT _id FROM messages WHERE conversation_id=? ORDER BY _id DESC LIMIT 1",
                            new String[]{String.valueOf(conversationId)});
                    if (cursor.moveToFirst()) {
                        messageId = cursor.getLong(0);
                    }
                } finally {
                    if (cursor != null) {
                        cursor.close();
                    }
                }
                if (messageId <= 0) {
                    return false;
                }

                db.execSQL("DELETE FROM custom_messages_ext WHERE messages_id=?",
                        new Object[]{messageId});
                db.execSQL("DELETE FROM parts WHERE message_id=?", new Object[]{messageId});
                db.execSQL("DELETE FROM messages WHERE _id=?", new Object[]{messageId});

                long previousId = -1L;
                String previousText = null;
                long previousTimestamp = 0L;
                cursor = null;
                try {
                    cursor = db.rawQuery(
                            "SELECT m._id, COALESCE(e.content, p.text), m.received_timestamp FROM messages m "
                                    + "LEFT JOIN custom_messages_ext e ON e.messages_id=m._id "
                                    + "LEFT JOIN parts p ON p.message_id=m._id "
                                    + "WHERE m.conversation_id=? ORDER BY m._id DESC LIMIT 1",
                            new String[]{String.valueOf(conversationId)});
                    if (cursor.moveToFirst()) {
                        previousId = cursor.getLong(0);
                        previousText = cursor.getString(1);
                        previousTimestamp = cursor.getLong(2);
                    }
                } finally {
                    if (cursor != null) {
                        cursor.close();
                    }
                }

                if (previousId > 0) {
                    db.execSQL("UPDATE conversations SET latest_message_id=?, snippet_text=?, "
                                    + "sort_timestamp=? WHERE _id=?",
                            new Object[]{previousId, previousText, previousTimestamp, conversationId});
                } else {
                    // 会话已空：连参与者一起清掉，避免列表里留下空会话
                    db.execSQL("DELETE FROM conversation_participants WHERE conversation_id=?",
                            new Object[]{conversationId});
                    db.execSQL("DELETE FROM conversations WHERE _id=?", new Object[]{conversationId});
                }
                db.setTransactionSuccessful();
            } finally {
                db.endTransaction();
            }
            log.log(Log.INFO, "Deleted mms service message in conversation " + conversationId);
            return true;
        } catch (Throwable t) {
            log.log(Log.WARN, "Failed to delete mms service message: " + t.getMessage());
            return false;
        } finally {
            if (db != null) {
                try {
                    db.close();
                } catch (Throwable ignored) {
                }
            }
        }
    }}
