package com.linflame.xposedsmscode.data.db;

import android.content.SharedPreferences;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteStatement;

import com.linflame.xposedsmscode.core.sms.CodeExtractor;
import com.linflame.xposedsmscode.core.sms.SmsCodeUtils;
import com.linflame.xposedsmscode.data.db.entity.SmsCodeRule;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.CancellationException;

/** Local history only. No delivery, deduplication, clipboard, notification or system SMS APIs. */
public final class HistoryRematch {
    private HistoryRematch() {}

    public interface Progress {
        void scanned(int done, int total);
    }

    // These objects live only in the open dialog. Do not serialize them or log their contents.
    public static final class Change {
        public final long id, date;
        public final String before, after;
        public final SmsCodeRule rule;
        private final String body;

        private Change(long id, long date, String body, String before, CodeExtractor.Match match) {
            this.id = id;
            this.date = date;
            this.body = body;
            this.before = before;
            this.after = match.code();
            this.rule = match.rule();
        }
    }

    public static final class Miss {
        public final long id, date;
        public final String company, body, before;
        public final boolean favorite;
        public final CodeExtractor.Reason reason;
        public final int gap;

        private Miss(long id, long date, String body, String before, String company, boolean favorite,
                     CodeExtractor.Diagnosis diagnosis) {
            this.id = id;
            this.date = date;
            this.company = company;
            this.body = body;
            this.before = before;
            this.favorite = favorite;
            this.reason = diagnosis.getReason();
            this.gap = diagnosis.getGap();
        }
    }

    public static final class Plan {
        private final List<SmsCodeRule> rules;
        private final String keywords;
        private final CodeExtractor.RuleSet matcher;
        private final List<Change> changes = new ArrayList<>();
        private final List<Miss> misses = new ArrayList<>();
        private int scanned;

        Plan(List<SmsCodeRule> rules, String keywords) {
            this.rules = rules;
            this.keywords = keywords;
            matcher = new CodeExtractor.RuleSet(rules, keywords);
        }

        public List<Change> getChanges() { return Collections.unmodifiableList(changes); }
        public int getScanned() { return scanned; }
        public int getUnmatched() { return misses.size(); }
        public List<Miss> getMisses() { return Collections.unmodifiableList(misses); }
        public boolean hasEnabledRules() { return rules.stream().anyMatch(SmsCodeRule::isEnabled); }

        void inspect(long id, long date, String body, String previous, String company, boolean favorite) {
            scanned++;
            CodeExtractor.Diagnosis diagnosis = new CodeExtractor.Diagnosis();
            CodeExtractor.Match match = matcher.inspect(body, diagnosis);
            if (Thread.currentThread().isInterrupted()) throw new CancellationException();
            if (match == null || match.code().isBlank()) {
                misses.add(new Miss(id, date, body, previous, company, favorite, diagnosis));
            } else if (!match.code().equals(previous)) {
                changes.add(new Change(id, date, body, previous, match));
            }
        }

        boolean stillCurrent(List<SmsCodeRule> live, String globalKeywords) {
            if (!Objects.equals(keywords, globalKeywords) || live.size() != rules.size()) return false;
            for (int i = 0; i < live.size(); i++) {
                SmsCodeRule a = rules.get(i), b = live.get(i);
                // SmsCodeRule.equals deliberately ignores ID, ordering, labels and switches.
                if (!a.equals(b) || !Objects.equals(a.getId(), b.getId()) || a.isEnabled() != b.isEnabled()
                        || a.getPriority() != b.getPriority() || !Objects.equals(a.getName(), b.getName())) return false;
            }
            return true;
        }
    }

    /** null = all records present at scan start. An empty selection never means all. */
    public static Plan preview(DBManager db, SharedPreferences prefs, Set<Long> ids, Progress progress) {
        Plan plan = new Plan(db.queryAllSmsCodeRules(), SmsCodeUtils.globalKeywords(prefs));
        if (!plan.hasEnabledRules()) return plan;
        SQLiteDatabase sql = db.getSQLiteDatabase();
        List<Long> targets = new ArrayList<>();
        if (ids == null) {
            try (Cursor rows = sql.rawQuery("SELECT _id FROM SMS_MSG ORDER BY DATE DESC, _id DESC", null)) {
                while (rows.moveToNext()) {
                    if (Thread.currentThread().isInterrupted()) throw new CancellationException();
                    targets.add(rows.getLong(0));
                }
            }
        } else {
            targets.addAll(ids);
        }
        // The last batch can be shorter or contain records deleted since the initial ID query.
        // Report visited IDs, not just every 32nd readable row. Completion is the returned Plan.
        progress.scanned(0, targets.size());
        long lastReport = System.nanoTime();
        // Keep below SQLite's bind limit and never load the whole inbox for a single record.
        for (int offset = 0; offset < targets.size(); offset += 200) {
            if (Thread.currentThread().isInterrupted()) throw new CancellationException();
            int end = Math.min(offset + 200, targets.size());
            String[] args = new String[end - offset];
            for (int i = offset; i < end; i++) args[i - offset] = targets.get(i).toString();
            String placeholders = String.join(",", Collections.nCopies(args.length, "?"));
            try (Cursor rows = sql.rawQuery("SELECT _id, DATE, BODY, SMS_CODE, COMPANY, FAVORITE FROM SMS_MSG WHERE _id IN ("
                    + placeholders + ") ORDER BY DATE DESC, _id DESC", args)) {
                int visited = offset;
                while (rows.moveToNext()) {
                    if (Thread.currentThread().isInterrupted()) throw new CancellationException();
                    plan.inspect(rows.getLong(0), rows.getLong(1), rows.getString(2), rows.getString(3),
                            rows.getString(4), rows.getInt(5) != 0);
                    visited++;
                    long now = System.nanoTime();
                    if (visited < end && now - lastReport >= 100_000_000L) {
                        progress.scanned(visited, targets.size());
                        lastReport = now;
                    }
                }
            }
            progress.scanned(end, targets.size());
            lastReport = System.nanoTime();
        }
        return plan;
    }

    static final String UPDATE_CODE = "UPDATE SMS_MSG SET SMS_CODE=? WHERE _id=? AND DATE=? AND BODY=? AND SMS_CODE IS ?";
    static final String DELETE_MISS = "DELETE FROM SMS_MSG WHERE _id=? AND DATE=? AND BODY IS ? "
            + "AND SMS_CODE IS ? AND COMPANY IS ? AND FAVORITE=0";
    public static final int STALE_RULES = -1;

    private static void bindText(SQLiteStatement statement, int index, String value) {
        if (value == null) statement.bindNull(index); else statement.bindString(index, value);
    }

    /** Deletion is a separate opt-in operation. IDs alone cannot authorize deleting arbitrary rows. */
    public static int deleteUnmatched(DBManager db, SharedPreferences prefs, Plan plan, Set<Long> selected) {
        if (selected.isEmpty() || !plan.hasEnabledRules()) return 0;
        return commit(db, prefs, plan, DELETE_MISS, statement -> {
            int deleted = 0;
            for (Miss miss : plan.misses) {
                // Check both the reviewed snapshot and the live favorite flag in the DELETE.
                if (miss.favorite || !selected.contains(miss.id)) continue;
                statement.bindLong(1, miss.id);
                statement.bindLong(2, miss.date);
                bindText(statement, 3, miss.body);
                bindText(statement, 4, miss.before);
                bindText(statement, 5, miss.company);
                deleted += statement.executeUpdateDelete();
            }
            return deleted;
        });
    }

    /** One short transaction after confirmation. Skip deleted or concurrently corrected records. */
    public static int apply(DBManager db, SharedPreferences prefs, Plan plan, Set<Long> excluded) {
        return commit(db, prefs, plan, UPDATE_CODE, update -> {
            int changed = 0;
            for (Change change : plan.changes) {
                if (excluded.contains(change.id)) continue;
                update.bindString(1, change.after);
                update.bindLong(2, change.id);
                update.bindLong(3, change.date);
                update.bindString(4, change.body);
                bindText(update, 5, change.before);
                changed += update.executeUpdateDelete();
            }
            return changed;
        });
    }

    private static int commit(DBManager db, SharedPreferences prefs, Plan plan, String statement,
                              java.util.function.ToIntFunction<SQLiteStatement> write) {
        SQLiteDatabase sql = db.getSQLiteDatabase();
        sql.beginTransactionNonExclusive();
        try (SQLiteStatement compiled = sql.compileStatement(statement)) {
            if (!plan.stillCurrent(db.queryAllSmsCodeRules(), SmsCodeUtils.globalKeywords(prefs))) return STALE_RULES;
            int changed = write.applyAsInt(compiled);
            if (!Objects.equals(plan.keywords, SmsCodeUtils.globalKeywords(prefs))) return STALE_RULES;
            sql.setTransactionSuccessful();
            return changed;
        } finally {
            sql.endTransaction();
        }
    }
}
