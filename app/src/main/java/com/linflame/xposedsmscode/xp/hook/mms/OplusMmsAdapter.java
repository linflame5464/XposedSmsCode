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

    private final LogSink log;

    private static final String LATEST = "SELECT COALESCE(e.content, p.text), m._id, m.received_timestamp FROM messages m "
            + "LEFT JOIN custom_messages_ext e ON e.messages_id=m._id "
            + "LEFT JOIN parts p ON p.message_id=m._id "
            + "WHERE m.conversation_id=? ORDER BY m._id DESC LIMIT 1";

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
    public Original readOriginal(Context context, Notification notification, String tag) {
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
            cursor = db.rawQuery(LATEST, new String[]{String.valueOf(conversationId)});
            if (cursor.moveToFirst()) {
                String body = cursor.getString(0);
                long received = cursor.getLong(2);
                if (notification == null || received <= 0 || notification.when <= 0
                        || Math.abs(notification.when - received) > 10_000L) return null;
                return TextUtils.isEmpty(body) ? null : new Original(cursor.getLong(1), body);
            }
        } catch (Throwable t) {
            log.log(Log.WARN, "Failed to read OPPO message body");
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

    private static boolean stillCurrent(SQLiteDatabase db, int conversationId, Original original) {
        try (Cursor cursor = db.rawQuery(LATEST, new String[]{Integer.toString(conversationId)})) {
            return cursor.moveToFirst() && cursor.getLong(1) == original.id()
                    && original.body().equals(cursor.getString(0));
        }
    }

    @Override
    public boolean markRead(Context context, Original original, String tag) {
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
                if (!stillCurrent(db, conversationId, original)) return false;
                android.content.ContentValues flags = new android.content.ContentValues();
                flags.put("read", 1);
                flags.put("seen", 1);
                if (db.update("messages", flags, "conversation_id=? AND _id=?",
                        new String[]{String.valueOf(conversationId), String.valueOf(original.id())}) != 1) return false;
                db.setTransactionSuccessful();
            } finally {
                db.endTransaction();
            }
            log.log(Log.INFO, "Marked current message as read");
            return true;
        } catch (Throwable t) {
            log.log(Log.WARN, "Failed to mark current message as read");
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
                long messageId = original.id();
                if (messageId <= 0 || !stillCurrent(db, conversationId, original)) return false;

                db.execSQL("DELETE FROM custom_messages_ext WHERE messages_id=?",
                        new Object[]{messageId});
                db.execSQL("DELETE FROM parts WHERE message_id=?", new Object[]{messageId});
                db.execSQL("DELETE FROM messages WHERE _id=?", new Object[]{messageId});

                long previousId = -1L;
                String previousText = null;
                long previousTimestamp = 0L;
                try (Cursor cursor = db.rawQuery(LATEST, new String[]{String.valueOf(conversationId)})) {
                    if (cursor.moveToFirst()) {
                        previousId = cursor.getLong(1);
                        previousText = cursor.getString(0);
                        previousTimestamp = cursor.getLong(2);
                    }
                }

                if (previousId > 0) {
                    db.execSQL("UPDATE conversations SET latest_message_id=?, snippet_text=?, "
                                    + "sort_timestamp=? WHERE _id=?",
                            new Object[]{previousId, previousText, previousTimestamp, conversationId});
                } else {
                    // The user only asked to delete one message, not participants or conversation settings.
                    db.execSQL("UPDATE conversations SET latest_message_id=NULL, snippet_text=NULL "
                            + "WHERE _id=? AND latest_message_id=?", new Object[]{conversationId, messageId});
                }
                db.setTransactionSuccessful();
            } finally {
                db.endTransaction();
            }
            log.log(Log.INFO, "Deleted current service message");
            return true;
        } catch (Throwable t) {
            log.log(Log.WARN, "Failed to delete mms service message");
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
