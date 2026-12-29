package com.linflame.xposedsmscode.core.sms;

import android.content.Context;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.text.TextUtils;

import com.linflame.xposedsmscode.core.constant.PrefConst;
import com.linflame.xposedsmscode.core.log.XLog;
import com.linflame.xposedsmscode.core.prefs.XSPUtils;
import com.linflame.xposedsmscode.data.db.DBProvider;
import com.linflame.xposedsmscode.data.db.entity.SmsCodeRule;
import com.linflame.xposedsmscode.data.db.entity.SmsCodeRuleDao;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class SmsCodeUtils {
    private SmsCodeUtils() {}

    public static String globalKeywords(SharedPreferences prefs) {
        String value = XSPUtils.getSMSCodeKeywords(prefs);
        return TextUtils.isEmpty(value) ? PrefConst.SMSCODE_KEYWORDS_DEFAULT : value;
    }

    public static String parseSmsCodeIfExists(Context context, String content, SharedPreferences prefs) {
        CodeExtractor.Match match = CodeExtractor.find(activeRules(context), content, globalKeywords(prefs));
        return match == null ? "" : match.code();
    }

    // Only matching fields cross the process boundary. A missing provider is not permission to
    // silently run the original hard-coded rules after the user has disabled or removed them.
    private static List<SmsCodeRule> activeRules(Context context) {
        List<SmsCodeRule> rules = new ArrayList<>();
        try (Cursor cursor = context.getContentResolver().query(DBProvider.ACTIVE_RULES_URI, null, null, null, null)) {
            if (cursor == null) throw new IllegalStateException("No rule cursor");
            int company = cursor.getColumnIndexOrThrow(SmsCodeRuleDao.Properties.Company.columnName);
            int keyword = cursor.getColumnIndexOrThrow(SmsCodeRuleDao.Properties.CodeKeyword.columnName);
            int regex = cursor.getColumnIndexOrThrow(SmsCodeRuleDao.Properties.CodeRegex.columnName);
            int kind = cursor.getColumnIndexOrThrow(SmsCodeRuleDao.Properties.Kind.columnName);
            // A v15 provider has no priority column; setKind supplies the corresponding default.
            int priority = cursor.getColumnIndex(SmsCodeRuleDao.Properties.Priority.columnName);
            while (cursor.moveToNext()) {
                SmsCodeRule rule = new SmsCodeRule(cursor.getString(company), cursor.getString(keyword), cursor.getString(regex));
                rule.setKind(cursor.getString(kind));
                if (priority >= 0) rule.setPriority(cursor.getInt(priority));
                rules.add(rule);
            }
            XLog.d("Load SmsCode rules succeed by content provider");
        } catch (RuntimeException error) {
            rules.clear();
            XLog.w("Custom rules unavailable (%s)", error.getClass().getSimpleName());
        }
        return rules;
    }

    /** Sender labels for history and icons are independent of code extraction. */
    public static String parseCompany(String content) {
        String regex = "((?<=【)(.*?)(?=】))|((?<=\\[)(.*?)(?=\\]))";
        Matcher matcher = Pattern.compile(regex).matcher(content);
        List<String> possibleCompanies = new ArrayList<>();
        while (matcher.find()) possibleCompanies.add(matcher.group());
        return String.join(" ", possibleCompanies);
    }
}
