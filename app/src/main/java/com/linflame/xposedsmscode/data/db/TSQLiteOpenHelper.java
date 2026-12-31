package com.linflame.xposedsmscode.data.db;

import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import com.linflame.xposedsmscode.core.sms.RuleDefaults;
import com.linflame.xposedsmscode.data.db.entity.AppInfoDao;
import com.linflame.xposedsmscode.data.db.entity.DaoMaster;
import com.linflame.xposedsmscode.data.db.entity.SmsCodeRule;
import com.linflame.xposedsmscode.data.db.entity.SmsCodeRuleDao;
import com.linflame.xposedsmscode.data.db.entity.SmsMsgDao;

import org.greenrobot.greendao.database.Database;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

public class TSQLiteOpenHelper extends DaoMaster.OpenHelper {

    public TSQLiteOpenHelper(Context context, String name) {
        super(context, name);
    }

    public TSQLiteOpenHelper(Context context, String name, SQLiteDatabase.CursorFactory factory) {
        super(context, name, factory);
    }

    @Override
    public void onCreate(Database db) {
        super.onCreate(db);
        installDefaults(db, false);
    }

    @Override
    public void onUpgrade(Database db, int oldVersion, int newVersion) {
        // SQLiteOpenHelper wraps the version change and these writes in one transaction.
        // Never seed on open: a missing built-in may have been deliberately deleted.
        if (oldVersion < 16 && newVersion >= 16) {
            if (oldVersion == 15) {
                SmsCodeRuleDao.upgradeFrom15(db);
            } else {
                if (oldVersion < 14) {
                    AppInfoDao.createTable(db, true);
                    addMissingColumns(db, AppInfoDao.TABLENAME, "LABEL TEXT", "BLOCKED INTEGER NOT NULL DEFAULT 0");
                    SmsMsgDao.createTable(db, true);
                    addMissingColumns(db, SmsMsgDao.TABLENAME, "SENDER TEXT", "BODY TEXT",
                            "DATE INTEGER NOT NULL DEFAULT 0", "COMPANY TEXT", "SMS_CODE TEXT",
                            "SIM_SLOT INTEGER", "SUB_ID INTEGER", "SIM_NUMBER TEXT",
                            "FAVORITE INTEGER NOT NULL DEFAULT 0", "ICON_PACKAGE TEXT");
                }
                if (oldVersion >= 14 || addMissingColumns(db, SmsCodeRuleDao.TABLENAME,
                        "COMPANY TEXT", "CODE_KEYWORD TEXT NOT NULL DEFAULT ''", "CODE_REGEX TEXT NOT NULL DEFAULT ''")) {
                    SmsCodeRuleDao.upgradeFromCustomOnly(db);
                } else {
                    SmsCodeRuleDao.createTable(db, false);
                }
            }
            installDefaults(db, oldVersion == 15);
        }
        if (oldVersion < 17 && newVersion >= 17) {
            migrateTo17(db);
        }
    }

    /** Remove the former WhatsApp-only rule and move código into the multilingual rule. */
    private static void migrateTo17(Database db) {
        db.execSQL("DELETE FROM SMS_CODE_RULE WHERE KIND = ?", new Object[]{RuleDefaults.LEGACY_WHATSAPP});
        db.execSQL("UPDATE SMS_CODE_RULE SET CODE_KEYWORD = ? WHERE KIND = ? AND CODE_KEYWORD = ?",
                new Object[]{RuleDefaults.MULTILINGUAL_KEYWORD, RuleDefaults.MULTILINGUAL,
                        RuleDefaults.LEGACY_MULTILINGUAL_KEYWORD});
    }

    /** Older versions may lack a table entirely. Only inspect its schema, never copy rows. */
    private static boolean addMissingColumns(Database db, String table, String... definitions) {
        Set<String> columns = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        try (Cursor cursor = db.rawQuery("PRAGMA table_info(" + table + ")", null)) {
            int name = cursor.getColumnIndexOrThrow("name");
            while (cursor.moveToNext()) columns.add(cursor.getString(name));
        }
        if (columns.isEmpty()) return false;
        for (String definition : definitions) {
            if (!columns.contains(definition.substring(0, definition.indexOf(' ')))) {
                db.execSQL("ALTER TABLE " + table + " ADD COLUMN " + definition);
            }
        }
        return true;
    }

    private static void installDefaults(Database db, boolean from15) {
        Map<String, SmsCodeRule> legacy = new HashMap<>();
        if (from15) {
            for (SmsCodeRule rule : RuleDefaults.legacyDefaults()) legacy.put(rule.getKind(), rule);
        }
        SmsCodeRuleDao dao = new DaoMaster(db).newSession().getSmsCodeRuleDao();
        for (SmsCodeRule rule : RuleDefaults.create()) {
            SmsCodeRule old = legacy.get(rule.getKind());
            if (old == null) {
                dao.insert(rule);
                continue;
            }
            // UPDATE only: a missing old kind is a deletion. Treat the two matching fields as a pair.
            db.execSQL("UPDATE SMS_CODE_RULE SET PRIORITY = ? WHERE KIND = ?",
                    new Object[]{rule.getPriority(), rule.getKind()});
            db.execSQL("UPDATE SMS_CODE_RULE SET CODE_KEYWORD = ?, CODE_REGEX = ? "
                            + "WHERE KIND = ? AND CODE_KEYWORD = ? AND CODE_REGEX = ?",
                    new Object[]{rule.getCodeKeyword(), rule.getCodeRegex(), rule.getKind(),
                            old.getCodeKeyword(), old.getCodeRegex()});
        }
    }
}
