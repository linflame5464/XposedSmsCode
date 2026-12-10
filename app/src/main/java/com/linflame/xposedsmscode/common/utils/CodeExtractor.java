package com.linflame.xposedsmscode.common.utils;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 纯 Java 的验证码文本提取逻辑，不依赖 Android，方便单元测试。
 *
 * <p>行为与原 {@code SmsCodeUtils} 中的私有实现保持一致；{@code SmsCodeUtils} 改为委托到这里。</p>
 */
public final class CodeExtractor {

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
        Pattern pattern = Pattern.compile("(?<![0-9A-Za-z])[0-9]{4,8}(?![0-9A-Za-z])");
        Matcher matcher = pattern.matcher(content);
        List<String> candidates = new ArrayList<>();
        while (matcher.find()) candidates.add(matcher.group());
        if (candidates.isEmpty()) return "";
        for (String candidate : candidates) {
            if (candidate.length() == 6) return candidate;
        }
        return candidates.get(0);
    }
}
