package com.linflame.xposedsmscode.core.sms;

import com.linflame.xposedsmscode.data.db.entity.SmsCodeRule;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

/** Shared by incoming messages and the local preview. Never adds rules missing from the snapshot. */
public final class CodeExtractor {
    public static final int MAX_GAP = 30;
    private static final Pattern CHINESE_TEXT = Pattern.compile("[\u4e00-\u9fa5]|。");
    private static final Pattern CONNECTOR = Pattern.compile("(?i)[\\s:：=,，-]*(?:是|为|為|is|为您|为你)?[\\s:：=,，-]*");
    private static final Pattern LABELLED_MIXED = Pattern.compile(
            "(?i)[\\s:：=,，-]{0,6}(?:是|为|為|is)?[\\s:：=,，-]{0,6}"
                    + "(?=[a-z0-9]{0,7}[a-z])(?=[a-z0-9]{0,7}[0-9])[a-z0-9]{4,8}(?![a-z0-9])");
    // Restore a token boundary for compact labels like Code123456. Do not split arbitrary IDs.
    private static final Pattern COMPACT_LABEL = Pattern.compile(
            "(?i)(?:^|(?<=[\\s，。；：、【】]))(code|otp|passcode|kod|код|mã)(?=[0-9])", Pattern.UNICODE_CASE);
    private static final Comparator<SmsCodeRule> ORDER = Comparator
            .comparingInt((SmsCodeRule r) -> RuleDefaults.CUSTOM.equals(r.getKind()) ? 0 : 1)
            .thenComparing(Comparator.comparingInt(SmsCodeRule::getPriority).reversed())
            .thenComparing(SmsCodeRule::getId, Comparator.nullsLast(Comparator.naturalOrder()));

    private CodeExtractor() {}

    public record Match(SmsCodeRule rule, String code) {}

    public enum Reason {
        MISSING_BODY, NO_TRIGGER, INVALID_PATTERN, FORMAT, OVERLAP, NO_DIGITS,
        LINK_OR_HASH, DATE_TIME, AMOUNT, UNIT, OTHER_LABEL, TOO_FAR
    }

    /** Collect the most specific failed check, not a copy of the SMS or its candidate values. */
    public static final class Diagnosis {
        private Reason reason = Reason.NO_TRIGGER;
        private int gap = Integer.MAX_VALUE;
        private int stage;

        public Reason getReason() { return reason; }
        public int getGap() { return reason == Reason.TOO_FAR ? gap : -1; }

        private void note(Reason why, int distance) {
            // Prefer an otherwise eligible candidate over noise like words and amounts. Among
            // equally useful explanations choose the nearest, then keep rule priority order.
            int level = switch (why) {
                case NO_TRIGGER -> 0;
                case INVALID_PATTERN -> 1;
                case FORMAT -> 2;
                case OVERLAP, NO_DIGITS -> 3;
                case LINK_OR_HASH, DATE_TIME, AMOUNT, UNIT, OTHER_LABEL -> 4;
                case TOO_FAR -> 5;
                case MISSING_BODY -> 6;
            };
            if (level > stage || (level == stage && distance < gap)) {
                stage = level;
                reason = why;
                gap = distance;
            }
        }
    }

    public static Match find(List<SmsCodeRule> rules, String content, String globalKeywords) {
        return new RuleSet(rules, globalKeywords).find(content);
    }

    /** One scan, one ordering and one pattern cache. Never retain a message or a Matcher here. */
    public static final class RuleSet {
        private final List<SmsCodeRule> ordered;
        private final String globalKeywords;
        private final Map<String, Pattern> patterns = new HashMap<>();
        private final Map<String, Pattern> triggers = new HashMap<>();

        public RuleSet(List<SmsCodeRule> rules, String globalKeywords) {
            this.globalKeywords = globalKeywords;
            ordered = new ArrayList<>(rules);
            // Remote projections omit IDs but are already ordered by ID, so keep ties stable.
            ordered.sort(ORDER);
        }

        private Pattern trigger(String regex) {
            return triggers.computeIfAbsent(regex, s -> Pattern.compile(s, Pattern.UNICODE_CASE));
        }

        private Pattern code(String regex) {
            return patterns.computeIfAbsent(regex, Pattern::compile);
        }

        public Match find(String content) {
            return match(this, content, null);
        }

        /** Only the history preview asks for diagnostics. Supply a fresh collector per row. */
        public Match inspect(String content, Diagnosis diagnosis) {
            if (content == null || content.isBlank()) {
                diagnosis.note(Reason.MISSING_BODY, 0);
                return null;
            }
            return match(this, content, diagnosis);
        }
    }

    private static Match match(RuleSet rules, String content, Diagnosis diagnosis) {
        if (content == null || content.isEmpty() || rules.ordered.isEmpty()) return null;
        String lower = content.toLowerCase(Locale.ROOT);
        boolean chinese = CHINESE_TEXT.matcher(content).find();
        String text = null;
        CodeCandidateFilter filter = null;
        for (SmsCodeRule rule : rules.ordered) {
            if (Thread.currentThread().isInterrupted()) return null;
            if (!rule.isEnabled()) continue;
            String kind = rule.getKind();
            String keyword = rule.getCodeKeyword();
            String company = rule.getCompany();
            String regex = rule.getCodeRegex();
            if (keyword == null || regex == null || regex.isEmpty()) continue;
            try {
                // Explicit user rules are the escape hatch for unusual codes (including letters only).
                // Keep the original literal filters and return the exact, unmodified first match.
                if (RuleDefaults.CUSTOM.equals(kind)) {
                    if (keyword.isEmpty() || !lower.contains(keyword.toLowerCase(Locale.ROOT))) continue;
                    if (company != null && !lower.contains(company.toLowerCase(Locale.ROOT))) continue;
                    Matcher match = rules.code(regex).matcher(content);
                    if (match.find() && match.end() > match.start()) return new Match(rule, match.group());
                    if (diagnosis != null) diagnosis.note(Reason.FORMAT, 0);
                    continue;
                }
                if (!RuleDefaults.isBuiltIn(kind)) continue;
                if (text == null) text = COMPACT_LABEL.matcher(content).replaceAll("$1 ");
                if (RuleDefaults.usesGlobalKeywords(kind)) {
                    if (chinese != RuleDefaults.CHINESE.equals(kind)) continue;
                    if (keyword.isEmpty()) keyword = rules.globalKeywords;
                }
                if (keyword == null || keyword.isEmpty()) continue;
                if (RuleDefaults.usesBrand(kind) && (company == null || company.isEmpty()
                        || !rules.trigger(company).matcher(content).find())) continue;
                Matcher cues = rules.trigger(keyword).matcher(text);
                if (!nextCue(cues)) continue;
                if (filter == null) filter = new CodeCandidateFilter(text);
                String value = ranked(rules.code(regex).matcher(text), cues, text, filter, diagnosis);
                if (value != null) return new Match(rule, value);
            } catch (PatternSyntaxException ignored) {
                // Invalid legacy rows do not disable later rules.
                if (diagnosis != null) diagnosis.note(Reason.INVALID_PATTERN, 0);
            }
        }
        return null;
    }

    private static boolean nextCue(Matcher cues) {
        while (cues.find()) {
            if (Thread.currentThread().isInterrupted()) return false;
            if (cues.start() != cues.end()) return true;
        }
        return false;
    }

    // Move both matchers forward on the original string. Removing whitespace beforehand joins
    // unrelated amounts, IDs and labels and destroys the positions needed for filtering.
    private static String ranked(Matcher codes, Matcher cues, String content, CodeCandidateFilter filter,
                                 Diagnosis diagnosis) {
        if (diagnosis != null) diagnosis.note(Reason.FORMAT, 0);
        int previousEnd = -1;
        boolean hasNext = true;
        int bestRank = -1;
        String best = null;
        while (codes.find()) {
            if (Thread.currentThread().isInterrupted()) return null;
            int start = codes.start(), end = codes.end();
            if (start == end) continue;
            while (hasNext && cues.end() <= start) {
                previousEnd = cues.end();
                hasNext = nextCue(cues);
            }
            // A keyword such as 'Code' or a brand containing digits is not itself the code.
            if (hasNext && cues.start() < end) {
                // Plain words like "Code" matching the alphanumeric pattern are not candidates.
                if (diagnosis != null && codes.group().chars().anyMatch(Character::isDigit)) {
                    diagnosis.note(Reason.OVERLAP, 0);
                }
                continue;
            }
            int after = previousEnd < 0 ? Integer.MAX_VALUE : start - previousEnd;
            int before = hasNext ? cues.start() - end : Integer.MAX_VALUE;
            // A numeric-only rule must not claim an unrelated number after a clearly labelled
            // mixed code. Let the next enabled rule handle that code instead.
            if (after <= MAX_GAP && after <= before && after >= 4 && LABELLED_MIXED.matcher(content)
                    .region(previousEnd, start).useTransparentBounds(true).lookingAt()) {
                continue;
            }
            int distance = Math.min(before, after);
            if (distance > MAX_GAP && diagnosis == null) continue;
            String raw = codes.group();
            String code = RuleDefaults.SPLIT_NUMBER.matcher(raw).matches() ? raw.replaceAll("[^0-9]", "") : raw;
            Reason rejected = filter.rejection(code, start, end);
            if (rejected != null || distance > MAX_GAP) {
                if (diagnosis != null) diagnosis.note(rejected != null ? rejected : Reason.TOO_FAR, distance);
                continue;
            }
            boolean adjacent = after <= 6 && CONNECTOR.matcher(content).region(previousEnd, start).matches();
            // One distance step must outrank any difference in format; a direct label wins first.
            int rank = ((adjacent ? MAX_GAP + 1 : 0) + MAX_GAP - distance) * 4 + formatRank(code);
            if (rank > bestRank) {
                best = code;
                bestRank = rank;
            }
        }
        return best;
    }

    private static int formatRank(String code) {
        for (int i = 0; i < code.length(); i++) if (!Character.isDigit(code.charAt(i))) return 0;
        return code.length() == 6 ? 3 : code.length() == 4 ? 2 : 1;
    }
}
