package com.linflame.xposedsmscode.core.sms;

import com.linflame.xposedsmscode.data.db.entity.SmsCodeRule;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

/** Offline catalog for setup, migration and explicit restore. Never injected at parse time.
 * Coverage adapted from magisk3171/shared/magisk-smscode-rules (f4c28559, GPLv3); see README.
 */
public final class RuleDefaults {
    public static final String CUSTOM = "custom";
    public static final String CHINESE = "chinese";
    public static final String INTERNATIONAL = "international";
    public static final String FALLBACK = "fallback";
    public static final String BANK = "bank";
    public static final String CARRIER = "carrier";
    public static final String PORTAL = "portal";
    public static final String MAIL = "mail";
    public static final String MULTILINGUAL = "multilingual";
    public static final int MAX_PRIORITY = 999;
    public static final int CUSTOM_PRIORITY = 100;
    /** Removed built-in kind, kept only for database and backup migration. */
    public static final String LEGACY_WHATSAPP = "whatsapp";
    public static final String MULTILINGUAL_KEYWORD =
            "(?i)(?<!\\p{L})(?:код|пароль|kod|mã|código|رمز|كود|کد|پویا)(?!\\p{L})";
    public static final String LEGACY_MULTILINGUAL_KEYWORD =
            "(?i)(?<!\\p{L})(?:код|пароль|kod|mã|رمز|كود|کد|پویا)(?!\\p{L})";

    private RuleDefaults() {}

    // Keep spaces inside a code, not between unrelated words or lines. Filter units against
    // the original text before removing separators from the chosen token.
    private static final String SPACE = "[ \\u00A0\\u202F]";
    private static final String SPLIT_SIX = "[0-9]{3}[- \\u00A0\\u202F\\u2010\\u2011][0-9]{3}"
            + "|(?:[0-9]{2}" + SPACE + "){2}[0-9]{2}";
    private static final String SPACED = "[0-9](?:" + SPACE + "+[0-9]){3,7}";
    static final Pattern SPLIT_NUMBER = Pattern.compile(SPLIT_SIX + "|" + SPACED);
    private static final String ALNUM = token("[A-Za-z0-9]{4,8}");
    private static final String DIGITS = token("[0-9]{4,8}");

    private static String token(String contiguous) {
        return "(?<![A-Za-z0-9])(?:" + SPLIT_SIX + "|" + SPACED + "|" + contiguous + ")(?![A-Za-z0-9])";
    }

    private record Definition(String kind, int priority, String brand, String keyword, String code) {
        SmsCodeRule newRule() {
            SmsCodeRule rule = new SmsCodeRule(brand, keyword, code);
            rule.setKind(kind);
            rule.setPriority(priority);
            return rule;
        }
    }

    // Stable kinds, not localized names or display order, identify a built-in across upgrades.
    // The catalog is separate from the mutable database snapshots used by the editor and parser.
    private static final List<Definition> CATALOG = List.of(
            new Definition(BANK, 160, "工商银行|工商銀行|汇丰银行|滙豐銀行|匯豐銀行|(?i)HSBC|ICBC",
                    "验证密码|驗證密碼|验证码|驗證碼|动态口令|動態口令|(?i)verification code|OTP", DIGITS),
            new Definition(CARRIER, 150, "中国移动|中國移動|移动云盘|移動雲盤",
                    "领奖验证码|領獎驗證碼|验证密码|驗證密碼|验证码|驗證碼", DIGITS),
            new Definition(PORTAL, 140, "(?i)SDP\\s*统一门户|SDP\\s*統一門戶",
                    "登录验证码|登入驗證碼|登錄驗證碼", DIGITS),
            new Definition(MAIL, 130, "(?i)\\b(?:Gmail|Email|Google Voice)\\b",
                    "(?i)verification code|验证码|驗證碼|one[- ]time (?:password|code)|OTP", token("[A-Za-z0-9]{4,10}")),
            new Definition(MULTILINGUAL, 80, "", MULTILINGUAL_KEYWORD, ALNUM),
            new Definition(CHINESE, 50, "", "", ALNUM),
            new Definition(INTERNATIONAL, 50, "", "", ALNUM),
            new Definition(FALLBACK, 10, "", "(?i)verification|verify|passcode|one[- ]time(?=\\s*(?:[:：]|password|code|pin))|(?<![a-z])otp(?![a-z])|验证|校验|驗證|校驗", DIGITS)
    );

    public static List<SmsCodeRule> create() {
        List<SmsCodeRule> rules = new ArrayList<>(CATALOG.size());
        for (Definition definition : CATALOG) rules.add(definition.newRule());
        return rules;
    }

    /** Exact schema-15 seeds: compare before replacing patterns so user edits survive migration. */
    public static List<SmsCodeRule> legacyDefaults() {
        return List.of(
                new Definition(CHINESE, 50, "", "", "(?<![a-zA-Z0-9])[a-zA-Z0-9]{4,8}(?![a-zA-Z0-9])").newRule(),
                new Definition(INTERNATIONAL, 50, "", "", "(?<![0-9])[0-9]{4,8}(?![0-9])").newRule(),
                new Definition(FALLBACK, 10, "", "(?i)verification|verify|passcode|one-time|otp|验证|校验",
                        "(?<![0-9A-Za-z])[0-9]{4,8}(?![0-9A-Za-z])").newRule());
    }

    private static Definition definition(String kind) {
        for (Definition definition : CATALOG) if (definition.kind.equals(kind)) return definition;
        return null;
    }

    public static int defaultPriority(String kind) {
        Definition definition = definition(kind);
        return definition != null ? definition.priority : CUSTOM_PRIORITY;
    }

    public static boolean isBuiltIn(String kind) {
        return definition(kind) != null;
    }

    public static boolean usesBrand(String kind) {
        Definition definition = definition(kind);
        return definition != null && !definition.brand.isEmpty();
    }

    public static boolean usesGlobalKeywords(String kind) {
        return CHINESE.equals(kind) || INTERNATIONAL.equals(kind);
    }

    public static boolean isValid(SmsCodeRule rule) {
        String kind = rule.getKind();
        String keyword = rule.getCodeKeyword();
        String regex = rule.getCodeRegex();
        if (rule.getPriority() < 0 || rule.getPriority() > MAX_PRIORITY) return false;
        if (keyword == null || regex == null || regex.trim().isEmpty()) return false;
        if (keyword.trim().isEmpty() && !(usesGlobalKeywords(kind) && keyword.isEmpty())) return false;
        try {
            if (!CUSTOM.equals(kind)) {
                if (!isBuiltIn(kind)) return false;
                String brand = rule.getCompany() == null ? "" : rule.getCompany();
                if (usesBrand(kind)) {
                    if (brand.trim().isEmpty() || Pattern.compile(brand).matcher("").find()) return false;
                } else if (!brand.isEmpty()) return false;
                if (!keyword.isEmpty() && Pattern.compile(keyword).matcher("").find()) return false;
            }
            return !Pattern.compile(regex).matcher("").find();
        } catch (PatternSyntaxException invalid) {
            return false;
        }
    }
}
