package com.linflame.xposedsmscode.data.db;

import android.content.ContentProvider;
import android.content.ContentUris;
import android.content.ContentValues;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.UriMatcher;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.net.Uri;
import android.os.Binder;
import android.os.Build;
import android.os.Bundle;
import android.os.Process;
import android.util.Log;

import com.linflame.xposedsmscode.BuildConfig;
import com.linflame.xposedsmscode.core.constant.ModulePlatform;
import com.linflame.xposedsmscode.core.constant.PrefConst;
import com.linflame.xposedsmscode.core.prefs.PrefSyncUtils;
import com.linflame.xposedsmscode.core.prefs.XSPUtils;
import com.linflame.xposedsmscode.core.sms.RuleDefaults;
import com.linflame.xposedsmscode.core.system.ModuleActivation;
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
    private static final String PATH_ACTIVE_RULES = "active_rules";
    private static final String PATH_APP_INFO = "app_info";

    public static final Uri SMS_MSG_CONTENT_URI =
            Uri.parse("content://" + AUTHORITY + "/" + PATH_SMS_MSG);
    public static final Uri SMS_CODE_RULE_URI =
            Uri.parse("content://" + AUTHORITY + "/" + PATH_SMS_CODE_RULE);
    public static final Uri ACTIVE_RULES_URI =
            Uri.parse("content://" + AUTHORITY + "/" + PATH_ACTIVE_RULES);
    public static final Uri APP_INFO_URI =
            Uri.parse("content://" + AUTHORITY + "/" + PATH_APP_INFO);

    private static final int SMS_MSG_DIR = 0;
    private static final int SMS_MSG_ID = 1;
    private static final int SMS_CODE_RULE_DIR = 2;
    private static final int SMS_CODE_RULE_ID = 3;
    private static final int APP_INFO_DIR = 4;
    private static final int APP_INFO_ID = 5;
    private static final int ACTIVE_RULES_DIR = 6;


    private static final String TABLE_SMS_MSG = SmsMsgDao.TABLENAME;
    private static final String TABLE_SMS_CODE_RULE = SmsCodeRuleDao.TABLENAME;
    private static final String TABLE_APP_INFO = AppInfoDao.TABLENAME;
    private static final java.util.Set<String> RECORD_COLUMNS = java.util.Set.of(
            SmsMsgDao.Properties.Sender.columnName, SmsMsgDao.Properties.Body.columnName,
            SmsMsgDao.Properties.Date.columnName, SmsMsgDao.Properties.Company.columnName,
            SmsMsgDao.Properties.SmsCode.columnName, SmsMsgDao.Properties.SimSlot.columnName,
            SmsMsgDao.Properties.SubId.columnName, SmsMsgDao.Properties.SimNumber.columnName,
            SmsMsgDao.Properties.Favorite.columnName, SmsMsgDao.Properties.IconPackage.columnName);

    private static final UriMatcher sUriMatcher;

    static {
        sUriMatcher = new UriMatcher(UriMatcher.NO_MATCH);
        sUriMatcher.addURI(AUTHORITY, PATH_SMS_MSG, SMS_MSG_DIR);
        sUriMatcher.addURI(AUTHORITY, PATH_SMS_MSG + "/#", SMS_MSG_ID);

        sUriMatcher.addURI(AUTHORITY, PATH_SMS_CODE_RULE, SMS_CODE_RULE_DIR);
        sUriMatcher.addURI(AUTHORITY, PATH_SMS_CODE_RULE + "/#", SMS_CODE_RULE_ID);
        sUriMatcher.addURI(AUTHORITY, PATH_ACTIVE_RULES, ACTIVE_RULES_DIR);

        sUriMatcher.addURI(AUTHORITY, PATH_APP_INFO, APP_INFO_DIR);
        sUriMatcher.addURI(AUTHORITY, PATH_APP_INFO + "/#", APP_INFO_ID);
    }

    private SQLiteDatabase mDatabase;
    private Context mContext;

    // Hook 以宿主进程的 UID 调用。只信任本用户的系统电话和短信应用，不能信任 extras 中的包名。
    private enum Access { LOCAL, PHONE, PREFERENCES }

    private Access enforceCaller(Access access) {
        int uid = Binder.getCallingUid();
        if (uid == Process.myUid()) return Access.LOCAL;
        if (access != Access.LOCAL) {
            long token = Binder.clearCallingIdentity();
            try {
                if (isSystemHost(uid, "com.android.phone")) return Access.PHONE;
                if (access == Access.PREFERENCES && isSystemHost(uid, "com.android.mms")) return Access.PREFERENCES;
            } finally {
                Binder.restoreCallingIdentity(token);
            }
        }
        throw new SecurityException("Unauthorized module provider caller");
    }

    private boolean isSystemHost(int uid, String host) {
        // Local tools never trust callers from another UID on unsupported platforms.
        if (!ModulePlatform.supportsIntegration()) return false;
        try {
            ApplicationInfo app;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                app = mContext.getPackageManager().getApplicationInfo(host,
                        PackageManager.ApplicationInfoFlags.of(PackageManager.MATCH_SYSTEM_ONLY));
            } else {
                app = mContext.getPackageManager().getApplicationInfo(host, PackageManager.MATCH_SYSTEM_ONLY);
            }
            return app.uid == uid && (app.flags & ApplicationInfo.FLAG_SYSTEM) != 0;
        } catch (PackageManager.NameNotFoundException | SecurityException ignored) {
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
        Access caller = enforceCaller(Access.PHONE);
        if (sUriMatcher.match(uri) != SMS_MSG_DIR) {
            throw new IllegalArgumentException("Unsupported record URI");
        }
        if (caller == Access.PHONE) {
            SharedPreferences prefs = mContext.getSharedPreferences(PrefConst.PREF_NAME, Context.MODE_PRIVATE);
            // Recheck at the destination even if a preference update missed the remote process.
            if (!XSPUtils.isEnabled(prefs) || !XSPUtils.recordSmsCodeEnabled(prefs)
                    || values == null || !RECORD_COLUMNS.containsAll(values.keySet())) {
                throw new SecurityException("Record write not allowed");
            }
        }
        // SQLiteDatabase.insert logs the entire ContentValues when it catches an error.
        // Propagate access denials; report other write failures without exposing the record.
        long id;
        try {
            id = mDatabase.insertOrThrow(TABLE_SMS_MSG, null, values);
        } catch (android.database.sqlite.SQLiteAccessPermException denied) {
            throw denied;
        } catch (android.database.sqlite.SQLiteException failed) {
            Log.w(BuildConfig.LOG_TAG, "Record insert failed");
            return null;
        }
        if (id <= 0) return null;
        Uri inserted = ContentUris.withAppendedId(SMS_MSG_CONTENT_URI, id);
        try {
            mContext.getContentResolver().notifyChange(SMS_MSG_CONTENT_URI, null);
        } catch (RuntimeException e) {
            // SQLite 已提交。通知失败不能让调用方误以为写入失败而保存第二份记录。
            Log.w(BuildConfig.LOG_TAG, "Record inserted, but observer notification failed");
        }
        return inserted;
    }

    @Nullable
    @Override
    public Cursor query(@NonNull Uri uri, @Nullable String[] projection, @Nullable String selection, @Nullable String[] selectionArgs, @Nullable String sortOrder) {
        int uriType = sUriMatcher.match(uri);
        boolean ruleQuery = uriType == SMS_CODE_RULE_DIR || uriType == ACTIVE_RULES_DIR;
        Access caller = enforceCaller(ruleQuery || uriType == APP_INFO_DIR ? Access.PHONE : Access.LOCAL);
        // Both local and phone callers get a fixed projection and order. An older hook
        // still runs its own built-in strategies, so it must only receive custom rules.
        if (ruleQuery) {
            boolean legacy = uriType == SMS_CODE_RULE_DIR;
            String company = SmsCodeRuleDao.Properties.Company.columnName;
            String keyword = SmsCodeRuleDao.Properties.CodeKeyword.columnName;
            String regex = SmsCodeRuleDao.Properties.CodeRegex.columnName;
            String kind = SmsCodeRuleDao.Properties.Kind.columnName;
            String priority = SmsCodeRuleDao.Properties.Priority.columnName;
            return mDatabase.query(TABLE_SMS_CODE_RULE,
                    legacy ? new String[]{company, keyword, regex} : new String[]{company, keyword, regex, kind, priority},
                    SmsCodeRuleDao.Properties.Enabled.columnName + " = 1" + (legacy ? " AND " + kind + " = ?" : ""),
                    legacy ? new String[]{RuleDefaults.CUSTOM} : null, null, null, SmsCodeRuleDao.RULE_ORDER);
        }
        if (caller == Access.PHONE) {
            // Never pass remote SQL fragments or projections to the database.
            return switch (uriType) {
                case APP_INFO_DIR -> mDatabase.query(TABLE_APP_INFO, new String[]{AppInfoDao.Properties.PackageName.columnName},
                        AppInfoDao.Properties.Blocked.columnName + " = ?", new String[]{"1"}, null, null, null);
                default -> throw new SecurityException("Unsupported remote query");
            };
        }
        String tableName;
        switch (uriType) {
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

    @Nullable
    @Override
    public Bundle call(@NonNull String method, @Nullable String arg, @Nullable Bundle extras) {
        Access caller = enforceCaller(switch (method) {
            case "get_preferences" -> Access.PREFERENCES;
            case "heartbeat", "notify_code" -> Access.PHONE;
            default -> Access.LOCAL;
        });
        if ("get_preferences".equals(method)) {
            Context ctx = getContext();
            if (ctx != null) {
                SharedPreferences pref = ctx.getSharedPreferences(PrefConst.PREF_NAME, Context.MODE_PRIVATE);
                return PrefSyncUtils.toBundle(pref, caller != Access.PREFERENCES);
            }
        } else if ("heartbeat".equals(method) && extras != null) {
            Bundle res = new Bundle();
            res.putBoolean("success", ModuleActivation.recordPhoneHeartbeat(mContext, extras));
            return res;
        } else if ("notify_code".equals(method) && extras != null) {
            // 电话进程委托模块 App 发出验证码通知（需 POST_NOTIFICATIONS 权限）
            Context ctx = getContext();
            boolean success = false;
            if (ctx != null) {
                String title = extras.getString("title", "");
                String content = extras.getString("content", "");
                String code = extras.getString("code", "");
                int notificationId = extras.getInt("id", 0);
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
