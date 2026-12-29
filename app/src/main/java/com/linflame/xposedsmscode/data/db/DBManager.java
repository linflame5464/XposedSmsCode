package com.linflame.xposedsmscode.data.db;

import android.content.ContentValues;
import android.content.Context;
import android.database.sqlite.SQLiteDatabase;

import com.linflame.xposedsmscode.core.sms.RuleDefaults;
import com.linflame.xposedsmscode.data.db.entity.AppInfo;
import com.linflame.xposedsmscode.data.db.entity.DaoMaster;
import com.linflame.xposedsmscode.data.db.entity.DaoSession;
import com.linflame.xposedsmscode.data.db.entity.SmsCodeRule;
import com.linflame.xposedsmscode.data.db.entity.SmsCodeRuleDao;
import com.linflame.xposedsmscode.data.db.entity.SmsMsg;
import com.linflame.xposedsmscode.data.db.entity.SmsMsgDao;

import org.greenrobot.greendao.AbstractDao;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Database Manager for GreenDao
 */
public class DBManager {

    private static final String DB_NAME = "sms-code.db";

    private static volatile DBManager sInstance;

    private DaoSession mDaoSession;
    private SQLiteDatabase mSQLiteDatabase;

    private DBManager(Context context) {
        TSQLiteOpenHelper dbOpenHelper =
                new TSQLiteOpenHelper(context.getApplicationContext(), DB_NAME);
        mSQLiteDatabase = dbOpenHelper.getWritableDatabase();
        mDaoSession = new DaoMaster(mSQLiteDatabase).newSession();
    }

    public static DBManager get(Context context) {
        if (sInstance == null) {
            synchronized (DBManager.class) {
                if (sInstance == null) {
                    sInstance = new DBManager(context);
                }
            }
        }
        return sInstance;
    }

    SQLiteDatabase getSQLiteDatabase() {
        return mSQLiteDatabase;
    }

    @SuppressWarnings("unchecked")
    private <T> AbstractDao<T, ?> getAbstractDao(Class<T> entityClass) {
        return (AbstractDao<T, ?>) mDaoSession.getDao(entityClass);
    }

    public <T> long insertOrReplace(Class<T> entityClass, T entity) {
        AbstractDao<T, ?> abstractDao = getAbstractDao(entityClass);
        return abstractDao.insertOrReplace(entity);
    }

    public <T> void insertOrReplaceInTx(Class<T> entityClass, List<T> entities) {
        AbstractDao<T, ?> abstractDao = getAbstractDao(entityClass);
        abstractDao.insertOrReplaceInTx(entities);
    }

    private <T> void delete(Class<T> entityClass, T entity) {
        AbstractDao<T, ?> abstractDao = getAbstractDao(entityClass);
        abstractDao.delete(entity);
    }

    private <T> void deleteInTx(Class<T> entityClass, List<T> entities) {
        AbstractDao<T, ?> abstractDao = getAbstractDao(entityClass);
        abstractDao.deleteInTx(entities);
    }

    private <T> List<T> queryAll(Class<T> entityClass) {
        return mDaoSession.queryBuilder(entityClass).list();
    }

    public long addSmsCodeRule(SmsCodeRule rule) {
        SmsCodeRuleDao dao = mDaoSession.getSmsCodeRuleDao();
        if (rule.getId() == null) return dao.insert(rule);
        // UPDATE, not REPLACE: an edit conflicting with another rule must fail, not delete it.
        dao.update(rule);
        return rule.getId();
    }

    public void addSmsCodeRules(List<SmsCodeRule> smsCodeRules) {
        mergeRules(smsCodeRules, RuleMerge.IMPORT);
    }

    public void restoreDefaultRules() {
        mergeRules(RuleDefaults.create(), RuleMerge.DEFAULTS);
    }

    private enum RuleMerge { IMPORT, DEFAULTS }

    private record RuleKey(String kind, String company, String keyword, String regex) {
        static RuleKey of(SmsCodeRule rule) {
            if (RuleDefaults.isBuiltIn(rule.getKind())) return new RuleKey(rule.getKind(), null, null, null);
            // Older exports represented a null company as an empty string.
            return new RuleKey(rule.getKind(), rule.getCompany() == null ? "" : rule.getCompany(),
                    rule.getCodeKeyword(), rule.getCodeRegex());
        }
    }

    private void mergeRules(List<SmsCodeRule> rules, RuleMerge mode) {
        mDaoSession.runInTx(() -> {
            Map<RuleKey, SmsCodeRule> local = new HashMap<>();
            for (SmsCodeRule row : queryAllSmsCodeRules()) local.putIfAbsent(RuleKey.of(row), row);
            for (SmsCodeRule incoming : rules) {
                RuleKey key = RuleKey.of(incoming);
                SmsCodeRule existing = local.get(key);
                SmsCodeRule row = new SmsCodeRule();
                row.copyFrom(incoming);
                // Never trust an ID from a different database, even when inserting a new row.
                row.setId(existing == null ? null : existing.getId());
                if (existing != null && mode == RuleMerge.IMPORT) {
                    row.fillMissingMetadataFrom(existing);
                    if (RuleDefaults.CUSTOM.equals(key.kind())) row.setCompany(existing.getCompany());
                }
                addSmsCodeRule(row);
                local.put(key, row);
            }
        });
    }

    public List<SmsCodeRule> queryAllSmsCodeRules() {
        return mDaoSession.getSmsCodeRuleDao().queryBuilder().orderRaw(SmsCodeRuleDao.RULE_ORDER).list();
    }

    public void removeSmsCodeRule(SmsCodeRule smsCodeRule) {
        delete(SmsCodeRule.class, smsCodeRule);
    }

    public void addSmsMsgList(List<SmsMsg> smsMsgList) {
        insertOrReplaceInTx(SmsMsg.class, smsMsgList);
    }

    /** Read current metadata and merge it under the same write lock as the inserts. */
    public <T> T inTransaction(java.util.concurrent.Callable<T> operation) throws Exception {
        return mDaoSession.callInTx(operation);
    }

    // A detached UI/backup snapshot may predate a rematch. Never write its stale code back.
    public void updateFavorite(SmsMsg row) {
        ContentValues values = new ContentValues();
        values.put(SmsMsgDao.Properties.Favorite.columnName, row.isFavorite());
        updateRecord(row, values);
    }

    public void updateSimFields(List<SmsMsg> rows) {
        mDaoSession.runInTx(() -> {
            for (SmsMsg row : rows) updateRecord(row, simFields(row));
        });
    }

    public void updateImportedMetadata(SmsMsg row) {
        ContentValues values = simFields(row);
        values.put(SmsMsgDao.Properties.Favorite.columnName, row.isFavorite());
        values.put(SmsMsgDao.Properties.IconPackage.columnName, row.getIconPackage());
        updateRecord(row, values);
    }

    private static ContentValues simFields(SmsMsg row) {
        ContentValues values = new ContentValues();
        values.put(SmsMsgDao.Properties.SimSlot.columnName, row.getSimSlot());
        values.put(SmsMsgDao.Properties.SubId.columnName, row.getSubId());
        values.put(SmsMsgDao.Properties.SimNumber.columnName, row.getSimNumber());
        return values;
    }

    private void updateRecord(SmsMsg row, ContentValues values) {
        mSQLiteDatabase.update(SmsMsgDao.TABLENAME, values, "_id=?", new String[]{row.getId().toString()});
    }

    /**
     * Explicit row update so appearance edits can never touch another record
     * that happens to share the sender/company.
     */
    public void updateSmsMsgAppearance(long id, String company, String iconPackage) {
        updateSmsMsgAppearance(
                SmsMsgDao.Properties.Id.columnName + "=?",
                new String[]{String.valueOf(id)},
                company,
                iconPackage
        );
    }

    private void updateSmsMsgAppearance(String where, String[] args,
            String company, String iconPackage) {
        android.content.ContentValues values = new android.content.ContentValues();
        if (company == null) values.putNull(SmsMsgDao.Properties.Company.columnName);
        else values.put(SmsMsgDao.Properties.Company.columnName, company);
        if (iconPackage == null) values.putNull(SmsMsgDao.Properties.IconPackage.columnName);
        else values.put(SmsMsgDao.Properties.IconPackage.columnName, iconPackage);
        mSQLiteDatabase.update(SmsMsgDao.TABLENAME, values, where, args);
    }

    public List<SmsMsg> queryAllSmsMsg() {
        return mDaoSession.queryBuilder(SmsMsg.class)
                .orderDesc(SmsMsgDao.Properties.Date)
                .list();
    }

    public void removeSmsMsgList(List<SmsMsg> smsMsgList) {
        deleteInTx(SmsMsg.class, smsMsgList);
    }

    public List<AppInfo> queryAllBlockedApps() {
        return queryAll(AppInfo.class);
    }

    public void removeBlockedApps(List<AppInfo> appList) {
        deleteInTx(AppInfo.class, appList);
    }
}
