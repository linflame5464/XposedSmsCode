package com.linflame.xposedsmscode.data.db;

import android.content.Context;
import android.database.sqlite.SQLiteDatabase;

import com.linflame.xposedsmscode.data.db.entity.AppInfo;
import com.linflame.xposedsmscode.data.db.entity.DaoMaster;
import com.linflame.xposedsmscode.data.db.entity.DaoSession;
import com.linflame.xposedsmscode.data.db.entity.SmsCodeRule;
import com.linflame.xposedsmscode.data.db.entity.SmsMsg;
import com.linflame.xposedsmscode.data.db.entity.SmsMsgDao;

import org.greenrobot.greendao.AbstractDao;
import org.greenrobot.greendao.query.QueryBuilder;

import java.util.List;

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

    private <T> void update(Class<T> entityClass, T entity) {
        AbstractDao<T, ?> abstractDao = getAbstractDao(entityClass);
        abstractDao.update(entity);
    }

    private <T> void delete(Class<T> entityClass, T entity) {
        AbstractDao<T, ?> abstractDao = getAbstractDao(entityClass);
        abstractDao.delete(entity);
    }

    private <T> void deleteInTx(Class<T> entityClass, List<T> entities) {
        AbstractDao<T, ?> abstractDao = getAbstractDao(entityClass);
        abstractDao.deleteInTx(entities);
    }

    public <T> void deleteAll(Class<T> entityClass) {
        AbstractDao abstractDao = getAbstractDao(entityClass);
        abstractDao.deleteAll();
    }

    private <T> QueryBuilder<T> getQueryBuilder(Class<T> entityClass) {
        return mDaoSession.queryBuilder(entityClass);
    }

    public <T> List<T> queryAll(Class<T> entityClass) {
        return getQueryBuilder(entityClass).list();
    }

    public long addSmsCodeRule(SmsCodeRule smsCodeRule) {
        return insertOrReplace(SmsCodeRule.class, smsCodeRule);
    }

    public void addSmsCodeRules(List<SmsCodeRule> smsCodeRules) {
        insertOrReplaceInTx(SmsCodeRule.class, smsCodeRules);
    }

    public List<SmsCodeRule> queryAllSmsCodeRules() {
        return queryAll(SmsCodeRule.class);
    }

    public void removeSmsCodeRule(SmsCodeRule smsCodeRule) {
        delete(SmsCodeRule.class, smsCodeRule);
    }

    public void removeAllSmsCodeRules() {
        deleteAll(SmsCodeRule.class);
    }

    public void addSmsMsgList(List<SmsMsg> smsMsgList) {
        insertOrReplaceInTx(SmsMsg.class, smsMsgList);
    }

    public void updateSmsMsg(SmsMsg smsMsg) {
        update(SmsMsg.class, smsMsg);
    }

    public void updateSmsMsgList(List<SmsMsg> smsMsgList) {
        for (SmsMsg smsMsg : smsMsgList) {
            update(SmsMsg.class, smsMsg);
        }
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
