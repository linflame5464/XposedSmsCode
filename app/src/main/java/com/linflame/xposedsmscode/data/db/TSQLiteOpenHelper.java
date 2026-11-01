package com.linflame.xposedsmscode.data.db;

import android.content.Context;
import android.database.sqlite.SQLiteDatabase;

import com.github.yuweiguocn.library.greendao.MigrationHelper;
import com.linflame.xposedsmscode.data.db.entity.AppInfoDao;
import com.linflame.xposedsmscode.data.db.entity.DaoMaster;
import com.linflame.xposedsmscode.data.db.entity.SmsCodeRuleDao;
import com.linflame.xposedsmscode.data.db.entity.SmsMsgDao;

import org.greenrobot.greendao.database.Database;

public class TSQLiteOpenHelper extends DaoMaster.OpenHelper{

    public TSQLiteOpenHelper(Context context, String name) {
        super(context, name);
    }

    public TSQLiteOpenHelper(Context context, String name, SQLiteDatabase.CursorFactory factory) {
        super(context, name, factory);
    }

    @SuppressWarnings("unchecked")
    @Override
    public void onUpgrade(Database db, int oldVersion, int newVersion) {
        // Do not call super.onUpgrade: DaoMaster.OpenHelper drops every table there.
        // MigrationHelper recreates tables while copying existing rows, preserving
        // history and favorites across schema upgrades.
        MigrationHelper.migrate(db, new MigrationHelper.ReCreateAllTableListener() {
            @Override
            public void onCreateAllTables(Database db, boolean ifNotExists) {
                DaoMaster.createAllTables(db, ifNotExists);
            }

            @Override
            public void onDropAllTables(Database db, boolean ifExists) {
                DaoMaster.dropAllTables(db, ifExists);
            }
        }, SmsCodeRuleDao.class, SmsMsgDao.class, AppInfoDao.class);
    }
}
