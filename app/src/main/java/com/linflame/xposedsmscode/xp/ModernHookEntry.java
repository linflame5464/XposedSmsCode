package com.linflame.xposedsmscode.xp;

import android.app.Notification;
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
    private static final String MMS_LOG_ACTION = "com.linflame.xposedsmscode.ACTION_MMS_LOG";
    private static final String SYSTEM_SERVER_PACKAGE = "android";
    private static final String SMSCODE_PACKAGE = BuildConfig.APPLICATION_ID;
    private static final String SMS_HANDLER_CLASS = "com.android.internal.telephony.InboundSmsHandler";
    private static final int EVENT_BROADCAST_COMPLETE = 3;

    private Context mPhoneContext;
    private Context mPluginContext;
    private final ThreadLocal<Boolean> mInDispatch = new ThreadLocal<>();
    private final java.util.concurrent.atomic.AtomicBoolean mProviderHooked = new java.util.concurrent.atomic.AtomicBoolean(false);
    private final java.util.concurrent.atomic.AtomicInteger mProviderBlockedCount = new java.util.concurrent.atomic.AtomicInteger(0);
    private BroadcastReceiver mLogExportReceiver;
    private final com.linflame.xposedsmscode.xp.hook.mms.MmsNotificationHandler mMmsNotificationHandler =
            new com.linflame.xposedsmscode.xp.hook.mms.MmsNotificationHandler(this::mmsLog);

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
        } else if (com.linflame.xposedsmscode.xp.hook.mms.MmsConst.PACKAGE.equals(packageName)) {
            hookMmsApp(classLoader);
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
                            try {
                                List<Object> args = chain.getArgs();
                                if (args.size() > 0 && args.get(0) instanceof Context) {
                                    initPhoneContext((Context) args.get(0));
                                }
                            } catch (Throwable t) {
                                log(Log.WARN, TAG, "initPhoneContext (Instrumentation) failed: " + t.getMessage());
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
                    try {
                        if (chain.getThisObject() instanceof Context) {
                            initPhoneContext((Context) chain.getThisObject());
                        }
                    } catch (Throwable t) {
                        log(Log.WARN, TAG, "initPhoneContext (Application) failed: " + t.getMessage());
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
                            try {
                                if (chain.getThisObject() instanceof Context) {
                                    initPhoneContext((Context) chain.getThisObject());
                                }
                            } catch (Throwable t) {
                                log(Log.WARN, TAG, "initPhoneContext (PhoneApp) failed: " + t.getMessage());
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
                    try {
                        List<Object> args = chain.getArgs();
                        for (Object arg : args) {
                            if (arg instanceof Context) {
                                initPhoneContext((Context) arg);
                                break;
                            }
                        }
                    } catch (Throwable t) {
                        // 绝不能让 Hook 里的异常穿透到 InboundSmsHandler 的构造流程
                        log(Log.WARN, TAG, "initPhoneContext (InboundSmsHandler) failed: " + t.getMessage());
                    }
                    return result;
                });
            }
            log(Log.INFO, TAG, "Hooked InboundSmsHandler constructors");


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
                        if (System.currentTimeMillis() < mFailOpenUntil) {
                            XLog.w("SMS hook in fail-open window, delivering without processing");
                            return chain.proceed();
                        }
                        boolean block = false;
                        try {
                            mInDispatch.set(Boolean.TRUE);
                            List<Object> args = chain.getArgs();
                            if (args.size() > 0 && args.get(0) instanceof Intent) {
                                Intent intent = (Intent) args.get(0);
                                if (Telephony.Sms.Intents.SMS_DELIVER_ACTION.equals(intent.getAction())) {
                                    XLog.i("dispatchIntent hook: SMS_DELIVER entered");
                                    Object receiver = (finalReceiverIdx >= 0 && finalReceiverIdx < args.size()) ? args.get(finalReceiverIdx) : null;
                                    block = handleSmsDeliver(chain.getThisObject(), intent, receiver);
                                }
                            }
                            mHookFailures.set(0);
                        } catch (Throwable t) {
                            // fail-open：任何 Hook 异常都不允许阻止短信投递
                            XLog.e("dispatchIntent hook failed (message will be delivered)", t);
                            if (mHookFailures.incrementAndGet() >= 3) {
                                mFailOpenUntil = System.currentTimeMillis() + FAIL_OPEN_WINDOW_MS;
                                XLog.e("SMS hook failed 3 times, fail-open for " + (FAIL_OPEN_WINDOW_MS / 60000) + " min");
                            }
                            block = false;
                        } finally {
                            mInDispatch.remove();
                        }
                        if (block) {
                            try {
                                log(Log.INFO, TAG, "SMS message blocked by XposedSmsCode");
                            } catch (Throwable ignored) {
                            }
                            return null;
                        }
                        return chain.proceed();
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

    /** 短信 App 的专门 hook：通知读取 + 厂商适配（见 xp/hook/mms） */
    private void hookMmsApp(ClassLoader classLoader) {
        if (!mMmsNotificationHandler.isSupported()) {
            log(Log.INFO, TAG, "com.android.mms is not an adapted vendor app, keep generic rules");
            return;
        }
        try {
            Class<?> nmClass = Class.forName("android.app.NotificationManager", true, classLoader);
            int hooked = 0;
            for (Method m : nmClass.getDeclaredMethods()) {
                if (!"notify".equals(m.getName())) {
                    continue;
                }
                Class<?>[] p = m.getParameterTypes();
                boolean twoArg = p.length == 2 && p[0] == int.class && p[1] == Notification.class;
                boolean threeArg = p.length == 3 && p[0] == String.class && p[1] == int.class
                        && p[2] == Notification.class;
                if (!twoArg && !threeArg) {
                    continue;
                }
                final int notificationIndex = p.length - 1;
                final boolean hasTag = threeArg;
                hook(m).intercept(chain -> {
                    boolean suppress = false;
                    try {
                        List<Object> args = chain.getArgs();
                        String tag = null;
                        if (hasTag && !args.isEmpty() && args.get(0) instanceof String) {
                            tag = (String) args.get(0);
                        }
                        if (notificationIndex < args.size()
                                && args.get(notificationIndex) instanceof Notification) {
                            suppress = mMmsNotificationHandler.handle(
                                    (Notification) args.get(notificationIndex), tag);
                        }
                    } catch (Throwable t) {
                        log(Log.WARN, TAG, "Failed to inspect mms notification: " + t.getMessage());
                    }
                    if (suppress) {
                        // 标记已读 / 拦截短信 都会把这条通知压掉
                        return null;
                    }
                    return chain.proceed();
                });
                hooked++;
            }
            log(Log.INFO, TAG, "Hooked " + hooked + " NotificationManager#notify in com.android.mms");
        } catch (Throwable t) {
            log(Log.ERROR, TAG, "Failed to hook com.android.mms", t);
        }
    }

    /** system_server 启动早期 AM 未就绪，延迟重试注册 ping 接收器 */
    private void schedulePingRegistration(Context sysCtx, BroadcastReceiver rx, IntentFilter filter) {
        Thread thread = new Thread(() -> {
            for (int attempt = 1; attempt <= 20; attempt++) {
                try {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        sysCtx.registerReceiver(rx, filter, Context.RECEIVER_EXPORTED);
                    } else {
                        sysCtx.registerReceiver(rx, filter);
                    }
                    log(Log.INFO, TAG, "Registered ACTION_PING_ACTIVATION receiver in system_server (attempt "
                            + attempt + ")");
                    return;
                } catch (Throwable t) {
                    if (attempt == 20) {
                        log(Log.WARN, TAG, "Failed to register ping receiver after retries: " + t.getMessage());
                        return;
                    }
                    try {
                        Thread.sleep(2000L);
                    } catch (InterruptedException interrupted) {
                        return;
                    }
                }
            }
        }, "XSmsCodePingRegister");
        thread.setDaemon(true);
        thread.start();
    }
    private void mmsLog(int priority, String message) {
        log(priority, TAG, message);
        // 短信 App 进程写不了电话进程的日志目录，转发给电话进程落盘，导出日志才能看到
        try {
            Context ctx = com.linflame.xposedsmscode.xp.hook.mms.MmsUtils.currentApplicationContext();
            if (ctx != null) {
                Intent intent = new Intent(MMS_LOG_ACTION)
                        .setPackage(ANDROID_PHONE_PACKAGE)
                        .putExtra("priority", priority)
                        .putExtra("message", message);
                ctx.sendBroadcast(intent);
            }
        } catch (Throwable ignored) {
        }
    }

    private void registerMmsLogReceiver(Context context) {
        try {
            BroadcastReceiver rx = new BroadcastReceiver() {
                @Override
                public void onReceive(Context ctx, Intent intent) {
                    if (intent == null) {
                        return;
                    }
                    String message = intent.getStringExtra("message");
                    if (!TextUtils.isEmpty(message)) {
                        XLog.i("[mms] %s", message);
                    }
                }
            };
            IntentFilter filter = new IntentFilter(MMS_LOG_ACTION);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.registerReceiver(rx, filter, Context.RECEIVER_EXPORTED);
            } else {
                context.registerReceiver(rx, filter);
            }
            log(Log.INFO, TAG, "Registered mms log receiver in phone process");
        } catch (Throwable t) {
            log(Log.WARN, TAG, "Failed to register mms log receiver: " + t.getMessage());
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
                registerMmsLogReceiver(mPhoneContext);
                com.linflame.xposedsmscode.xp.hook.mms.MmsCodeBridge.register(
                        mPhoneContext, mPluginContext, this::mmsLog);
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
            try {
                SmsRawTableCleaner.purgeOldRawRows(mPhoneContext);
                SmsRawTableCleaner.purgeStaleRawRows(mPhoneContext);
            } catch (Throwable t) {
                XLog.e("Raw purge failed (continue parsing)", t);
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

    /** 连续 Hook 异常次数与 fail-open 截止时间：异常过多时只放行、不处理。 */
    private final java.util.concurrent.atomic.AtomicInteger mHookFailures = new java.util.concurrent.atomic.AtomicInteger(0);
    private static final long FAIL_OPEN_WINDOW_MS = 10 * 60 * 1000L;
    private static volatile long mFailOpenUntil = 0L;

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
            // 开机早期 ActivityManager 还没就绪，直接注册会 NPE；放到后台线程重试
            schedulePingRegistration(sysCtx, rx, f);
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
