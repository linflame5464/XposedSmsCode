package com.linflame.xposedsmscode.core.log;

import androidx.annotation.StringRes;

import com.linflame.xposedsmscode.R;
import com.linflame.xposedsmscode.core.log.SmsTrace.Mark;
import com.linflame.xposedsmscode.core.log.SmsTrace.Result;
import com.linflame.xposedsmscode.core.log.SmsTrace.Source;
import com.linflame.xposedsmscode.core.log.SmsTrace.Step;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** App-side formatting, after Binder transfer. Never infer an association from nearby timestamps. */
final class LogReport {
    private static final Pattern LINE = Pattern.compile(
            "(\\d\\d-\\d\\d \\d\\d:\\d\\d:\\d\\d\\.\\d{3}) ([VDIWE]) (.+)");
    private static final Pattern TOKEN = Pattern.compile("[0-9a-f]{1,16}");

    private LogReport() {}

    /** Supplied by the current settings screen, never cached across language changes. */
    @FunctionalInterface
    interface Text {
        String get(@StringRes int id);

        default String format(@StringRes int id, Object... args) {
            return String.format(Locale.ROOT, get(id), args);
        }
    }

    private record Attempt(long started, String time, Source source, EnumMap<Step, Mark> steps) {
        boolean has(Result result) {
            return steps.values().stream().anyMatch(mark -> mark.result() == result);
        }

        boolean warning() {
            return steps.values().stream().anyMatch(mark -> mark.result().warning);
        }

        void appendTo(StringBuilder out, int index, Text text) {
            out.append('\n').append(time).append("  #").append(index).append(" · ").append(text.get(label(source)));
            if (warning()) out.append("  [").append(text.get(R.string.log_report_warning)).append(']');
            if (has(Result.PENDING)) out.append("  [").append(text.get(R.string.log_report_pending)).append(']');
            out.append('\n');
            steps.entrySet().stream().sorted(Comparator.comparingLong(e -> e.getValue().ms()))
                    .forEach(entry -> {
                        Mark mark = entry.getValue();
                        String offset = "+" + mark.ms();
                        out.append("  ").append(" ".repeat(Math.max(0, 5 - offset.length())))
                                .append(offset).append(" ms  ").append(text.format(R.string.log_report_step,
                                        text.get(label(entry.getKey())), text.get(label(mark.result())))).append('\n');
                    });
        }
    }

    static String render(String raw, Text text) {
        if (raw.isBlank()) return "";
        Map<String, Attempt> attempts = new LinkedHashMap<>();
        List<String> runtime = new ArrayList<>();
        boolean omitted = false;
        boolean cut = raw.startsWith(XLog.TRUNCATED);
        for (String line : (cut ? raw.substring(XLog.TRUNCATED.length()) : raw).split("\n")) {
            Matcher match = LINE.matcher(line);
            if (!match.matches()) {
                omitted = true;
                continue;
            }
            String time = match.group(1), message = match.group(3);
            if (message.startsWith(SmsTrace.PREFIX)) {
                if (!accept(attempts, time, message.substring(SmsTrace.PREFIX.length()))) omitted = true;
            } else {
                String event = runtimeEvent(message, text);
                if (event == null) omitted = true;
                else runtime.add(time + "  [" + match.group(2) + "] " + event);
            }
        }

        int duplicates = 0, unmatched = 0, warnings = 0, matched = 0;
        for (Attempt attempt : attempts.values()) {
            if (attempt.has(Result.RECENT) || attempt.has(Result.REPLAY)) duplicates++;
            else if (attempt.has(Result.MATCH)) matched++;
            if (attempt.has(Result.NO_MATCH)) unmatched++;
            if (attempt.warning()) warnings++;
        }
        StringBuilder out = new StringBuilder(text.get(R.string.log_report_title)).append('\n');
        // XLog.TRUNCATED is a protocol marker, including for hooks loaded before the upgrade.
        if (cut) out.append(text.get(R.string.log_report_truncated)).append('\n');
        if (omitted) out.append(text.get(R.string.log_report_omitted)).append('\n');
        if (!attempts.isEmpty()) {
            out.append(text.format(R.string.log_report_summary, attempts.size(), matched, duplicates,
                    unmatched, warnings)).append('\n');
            List<Attempt> ordered = new ArrayList<>(attempts.values());
            ordered.sort(Comparator.comparingLong(Attempt::started));
            int index = 0;
            for (Attempt attempt : ordered) attempt.appendTo(out, ++index, text);
        }
        if (!runtime.isEmpty()) {
            out.append('\n').append(text.get(R.string.log_report_runtime)).append('\n');
            for (String event : runtime) out.append(event).append('\n');
        }
        return out.toString();
    }

    private static boolean accept(Map<String, Attempt> attempts, String time, String snapshot) {
        String[] items = snapshot.split(" ", Step.values().length + 4);
        if (items.length < 4 || items.length > Step.values().length + 3 || !TOKEN.matcher(items[0]).matches()) {
            return false;
        }
        try {
            long started = Long.parseLong(items[1]);
            Source source = Source.valueOf(items[2]);
            EnumMap<Step, Mark> steps = new EnumMap<>(Step.class);
            for (int i = 3; i < items.length; i++) {
                String[] parts = items[i].split(":", 3);
                if (parts.length != 3) return false;
                long ms = Long.parseLong(parts[2]);
                if (ms < 0 || ms > Integer.MAX_VALUE) return false;
                Mark mark = new Mark(Result.valueOf(parts[1]), ms);
                if (steps.put(Step.valueOf(parts[0]), mark) != null) return false;
            }
            // Replace the earlier snapshot in place, even across a rotation or an intervening attempt.
            attempts.put(items[0] + ":" + started, new Attempt(started, time, source, steps));
            return true;
        } catch (IllegalArgumentException invalid) {
            return false;
        }
    }

    // Explicit resource references keep the release shrinker and compiler aware of every label.
    @StringRes private static int label(Source source) {
        return switch (source) {
            case SMS -> R.string.log_source_sms;
            case PROVIDER -> R.string.log_source_provider;
            case SERVICE -> R.string.log_source_service;
        };
    }

    @StringRes private static int label(Step step) {
        return switch (step) {
            case PARSE -> R.string.log_step_parse;
            case DEDUP -> R.string.log_step_dedup;
            case DELIVERY -> R.string.log_step_delivery;
            case COPY -> R.string.log_step_copy;
            case TOAST -> R.string.log_step_toast;
            case NOTIFY -> R.string.log_step_notify;
            case RECORD -> R.string.log_step_record;
            case INPUT -> R.string.log_step_input;
            case INBOX -> R.string.log_step_inbox;
            case CLEANUP -> R.string.log_step_cleanup;
            case CIRCUIT -> R.string.log_step_circuit;
        };
    }

    @StringRes private static int label(Result result) {
        return switch (result) {
            case MATCH -> R.string.log_result_match;
            case NO_MATCH -> R.string.log_result_no_match;
            case TIMEOUT -> R.string.log_result_timeout;
            case PASS -> R.string.log_result_pass;
            case BLOCK -> R.string.log_result_block;
            case FORWARDED -> R.string.log_result_forwarded;
            case REPLAY -> R.string.log_result_replay;
            case RECENT -> R.string.log_result_recent;
            case CHANGED -> R.string.log_result_changed;
            case UNCONFIRMED -> R.string.log_result_unconfirmed;
            case BYPASS -> R.string.log_result_bypass;
            case COOLDOWN -> R.string.log_result_cooldown;
            case REJECTED -> R.string.log_result_rejected;
            case FAIL_OPEN -> R.string.log_result_fail_open;
            case PENDING -> R.string.log_result_pending;
            case DISABLED -> R.string.log_result_disabled;
            case SKIPPED -> R.string.log_result_skipped;
            case FAILED -> R.string.log_result_failed;
            case DENIED -> R.string.log_result_denied;
            case UNAVAILABLE -> R.string.log_result_unavailable;
            case COPIED -> R.string.log_result_copied;
            case REQUESTED -> R.string.log_result_requested;
            case INPUT_REQUESTED -> R.string.log_result_input_requested;
            case LOCKED -> R.string.log_result_locked;
            case EXCLUDED -> R.string.log_result_excluded;
            case UNKNOWN_APP -> R.string.log_result_unknown_app;
            case CHECK_FAILED -> R.string.log_result_check_failed;
            case APP -> R.string.log_result_app;
            case PHONE -> R.string.log_result_phone;
            case FALLBACK -> R.string.log_result_fallback;
            case DUPLICATE -> R.string.log_result_duplicate;
            case SAVED -> R.string.log_result_saved;
            case DEFERRED -> R.string.log_result_deferred;
            case NOT_SAVED -> R.string.log_result_not_saved;
            case UNKNOWN_WRITE -> R.string.log_result_unknown_write;
            case NO_ROW -> R.string.log_result_no_row;
            case READ -> R.string.log_result_read;
            case DELETED -> R.string.log_result_deleted;
            case READ_DELETED -> R.string.log_result_read_deleted;
            case DELETE_FAILED -> R.string.log_result_delete_failed;
        };
    }

    private static String runtimeEvent(String raw, Text text) {
        // Earlier logs may contain multi-line message bodies. Even a forged prefix must not
        // turn arbitrary text into a trusted event. Display only fixed labels and known causes.
        boolean current = raw.startsWith(XLog.RUNTIME);
        String message = current ? raw.substring(XLog.RUNTIME.length()) : raw;
        int suffix = message.lastIndexOf(" (");
        String name = suffix < 0 ? message : message.substring(0, suffix);
        @StringRes int id = switch (name) {
            case "Failed to load preferences from DBProvider" -> R.string.log_event_prefs_error;
            case "Legacy module preferences unavailable" -> R.string.log_event_cache_error;
            case "No preferences available; leaving delivery untouched" -> R.string.log_event_prefs_missing;
            case "Custom rules unavailable" -> R.string.log_event_rules_error;
            case "Load SmsCode rules succeed by content provider" -> R.string.log_event_rules_loaded;
            case "Replay history unavailable; retaining in-memory receipts only" -> R.string.log_event_history_error;
            case "Cannot persist replay receipts; keeping previous file" -> R.string.log_event_history_write_error;
            case "Cannot inspect delivery; allowing original", "SMS processing failed; delivering normally" -> R.string.log_result_fail_open;
            case "Current delivery not confirmed; keeping normal delivery" -> R.string.log_result_unconfirmed;
            case "Ignoring invalid provider routing metadata" -> R.string.log_event_route_error;
            case "Failed to post notification" -> R.string.log_event_post_error;
            case "Delegate notification failed" -> R.string.log_event_delegate_error;
            case "Copy receiver registration failed" -> R.string.log_event_receiver_error;
            case "Notification click failed" -> R.string.log_event_click_error;
            case "Create notification channel failed" -> R.string.log_event_channel_error;
            case "[mms] adapter warning" -> R.string.log_event_adapter_warning;
            case "[mms] adapter event" -> R.string.log_event_adapter;
            case "Copy failed, clipboard manager is null" -> R.string.log_event_clipboard_error;
            case "Copy to clipboard succeed" -> R.string.log_result_copied;
            case "Code record saved by provider" -> R.string.log_result_saved;
            case "Auto input code succeed" -> R.string.log_event_input_requested;
            case "Auto input failed" -> R.string.log_event_input_error;
            case "Checking input blocklist failed" -> R.string.log_event_check_error;
            case "SMS_DELIVER received, parsing", "dispatchIntent hook: SMS_DELIVER entered" -> R.string.log_event_received;
            case "SmsParseWorker result: code parsed" -> R.string.log_result_match;
            case "SmsParseWorker result: no code" -> R.string.log_result_no_match;
            case "SMS message blocked by XposedSmsCode" -> R.string.log_result_block;
            default -> 0;
        };
        if (id == 0) return null;
        String cause = suffix < 0 ? "" : switch (message.substring(suffix)) {
            case " (IllegalArgumentException)", " (IllegalStateException)", " (SecurityException)",
                 " (TimeoutException)", " (RejectedExecutionException)", " (SQLiteException)",
                 " (RemoteException)", " (DeadObjectException)", " (NullPointerException)" -> message.substring(suffix);
            default -> "";
        };
        String event = text.get(id) + cause;
        return current ? event : text.format(R.string.log_report_legacy, event);
    }
}
