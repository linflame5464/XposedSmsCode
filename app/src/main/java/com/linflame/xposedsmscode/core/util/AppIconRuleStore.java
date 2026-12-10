package com.linflame.xposedsmscode.core.util;

import com.linflame.xposedsmscode.core.sms.SmsCodeUtils;

import android.content.Context;
import android.content.SharedPreferences;
import android.text.TextUtils;

import com.linflame.xposedsmscode.common.constant.PrefConst;
import com.linflame.xposedsmscode.data.db.DBManager;
import com.linflame.xposedsmscode.data.db.entity.SmsMsg;

import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Persisted mapping from the company parsed out of the SMS body to a custom
 * app label/package. This keeps the rule even when the target app is not
 * installed on the current phone.
 */
public final class AppIconRuleStore {

    public static final class Rule {
        public final String packageName;
        public final String label;

        public Rule(String packageName, String label) {
            this.packageName = packageName;
            this.label = label;
        }
    }

    private AppIconRuleStore() {
    }

    public static Rule find(SharedPreferences prefs, String sourceName) {
        if (prefs == null || TextUtils.isEmpty(sourceName)) return null;
        try {
            JSONObject root = rules(prefs);
            String key = normalizeSource(sourceName);
            JSONObject item = root.optJSONObject(key);
            if (item == null) item = root.optJSONObject(sourceName.trim());
            if (item == null) return null;
            String pkg = item.optString("package", "");
            String label = item.optString("label", "");
            if (pkg.isEmpty() && label.isEmpty()) return null;
            return new Rule(pkg.isEmpty() ? null : pkg,
                    label.isEmpty() ? sourceName.trim() : label);
        } catch (Throwable ignored) {
            return null;
        }
    }

    public static void save(SharedPreferences prefs, String sourceName,
            String packageName, String label) {
        if (prefs == null || TextUtils.isEmpty(sourceName)) return;
        try {
            JSONObject root = rules(prefs);
            JSONObject item = new JSONObject();
            if (!TextUtils.isEmpty(packageName)) item.put("package", packageName);
            if (!TextUtils.isEmpty(label)) item.put("label", label);
            root.put(normalizeSource(sourceName), item);
            prefs.edit().putString(PrefConst.KEY_APP_ICON_RULES, root.toString()).apply();
        } catch (Throwable ignored) {
        }
    }

    public static void remove(SharedPreferences prefs, String sourceName) {
        if (prefs == null || TextUtils.isEmpty(sourceName)) return;
        try {
            JSONObject root = rules(prefs);
            root.remove(normalizeSource(sourceName));
            root.remove(sourceName.trim());
            prefs.edit().putString(PrefConst.KEY_APP_ICON_RULES, root.toString()).apply();
        } catch (Throwable ignored) {
        }
    }

    /**
     * Re-apply rules to already saved history (e.g. after settings/WebDAV restore).
     * Rules containing a package also survive when that app was absent at restore time;
     * the icon starts rendering as soon as the package becomes available.
     */
    public static int applyToRecords(Context context) {
        SharedPreferences prefs = context.getSharedPreferences(
                PrefConst.PREF_NAME, Context.MODE_PRIVATE);
        List<SmsMsg> records = DBManager.get(context).queryAllSmsMsg();
        List<SmsMsg> changed = new ArrayList<>();
        for (SmsMsg record : records) {
            String source = SmsCodeUtils.parseCompany(record.getBody());
            Rule rule = find(prefs, source);
            if (rule == null) continue;
            boolean update = false;
            if (!TextUtils.equals(record.getCompany(), rule.label)) {
                record.setCompany(rule.label);
                update = true;
            }
            if (!TextUtils.equals(record.getIconPackage(), rule.packageName)) {
                record.setIconPackage(rule.packageName);
                update = true;
            }
            if (update) changed.add(record);
        }
        for (SmsMsg record : changed) {
            if (record.getId() != null) {
                DBManager.get(context).updateSmsMsgAppearance(
                        record.getId(), record.getCompany(), record.getIconPackage());
            }
        }
        return changed.size();
    }

    private static JSONObject rules(SharedPreferences prefs) throws Exception {
        String value = prefs.getString(PrefConst.KEY_APP_ICON_RULES, "");
        return TextUtils.isEmpty(value) ? new JSONObject() : new JSONObject(value);
    }

    private static String normalizeSource(String source) {
        return source.trim().toLowerCase(Locale.getDefault());
    }
}
