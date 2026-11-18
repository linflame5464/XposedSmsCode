package com.linflame.xposedsmscode.xp;

import android.app.NotificationManager;
import android.content.BroadcastReceiver;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Binder;
import android.os.Build;
import android.provider.Telephony;
import android.telephony.SmsMessage;
import android.text.TextUtils;
import android.util.Log;

import androidx.annotation.NonNull;

import com.linflame.xposedsmscode.BuildConfig;
import com.linflame.xposedsmscode.R;
import com.linflame.xposedsmscode.common.constant.NotificationConst;
import com.linflame.xposedsmscode.common.utils.ModuleUtils;
import com.linflame.xposedsmscode.common.utils.NotificationUtils;
import com.linflame.xposedsmscode.common.utils.XLog;
import com.linflame.xposedsmscode.common.utils.XSPUtils;
import com.linflame.xposedsmscode.xp.hook.code.CodeWorker;
import com.linflame.xposedsmscode.xp.hook.code.CopyCodeReceiver;
import com.linflame.xposedsmscode.xp.hook.code.ParseResult;
import com.linflame.xposedsmscode.xp.hook.code.SmsRawTableCleaner;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.List;
import java.util.Locale;

import io.github.libxposed.api.XposedModule;

/**
 * Modern Xposed Module entry (API 102) for LibXposed / LSPosed Modern API.
 */
public class ModernHookEntry extends XposedModule {

    private static final String TAG = "XSmsCode-API102";
    private static final String ANDROID_PHONE_PACKAGE = "com.android.phone";
    private static final String SYSTEM_SERVER_PACKAGE = "android";
    private static final String SMSCODE_PACKAGE = BuildConfig.APPLICATION_ID;
    private static final String SMS_HANDLER_CLASS = "com.android.internal.telephony.InboundSmsHandler";
    private static final int EVENT_BROADCAST_COMPLETE = 3;

    private Context mPhoneContext;
    private Context mPluginContext;
    private final ThreadLocal<Boolean> mInDispatch = new ThreadLocal<>();
    private final java.util.concurrent.atomic.AtomicBoolean mProviderHooked = new java.util.concurrent.atomic.AtomicBoolean(false);
    private final java.util.concurrent.atomic.AtomicInteger mProviderBlockedCount = new java.util.concurrent.atomic.AtomicInteger(0);
    private volatile boolean mTrackerDumped = false;
    /**
     * processMessagePart 阶段已经执行过动作的短信（key -> 处理时间）。
     * dispatchIntent 阶段命中后直接丢弃，避免重复执行动作。
     */
    private final java.util.Map<String, Long> mEarlyHandled = new java.util.concurrent.ConcurrentHashMap<>();
    private static final long EARLY_KEY_TTL_MS = 60_000L;
    private BroadcastReceiver mLogExportReceiver;

    @Override
    public void onModuleLoaded(@NonNull ModuleLoadedParam param) {
        log(Log.INFO, TAG, String.format(Locale.getDefault(),
                "Loaded in %s, framework: %s (%s) API %d",
                param.getProcessName(), getFrameworkName(), getFrameworkVersion(), getApiVersion()));
    }

    @Override
    public void onPackageReady(@NonNull PackageReadyParam param) {
        String packageName = param.getPackageName();
        ClassLoader classLoader = param.getClassLoader();

        if (SMSCODE_PACKAGE.equals(packageName)) {
            hookOwnModule(classLoader);
        } else if (ANDROID_PHONE_PACKAGE.equals(packageName)
                || (packageName != null && packageName.startsWith(ANDROID_PHONE_PACKAGE + ":"))) {
            hookSmsHandler(classLoader);
        } else if (SYSTEM_SERVER_PACKAGE.equals(packageName) || "system".equals(packageName)) {
            hookSystemServer(classLoader);
        }
    }

    @Override
    public void onSystemServerStarting(@NonNull SystemServerStartingParam param) {
        hookSystemServer(param.getClassLoader());
    }

    private void hookOwnModule(ClassLoader classLoader) {
        try {
            Class<?> moduleUtilsClass = Class.forName("com.linflame.xposedsmscode.common.utils.ModuleUtils", true, classLoader);
            Method getModuleVersionMethod = moduleUtilsClass.getDeclaredMethod("getModuleVersion");
            hook(getModuleVersionMethod).intercept(chain -> BuildConfig.MODULE_VERSION);

            Method getApiVersionMethod = moduleUtilsClass.getDeclaredMethod("getApiVersion");
            hook(getApiVersionMethod).intercept(chain -> 102);

            log(Log.INFO, TAG, "Hooked ModuleUtils: reported module version " + BuildConfig.MODULE_VERSION + ", API 102");
        } catch (Throwable t) {
            log(Log.ERROR, TAG, "Failed to hook ModuleUtils in own package", t);
        }
    }

    private void hookSmsHandler(ClassLoader classLoader) {
        try {
            // 1. Attempt immediate context acquisition if phone Application is already created
            try {
                Class<?> activityThreadClass = Class.forName("android.app.ActivityThread", true, classLoader);
                Method currentAppMethod = activityThreadClass.getDeclaredMethod("currentApplication");
                Object app = currentAppMethod.invoke(null);
                if (app instanceof Context) {
                    initPhoneContext((Context) app);
                }
            } catch (Throwable ignored) {}

            // 2. Hook Instrumentation#callApplicationOnCreate to capture Application context immediately
            try {
                Class<?> instrClass = Class.forName("android.app.Instrumentation", true, classLoader);
                for (Method m : instrClass.getDeclaredMethods()) {
                    if ("callApplicationOnCreate".equals(m.getName()) && m.getParameterTypes().length == 1) {
                        hook(m).intercept(chain -> {
                            Object result = chain.proceed();
                            List<Object> args = chain.getArgs();
                            if (args.size() > 0 && args.get(0) instanceof Context) {
                                initPhoneContext((Context) args.get(0));
                            }
                            return result;
                        });
                        log(Log.INFO, TAG, "Hooked Instrumentation#callApplicationOnCreate in com.android.phone");
                        break;
                    }
                }
            } catch (Throwable t) {
                log(Log.WARN, TAG, "Failed to hook Instrumentation#callApplicationOnCreate: " + t.getMessage());
            }

            // 3. Hook Application.onCreate in com.android.phone
            try {
                Class<?> appClass = Class.forName("android.app.Application", true, classLoader);
                Method onCreateMethod = appClass.getDeclaredMethod("onCreate");
                hook(onCreateMethod).intercept(chain -> {
                    Object result = chain.proceed();
                    if (chain.getThisObject() instanceof Context) {
                        initPhoneContext((Context) chain.getThisObject());
                    }
                    return result;
                });
                log(Log.INFO, TAG, "Hooked Application#onCreate in com.android.phone");
            } catch (Throwable t) {
                log(Log.WARN, TAG, "Failed to hook Application#onCreate in phone: " + t.getMessage());
            }

            // 4. Hook PhoneApp#onCreate if present
            try {
                Class<?> phoneAppClass = Class.forName("com.android.phone.PhoneApp", true, classLoader);
                for (Method m : phoneAppClass.getDeclaredMethods()) {
                    if ("onCreate".equals(m.getName()) && m.getParameterTypes().length == 0) {
                        hook(m).intercept(chain -> {
                            Object result = chain.proceed();
                            if (chain.getThisObject() instanceof Context) {
                                initPhoneContext((Context) chain.getThisObject());
                            }
                            return result;
                        });
                        log(Log.INFO, TAG, "Hooked PhoneApp#onCreate");
                        break;
                    }
                }
            } catch (Throwable ignored) {}

            Class<?> handlerClass = Class.forName(SMS_HANDLER_CLASS, true, classLoader);

            // 5. Hook constructors to capture Context
            Constructor<?>[] constructors = handlerClass.getDeclaredConstructors();
            for (Constructor<?> ctor : constructors) {
                hook(ctor).intercept(chain -> {
                    Object result = chain.proceed();
                    List<Object> args = chain.getArgs();
                    for (Object arg : args) {
                        if (arg instanceof Context) {
                            initPhoneContext((Context) arg);
                            break;
                        }
                    }
                    return result;
                });
            }
            log(Log.INFO, TAG, "Hooked InboundSmsHandler constructors");

            // 5.5 提前拦截：系统是「先写 raw 表 -> 1~2 秒后才 dispatchIntent」，
            //     这里在写 raw 之前就把单条验证码短信拦下来，省掉那段系统延迟。
            //     多片（count > 1）短信不在这里处理，仍走 dispatchIntent 通道。
            int hookedProcessCount = 0;
            for (Method method : handlerClass.getDeclaredMethods()) {
                if (!"processMessagePart".equals(method.getName())) continue;
                if (method.getParameterTypes().length != 1) continue;

                Class<?> returnType = method.getReturnType();
                boolean returnsVoid = returnType == void.class;
                log(Log.INFO, TAG, "processMessagePart signature: returns " + returnType
                        + (returnsVoid ? " (safe to block)" : " (observe only)"));

                if (!returnsVoid) {
                    // MIUI 的 Hinten 层会把返回值当 Boolean 拆箱；这里如果返回 null 会 NPE
                    // 直接让电话进程崩溃（实测 FATAL EXCEPTION）。所以这个重载不丢弃消息，
                    // 只在这里提前解析并执行动作，真正的拦截留给 dispatchIntent。
                    hook(method).intercept(chain -> {
                        try {
                            Object tracker = chain.getArgs().isEmpty() ? null : chain.getArgs().get(0);
                            handleTrackerEarly(tracker);
                        } catch (Throwable t) {
                            XLog.e("Error in early processMessagePart hook", t);
                        }
                        return chain.proceed();
                    });
                    hookedProcessCount++;
                    continue;
                }

                hook(method).intercept(chain -> {
                    try {
                        Object tracker = chain.getArgs().isEmpty() ? null : chain.getArgs().get(0);
                        if (shouldBlockSinglePartTracker(tracker)) {
                            XLog.i("Blocked code SMS before raw insert (early hook)");
                            return null;
                        }
                    } catch (Throwable t) {
                        XLog.e("Error in processMessagePart hook", t);
                    }
                    return chain.proceed();
                });
                hookedProcessCount++;
            }
            if (hookedProcessCount > 0) {
                log(Log.INFO, TAG, "Hooked processMessagePart (" + hookedProcessCount + "): early block before raw insert");
            } else {
                log(Log.WARN, TAG, "processMessagePart not found, fallback to dispatchIntent only");
            }

            // 6. Hook ALL dispatchIntent overloads to ensure compatibility across all Android versions and OEM ROMs
            int hookedDispatchCount = 0;
            for (Method method : handlerClass.getDeclaredMethods()) {
                if ("dispatchIntent".equals(method.getName())) {
                    int receiverIdx = -1;
                    Class<?>[] paramTypes = method.getParameterTypes();
                    for (int i = 0; i < paramTypes.length; i++) {
                        if (BroadcastReceiver.class.isAssignableFrom(paramTypes[i])) {
                            receiverIdx = i;
                            break;
                        }
                    }
                    final int finalReceiverIdx = receiverIdx;
                    hook(method).intercept(chain -> {
                        if (Boolean.TRUE.equals(mInDispatch.get())) {
                            return chain.proceed();
                        }
                        try {
                            mInDispatch.set(Boolean.TRUE);
                            List<Object> args = chain.getArgs();
                            if (args.size() > 0 && args.get(0) instanceof Intent) {
                                Intent intent = (Intent) args.get(0);
                                if (Telephony.Sms.Intents.SMS_DELIVER_ACTION.equals(intent.getAction())) {
                                    Object receiver = (finalReceiverIdx >= 0 && finalReceiverIdx < args.size()) ? args.get(finalReceiverIdx) : null;
                                    boolean block = handleSmsDeliver(chain.getThisObject(), intent, receiver);
                                    if (block) {
                                        log(Log.INFO, TAG, "SMS message blocked by XposedSmsCode");
                                        return null;
                                    }
                                }
                            }
                            return chain.proceed();
                        } finally {
                            mInDispatch.remove();
                        }
                    });
                    hookedDispatchCount++;
                }
            }
            log(Log.INFO, TAG, "Hooked " + hookedDispatchCount + " InboundSmsHandler#dispatchIntent overloads");

            // 7. 兜底：有些厂商的副卡短信走云推送，由短信 App 直接写 Provider，
            //    完全不经过 InboundSmsHandler。Provider 写入统一经过
            //    ContentProvider$Transport，且该框架类一定可加载。
            hookContentProviderTransport();

        } catch (Throwable t) {
            log(Log.ERROR, TAG, "Failed to hook InboundSmsHandler", t);
        }
    }

    /**
     * Hook ContentProvider$Transport#insert。
     *
     * <p>部分厂商（如 HyperOS）把副卡短信走云推送，短信 App 直接把内容写进
     * TelephonyProvider，完全不经过 InboundSmsHandler，模块因此看不到。</p>
     *
     * <p>不能直接 hook TelephonyProvider 类：它属于
     * com.android.providers.telephony 这个独立 APK，虽然跑在 com.android.phone
     * 进程里，却用自己那个 APK 的 ClassLoader，从本进程拿不到它的 Class。
     * 而 ContentProvider$Transport 是框架类，是**所有** Provider 写入的统一入口，
     * 一定可以加载；再用 URI authority 过滤出 content://sms 即可。</p>
     *
     * <p>幂等保护：正常通道已处理过的短信会命中 ProcessedSmsStore 指纹，直接放行，
     * 所以对没有云短信通道的机型（如 ColorOS）行为为零变化。</p>
     */
    private void hookContentProviderTransport() {
        if (!mProviderHooked.compareAndSet(false, true)) return;
        try {
            Class<?> transportClass = Class.forName("android.content.ContentProvider$Transport");
            // Android 14+ 是 insert(AttributionSource, Uri, ContentValues, Bundle)；
            // 旧版本是 insert(Uri, ContentValues)。两种都兼容。
            Method insert = findDeclaredMethod(transportClass, "insert",
                    android.content.AttributionSource.class, Uri.class, ContentValues.class, android.os.Bundle.class);
            int uriIndex = 1;
            int valuesIndex = 2;
            if (insert == null) {
                insert = findDeclaredMethod(transportClass, "insert", Uri.class, ContentValues.class);
                uriIndex = 0;
                valuesIndex = 1;
            }
            if (insert == null) {
                log(Log.WARN, TAG, "ContentProvider$Transport#insert not found");
                dumpProviderEntryMethods(transportClass);
                return;
            }
            final int finalUriIndex = uriIndex;
            final int finalValuesIndex = valuesIndex;
            hook(insert).intercept(chain -> {
                try {
                    List<Object> args = chain.getArgs();
                    Uri uri = (Uri) args.get(finalUriIndex);
                    ContentValues values = (ContentValues) args.get(finalValuesIndex);
                    if (shouldBlockProviderInsert(uri, values)) {
                        // 返回 null（写入失败）：短信 App 拿不到 rowId，就不会落库也不会挂通知。
                        // 早先返回 id=0 的假 URI 时，库里确实没数据，但 App 仍会弹通知。
                        return null;
                    }
                } catch (Throwable t) {
                    log(Log.ERROR, TAG, "Error in provider insert hook", t);
                }
                return chain.proceed();
            });
            log(Log.INFO, TAG, "Hooked ContentProvider$Transport#insert (" + insert + ")");
        } catch (Throwable t) {
            log(Log.ERROR, TAG, "Failed to hook ContentProvider$Transport", t);
        }
    }

    private void dumpProviderEntryMethods(Class<?> start) {
        try {
            for (Class<?> c = start; c != null && c != Object.class; c = c.getSuperclass()) {
                log(Log.INFO, TAG, "class " + c.getName() + " methods:");
                for (Method m : c.getDeclaredMethods()) {
                    if (!m.getName().contains("insert") && !m.getName().contains("bulk")) continue;
                    StringBuilder sb = new StringBuilder("  ").append(m.getName()).append('(');
                    Class<?>[] ps = m.getParameterTypes();
                    for (int i = 0; i < ps.length; i++) {
                        if (i > 0) sb.append(", ");
                        sb.append(ps[i].getName());
                    }
                    sb.append(')');
                    log(Log.INFO, TAG, sb.toString());
                }
            }
        } catch (Throwable t) {
            log(Log.ERROR, TAG, "dumpProviderEntryMethods failed", t);
        }
    }

    /**
     * 判断这次 Provider 写入是否该拦。
     *
     * <p>日志策略：默认只对"确实可能是短信"的写入打一条 INFO 摘要，
     * 其余过滤原因只在开启详细日志（verbose）时打在 DEBUG，避免刷屏。</p>
     */
    private boolean shouldBlockProviderInsert(Uri uri, ContentValues values) {
        if (uri == null || values == null || mPhoneContext == null) return false;

        // 只处理 content://sms。其他 authority（APN、联系人等）的写入量很大，静默跳过。
        if (!"sms".equals(uri.getAuthority())) return false;

        SharedPreferences sp = getModulePreferences();

        // content://sms/raw 是框架的未投递表，绝不能拦
        List<String> segments = uri.getPathSegments();
        if (segments != null && !segments.isEmpty() && "raw".equals(segments.get(0))) {
            XLog.d("provider insert skip: raw table (%s)", uri);
            return false;
        }

        // 只处理收件箱，避免拦掉已发送/草稿
        Integer type = getIntegerSafe(values, "type");
        if (type != null && type != Telephony.Sms.MESSAGE_TYPE_INBOX) {
            XLog.d("provider insert skip: type=%s (not inbox), uri=%s", type, uri);
            return false;
        }

        String address = values.getAsString("address");
        String body = values.getAsString("body");
        if (TextUtils.isEmpty(address) || TextUtils.isEmpty(body)) {
            XLog.d("provider insert skip: empty address/body, uri=%s", uri);
            return false;
        }

        // 没开拦截就不插手，保持原样
        if (!XSPUtils.blockSmsEnabled(sp)) {
            XLog.d("provider insert skip: block disabled, from=%s",
                    com.linflame.xposedsmscode.common.utils.StringUtils.escape(address));
            return false;
        }

        // SIM 路由：云短信没有 Intent，只能从 ContentValues 里读。
        // 关键是 MIUI/HyperOS 只给 sim_id（0 基卡槽下标），没有 sub_id，
        // 所以先取卡槽，再从卡槽反查 subId；反过来也一样兼容。
        int subIdRaw = com.linflame.xposedsmscode.common.utils.SmsRoutingUtils.readSubId(values);

        // MIUI/HyperOS 云短信只给 sim_id，它其实是 **subscriptionId**，不是卡槽下标：
        //   电信 subId=1 -> slotIndex 1；广电 subId=2 -> slotIndex 0。
        // 所以拿它当 subId 用，再反查卡槽；当成下标会整个错位。
        if (subIdRaw < 0) {
            Integer simId = com.linflame.xposedsmscode.common.utils.SmsRoutingUtils.readSimId(values);
            if (simId != null && simId >= 0) {
                subIdRaw = simId;
            }
        }

        int slotRaw = com.linflame.xposedsmscode.common.utils.SmsRoutingUtils.readSlot(values);
        if (slotRaw < 0 && subIdRaw >= 0) {
            slotRaw = com.linflame.xposedsmscode.common.utils.SmsRoutingUtils
                    .resolveSlot(mPhoneContext, subIdRaw, null);
        }
        if (subIdRaw < 0 && slotRaw >= 0) {
            subIdRaw = com.linflame.xposedsmscode.common.utils.SmsRoutingUtils
                    .getSubIdForSlot(mPhoneContext, slotRaw);
        }

        // sim_id 的语义在 MIUI 上不可靠（不同通道给的值含义不一致），
        // 超出实际卡槽数就直接判为未知，宁可空着也别标错卡。
        if (slotRaw >= 0) {
            int modemCount = 1;
            try {
                android.telephony.TelephonyManager tm =
                        mPhoneContext.getSystemService(android.telephony.TelephonyManager.class);
                if (tm != null) modemCount = Math.max(1, tm.getActiveModemCount());
            } catch (Throwable ignored) {
            }
            if (slotRaw >= modemCount) {
                XLog.i("provider insert: slot out of range (slot=%s, modems=%s), treat as unknown",
                        slotRaw, modemCount);
                slotRaw = -1;
                subIdRaw = -1;
            }
        }

        // 云短信到达时也顺手清一次 raw 残留（此时开机补发早已结束，删除安全）
        SmsRawTableCleaner.purgeStaleRawRows(mPhoneContext);

        Integer subId = subIdRaw >= 0 ? subIdRaw : null;
        Integer simSlot = slotRaw >= 0 ? slotRaw : null;
        Long date = getLongSafe(values, "date");

        XLog.d("provider insert: uri=%s type=%s from=%s date=%s bodyLen=%d keys=%s",
                uri, type,
                com.linflame.xposedsmscode.common.utils.StringUtils.escape(address),
                date, body.length(), values.keySet());

        Context pluginCtx = (mPluginContext != null) ? mPluginContext : mPhoneContext;
        CodeWorker worker = new CodeWorker(pluginCtx, mPhoneContext, address, body,
                date != null ? date : 0L, subId, simSlot, sp);
        ParseResult parseResult = worker.parse();
        boolean blocked = parseResult != null && parseResult.isBlockSms();

        // 有验证码但认不出卡槽时，把 ContentValues 的字段名打出来，方便定位厂商用了哪个 key
        if (parseResult != null && simSlot == null) {
            XLog.i("provider insert routing unknown: subId=%s keys=%s", subId, values.keySet());
        }
        // 原始路由字段值：sim_id 的语义在各通道不一致，留作后续校准
        if (parseResult != null) {
            XLog.i("provider insert raw routing: sim_id=%s sub_id=%s sim=%s b2c=%s -> sub=%s slot=%s",
                    values.get("sim_id"), values.get("sub_id"), values.get("sim"),
                    values.get("b2c_numbers"), subId, simSlot);
        }

        // 一条摘要：谁发的、哪张卡、有没有验证码、最终处理方式
        XLog.i("provider insert result: from=%s sub=%s slot=%s code=%s action=%s",
                com.linflame.xposedsmscode.common.utils.StringUtils.escape(address),
                subId, simSlot,
                parseResult == null ? "none" : "found",
                parseResult == null ? "pass" : (blocked ? "block" : "pass(block off)"));

        if (blocked) {
            XLog.i("provider insert blocked #%d (row not inserted, notification suppressed)",
                    mProviderBlockedCount.incrementAndGet());
        }
        return blocked;
    }

    /**
     * 响应 App 的「导出日志」请求：读自己的日志文件，把内容广播回去。
     *
     * <p>App 读不到 com.android.phone 的私有目录，走 su 又要给它 root 授权，
     * 而模块本身不需要 root 就能用，所以改成这条广播通道。</p>
     */
    private void registerLogExportReceiver(Context context) {
        if (mLogExportReceiver != null) return;
        try {
            BroadcastReceiver receiver = new BroadcastReceiver() {
                @Override
                public void onReceive(Context ctx, Intent intent) {
                    if (intent == null || intent.getAction() == null) {
                        return;
                    }
                    String action = intent.getAction();
                    boolean isExport = com.linflame.xposedsmscode.common.utils.LogExportProtocol
                            .ACTION_REQUEST.equals(action);
                    boolean isClear = com.linflame.xposedsmscode.common.utils.LogExportProtocol
                            .ACTION_CLEAR.equals(action);
                    if (!isExport && !isClear) {
                        return;
                    }
                    // 只接受本 App 的请求（API 34+ 能拿到发送方包名）
                    String sender = null;
                    if (Build.VERSION.SDK_INT >= 34) {
                        try {
                            sender = getSentFromPackage();
                        } catch (Throwable ignored) {
                        }
                    }
                    XLog.i("%s request from %s",
                            isClear ? "clear log" : "export log",
                            sender == null ? "unknown" : sender);
                    if (sender != null && !SMSCODE_PACKAGE.equals(sender)) {
                        XLog.i("log request ignored (not %s)", SMSCODE_PACKAGE);
                        return;
                    }
                    try {
                        if (isClear) {
                            boolean ok = clearLogFiles();
                            Intent reply = new Intent(
                                    com.linflame.xposedsmscode.common.utils.LogExportProtocol.ACTION_CLEAR_RESULT)
                                    .setPackage(SMSCODE_PACKAGE)
                                    .putExtra(
                                            com.linflame.xposedsmscode.common.utils.LogExportProtocol.EXTRA_OK,
                                            ok);
                            context.sendBroadcast(reply);
                            // 用框架日志记录，避免清空后又写回文件、重新生成日志
                            log(Log.INFO, TAG, "Cleared log files: " + ok);
                            return;
                        }

                        String text = readLogForExport();
                        Intent reply = new Intent(
                                com.linflame.xposedsmscode.common.utils.LogExportProtocol.ACTION_RESULT)
                                .setPackage(SMSCODE_PACKAGE)
                                .putExtra(
                                        com.linflame.xposedsmscode.common.utils.LogExportProtocol.EXTRA_TEXT,
                                        text);
                        context.sendBroadcast(reply);
                        XLog.i("Exported log (%d chars) to %s", text.length(), SMSCODE_PACKAGE);
                    } catch (Throwable t) {
                        log(Log.ERROR, TAG, "Failed to handle log request", t);
                    }
                }
            };
            IntentFilter filter = new IntentFilter(
                    com.linflame.xposedsmscode.common.utils.LogExportProtocol.ACTION_REQUEST);
            filter.addAction(
                    com.linflame.xposedsmscode.common.utils.LogExportProtocol.ACTION_CLEAR);
            context.registerReceiver(receiver, filter, Context.RECEIVER_EXPORTED);
            mLogExportReceiver = receiver;
            log(Log.INFO, TAG, "Registered log export receiver");
        } catch (Throwable t) {
            log(Log.WARN, TAG, "Failed to register log export receiver: " + t.getMessage());
        }
    }

    /**
     * 删除所有日志文件（当前 + 轮转的历史）。
     */
    private boolean clearLogFiles() {
        try {
            java.io.File dir = new java.io.File(XLog.LOG_DIR_PATH);
            java.io.File[] files = dir.listFiles();
            if (files != null) {
                for (java.io.File f : files) {
                    if (f != null && f.isFile()) {
                        //noinspection ResultOfMethodCallIgnored
                        f.delete();
                    }
                }
            }
            return true;
        } catch (Throwable t) {
            log(Log.ERROR, TAG, "Failed to clear log files", t);
            return false;
        }
    }

    /**
     * 读日志用于导出：从最旧的历史文件（.N）到当前文件依次拼接，
     * 再按字符数截断到协议上限。
     */
    private String readLogForExport() {
        int max = com.linflame.xposedsmscode.common.utils.LogExportProtocol.MAX_EXPORT_CHARS;
        java.io.File dir = new java.io.File(XLog.LOG_DIR_PATH);

        java.util.List<java.io.File> files = new java.util.ArrayList<>();
        for (int i = XLog.MAX_BACKUPS; i >= 1; i--) {
            files.add(new java.io.File(dir, XLog.LOG_FILE_NAME + "." + i));
        }
        files.add(new java.io.File(dir, XLog.LOG_FILE_NAME));

        StringBuilder sb = new StringBuilder();
        for (java.io.File file : files) {
            appendFileTail(sb, file, max);
        }

        String text = sb.toString();
        boolean truncated = text.length() > max;
        if (truncated) {
            text = text.substring(text.length() - max);
            // 从中间截断可能落在半行/半个多字节字符上，跳到下一行开头
            int nl = text.indexOf('\n');
            if (nl >= 0 && nl + 1 < text.length()) {
                text = text.substring(nl + 1);
            }
        }
        if (truncated) {
            text = "...(日志过长，仅保留最近部分)...\n" + text;
        }
        return text;
    }

    private void appendFileTail(StringBuilder sb, java.io.File file, int maxBytes) {
        if (file == null || !file.isFile()) return;
        try (java.io.FileInputStream in = new java.io.FileInputStream(file)) {
            long skip = Math.max(0L, file.length() - maxBytes);
            while (skip > 0) {
                long skipped = in.skip(skip);
                if (skipped <= 0) break;
                skip -= skipped;
            }
            java.io.BufferedReader reader = new java.io.BufferedReader(
                    new java.io.InputStreamReader(in, java.nio.charset.StandardCharsets.UTF_8));
            char[] buf = new char[4096];
            int n;
            while ((n = reader.read(buf)) > 0) {
                sb.append(buf, 0, n);
            }
        } catch (Throwable ignored) {
        }
    }

    /**
     * 早期阶段（processMessagePart）只做「解析 + 执行动作」，不丢弃消息。
     *
     * <p>因为该重载在这台 ROM 上返回 boolean，MIUI 的 Hinten 层会拆箱，
     * 返回 null 会让电话进程崩溃。真正的拦截仍在 dispatchIntent 里完成，
     * 届时按 {@link #mEarlyHandled} 命中直接丢弃，不再重复解析。</p>
     */
    private void handleTrackerEarly(Object tracker) {
        if (tracker == null || mPhoneContext == null) return;

        Object countObj = invokeNoArg(tracker, "getMessageCount");
        if (!(countObj instanceof Integer)) {
            countObj = invokeNoArg(tracker, "getCount");
        }
        if (!(countObj instanceof Integer) || (Integer) countObj != 1) {
            describeTracker(tracker);
            return;
        }

        Object pduObj = invokeNoArg(tracker, "getPdu");
        if (!(pduObj instanceof byte[])) return;
        byte[] pdu = (byte[]) pduObj;

        Object formatObj = invokeNoArg(tracker, "getFormat");
        String format = formatObj instanceof String ? (String) formatObj : null;

        Object bodyObj = invokeNoArg(tracker, "getMessageBody");
        String body = bodyObj instanceof String ? (String) bodyObj : null;

        SmsMessage sms = null;
        try {
            sms = SmsMessage.createFromPdu(pdu, format);
        } catch (Throwable ignored) {
            try {
                sms = SmsMessage.createFromPdu(pdu);
            } catch (Throwable ignored2) {
            }
        }
        if (TextUtils.isEmpty(body) && sms != null) {
            body = sms.getDisplayMessageBody();
        }
        String sender = sms != null ? sms.getDisplayOriginatingAddress() : null;
        if (TextUtils.isEmpty(sender)) {
            Object addressObj = invokeNoArg(tracker, "getDisplayAddress");
            if (!(addressObj instanceof String)) {
                addressObj = invokeNoArg(tracker, "getAddress");
            }
            if (addressObj instanceof String) sender = (String) addressObj;
        }
        if (TextUtils.isEmpty(body) || TextUtils.isEmpty(sender)) return;

        SharedPreferences sp = getModulePreferences();
        if (!XSPUtils.blockSmsEnabled(sp)) return;

        long timestamp = sms != null ? sms.getTimestampMillis() : 0L;
        if (timestamp <= 0) {
            Object tsObj = invokeNoArg(tracker, "getTimestamp");
            if (tsObj instanceof Long) {
                timestamp = (Long) tsObj;
                if (timestamp > 0 && timestamp < 100000000000L) timestamp *= 1000L;
            }
        }

        int subId = -1;
        Object subIdObj = invokeNoArg(tracker, "getSubId");
        if (subIdObj instanceof Integer && (Integer) subIdObj >= 0) {
            subId = (Integer) subIdObj;
        }
        Integer simSlot = com.linflame.xposedsmscode.common.utils.SmsRoutingUtils
                .resolveSlot(mPhoneContext, subId, null);
        Integer subIdValue = subId >= 0 ? subId : null;

        XLog.i("SMS received (early): subId=%s slot=%s lag=%d ms",
                subIdValue, simSlot, System.currentTimeMillis() - timestamp);

        Context pluginCtx = (mPluginContext != null) ? mPluginContext : mPhoneContext;
        CodeWorker worker = new CodeWorker(pluginCtx, mPhoneContext, sender, body,
                timestamp, subIdValue, simSlot, sp);
        ParseResult parseResult = worker.parse();
        if (parseResult != null && parseResult.isBlockSms()) {
            pruneEarlyHandled();
            mEarlyHandled.put(earlyKey(sender, body, timestamp), System.currentTimeMillis());
            XLog.i("Early stage handled: code actions done, will block at dispatchIntent");
        }
    }

    private static String earlyKey(String sender, String body, long timestamp) {
        return sender + '|' + timestamp + '|' + (body == null ? 0 : body.length())
                + '|' + (body == null ? 0 : body.hashCode());
    }

    private void pruneEarlyHandled() {
        long now = System.currentTimeMillis();
        mEarlyHandled.entrySet().removeIf(e -> now - e.getValue() > EARLY_KEY_TTL_MS);
    }

    /**
     * 该短信是否已经在 processMessagePart 阶段处理过（动作已执行）。
     */
    private boolean isHandledEarly(Intent intent) {
        try {
            SmsMessage[] parts = Telephony.Sms.Intents.getMessagesFromIntent(intent);
            if (parts == null || parts.length == 0) return false;
            StringBuilder sb = new StringBuilder();
            String sender = null;
            for (SmsMessage p : parts) {
                if (p == null) continue;
                String b = p.getDisplayMessageBody();
                if (b != null) sb.append(b);
                if (sender == null) sender = p.getDisplayOriginatingAddress();
            }
            long ts = com.linflame.xposedsmscode.common.utils.SmsMessageUtils
                    .getTimestampMillis(intent);
            if (TextUtils.isEmpty(sender)) return false;
            String key = earlyKey(sender, sb.toString(), ts);
            Long at = mEarlyHandled.remove(key);
            return at != null && System.currentTimeMillis() - at <= EARLY_KEY_TTL_MS;
        } catch (Throwable t) {
            return false;
        }
    }

    /**
     * 只做观察：打印 tracker 的关键字段，不改变任何行为。
     */
    private void describeTracker(Object tracker) {
        if (tracker == null || !mTrackerDumped) return;
        mTrackerDumped = false;
        try {
            Object count = invokeNoArg(tracker, "getMessageCount");
            Object body = invokeNoArg(tracker, "getMessageBody");
            XLog.i("early(observe): tracker=%s count=%s bodyLen=%s",
                    tracker.getClass().getName(), count,
                    body instanceof String ? ((String) body).length() : -1);
        } catch (Throwable ignored) {
        }
    }

    /**
     * 提前拦截用的判定：{@code InboundSmsHandler#processMessagePart} 的 tracker。
     *
     * <p>只处理单条短信（count == 1）。验证码短信都是短消息，
     * 多片长短信继续交给 dispatchIntent 通道，避免影响分片拼接。</p>
     */
    private boolean shouldBlockSinglePartTracker(Object tracker) {
        if (tracker == null || mPhoneContext == null) return false;

        if (!mTrackerDumped) {
            mTrackerDumped = true;
            try {
                Method[] methods = tracker.getClass().getDeclaredMethods();
                StringBuilder names = new StringBuilder();
                for (Method m : methods) {
                    if (names.length() > 0) names.append(',');
                    names.append(m.getName());
                }
                XLog.i("early: tracker=%s methods=[%s]",
                        tracker.getClass().getName(), names);
            } catch (Throwable ignored) {
            }
        }

        // 不同版本/ROM 的方法名不同：AOSP 新版是 getMessageCount，旧版/部分 ROM 是 getCount
        Object countObj = invokeNoArg(tracker, "getMessageCount");
        if (!(countObj instanceof Integer)) {
            countObj = invokeNoArg(tracker, "getCount");
        }
        XLog.d("early: enter tracker=%s count=%s", tracker.getClass().getSimpleName(), countObj);
        if (!(countObj instanceof Integer) || (Integer) countObj != 1) {
            return false;
        }

        Object pduObj = invokeNoArg(tracker, "getPdu");
        if (!(pduObj instanceof byte[])) {
            XLog.d("early: no pdu (%s)", pduObj);
            return false;
        }
        byte[] pdu = (byte[]) pduObj;

        Object formatObj = invokeNoArg(tracker, "getFormat");
        String format = formatObj instanceof String ? (String) formatObj : null;

        // tracker 自己往往已经带了解析好的正文（getMessageBody），优先用，省掉 PDU 解码
        Object bodyObj = invokeNoArg(tracker, "getMessageBody");
        String body = bodyObj instanceof String ? (String) bodyObj : null;

        SmsMessage sms = null;
        try {
            sms = SmsMessage.createFromPdu(pdu, format);
        } catch (Throwable ignored) {
            try {
                sms = SmsMessage.createFromPdu(pdu);
            } catch (Throwable ignored2) {
            }
        }
        if (sms == null && TextUtils.isEmpty(body)) {
            XLog.d("early: decode failed (pduLen=%d format=%s)", pdu.length, format);
            return false;
        }

        if (TextUtils.isEmpty(body) && sms != null) {
            body = sms.getDisplayMessageBody();
        }
        String sender = sms != null ? sms.getDisplayOriginatingAddress() : null;
        if (TextUtils.isEmpty(sender)) {
            Object addressObj = invokeNoArg(tracker, "getDisplayAddress");
            if (!(addressObj instanceof String)) {
                addressObj = invokeNoArg(tracker, "getAddress");
            }
            if (addressObj instanceof String) {
                sender = (String) addressObj;
            }
        }
        XLog.d("early: sender=%s bodyLen=%d", com.linflame.xposedsmscode.common.utils.StringUtils.escape(sender),
                body == null ? 0 : body.length());
        if (TextUtils.isEmpty(body) || TextUtils.isEmpty(sender)) return false;

        SharedPreferences sp = getModulePreferences();
        if (!XSPUtils.blockSmsEnabled(sp)) return false;

        long timestamp = sms != null ? sms.getTimestampMillis() : 0L;
        if (timestamp <= 0) {
            Object tsObj = invokeNoArg(tracker, "getTimestamp");
            if (tsObj instanceof Long) {
                timestamp = (Long) tsObj;
                if (timestamp > 0 && timestamp < 100000000000L) timestamp *= 1000L;
            }
        }
        XLog.i("SMS lag (early): %d ms", System.currentTimeMillis() - timestamp);

        // 路由：优先 tracker 的 subId，其次用号码解析出的 subId
        int subId = -1;
        Object subIdObj = invokeNoArg(tracker, "getSubId");
        if (subIdObj instanceof Integer && (Integer) subIdObj >= 0) {
            subId = (Integer) subIdObj;
        }
        Integer simSlot = com.linflame.xposedsmscode.common.utils.SmsRoutingUtils
                .resolveSlot(mPhoneContext, subId, null);
        Integer subIdValue = subId >= 0 ? subId : null;

        XLog.i("SMS received (early, count=1): subId=%s slot=%s", subIdValue, simSlot);

        Context pluginCtx = (mPluginContext != null) ? mPluginContext : mPhoneContext;
        CodeWorker worker = new CodeWorker(pluginCtx, mPhoneContext, sender, body,
                timestamp, subIdValue, simSlot, sp);
        ParseResult parseResult = worker.parse();

        XLog.i("early: parse done, blocked=%s", parseResult != null && parseResult.isBlockSms());
        return parseResult != null && parseResult.isBlockSms();
    }

    /**
     * 无参反射调用，沿父类向上找。
     */
    private static Object invokeNoArg(Object target, String methodName) {
        if (target == null || TextUtils.isEmpty(methodName)) return null;
        Class<?> clazz = target.getClass();
        while (clazz != null && clazz != Object.class) {
            try {
                Method method = clazz.getDeclaredMethod(methodName);
                method.setAccessible(true);
                return method.invoke(target);
            } catch (NoSuchMethodException e) {
                clazz = clazz.getSuperclass();
            } catch (Throwable t) {
                return null;
            }
        }
        return null;
    }

    private static Method findDeclaredMethod(Class<?> type, String name, Class<?>... parameterTypes) {
        for (Class<?> c = type; c != null && c != Object.class; c = c.getSuperclass()) {
            try {
                return c.getDeclaredMethod(name, parameterTypes);
            } catch (NoSuchMethodException ignored) {
                // 继续往父类找
            }
        }
        return null;
    }

    private static Integer getIntegerSafe(ContentValues values, String key) {
        try {
            return values.getAsInteger(key);
        } catch (Throwable t) {
            return null;
        }
    }

    private static Long getLongSafe(ContentValues values, String key) {
        try {
            return values.getAsLong(key);
        } catch (Throwable t) {
            return null;
        }
    }

    private synchronized void initPhoneContext(Context context) {
        if (mPhoneContext == null && context != null) {
            mPhoneContext = context.getApplicationContext() != null ? context.getApplicationContext() : context;
            try {
                mPluginContext = mPhoneContext.createPackageContext(SMSCODE_PACKAGE, Context.CONTEXT_IGNORE_SECURITY);
            } catch (Throwable t) {
                log(Log.WARN, TAG, "createPackageContext failed, fallback to mPhoneContext: " + t.getMessage());
                mPluginContext = mPhoneContext;
            }
            try {
                initNotificationChannel();
                registerPrefChangeReceiver(mPhoneContext);
                registerCopyCodeReceiver();
                sendHeartbeat(mPhoneContext, ANDROID_PHONE_PACKAGE);
                registerActivationReceivers(mPhoneContext);
                registerLogExportReceiver(mPhoneContext);
                requestPrefSync(mPhoneContext);
                SmsRawTableCleaner.purgeOldRawRows(mPhoneContext);
                log(Log.INFO, TAG, "Phone context initialized successfully");
            } catch (Throwable t) {
                log(Log.ERROR, TAG, "Failed to initialize phone context / plugin context", t);
            }
        }
    }

    private void registerPrefChangeReceiver(Context context) {
        try {
            BroadcastReceiver rx = new BroadcastReceiver() {
                @Override
                public void onReceive(Context ctx, Intent intent) {
                    if (intent == null) return;
                    android.os.Bundle extras = intent.getExtras();
                    if (extras != null) {
                        com.linflame.xposedsmscode.common.utils.PrefBridge.updateCachedPreferences(extras, ctx != null ? ctx : mPhoneContext);
                        registerCopyCodeReceiver();
                        log(Log.INFO, TAG, "Preferences synchronized in real-time in phone process");
                    }
                }
            };
            IntentFilter filter = new IntentFilter("com.linflame.xposedsmscode.ACTION_PREF_CHANGED");
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.registerReceiver(rx, filter, Context.RECEIVER_EXPORTED);
            } else {
                context.registerReceiver(rx, filter);
            }
            log(Log.INFO, TAG, "Registered pref change receiver in phone process");
        } catch (Throwable t) {
            log(Log.WARN, TAG, "Failed to register pref change receiver: " + t.getMessage());
        }
    }

    private void requestPrefSync(Context context) {
        try {
            Intent req = new Intent("com.linflame.xposedsmscode.ACTION_REQUEST_PREF_SYNC");
            req.setPackage(SMSCODE_PACKAGE);
            context.sendBroadcast(req);
            log(Log.INFO, TAG, "Requested pref sync from module app");
        } catch (Throwable ignored) {}
    }

    private void registerActivationReceivers(Context context) {
        try {
            BroadcastReceiver rx = new BroadcastReceiver() {
                @Override
                public void onReceive(Context ctx, Intent intent) {
                    sendHeartbeat(mPhoneContext != null ? mPhoneContext : ctx, ANDROID_PHONE_PACKAGE);
                }
            };
            IntentFilter filter = new IntentFilter();
            filter.addAction("com.linflame.xposedsmscode.ACTION_PING_ACTIVATION");
            filter.addAction(Intent.ACTION_USER_UNLOCKED);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.registerReceiver(rx, filter, Context.RECEIVER_EXPORTED);
            } else {
                context.registerReceiver(rx, filter);
            }
            log(Log.INFO, TAG, "Registered activation ping/unlock receivers in phone process");
        } catch (Throwable t) {
            log(Log.WARN, TAG, "Failed to register activation receivers: " + t.getMessage());
        }
    }

    private void sendHeartbeat(Context context, String fromPkg) {
        if (context == null) return;
        new Thread(() -> {
            // 1. Write Settings.Global directly (if permissible)
            try {
                android.provider.Settings.Global.putInt(context.getContentResolver(), "xsmscode_active_api", 102);
                android.provider.Settings.Global.putInt(context.getContentResolver(), "xsmscode_active_version", BuildConfig.MODULE_VERSION);
                android.provider.Settings.Global.putString(context.getContentResolver(), "xsmscode_active_sig", BuildConfig.HOOK_SIGNATURE);
                android.provider.Settings.Global.putLong(context.getContentResolver(), "xsmscode_active_time", System.currentTimeMillis());
                log(Log.INFO, TAG, "Updated Settings.Global activation status from " + fromPkg);
            } catch (Throwable t) {
                log(Log.WARN, TAG, "Failed to write Settings.Global from " + fromPkg + ": " + t.getMessage());
            }

            // 2. Call DBProvider IPC (if permissible)
            try {
                android.os.Bundle extras = new android.os.Bundle();
                extras.putInt("apiVersion", 102);
                extras.putInt("moduleVersion", BuildConfig.MODULE_VERSION);
                extras.putString("hookSignature", BuildConfig.HOOK_SIGNATURE);
                extras.putString("fromPackage", fromPkg);
                extras.putLong("timestamp", System.currentTimeMillis());
                context.getContentResolver().call(com.linflame.xposedsmscode.data.db.DBProvider.AUTHORITY_URI, "heartbeat", null, extras);
                log(Log.INFO, TAG, "Sent activation heartbeat from " + fromPkg);
            } catch (Throwable t) {
                log(Log.WARN, TAG, "Failed to send activation heartbeat: " + t.getMessage());
            }

            // 3. Send PONG broadcast back to the app
            try {
                Intent pong = new Intent("com.linflame.xposedsmscode.ACTION_PONG_ACTIVATION");
                pong.putExtra("apiVersion", 102);
                pong.putExtra("moduleVersion", BuildConfig.MODULE_VERSION);
                pong.putExtra("hookSignature", BuildConfig.HOOK_SIGNATURE);
                pong.setPackage(SMSCODE_PACKAGE);
                context.sendBroadcast(pong);
                log(Log.INFO, TAG, "Sent ACTION_PONG_ACTIVATION to " + SMSCODE_PACKAGE);
            } catch (Throwable ignored) {}
        }, "xsmscode-heartbeat").start();
    }

    private Context getContextFromHandler(Object handler) {
        if (handler == null) return null;
        Class<?> clazz = handler.getClass();
        while (clazz != null && clazz != Object.class) {
            try {
                Field f = clazz.getDeclaredField("mContext");
                f.setAccessible(true);
                Object obj = f.get(handler);
                if (obj instanceof Context) {
                    return (Context) obj;
                }
            } catch (Throwable ignored) {}
            clazz = clazz.getSuperclass();
        }
        return null;
    }

    private SharedPreferences getModulePreferences() {
        Context ctx = mPhoneContext;
        if (ctx == null) {
            try {
                Class<?> activityThreadClass = Class.forName("android.app.ActivityThread");
                Method currentAppMethod = activityThreadClass.getDeclaredMethod("currentApplication");
                Object app = currentAppMethod.invoke(null);
                if (app instanceof Context) {
                    ctx = (Context) app;
                }
            } catch (Throwable ignored) {}
        }
        return com.linflame.xposedsmscode.common.utils.PrefBridge.loadPreferences(ctx);
    }

    private void initNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && mPhoneContext != null && mPluginContext != null) {
            try {
                String channelId = NotificationConst.CHANNEL_ID_SMSCODE_NOTIFICATION;
                String channelName = mPluginContext.getString(R.string.channel_name_smscode_notification);
                NotificationUtils.createNotificationChannel(mPhoneContext, channelId, channelName, NotificationManager.IMPORTANCE_HIGH);
                log(Log.INFO, TAG, "Initialized notification channel");
            } catch (Throwable t) {
                log(Log.ERROR, TAG, "Failed to init notification channel", t);
            }
        }
    }

    private void registerCopyCodeReceiver() {
        if (mPhoneContext != null) {
            try {
                SharedPreferences sp = getModulePreferences();
                if (XSPUtils.showCodeNotification(sp)) {
                    CopyCodeReceiver.registerMe(mPhoneContext);
                    log(Log.INFO, TAG, "Registered CopyCodeReceiver");
                } else {
                    CopyCodeReceiver.unregisterMe(mPhoneContext);
                    log(Log.INFO, TAG, "Unregistered CopyCodeReceiver (notification disabled)");
                }
            } catch (Throwable t) {
                log(Log.ERROR, TAG, "Failed to update CopyCodeReceiver", t);
            }
        }
    }

    private boolean handleSmsDeliver(Object inboundSmsHandler, Intent intent, Object smsReceiver) {
        try {
            if (mPhoneContext == null && inboundSmsHandler != null) {
                Context ctx = getContextFromHandler(inboundSmsHandler);
                if (ctx != null) {
                    initPhoneContext(ctx);
                }
            }

            Context pluginCtx = (mPluginContext != null) ? mPluginContext : mPhoneContext;
            SharedPreferences sp = getModulePreferences();
            SmsRawTableCleaner.purgeOldRawRows(mPhoneContext);
            SmsRawTableCleaner.purgeStaleRawRows(mPhoneContext);

            // 这条短信在 processMessagePart 阶段已经解析并执行过动作（剪贴板/自动输入/记录），
            // 这里只负责把它拦下来，避免重复处理。
            if (isHandledEarly(intent)) {
                XLog.i("SMS already handled at early stage, blocking now");
                deleteRawTableAndSendMessage(inboundSmsHandler, smsReceiver, intent);
                if (mPhoneContext != null) {
                    sendHeartbeat(mPhoneContext, ANDROID_PHONE_PACKAGE);
                }
                return true;
            }

            com.linflame.xposedsmscode.common.utils.SmsRoutingUtils.enrichFromHandler(intent, inboundSmsHandler);
            XLog.i("SMS_DELIVER received, parsing");
            CodeWorker worker = new CodeWorker(pluginCtx, mPhoneContext, intent, sp);
            ParseResult parseResult = worker.parse();
            XLog.i("CodeWorker result: " + (parseResult == null ? "no code" : "code parsed"));
            if (mPhoneContext != null) {
                sendHeartbeat(mPhoneContext, ANDROID_PHONE_PACKAGE);
            }
            if (parseResult != null && parseResult.isBlockSms()) {
                deleteRawTableAndSendMessage(inboundSmsHandler, smsReceiver, intent);
                XLog.i("SMS message blocked by XposedSmsCode (dispatchIntent)");
                return true;
            }
        } catch (Throwable t) {
            XLog.e("Error in handleSmsDeliver", t);
        }
        return false;
    }

    private void deleteRawTableAndSendMessage(Object inboundSmsHandler, Object smsReceiver, Intent intent) {
        try {
            int rows = SmsRawTableCleaner.purgeBlockedSms(mPhoneContext, smsReceiver, intent);
            XLog.i("Blocked code SMS, %d row(s) purged from SMS database", rows);
        } catch (Throwable e) {
            XLog.e("Error when purging the blocked SMS", e);
        }

        try {
            Method sendMessageMethod = inboundSmsHandler.getClass().getMethod("sendMessage", int.class);
            sendMessageMethod.invoke(inboundSmsHandler, EVENT_BROADCAST_COMPLETE);
            XLog.d("Sent EVENT_BROADCAST_COMPLETE");
        } catch (Throwable t) {
            XLog.e("Failed to send EVENT_BROADCAST_COMPLETE", t);
        }
    }

    private final java.util.concurrent.atomic.AtomicBoolean mSystemServerHooked = new java.util.concurrent.atomic.AtomicBoolean(false);

    private void hookSystemServer(ClassLoader classLoader) {
        if (!mSystemServerHooked.compareAndSet(false, true)) {
            log(Log.INFO, TAG, "System server already hooked, skipping duplicate hook");
            return;
        }

        try {
            final int sdkInt = Build.VERSION.SDK_INT;
            if (sdkInt >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                new com.linflame.xposedsmscode.xp.hook.permission.PermissionManagerServiceHook34(classLoader).startHook();
            } else if (sdkInt >= Build.VERSION_CODES.TIRAMISU) {
                new com.linflame.xposedsmscode.xp.hook.permission.PermissionManagerServiceHook33(classLoader).startHook();
            } else if (sdkInt >= Build.VERSION_CODES.S) {
                new com.linflame.xposedsmscode.xp.hook.permission.PermissionManagerServiceHook31(classLoader).startHook();
            } else if (sdkInt >= Build.VERSION_CODES.R) {
                new com.linflame.xposedsmscode.xp.hook.permission.PermissionManagerServiceHook30(classLoader).startHook();
            } else {
                new com.linflame.xposedsmscode.xp.hook.permission.PermissionManagerServiceHook(classLoader).startHook();
            }
            log(Log.INFO, TAG, "System server permissions granted successfully");
        } catch (Throwable t) {
            log(Log.WARN, TAG, "Failed to hook system server permissions: " + t.getMessage());
        }

        try {
            Class<?> amsClass = Class.forName("com.android.server.am.ActivityManagerService", true, classLoader);
            for (Method m : amsClass.getDeclaredMethods()) {
                if ("systemReady".equals(m.getName())) {
                    hook(m).intercept(chain -> {
                        Object res = chain.proceed();
                        try {
                            Context sysCtx = getSystemContextFromAms(chain.getThisObject());
                            if (sysCtx != null) {
                                initSystemContext(sysCtx);
                            }
                        } catch (Throwable t) {
                            log(Log.WARN, TAG, "Error in systemReady hook: " + t.getMessage());
                        }
                        return res;
                    });
                    log(Log.INFO, TAG, "Hooked ActivityManagerService#systemReady");
                    break;
                }
            }
        } catch (Throwable t) {
            log(Log.WARN, TAG, "Failed to hook ActivityManagerService#systemReady: " + t.getMessage());
        }

        try {
            Class<?> activityThreadClass = Class.forName("android.app.ActivityThread", true, classLoader);
            Method currentActivityThreadMethod = activityThreadClass.getDeclaredMethod("currentActivityThread");
            Object at = currentActivityThreadMethod.invoke(null);
            if (at != null) {
                Method getSystemContextMethod = at.getClass().getDeclaredMethod("getSystemContext");
                Object sysCtxObj = getSystemContextMethod.invoke(at);
                if (sysCtxObj instanceof Context) {
                    initSystemContext((Context) sysCtxObj);
                }
            }
        } catch (Throwable ignored) {}

        // Hook InputManagerService#injectInputEvent to bypass INJECT_EVENTS permission check
        try {
            Class<?> imsClass = Class.forName("com.android.server.input.InputManagerService", true, classLoader);
            java.util.Set<Method> targetMethods = new java.util.HashSet<>();
            for (Method m : imsClass.getDeclaredMethods()) {
                String name = m.getName();
                if (name.startsWith("injectInput") || name.contains("injectInputEvent")) {
                    targetMethods.add(m);
                }
            }
            for (Method m : imsClass.getMethods()) {
                String name = m.getName();
                if (name.startsWith("injectInput") || name.contains("injectInputEvent")) {
                    targetMethods.add(m);
                }
            }
            for (Method m : targetMethods) {
                try {
                    hook(m).intercept(chain -> {
                        long token = Binder.clearCallingIdentity();
                        try {
                            return chain.proceed();
                        } finally {
                            Binder.restoreCallingIdentity(token);
                        }
                    });
                } catch (Throwable ignored) {}
            }
            log(Log.INFO, TAG, "Hooked " + targetMethods.size() + " InputManagerService#injectInput* methods via LibXposed API");
        } catch (Throwable t) {
            log(Log.WARN, TAG, "Failed to hook InputManagerService via Modern API: " + t.getMessage());
        }

        // Grant INJECT_EVENTS in ActivityManagerService as fallback
        try {
            Class<?> amsClass = Class.forName("com.android.server.am.ActivityManagerService", true, classLoader);
            for (Method m : amsClass.getDeclaredMethods()) {
                if ("checkPermission".equals(m.getName())) {
                    hook(m).intercept(chain -> {
                        List<Object> args = chain.getArgs();
                        if (args.size() >= 2 && "android.permission.INJECT_EVENTS".equals(args.get(0))) {
                            Object uidObj = args.get(args.size() - 1);
                            if (uidObj instanceof Integer) {
                                int uid = (Integer) uidObj;
                                if ((uid % 100000) == 1001) {
                                    return android.content.pm.PackageManager.PERMISSION_GRANTED;
                                }
                            }
                        }
                        return chain.proceed();
                    });
                }
            }
        } catch (Throwable ignored) {}

        // Grant INJECT_EVENTS in PackageManagerService as fallback
        try {
            Class<?> pmsClass = Class.forName("com.android.server.pm.PackageManagerService", true, classLoader);
            for (Method m : pmsClass.getDeclaredMethods()) {
                if ("checkUidPermission".equals(m.getName())) {
                    hook(m).intercept(chain -> {
                        List<Object> args = chain.getArgs();
                        if (args.size() >= 2 && "android.permission.INJECT_EVENTS".equals(args.get(0))) {
                            Object uidObj = args.get(1);
                            if (uidObj instanceof Integer) {
                                int uid = (Integer) uidObj;
                                if ((uid % 100000) == 1001) {
                                    return android.content.pm.PackageManager.PERMISSION_GRANTED;
                                }
                            }
                        }
                        return chain.proceed();
                    });
                }
            }
        } catch (Throwable ignored) {}
    }

    private final java.util.concurrent.atomic.AtomicBoolean mSystemContextInitialized = new java.util.concurrent.atomic.AtomicBoolean(false);

    private Context getSystemContextFromAms(Object ams) {
        if (ams != null) {
            Class<?> cur = ams.getClass();
            while (cur != null && cur != Object.class) {
                try {
                    Field mContextField = cur.getDeclaredField("mContext");
                    mContextField.setAccessible(true);
                    Object val = mContextField.get(ams);
                    if (val instanceof Context) {
                        return (Context) val;
                    }
                } catch (Throwable ignored) {}
                cur = cur.getSuperclass();
            }
        }
        try {
            Class<?> atClass = Class.forName("android.app.ActivityThread");
            Method curAtMethod = atClass.getDeclaredMethod("currentActivityThread");
            Object at = curAtMethod.invoke(null);
            if (at != null) {
                Method getSysCtx = atClass.getDeclaredMethod("getSystemContext");
                Object sysCtx = getSysCtx.invoke(at);
                if (sysCtx instanceof Context) {
                    return (Context) sysCtx;
                }
            }
        } catch (Throwable ignored) {}
        return null;
    }

    private void initSystemContext(Context sysCtx) {
        if (sysCtx == null || !mSystemContextInitialized.compareAndSet(false, true)) {
            return;
        }
        try {
            android.provider.Settings.Global.putInt(sysCtx.getContentResolver(), "xsmscode_active_api", 102);
            android.provider.Settings.Global.putInt(sysCtx.getContentResolver(), "xsmscode_active_version", BuildConfig.MODULE_VERSION);
            android.provider.Settings.Global.putString(sysCtx.getContentResolver(), "xsmscode_active_sig", BuildConfig.HOOK_SIGNATURE);
            android.provider.Settings.Global.putLong(sysCtx.getContentResolver(), "xsmscode_active_time", System.currentTimeMillis());
            log(Log.INFO, TAG, "System server wrote activation to Settings.Global successfully");
        } catch (Throwable t) {
            log(Log.WARN, TAG, "System server failed to write Settings.Global: " + t.getMessage());
        }

        try {
            BroadcastReceiver rx = new BroadcastReceiver() {
                @Override
                public void onReceive(Context ctx, Intent intent) {
                    try {
                        Context targetCtx = ctx != null ? ctx : sysCtx;
                        android.provider.Settings.Global.putInt(targetCtx.getContentResolver(), "xsmscode_active_api", 102);
                        android.provider.Settings.Global.putInt(targetCtx.getContentResolver(), "xsmscode_active_version", BuildConfig.MODULE_VERSION);
                        android.provider.Settings.Global.putString(targetCtx.getContentResolver(), "xsmscode_active_sig", BuildConfig.HOOK_SIGNATURE);
                        android.provider.Settings.Global.putLong(targetCtx.getContentResolver(), "xsmscode_active_time", System.currentTimeMillis());

                        Intent pong = new Intent("com.linflame.xposedsmscode.ACTION_PONG_ACTIVATION");
                        pong.putExtra("apiVersion", 102);
                        pong.putExtra("moduleVersion", BuildConfig.MODULE_VERSION);
                        pong.putExtra("hookSignature", BuildConfig.HOOK_SIGNATURE);
                        pong.setPackage(SMSCODE_PACKAGE);
                        targetCtx.sendBroadcast(pong);
                        log(Log.INFO, TAG, "System server responded to activation ping");
                    } catch (Throwable ignored) {}
                }
            };
            IntentFilter f = new IntentFilter("com.linflame.xposedsmscode.ACTION_PING_ACTIVATION");
            f.addAction(Intent.ACTION_USER_UNLOCKED);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                sysCtx.registerReceiver(rx, f, Context.RECEIVER_EXPORTED);
            } else {
                sysCtx.registerReceiver(rx, f);
            }
            log(Log.INFO, TAG, "Registered ACTION_PING_ACTIVATION receiver in system_server");
        } catch (Throwable t) {
            log(Log.WARN, TAG, "Failed to register ping receiver in system_server: " + t.getMessage());
        }

        try {
            Intent pong = new Intent("com.linflame.xposedsmscode.ACTION_PONG_ACTIVATION");
            pong.putExtra("apiVersion", 102);
            pong.putExtra("moduleVersion", BuildConfig.MODULE_VERSION);
            pong.setPackage(SMSCODE_PACKAGE);
            sysCtx.sendBroadcast(pong);
        } catch (Throwable ignored) {}
    }
}
