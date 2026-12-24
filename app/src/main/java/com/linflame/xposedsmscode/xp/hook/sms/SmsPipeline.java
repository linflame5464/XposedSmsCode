package com.linflame.xposedsmscode.xp.hook.sms;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;

import com.linflame.xposedsmscode.BuildConfig;
import com.linflame.xposedsmscode.core.log.SmsTrace;
import com.linflame.xposedsmscode.core.log.SmsTrace.Result;
import com.linflame.xposedsmscode.core.log.SmsTrace.Step;
import com.linflame.xposedsmscode.core.log.XLog;
import com.linflame.xposedsmscode.core.prefs.PrefBridge;
import com.linflame.xposedsmscode.core.prefs.XSPUtils;
import com.linflame.xposedsmscode.core.sms.SmsRoutingUtils;
import com.linflame.xposedsmscode.data.db.entity.SmsMsg;
import com.linflame.xposedsmscode.xp.hook.code.ParseResult;
import com.linflame.xposedsmscode.xp.hook.code.ProcessedSmsStore;
import com.linflame.xposedsmscode.xp.hook.code.SmsRawTableCleaner;

import java.lang.reflect.Method;
import java.util.EnumMap;
import java.util.concurrent.TimeoutException;

/** One admission, timeout, commit and failure policy for all existing sources. */
public final class SmsPipeline {
    private static final long PARSE_TIMEOUT_MS = 3_000L;
    private static final SmsReceiptWindow RECENT = new SmsReceiptWindow();
    private static final EnumMap<SmsEnvelope.Source, SmsCircuit> CIRCUITS = new EnumMap<>(SmsEnvelope.Source.class);
    static {
        for (SmsEnvelope.Source source : SmsEnvelope.Source.values()) CIRCUITS.put(source, new SmsCircuit());
    }

    private SmsPipeline() {}

    public record Delivery(Object handler, Object receiver, int completeEvent) {}

    public static ParseResult process(Context plugin, Context phone, SmsEnvelope input,
                                      SharedPreferences prefs, Delivery delivery) {
        if (phone == null || input == null) return ParseResult.SKIPPED;
        SmsCircuit circuit = CIRCUITS.get(input.getSource());
        SmsTrace trace = new SmsTrace(switch (input.getSource()) {
            case INTENT -> SmsTrace.Source.SMS;
            case PARTS -> SmsTrace.Source.PROVIDER;
            case MMS -> SmsTrace.Source.SERVICE;
        }, task -> SmsExecutors.maintenance(task, 0));
        if (!circuit.allows(SystemClock.elapsedRealtime())) {
            trace.mark(Step.CIRCUIT, Result.COOLDOWN);
            trace.publish();
            return ParseResult.SKIPPED;
        }
        ParseResult result;
        try {
            if (!SmsRouter.shouldProcess(input, prefs)) return ParseResult.SKIPPED;
            if (input.getSource() == SmsEnvelope.Source.INTENT) {
                if (delivery == null) return ParseResult.SKIPPED;
                SmsRoutingUtils.enrichFromHandler(input.getIntent(), delivery.handler());
            }
            XLog.setLogLevel(XSPUtils.isVerboseLogMode(prefs) ? Log.VERBOSE : BuildConfig.LOG_LEVEL);
            SmsParser.Parsed parsed = SmsParseWorker.await(SmsExecutors.PARSERS,
                    () -> SmsParser.parse(phone, input, prefs), PARSE_TIMEOUT_MS);
            trace.mark(Step.PARSE, parsed == null ? Result.NO_MATCH : Result.MATCH);
            if (parsed == null) {
                if (input.getSource() != SmsEnvelope.Source.MMS) trace.mark(Step.DELIVERY, Result.PASS);
                result = ParseResult.NO_CODE;
            } else {
                result = commit(plugin, phone, input.getSource(), prefs, parsed, delivery, trace);
            }
        } catch (Throwable error) {
            if (error instanceof TimeoutException) trace.mark(Step.PARSE, Result.TIMEOUT);
            trace.mark(Step.DELIVERY, Result.FAIL_OPEN);
            XLog.d("SMS processing failed; delivering normally (%s)", error.getClass().getSimpleName());
            result = ParseResult.FAILED;
        }
        if (circuit.record(result, SystemClock.elapsedRealtime())) {
            trace.mark(Step.CIRCUIT, Result.BYPASS);
        }
        trace.publish();
        return result;
    }

    private static ParseResult commit(Context plugin, Context phone, SmsEnvelope.Source source,
                                      SharedPreferences prefs, SmsParser.Parsed parsed, Delivery delivery,
                                      SmsTrace trace)
            throws ReflectiveOperationException {
        SmsMsg message = parsed.message();
        if (PrefBridge.latest(prefs) != prefs) {
            trace.mark(Step.DELIVERY, Result.CHANGED);
            return ParseResult.SKIPPED;
        }
        boolean block = source != SmsEnvelope.Source.MMS && XSPUtils.blockSmsEnabled(prefs);
        Integer sub = message.getSubId();
        Integer slot = message.getSimSlot();
        int route = sub != null && sub >= 0 && sub != Integer.MAX_VALUE ? sub
                : slot != null && slot >= 0 && slot < 16 ? -2 - slot : -1;
        String fingerprint = ProcessedSmsStore.fingerprint(message.getSender(), parsed.originalTime(),
                message.getBody(), message.getSmsCode(), route);
        // Never retry blocking on a second channel after an earlier normal delivery.
        synchronized (RECENT) {
            if (ProcessedSmsStore.contains(phone, fingerprint)) {
                trace.mark(Step.DEDUP, Result.REPLAY);
                return ParseResult.HANDLED;
            }
            SmsReceiptWindow.Result receipt = RECENT.admit(SystemClock.elapsedRealtime(), source, sub, slot,
                    message.getSender(), message.getBody(), message.getSmsCode(), XSPUtils.deduplicateSms(prefs),
                    () -> MessageSink.dispatch(plugin, phone, message, prefs, SmsExecutors.ACTIONS,
                            new Handler(Looper.getMainLooper()), source == SmsEnvelope.Source.INTENT, trace));
            if (receipt == SmsReceiptWindow.Result.REJECTED) {
                trace.mark(Step.DELIVERY, Result.REJECTED);
                return ParseResult.FAILED;
            }
            if (receipt == SmsReceiptWindow.Result.DUPLICATE) {
                trace.mark(Step.DEDUP, Result.RECENT);
                return ParseResult.HANDLED;
            }
            ProcessedSmsStore.remember(fingerprint);
        }
        if (!block) {
            trace.mark(Step.DELIVERY, source == SmsEnvelope.Source.MMS ? Result.FORWARDED : Result.PASS);
            return ParseResult.HANDLED;
        }
        if (source == SmsEnvelope.Source.INTENT) {
            // A missing receiver or ambiguous selector must leave the system delivery intact.
            if (delivery == null || delivery.receiver() == null) {
                trace.mark(Step.DELIVERY, Result.UNCONFIRMED);
                return ParseResult.HANDLED;
            }
            Method complete = delivery.handler().getClass().getMethod("sendMessage", int.class);
            if (!SmsRawTableCleaner.purgeBlockedSms(phone, delivery.receiver())) {
                trace.mark(Step.DELIVERY, Result.UNCONFIRMED);
                return ParseResult.HANDLED;
            }
            complete.invoke(delivery.handler(), delivery.completeEvent());
        }
        trace.mark(Step.DELIVERY, Result.BLOCK);
        return ParseResult.BLOCK;
    }
}
