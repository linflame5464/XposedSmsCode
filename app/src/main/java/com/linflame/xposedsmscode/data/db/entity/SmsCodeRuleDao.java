package com.linflame.xposedsmscode.data.db.entity;

import android.database.Cursor;
import android.database.sqlite.SQLiteStatement;

import com.linflame.xposedsmscode.core.sms.RuleDefaults;

import org.greenrobot.greendao.AbstractDao;
import org.greenrobot.greendao.Property;
import org.greenrobot.greendao.internal.DaoConfig;
import org.greenrobot.greendao.database.Database;
import org.greenrobot.greendao.database.DatabaseStatement;

/** Checked-in greenDAO mapping for SMS_CODE_RULE, including its partial index. */
public class SmsCodeRuleDao extends AbstractDao<SmsCodeRule, Long> {

    public static final String TABLENAME = "SMS_CODE_RULE";
    public static final String RULE_ORDER = "CASE KIND WHEN 'custom' THEN 0 ELSE 1 END, PRIORITY DESC, _id ASC";

    private static final String NAME = "NAME TEXT NOT NULL DEFAULT ''";
    private static final String DESCRIPTION = "DESCRIPTION TEXT NOT NULL DEFAULT ''";
    private static final String KIND = "KIND TEXT NOT NULL DEFAULT 'custom'";
    private static final String ENABLED = "ENABLED INTEGER NOT NULL DEFAULT 1";
    private static final String PRIORITY = "PRIORITY INTEGER NOT NULL DEFAULT " + RuleDefaults.CUSTOM_PRIORITY
            + " CHECK (PRIORITY BETWEEN 0 AND " + RuleDefaults.MAX_PRIORITY + ")";

    /**
     * Properties of entity SmsCodeRule.<br/>
     * Can be used for QueryBuilder and for referencing column names.
     */
    public static class Properties {
        public final static Property Id = new Property(0, Long.class, "id", true, "_id");
        public final static Property Company = new Property(1, String.class, "company", false, "COMPANY");
        public final static Property CodeKeyword = new Property(2, String.class, "codeKeyword", false, "CODE_KEYWORD");
        public final static Property CodeRegex = new Property(3, String.class, "codeRegex", false, "CODE_REGEX");
        public final static Property Name = new Property(4, String.class, "name", false, "NAME");
        public final static Property Description = new Property(5, String.class, "description", false, "DESCRIPTION");
        public final static Property Kind = new Property(6, String.class, "kind", false, "KIND");
        public final static Property Enabled = new Property(7, boolean.class, "enabled", false, "ENABLED");
        public final static Property Priority = new Property(8, int.class, "priority", false, "PRIORITY");
    }


    public SmsCodeRuleDao(DaoConfig config) {
        super(config);
    }
    
    public SmsCodeRuleDao(DaoConfig config, DaoSession daoSession) {
        super(config, daoSession);
    }

    /** Creates the underlying database table. */
    public static void createTable(Database db, boolean ifNotExists) {
        String constraint = ifNotExists? "IF NOT EXISTS ": "";
        db.execSQL("CREATE TABLE " + constraint + "\"SMS_CODE_RULE\" (" + //
                "\"_id\" INTEGER PRIMARY KEY AUTOINCREMENT ," + // 0: id
                "\"COMPANY\" TEXT," + // 1: company
                "\"CODE_KEYWORD\" TEXT NOT NULL ," + // 2: codeKeyword
                "\"CODE_REGEX\" TEXT NOT NULL," + // 3: codeRegex
                NAME + "," + DESCRIPTION + "," + KIND + "," + ENABLED + "," + PRIORITY + ");");
        createIndexes(db, constraint);
    }

    public static void upgradeFromCustomOnly(Database db) {
        for (String definition : new String[]{NAME, DESCRIPTION, KIND, ENABLED, PRIORITY}) {
            db.execSQL("ALTER TABLE SMS_CODE_RULE ADD COLUMN " + definition);
        }
        db.execSQL("DROP INDEX IF EXISTS IDX_SMS_CODE_RULE_COMPANY_CODE_KEYWORD_CODE_REGEX");
        createIndexes(db, "");
    }

    /** Only v15 has a closed KIND check. Rebuild just this table inside the upgrade transaction. */
    public static void upgradeFrom15(Database db) {
        db.execSQL("ALTER TABLE SMS_CODE_RULE RENAME TO SMS_CODE_RULE_V15");
        db.execSQL("DROP INDEX IF EXISTS IDX_SMS_CODE_RULE_CONTENT");
        db.execSQL("DROP INDEX IF EXISTS IDX_SMS_CODE_RULE_BUILTIN");
        createTable(db, false);
        // RENAME moved the AUTOINCREMENT counter too. Keep deleted IDs reserved even if no rows remain.
        db.execSQL("INSERT INTO sqlite_sequence(name, seq) SELECT 'SMS_CODE_RULE', seq FROM sqlite_sequence "
                + "WHERE name = 'SMS_CODE_RULE_V15'");
        String columns = "_id, COMPANY, CODE_KEYWORD, CODE_REGEX, NAME, DESCRIPTION, KIND, ENABLED";
        db.execSQL("INSERT INTO SMS_CODE_RULE (" + columns + ") SELECT " + columns + " FROM SMS_CODE_RULE_V15");
        db.execSQL("DROP TABLE SMS_CODE_RULE_V15");
    }

    private static void createIndexes(Database db, String constraint) {
        db.execSQL("CREATE UNIQUE INDEX " + constraint + "IDX_SMS_CODE_RULE_CONTENT "
                + "ON SMS_CODE_RULE (KIND, COMPANY, CODE_KEYWORD, CODE_REGEX)");
        db.execSQL("CREATE UNIQUE INDEX " + constraint + "IDX_SMS_CODE_RULE_BUILTIN "
                + "ON SMS_CODE_RULE (KIND) WHERE KIND <> 'custom'");
    }

    /** Drops the underlying database table. */
    public static void dropTable(Database db, boolean ifExists) {
        String sql = "DROP TABLE " + (ifExists ? "IF EXISTS " : "") + "\"SMS_CODE_RULE\"";
        db.execSQL(sql);
    }

    private static String checkedKind(SmsCodeRule entity) {
        String kind = entity.getKind();
        if (!RuleDefaults.CUSTOM.equals(kind) && !RuleDefaults.isBuiltIn(kind)) {
            throw new IllegalArgumentException("Unknown rule kind");
        }
        return kind;
    }

    @Override
    protected final void bindValues(DatabaseStatement stmt, SmsCodeRule entity) {
        stmt.clearBindings();
 
        Long id = entity.getId();
        if (id != null) {
            stmt.bindLong(1, id);
        }
 
        String company = entity.getCompany();
        if (company != null) {
            stmt.bindString(2, company);
        }
        stmt.bindString(3, entity.getCodeKeyword());
        stmt.bindString(4, entity.getCodeRegex());
        stmt.bindString(5, entity.getName());
        stmt.bindString(6, entity.getDescription());
        stmt.bindString(7, checkedKind(entity));
        stmt.bindLong(8, entity.isEnabled() ? 1L : 0L);
        stmt.bindLong(9, entity.getPriority());
    }

    @Override
    protected final void bindValues(SQLiteStatement stmt, SmsCodeRule entity) {
        stmt.clearBindings();
 
        Long id = entity.getId();
        if (id != null) {
            stmt.bindLong(1, id);
        }
 
        String company = entity.getCompany();
        if (company != null) {
            stmt.bindString(2, company);
        }
        stmt.bindString(3, entity.getCodeKeyword());
        stmt.bindString(4, entity.getCodeRegex());
        stmt.bindString(5, entity.getName());
        stmt.bindString(6, entity.getDescription());
        stmt.bindString(7, checkedKind(entity));
        stmt.bindLong(8, entity.isEnabled() ? 1L : 0L);
        stmt.bindLong(9, entity.getPriority());
    }

    @Override
    public Long readKey(Cursor cursor, int offset) {
        return cursor.isNull(offset + 0) ? null : cursor.getLong(offset + 0);
    }    

    @Override
    public SmsCodeRule readEntity(Cursor cursor, int offset) {
        SmsCodeRule entity = new SmsCodeRule();
        readEntity(cursor, entity, offset);
        return entity;
    }
     
    @Override
    public void readEntity(Cursor cursor, SmsCodeRule entity, int offset) {
        entity.setId(cursor.isNull(offset + 0) ? null : cursor.getLong(offset + 0));
        entity.setCompany(cursor.isNull(offset + 1) ? null : cursor.getString(offset + 1));
        entity.setCodeKeyword(cursor.getString(offset + 2));
        entity.setCodeRegex(cursor.getString(offset + 3));
        entity.setName(cursor.getString(offset + 4));
        entity.setDescription(cursor.getString(offset + 5));
        entity.setKind(cursor.getString(offset + 6));
        entity.setEnabled(cursor.getShort(offset + 7) != 0);
        entity.setPriority(cursor.getInt(offset + 8));
    }
    
    @Override
    protected final Long updateKeyAfterInsert(SmsCodeRule entity, long rowId) {
        entity.setId(rowId);
        return rowId;
    }
    
    @Override
    public Long getKey(SmsCodeRule entity) {
        if(entity != null) {
            return entity.getId();
        } else {
            return null;
        }
    }

    @Override
    public boolean hasKey(SmsCodeRule entity) {
        return entity.getId() != null;
    }

    @Override
    protected final boolean isEntityUpdateable() {
        return true;
    }
    
}
