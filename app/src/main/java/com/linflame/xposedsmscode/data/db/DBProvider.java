package com.linflame.xposedsmscode.data.db;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.Context;
import android.content.UriMatcher;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.net.Uri;
import android.os.Binder;
import android.os.Bundle;
import android.os.Process;

import com.linflame.xposedsmscode.BuildConfig;
import com.linflame.xposedsmscode.core.prefs.PrefSyncUtils;
import com.linflame.xposedsmscode.data.db.entity.AppInfoDao;
import com.linflame.xposedsmscode.data.db.entity.SmsCodeRuleDao;
import com.linflame.xposedsmscode.data.db.entity.SmsMsgDao;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

public class DBProvider extends ContentProvider {

    public static final String AUTHORITY = BuildConfig.APPLICATION_ID + ".db.provider";
    public static final Uri AUTHORITY_URI = Uri.parse("content://" + AUTHORITY);

    private static final String PATH_SMS_MSG = "sms_msg";
    private static final String PATH_SMS_CODE_RULE = "sms_code_rule";
    private static final String PATH_APP_INFO = "app_info";

    public static final Uri SMS_MSG_CONTENT_URI =
            Uri.parse("content://" + AUTHORITY + "/" + PATH_SMS_MSG);
    public static final Uri SMS_CODE_RULE_URI =
            Uri.parse("content://" + AUTHORITY + "/" + PATH_SMS_CODE_RULE);
    public static final Uri APP_INFO_URI =
            Uri.parse("content://" + AUTHORITY + "/" + PATH_APP_INFO);

    private static final int SMS_MSG_DIR = 0;
    private static final int SMS_MSG_ID = 1;
    private static final int SMS_CODE_RULE_DIR = 2;
    private static final int SMS_CODE_RULE_ID = 3;
    private static final int APP_INFO_DIR = 4;
    private static final int APP_INFO_ID = 5;


    private static final String TABLE_SMS_MSG = SmsMsgDao.TABLENAME;
    private static final String TABLE_SMS_CODE_RULE = SmsCodeRuleDao.TABLENAME;
    private static final String TABLE_APP_INFO = AppInfoDao.TABLENAME;

    private static final UriMatcher sUriMatcher;

    static {
        sUriMatcher = new UriMatcher(UriMatcher.NO_MATCH);
        sUriMatcher.addURI(AUTHORITY, PATH_SMS_MSG, SMS_MSG_DIR);
        sUriMatcher.addURI(AUTHORITY, PATH_SMS_MSG + "/#", SMS_MSG_ID);

        sUriMatcher.addURI(AUTHORITY, PATH_SMS_CODE_RULE, SMS_CODE_RULE_DIR);
        sUriMatcher.addURI(AUTHORITY, PATH_SMS_CODE_RULE + "/#", SMS_CODE_RULE_ID);

        sUriMatcher.addURI(AUTHORITY, PATH_APP_INFO, APP_INFO_DIR);
        sUriMatcher.addURI(AUTHORITY, PATH_APP_INFO + "/#", APP_INFO_ID);
    }

    private SQLiteDatabase mDatabase;
    private Context mContext;

    // Hook 以宿主进程的 UID 调用。只信任本用户的系统电话和短信应用，不能信任 extras 中的包名。
    private enum Access { LOCAL, PHONE, PREFERENCES }

    private void enforceCaller(Access access) {
        int uid = Binder.getCallingUid();
        if (uid == Process.myUid()) return;
        if (access != Access.LOCAL) {
            long token = Binder.clearCallingIdentity();
            try {
                if (isSystemHost(uid, "com.android.phone")) return;
                if (access == Access.PREFERENCES && isSystemHost(uid, "com.android.mms")) return;
            } finally {
                Binder.restoreCallingIdentity(token);
            }
        }
        throw new SecurityException("Unauthorized module provider caller");
    }

    private boolean isSystemHost(int uid, String host) {
        try {
            ApplicationInfo app = mContext.getPackageManager().getApplicationInfo(host,
                    PackageManager.ApplicationInfoFlags.of(PackageManager.MATCH_SYSTEM_ONLY));
            return app.uid == uid && (app.flags & ApplicationInfo.FLAG_SYSTEM) != 0;
        } catch (PackageManager.NameNotFoundException ignored) {
            return false;
        }
    }

    @Override
    public boolean onCreate() {
        mContext = getContext();
        mDatabase = DBManager.get(mContext).getSQLiteDatabase();
        return true;
    }

    @Nullable
    @Override
    public String getType(@NonNull Uri uri) {
        return null;
    }

    @Nullable
    @Override
    public Uri insert(@NonNull Uri uri, @Nullable ContentValues values) {
        enforceCaller(Access.PHONE);
        recordActivation();
        int uriType = sUriMatcher.match(uri);
        long id;
        String path;
        switch (uriType) {
            case SMS_MSG_DIR:
                id = mDatabase.insert(TABLE_SMS_MSG, null, values);
                path = PATH_SMS_MSG + "/" + id;
                break;
            default:
                throw new IllegalArgumentException("Unsupported URI: " + uri);
        }
        if (mContext != null) {
            mContext.getContentResolver().notifyChange(uri, null);
        }
        return Uri.parse(path);
    }

    @Nullable
    @Override
    public Cursor query(@NonNull Uri uri, @Nullable String[] projection, @Nullable String selection, @Nullable String[] selectionArgs, @Nullable String sortOrder) {
        int uriType = sUriMatcher.match(uri);
        enforceCaller(uriType == SMS_CODE_RULE_DIR || uriType == APP_INFO_DIR ? Access.PHONE : Access.LOCAL);
        recordActivation();
        String tableName;
        switch (uriType) {
            case SMS_CODE_RULE_DIR:
                tableName = TABLE_SMS_CODE_RULE;
                break;
            case SMS_MSG_DIR:
                tableName = TABLE_SMS_MSG;
                break;
            case APP_INFO_DIR:
                tableName = TABLE_APP_INFO;
                break;
            default:
                throw new IllegalArgumentException("Unsupported URI: " + uri);
        }
        return mDatabase.query(tableName, projection, selection, selectionArgs, null, null, sortOrder);
    }

    @Override
    public int delete(@NonNull Uri uri, @Nullable String selection, @Nullable String[] selectionArgs) {
        enforceCaller(Access.LOCAL);
        int uriType = sUriMatcher.match(uri);
        int rowsDeleted;
        switch (uriType) {
            case SMS_MSG_DIR:
                rowsDeleted = mDatabase.delete(TABLE_SMS_MSG, selection, selectionArgs);
                break;
            default:
                throw new IllegalArgumentException("Unsupported URI: " + uri);
        }
        if (rowsDeleted > 0) {
            mContext.getContentResolver().notifyChange(uri, null);
        }
        return rowsDeleted;
    }

    @Override
    public int update(@NonNull Uri uri, @Nullable ContentValues values, @Nullable String selection, @Nullable String[] selectionArgs) {
        enforceCaller(Access.LOCAL);
        return 0;
    }

    private void recordActivation() {
        recordActivation(102, BuildConfig.MODULE_VERSION, "ipc");
    }

    private void recordActivation(int apiVersion, int moduleVersion, String fromPkg) {
        Context ctx = getContext() != null ? getContext() : mContext;
        if (ctx != null) {
            try {
                android.content.SharedPreferences sp =
                        ctx.getSharedPreferences("module_status", Context.MODE_PRIVATE);
                sp.edit()
                        .putBoolean("is_activated", true)
                        .putInt("api_version", apiVersion)
                        .putInt("module_version", moduleVersion)
                        .putString("from_package", fromPkg)
                        .putLong("last_heartbeat", System.currentTimeMillis())
                        .apply();
            } catch (Throwable ignored) {}
        }
    }

    @Nullable
    @Override
    public Bundle call(@NonNull String method, @Nullable String arg, @Nullable Bundle extras) {
        enforceCaller(switch (method) {
            case "get_preferences" -> Access.PREFERENCES;
            case "heartbeat", "notify_code" -> Access.PHONE;
            default -> Access.LOCAL;
        });
        if ("get_preferences".equals(method)) {
            Context ctx = getContext();
            if (ctx != null) {
                recordActivation();
                android.content.SharedPreferences pref =
                        ctx.getSharedPreferences(com.linflame.xposedsmscode.core.constant.PrefConst.PREF_NAME, Context.MODE_PRIVATE);
                return PrefSyncUtils.toBundle(pref);
            }
        } else if ("heartbeat".equals(method) && extras != null) {
            int apiVersion = extras.getInt("apiVersion", 102);
            int moduleVersion = extras.getInt("moduleVersion", BuildConfig.MODULE_VERSION);
            String hookSignature = extras.getString("hookSignature", "");
            String fromPkg = extras.getString("fromPackage", "");
            long ts = extras.getLong("timestamp", System.currentTimeMillis());

            Context ctx = getContext();
            if (ctx != null) {
                android.content.SharedPreferences sp =
                        ctx.getSharedPreferences("module_status", Context.MODE_PRIVATE);
                sp.edit()
                        .putBoolean("is_activated", true)
                        .putInt("api_version", apiVersion)
                        .putInt("module_version", moduleVersion)
                        .putString("hook_signature", hookSignature)
                        .putString("from_package", fromPkg)
                        .putLong("last_heartbeat", ts)
                        .apply();
            }
            Bundle res = new Bundle();
            res.putBoolean("success", true);
            return res;
        } else if ("notify_code".equals(method) && extras != null) {
            // 电话进程委托模块 App 发出验证码通知（需 POST_NOTIFICATIONS 权限）
            Context ctx = getContext();
            boolean success = false;
            if (ctx != null) {
                String title = extras.getString("title", "");
                String content = extras.getString("content", "");
                String code = extras.getString("code", "");
                int notificationId = extras.getInt("id", code.hashCode());
                long autoCancelMs = extras.getLong("retention", 0L);
                success = com.linflame.xposedsmscode.core.util.NotificationUtils
                        .notifyCode(ctx, title, content, code, notificationId, autoCancelMs);
            }
            Bundle res = new Bundle();
            res.putBoolean("success", success);
            return res;
        }
        return super.call(method, arg, extras);
    }
}
