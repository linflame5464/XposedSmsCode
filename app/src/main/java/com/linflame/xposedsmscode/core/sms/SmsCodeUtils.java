package com.linflame.xposedsmscode.core.sms;

import com.linflame.xposedsmscode.core.prefs.XSPUtils;
import com.linflame.xposedsmscode.core.log.XLog;

import android.content.ContentResolver;
import android.content.Context;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.net.Uri;
import android.text.TextUtils;

import com.linflame.xposedsmscode.core.constant.PrefConst;
import com.linflame.xposedsmscode.data.db.DBProvider;
import com.linflame.xposedsmscode.data.db.entity.SmsCodeRule;
import com.linflame.xposedsmscode.data.db.entity.SmsCodeRuleDao;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 验证码相关Utils
 */
public class SmsCodeUtils {

    private SmsCodeUtils() {
    }

    /**
     * 是否包含中文
     *
     * @param text text
     */
    private static boolean containsChinese(String text) {
        String regex = "[\u4e00-\u9fa5]|。";
        Pattern pattern = Pattern.compile(regex);
        Matcher matcher = pattern.matcher(text);
        return matcher.find();
    }

    /**
     * 解析文本中的验证码并返回，如果不存在返回空字符
     */
    public static String parseSmsCodeIfExists(Context context, String content, SharedPreferences sp) {
        String result = parseByCustomRules(context, content);
        if (TextUtils.isEmpty(result)) {
            result = parseByDefaultRule(content, sp);
        }
        if (TextUtils.isEmpty(result)) {
            result = CodeExtractor.fallback(content);
        }
        return result;
    }

    private static String parseByDefaultRule(String content, SharedPreferences sp) {
        String keywordsRegex = XSPUtils.getSMSCodeKeywords(sp);
        if (TextUtils.isEmpty(keywordsRegex)) {
            keywordsRegex = PrefConst.SMSCODE_KEYWORDS_DEFAULT;
        }
        String keyword = CodeExtractor.parseKeyword(keywordsRegex, content);
        String result = "";
        if (!TextUtils.isEmpty(keyword)) {
            if (containsChinese(content)) {
                result = getSmsCodeCN(keyword, content);
            } else {
                result = getSmsCodeEN(keyword, content);
            }
        }
        return result;
    }

    /**
     * 获取中文短信中包含的验证码
     */
    private static String getSmsCodeCN(String keyword, String content) {
        String codeRegex = "(?<![a-zA-Z0-9])[a-zA-Z0-9]{4,8}(?![a-zA-Z0-9])";
        // 先去掉所有空白字符处理
        String handledContent = removeAllWhiteSpaces(content);
        String smsCode = getSmsCode(codeRegex, keyword, handledContent);
        if (TextUtils.isEmpty(smsCode)) {
            // 没解析出就按照原文本再处理一遍
            smsCode = getSmsCode(codeRegex, keyword, content);
        }
        return smsCode;
    }

    /**
     * 获取英文短信包含的验证码
     */
    private static String getSmsCodeEN(String keyword, String content) {
        String codeRegex = "(?<![0-9])[0-9]{4,8}(?![0-9])";
        String smsCode = getSmsCode(codeRegex, keyword, content);
        if (TextUtils.isEmpty(smsCode)) {
            // 没解析出就去掉所有空白字符再处理
            content = removeAllWhiteSpaces(content);
            smsCode = getSmsCode(codeRegex, keyword, content);
        }
        return smsCode;
    }

    /**
     * Remove all white spaces.
     */
    private static String removeAllWhiteSpaces(String content) {
        return content.replaceAll("\\s*", "");
    }

    /**
     * Parse SMS code
     *
     * @param codeRegex SMS code regular expression
     * @param keyword   SMS code SMS keywords expression
     * @param content   SMS content
     * @return the SMS code if it's found, otherwise return empty string ""
     */
    private static String getSmsCode(String codeRegex, String keyword, String content) {
        Pattern p = Pattern.compile(codeRegex);
        Matcher m = p.matcher(content);
        List<String> possibleCodes = new ArrayList<>();
        while (m.find()) {
            final String matchedStr = m.group();
            possibleCodes.add(matchedStr);
        }
        if (possibleCodes.isEmpty()) { // no possible code
            return "";
        }

        List<String> filteredCodes = new ArrayList<>();
        for (String possibleCode : possibleCodes) {
            if (isNearToKeyword(keyword, possibleCode, content)) {
                filteredCodes.add(possibleCode);
            }
        }
        if (filteredCodes.isEmpty()) { // no possible code near to keywords
            filteredCodes = possibleCodes;
        }

        // 优先取紧跟在关键字后面的候选码，避免“验证码为98U4，咨询电话87092701”
        // 这类短信里更远的纯数字号码因为匹配等级更高而抢走验证码。
        List<String> adjacentCodes = new ArrayList<>();
        for (String possibleCode : filteredCodes) {
            if (isImmediatelyAfterKeyword(keyword, possibleCode, content)) {
                adjacentCodes.add(possibleCode);
            }
        }
        if (!adjacentCodes.isEmpty()) {
            filteredCodes = adjacentCodes;
        }

        int maxMatchLevel = LEVEL_NONE;
        // minimum distance of possible code to keyword
        int minDistance = content.length();
        String smsCode = "";
        for (String filteredCode : filteredCodes) {
            final int curLevel = getMatchLevel(filteredCode);
            if (curLevel > maxMatchLevel) {
                maxMatchLevel = curLevel;
                // reset the minDistance
                minDistance = distanceToKeyword(keyword, filteredCode, content);
                smsCode = filteredCode;
            } else if (curLevel == maxMatchLevel) {
                int curDistance = distanceToKeyword(keyword, filteredCode, content);
                if (curDistance < minDistance) {
                    minDistance = curDistance;
                    smsCode = filteredCode;
                }
            }
        }
        return smsCode;
    }

    /* 匹配度：6位纯数字，匹配度最高 */
    private static final int LEVEL_DIGITAL_6 = 4;
    /* 匹配度：4位纯数字，匹配度次之 */
    private static final int LEVEL_DIGITAL_4 = 3;
    /* 匹配度：纯数字, 匹配度次之 */
    private static final int LEVEL_DIGITAL_OTHERS = 2;
    /* 匹配度：数字+字母 混合, 匹配度次之 */
    private static final int LEVEL_TEXT = 1;
    /* 匹配度：纯字母, 匹配度最低 */
    private static final int LEVEL_CHARACTER = 0;
    private static final int LEVEL_NONE = -1;

    private static int getMatchLevel(String matchedStr) {
        if (matchedStr.matches("^[0-9]{6}$"))
            return LEVEL_DIGITAL_6;
        if (matchedStr.matches("^[0-9]{4}$"))
            return LEVEL_DIGITAL_4;
        if (matchedStr.matches("^[0-9]*$"))
            return LEVEL_DIGITAL_OTHERS;
        if (matchedStr.matches("^[a-zA-Z]*$"))
            return LEVEL_CHARACTER;
        return LEVEL_TEXT;
    }

    /**
     * 可能的验证码是否靠近关键字；
     * @return 可能的验证码前后30个字符内是否包含验证码关键字，如果包含则返回true；否则返回false
     */
    private static boolean isNearToKeyword(String keyword, String possibleCode, String content) {
        return distanceToKeyword(keyword, possibleCode, content) <= 30;
    }

    /**
     * 计算可能的验证码与关键字的距离
     */
    private static int distanceToKeyword(String keyword, String possibleCode, String content) {
        int keywordIdx = content.indexOf(keyword);
        int possibleCodeIdx = content.indexOf(possibleCode);
        return Math.abs(keywordIdx - possibleCodeIdx);
    }

    /**
     * 候选码是否紧跟在关键字之后，允许中间只有空白、冒号或“为/是”。
     * 例如“验证码为98U4”“验证码：123456”。
     */
    private static boolean isImmediatelyAfterKeyword(String keyword, String possibleCode, String content) {
        int keywordIdx = content.indexOf(keyword);
        if (keywordIdx < 0) {
            return false;
        }
        int start = keywordIdx + keyword.length();
        int codeIdx = content.indexOf(possibleCode, start);
        if (codeIdx < 0) {
            return false;
        }
        String between = content.substring(start, codeIdx).trim().toLowerCase(Locale.ROOT);
        return between.length() <= 6
                && (between.matches("[\\s:：是为]*") || between.equals("is") || between.equals("is:"));
    }

    /**
     * Parse SMS code by custom rules
     *
     * @param context context
     * @param content message body
     * @return the SMS code if matches, otherwise return empty string
     */
    private static String parseByCustomRules(Context context, String content) {
        List<SmsCodeRule> rules = queryAllSmsCodeRules(context);
        String lowerContent = content.toLowerCase(Locale.ROOT);
        for (SmsCodeRule rule : rules) {
            if (Thread.currentThread().isInterrupted()) return "";
            if (rule == null || rule.getCompany() == null || rule.getCodeKeyword() == null
                    || TextUtils.isEmpty(rule.getCodeRegex())) continue;
            if (lowerContent.contains(rule.getCompany().toLowerCase(Locale.ROOT))
                    && lowerContent.contains(rule.getCodeKeyword().toLowerCase(Locale.ROOT))) {
                Pattern pattern = Pattern.compile(rule.getCodeRegex());
                Matcher matcher = pattern.matcher(content);
                if (matcher.find()) {
                    return matcher.group();
                }
            }
        }
        return "";
    }

    private static List<SmsCodeRule> queryAllSmsCodeRules(Context context) {
        List<SmsCodeRule> rules = new ArrayList<>();
        try {
            Uri smsCodeRuleUri = DBProvider.SMS_CODE_RULE_URI;
            ContentResolver resolver = context.getContentResolver();

            final String companyColumn = SmsCodeRuleDao.Properties.Company.columnName;
            final String keywordColumn = SmsCodeRuleDao.Properties.CodeKeyword.columnName;
            final String regexColumn = SmsCodeRuleDao.Properties.CodeRegex.columnName;

            String[] projection = {
                    companyColumn,
                    keywordColumn,
                    regexColumn,
            };

            try (Cursor cursor = resolver.query(smsCodeRuleUri, projection, null, null, null)) {
                if (cursor == null) throw new IllegalStateException("No rule cursor");
                while (cursor.moveToNext()) {
                    SmsCodeRule rule = new SmsCodeRule();
                    rule.setCompany(cursor.getString(cursor.getColumnIndexOrThrow(companyColumn)));
                    rule.setCodeKeyword(cursor.getString(cursor.getColumnIndexOrThrow(keywordColumn)));
                    rule.setCodeRegex(cursor.getString(cursor.getColumnIndexOrThrow(regexColumn)));
                    rules.add(rule);
                }
                XLog.d("Load SmsCode rules succeed by content provider");
            }
        } catch (RuntimeException e) {
            // Never use a partial list or a stale file after the provider denies a read.
            rules.clear();
            XLog.w("Custom rules unavailable (%s)", e.getClass().getSimpleName());
        }
        return rules;
    }

    /**
     * Parse company info from message content if it exists
     *
     * @param content message content
     * @return company info if it exists, otherwise return empty string
     */
    public static String parseCompany(String content) {
        String regex = "((?<=【)(.*?)(?=】))|((?<=\\[)(.*?)(?=\\]))";
        Pattern pattern = Pattern.compile(regex);
        Matcher matcher = pattern.matcher(content);
        List<String> possibleCompanies = new ArrayList<>();
        while (matcher.find()) {
            possibleCompanies.add(matcher.group());
        }
        StringBuilder sb = new StringBuilder();
        boolean needSpace = false; // 是否需要空格分隔
        for (String company : possibleCompanies) {
            if (needSpace) {
                sb.append(' ');
            } else {
                needSpace = true;
            }
            sb.append(company);
        }
        return sb.toString();
    }
}
