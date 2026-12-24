package com.linflame.xposedsmscode.core.sms;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** 与 Android 无关的验证码关键字匹配与兜底提取。 */
public final class CodeExtractor {
    private static final Pattern FALLBACK_CODE = Pattern.compile("(?<![0-9A-Za-z])[0-9]{4,8}(?![0-9A-Za-z])");

    private CodeExtractor() {
    }

    /**
     * 解析关键字正则，返回第一个匹配，未匹配返回空字符串。
     */
    public static String parseKeyword(String keywordsRegex, String content) {
        if (keywordsRegex == null || content == null) return "";
        Pattern pattern = Pattern.compile(keywordsRegex);
        Matcher matcher = pattern.matcher(content);
        if (matcher.find()) {
            return matcher.group();
        }
        return "";
    }

    /**
     * 某些银行/海外短信没有使用默认关键字，只给出 “Your verification code: 123456”
     * 或类似描述。仅在正文明确是验证码场景时做一次兜底提取。
     */
    public static String fallback(String content) {
        if (content == null || content.isEmpty()) return "";
        String lower = content.toLowerCase(Locale.ROOT);
        if (!(lower.contains("verification")
                || lower.contains("verify")
                || lower.contains("passcode")
                || lower.contains("one-time")
                || lower.contains("otp")
                || lower.contains("验证")
                || lower.contains("校验"))) {
            return "";
        }
        Matcher matcher = FALLBACK_CODE.matcher(content);
        String first = "";
        while (matcher.find()) {
            if (matcher.end() - matcher.start() == 6) return matcher.group();
            if (first.isEmpty()) first = matcher.group();
        }
        return first;
    }
}
