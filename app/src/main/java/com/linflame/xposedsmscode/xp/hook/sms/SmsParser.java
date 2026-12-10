package com.linflame.xposedsmscode.xp.hook.sms;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.text.TextUtils;

import com.linflame.xposedsmscode.BuildConfig;
import com.linflame.xposedsmscode.core.constant.PrefConst;
import com.linflame.xposedsmscode.core.log.XLog;
import com.linflame.xposedsmscode.core.prefs.XSPUtils;
import com.linflame.xposedsmscode.core.sim.SimCardConfigStore;
import com.linflame.xposedsmscode.core.sms.SmsCodeUtils;
import com.linflame.xposedsmscode.core.sms.SmsMessageUtils;
import com.linflame.xposedsmscode.core.util.AppIconRuleStore;
import com.linflame.xposedsmscode.core.util.StringUtils;
import com.linflame.xposedsmscode.data.db.entity.SmsMsg;
import com.linflame.xposedsmscode.feature.store.EntityStoreManager;
import com.linflame.xposedsmscode.feature.store.EntityType;
import com.linflame.xposedsmscode.xp.hook.code.ProcessedSmsStore;

import java.io.File;

/**
 * 纯解析：把一条短信（Intent 或 号码+正文）解析成 SmsMsg，并做去重判断。
 *
 * <p>不调度任何副作用，异常由调用方 {@link SmsParseWorker} 兜底。</p>
 */
public final class SmsParser {

    private SmsParser() {
    }

    public static final class Parsed {
        public final SmsMsg msg;
        public final boolean duplicated;

        Parsed(SmsMsg msg, boolean duplicated) {
            this.msg = msg;
            this.duplicated = duplicated;
        }
    }

    public static Parsed parseIntent(Context pluginContext, Context phoneContext,
                                     Intent intent, SharedPreferences sp) {
        SmsMsg smsMsg = SmsMsg.fromIntent(intent, phoneContext);
        return parse(pluginContext, phoneContext, smsMsg, intent, false, null, 0L, null, null, sp);
    }

    public static Parsed parseParts(Context pluginContext, Context phoneContext,
                                    String sender, String body, long timestampMillis,
                                    Integer subId, Integer simSlot, SharedPreferences sp) {
        SmsMsg smsMsg = SmsMsg.fromParts(sender, body, subId, simSlot);
        return parse(pluginContext, phoneContext, smsMsg, null, true, sender, timestampMillis,
                subId, simSlot, sp);
    }

    private static Parsed parse(Context pluginContext, Context phoneContext, SmsMsg smsMsg,
                                Intent intent, boolean fromParts, String partsSender,
                                long partsTimestamp, Integer partsSubId, Integer partsSimSlot,
                                SharedPreferences sp) {
        final long smsTimestamp;
        if (fromParts) {
            smsTimestamp = partsTimestamp > 0 ? partsTimestamp : System.currentTimeMillis();
            XLog.i("SMS from non-PDU channel: subId=%s, simSlot=%s, timestamp=%s",
                    smsMsg.getSubId(), smsMsg.getSimSlot(), smsTimestamp);
        } else {
            smsTimestamp = SmsMessageUtils.getTimestampMillis(intent);
            XLog.i("SMS routing: subId=%s, simSlot=%s, extras=%s",
                    smsMsg.getSubId(), smsMsg.getSimSlot(),
                    (intent != null && intent.getExtras() != null) ? intent.getExtras().keySet() : "none");
        }

        String sender = smsMsg.getSender();
        String msgBody = smsMsg.getBody();

        // 从“短信自带时间”到“我们拿到它”的间隔：能区分是上游投递慢还是模块处理慢。
        XLog.i("SMS lag: %d ms (from %s, timestamp=%d)",
                System.currentTimeMillis() - smsTimestamp,
                fromParts ? "cloud/provider" : "pdus", smsTimestamp);

        if (BuildConfig.DEBUG) {
            XLog.d("Sender: %s", sender);
            XLog.d("Body: %s", msgBody);
        } else {
            XLog.d("Sender: %s", StringUtils.escape(sender));
            XLog.d("Body: %s", StringUtils.escape(msgBody));
        }

        if (TextUtils.isEmpty(sender) || TextUtils.isEmpty(msgBody)) {
            return null;
        }

        Context ctx = (pluginContext != null) ? pluginContext : phoneContext;
        String smsCode = SmsCodeUtils.parseSmsCodeIfExists(ctx, msgBody, sp);
        if (TextUtils.isEmpty(smsCode)) { // isn't code message
            return null;
        }

        smsMsg.setSmsCode(smsCode);
        String parsedCompany = SmsCodeUtils.parseCompany(msgBody);
        smsMsg.setCompany(parsedCompany);
        AppIconRuleStore.Rule iconRule = AppIconRuleStore.find(sp, parsedCompany);
        if (iconRule != null) {
            if (!TextUtils.isEmpty(iconRule.label)) {
                smsMsg.setCompany(iconRule.label);
            }
            smsMsg.setIconPackage(iconRule.packageName);
        }
        long timestamp = System.currentTimeMillis();
        smsMsg.setDate(timestamp);

        // 原始 PDU 时间在 raw 表重放时保持不变，用它与发送方、正文、验证码组成指纹。
        // SIM 号码：以「卡」（ICCID）为身份，而不是卡槽。
        Integer simSlot = smsMsg.getSimSlot();
        int subIdForSim = smsMsg.getSubId() != null ? smsMsg.getSubId() : -1;
        String iccId = SimCardConfigStore.iccIdForSubId(phoneContext, subIdForSim);
        if (TextUtils.isEmpty(iccId) && simSlot != null && simSlot >= 0) {
            iccId = SimCardConfigStore.iccIdForSlot(phoneContext, simSlot);
        }
        SimCardConfigStore.Config simConfig = SimCardConfigStore.configForIccId(sp, iccId);
        if (simConfig != null && simConfig.hasNumber()) {
            smsMsg.setSimNumber(simConfig.fullNumber());
        } else if (simSlot != null && simSlot >= 0) {
            // 旧行为兜底：没有按卡配置时按卡槽读
            String prefixKey = simSlot == 0 ? PrefConst.KEY_SIM_SLOT1_PREFIX : PrefConst.KEY_SIM_SLOT2_PREFIX;
            String numberKey = simSlot == 0 ? PrefConst.KEY_SIM_SLOT1_NUMBER : PrefConst.KEY_SIM_SLOT2_NUMBER;
            String prefix = sp.getString(prefixKey, "");
            String number = sp.getString(numberKey, "");
            if (!TextUtils.isEmpty(number)) {
                smsMsg.setSimNumber(prefix + number);
            }
        }

        int subId = smsMsg.getSubId() != null ? smsMsg.getSubId() : -1;
        String fingerprint = ProcessedSmsStore.fingerprint(sender, smsTimestamp, msgBody, smsCode, subId);
        boolean alreadyProcessed = !ProcessedSmsStore.markIfNew(phoneContext, fingerprint, smsTimestamp);

        boolean duplicated = alreadyProcessed;
        if (alreadyProcessed) {
            XLog.i("Duplicated message skipped by persistent fingerprint");
        } else {
            SmsMsg prevSmsMsg = EntityStoreManager.loadEntityFromFile(
                    phoneStoreDir(phoneContext), EntityType.PREV_SMS_MSG, SmsMsg.class);
            boolean prefDedup = XSPUtils.deduplicateSms(sp);
            if (prevSmsMsg != null) {
                long delta = Math.abs(timestamp - prevSmsMsg.getDate());
                boolean sameBody = msgBody.equals(prevSmsMsg.getBody());
                boolean sameSender = sender.equals(prevSmsMsg.getSender());

                if (prefDedup && delta <= 15000
                        && ((sameSender && smsCode.equals(prevSmsMsg.getSmsCode())) || sameBody)) {
                    duplicated = true;
                    XLog.i("Duplicated message, ignore");
                } else if (delta <= 10000 && sameBody && !sameSender) {
                    // 同一条短信被厂商云通道与电话通道各投递一次时，两边给的号码可能不同，
                    // 持久化指纹（含 sender）对不上，这里按正文相同判重，避免记录/通知两次。
                    duplicated = true;
                    XLog.i("Duplicated across channels (same body, different sender), ignore");
                } else if (delta <= 15000 && !TextUtils.isEmpty(smsCode)
                        && smsCode.equals(prevSmsMsg.getSmsCode())) {
                    // 同一个验证码同时走了短信通道和 OPPO 服务号通道：服务号那边是系统提取后的
                    // 文本（"验证码：3089，请勿泄露，点击查看详情…"），正文对不上，只能按
                    // 验证码 + 时间窗判重，避免记录/自动输入两次。
                    duplicated = true;
                    XLog.i("Duplicated across channels (same code), ignore");
                }
            }
            // 无论是否开启过滤重复，都要记住上一条，跨通道判重才有依据
            EntityStoreManager.storeEntityToFile(phoneStoreDir(phoneContext), EntityType.PREV_SMS_MSG, smsMsg);
        }

        return new Parsed(smsMsg, duplicated);
    }

    /**
     * 电话进程自己可写的目录。模块 App 的外部目录（/sdcard/Android/data/...）
     * 对 uid 1001 不可写，旧实现每次都会抛 ENOENT，导致“上一条短信”记不下来、
     * 跨通道判重失效。
     */
    private static File phoneStoreDir(Context phoneContext) {
        File dir = new File(phoneContext.getFilesDir(), "xsmscode");
        if (!dir.exists()) {
            //noinspection ResultOfMethodCallIgnored
            dir.mkdirs();
        }
        return dir;
    }
}
