package com.linflame.xposedsmscode.core.sms;

import com.linflame.xposedsmscode.core.sms.CodeExtractor.Reason;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Context checks for built-in rules only. Inspired by magisk3171/shared/magisk-smscode-core
 * (8dba4cc9) and the localized units in magisk-smscode-rules (f4c28559). */
final class CodeCandidateFilter {
    private static final Pattern UNIT = Pattern.compile(
            "(?i)\\s*(?:(元|角|分(?!享)|块|塊|(?:usd|cny|rmb|vnd)(?![a-z])|руб|ریال|تومان|ريال|đ)|" +
            "(年|月|日|时|時|点|點|秒|天|小时|小時|(?:mins?|minutes?|secs?|seconds?|hours?)(?![a-z]))|" +
            "号|號|积分|積分|折|%|％|(?:[kmgtp]i?b|bytes?|pts?|points?|credits?)(?![a-z]))", Pattern.UNICODE_CASE);
    private static final Pattern NON_CODE_LABEL = Pattern.compile(
            "(?i)(?:卡号|卡號|尾号|尾號|订单号?|訂單號?|编号|編號|流水号|流水號|金额|金額|余额|餘額|" +
            "电话|電話|客服|详询|詳詢|咨询|諮詢|联系|聯繫|热线|熱線|致电|致電|拨打|撥打|手机号|手機號|" +
            "\\b(?:call|tel\\.?|phone|id|ref\\.?)|(?:order|transaction|reference|invoice)(?:\\s*(?:no\\.?|id))?|" +
            "balance|amount|ending in|有效期|倒计时|倒計時|(?:\\b(?:usd|cny|rmb|vnd))|[$¥￥€£])\\s*[:：#为為是=]?\\s*$");
    private static final Pattern EXCLUDED = Pattern.compile(
            // Explicit links, bare domain paths and SMS Retriever hashes (11 Base64 characters).
            "(?i)((?:https?://|www\\.)[^\\s，。；、！<>]+|(?<![a-z0-9.-])[a-z0-9.-]+\\.[a-z]{2,}/[^\\s，。；、！<>]+" +
            "|(?:^|\\s)[a-z0-9+/]{11}\\s*\\z)" +
            // Reject all parts of a date/time or a decimal, including a leading four-digit year.
            "|(?<![0-9])(?:([0-9]{4}[-/.][0-9]{1,2}[-/.][0-9]{1,2}|[0-9]{1,2}[-/.][0-9]{1,2}[-/.][0-9]{4}" +
            "|[0-9]{1,2}:[0-9]{2}(?::[0-9]{2})?)|[0-9]+[.][0-9]+|[0-9]{1,3}(?:,[0-9]{3})+)(?![0-9])" +
            // Do not turn the middle of a phone number such as 1-800-123-4567 into a grouped OTP.
            "|(?<![0-9])((?:\\+?[0-9]{1,3}[- ])?(?:\\([0-9]{3}\\)|[0-9]{3,4})[- ][0-9]{3,4}[- ][0-9]{4})(?![0-9])");

    private record Span(int start, int end, Reason reason) {}
    private final List<Span> excluded = new ArrayList<>();
    private final String content;

    CodeCandidateFilter(String content) {
        this.content = content;
        Matcher matcher = EXCLUDED.matcher(content);
        while (matcher.find()) {
            Reason reason = matcher.start(1) >= 0 ? Reason.LINK_OR_HASH
                    : matcher.start(2) >= 0 ? Reason.DATE_TIME
                    : matcher.start(3) >= 0 ? Reason.OTHER_LABEL : Reason.AMOUNT;
            excluded.add(new Span(matcher.start(), matcher.end(), reason));
        }
    }

    private static Reason unitReason(Matcher unit) {
        if (unit.start(1) >= 0) return Reason.AMOUNT;
        return unit.start(2) >= 0 ? Reason.DATE_TIME : Reason.UNIT;
    }

    Reason rejection(String code, int start, int end) {
        boolean hasDigit = false;
        for (int i = 0; i < code.length(); i++) {
            if (Character.isDigit(code.charAt(i))) { hasDigit = true; break; }
        }
        if (!hasDigit) return Reason.NO_DIGITS;
        for (Span span : excluded) {
            if (span.start >= end) break;
            if (span.end > start) return span.reason;
        }
        Matcher unit = UNIT.matcher(content).region(end, content.length());
        if (unit.lookingAt()) return unitReason(unit);
        if (NON_CODE_LABEL.matcher(content).region(Math.max(0, start - 32), start).find()) return Reason.OTHER_LABEL;
        // A general alphanumeric match can swallow the unit itself (e.g. 1024MB).
        int digits = 0;
        while (digits < code.length() && Character.isDigit(code.charAt(digits))) digits++;
        if (digits > 0 && digits < code.length()) {
            Matcher suffix = UNIT.matcher(code).region(digits, code.length());
            if (suffix.matches()) return unitReason(suffix);
        }
        return null;
    }
}
