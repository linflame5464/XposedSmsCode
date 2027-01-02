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
import androidx.core.content.ContextCompat;

import com.linflame.xposedsmscode.BuildConfig;
import com.linflame.xposedsmscode.R;
import com.linflame.xposedsmscode.core.constant.ModulePlatform;
import com.linflame.xposedsmscode.core.constant.NotificationConst;
import com.linflame.xposedsmscode.core.util.NotificationUtils;
import com.linflame.xposedsmscode.core.log.XLog;
import com.linflame.xposedsmscode.core.prefs.PrefBridge;
import com.linflame.xposedsmscode.core.prefs.PrefSyncUtils;
import com.linflame.xposedsmscode.core.prefs.XSPUtils;
import com.linflame.xposedsmscode.feature.store.EntityStoreManager;
import com.linflame.xposedsmscode.xp.hook.code.ProcessedSmsStore;
import com.linflame.xposedsmscode.xp.hook.sms.DispatchGuard;
import com.linflame.xposedsmscode.xp.hook.sms.SmsEnvelope;
import com.linflame.xposedsmscode.xp.hook.sms.SmsExecutors;
import com.linflame.xposedsmscode.xp.hook.code.CopyCodeReceiver;
import com.linflame.xposedsmscode.xp.hook.sms.SmsPipeline;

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
    private static final String REQUEST_PERMISSION = SMSCODE_PACKAGE + ".permission.MODULE_REQUEST";
    private static final String SMS_HANDLER_CLASS = "com.android.internal.telephony.InboundSmsHandler";
    private static final int EVENT_BROADCAST_COMPLETE = 3;

    private volatile Context mPhoneContext;
    private volatile Context mPluginContext;
    private volatile boolean mDeliveryHookReady;
    // Accessed only on the single maintenance thread, never on the SMS delivery thread.
    private boolean mPreferencesStarted;
    private final DispatchGuard mDispatch = new DispatchGuard();
    private final DispatchGuard mNotificationDispatch = new DispatchGuard();
    private final ActivationHeartbeat mHeartbeat = new ActivationHeartbeat(this::getApiVersion);
    private final java.util.concurrent.atomic.AtomicBoolean mProviderHooked = new java.util.concurrent.atomic.AtomicBoolean(false);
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
        if (!ModulePlatform.supportsIntegration() || !ModulePlatform.supportsRuntimeApi(getApiVersion())) return;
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
        if (!ModulePlatform.supportsIntegration() || !ModulePlatform.supportsRuntimeApi(getApiVersion())) return;
        hookSystemServer(param.getClassLoader());
    }

    private void hookOwnModule(ClassLoader classLoader) {
        try {
            Class<?> moduleUtilsClass = Class.forName("com.linflame.xposedsmscode.core.system.ModuleUtils", true, classLoader);
            Method getModuleVersionMethod = moduleUtilsClass.getDeclaredMethod("getModuleVersion");
            hook(getModuleVersionMethod).intercept(chain -> BuildConfig.MODULE_VERSION);

            Method getApiVersionMethod = moduleUtilsClass.getDeclaredMethod("getApiVersion");
            int apiVersion = getApiVersion();
            hook(getApiVersionMethod).intercept(chain -> apiVersion);

            log(Log.INFO, TAG, "Hooked ModuleUtils: reported module version " + BuildConfig.MODULE_VERSION + ", API " + apiVersion);
        } catch (Throwable t) {
            log(Log.ERROR, TAG, "Failed to hook ModuleUtils in own package: " + t.getClass().getSimpleName());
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
                                log(Log.WARN, TAG, "initPhoneContext (Instrumentation) failed: " + t.getClass().getSimpleName());
                            }
                            return result;
                        });
                        log(Log.INFO, TAG, "Hooked Instrumentation#callApplicationOnCreate in com.android.phone");
                        break;
                    }
                }
            } catch (Throwable t) {
                log(Log.WARN, TAG, "Failed to hook Instrumentation#callApplicationOnCreate: " + t.getClass().getSimpleName());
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
                        log(Log.WARN, TAG, "initPhoneContext (Application) failed: " + t.getClass().getSimpleName());
                    }
                    return result;
                });
                log(Log.INFO, TAG, "Hooked Application#onCreate in com.android.phone");
            } catch (Throwable t) {
                log(Log.WARN, TAG, "Failed to hook Application#onCreate in phone: " + t.getClass().getSimpleName());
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
                                log(Log.WARN, TAG, "initPhoneContext (PhoneApp) failed: " + t.getClass().getSimpleName());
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
                        log(Log.WARN, TAG, "initPhoneContext (InboundSmsHandler) failed: " + t.getClass().getSimpleName());
                    }
                    return result;
                });
            }
            log(Log.INFO, TAG, "Hooked InboundSmsHandler constructors");


            // Do not short-circuit OEM methods with an unknown return contract.
            int hookedDispatchCount = 0;
            for (Method method : handlerClass.getDeclaredMethods()) {
                if ("dispatchIntent".equals(method.getName()) && method.getReturnType() == void.class) {
                    int receiverIdx = -1;
                    Class<?>[] paramTypes = method.getParameterTypes();
                    for (int i = 0; i < paramTypes.length; i++) {
                        if (BroadcastReceiver.class.isAssignableFrom(paramTypes[i])) {
                            receiverIdx = i;
                            break;
                        }
                    }
                    final int finalReceiverIdx = receiverIdx;
                    hook(method).intercept(chain -> mDispatch.run(() -> {
                        boolean block = false;
                        try {
                            List<Object> args = chain.getArgs();
                            if (args.size() > 0 && args.get(0) instanceof Intent) {
                                Intent intent = (Intent) args.get(0);
                                if (Telephony.Sms.Intents.SMS_DELIVER_ACTION.equals(intent.getAction())) {
                                    Object receiver = (finalReceiverIdx >= 0 && finalReceiverIdx < args.size()) ? args.get(finalReceiverIdx) : null;
                                    block = handleSmsDeliver(chain.getThisObject(), intent, receiver);
                                }
                            }
                        } catch (Throwable t) {
                            XLog.w("Cannot inspect delivery; allowing original (%s)", t.getClass().getSimpleName());
                        }
                        // Never catch or repeat a system exception, and keep the guard across proceed().
                        return block ? null : chain.proceed();
                    }, chain::proceed));
                    hookedDispatchCount++;
                    if (hookedDispatchCount == 1) {
                        mDeliveryHookReady = true;
                        mHeartbeat.send(mPhoneContext, ANDROID_PHONE_PACKAGE);
                    }
                }
            }
            log(Log.INFO, TAG, "Hooked " + hookedDispatchCount + " InboundSmsHandler#dispatchIntent overloads");

            // 7. 兜底：有些厂商的副卡短信走云推送，由短信 App 直接写 Provider，
            //    完全不经过 InboundSmsHandler。Provider 写入统一经过
            //    ContentProvider$Transport，且该框架类一定可加载。
            hookContentProviderTransport();

        } catch (Throwable t) {
            log(Log.ERROR, TAG, "Failed to hook InboundSmsHandler: " + t.getClass().getSimpleName());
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
                hook(m).intercept(chain -> mNotificationDispatch.run(() -> {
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
                        log(Log.WARN, TAG, "Failed to inspect mms notification: " + t.getClass().getSimpleName());
                    }
                    return suppress ? null : chain.proceed();
                }, chain::proceed));
                hooked++;
            }
            log(Log.INFO, TAG, "Hooked " + hooked + " NotificationManager#notify in com.android.mms");
        } catch (Throwable t) {
            log(Log.ERROR, TAG, "Failed to hook com.android.mms: " + t.getClass().getSimpleName());
        }
    }

    /** system_server 启动早期 AM 未就绪，延迟重试注册 ping 接收器 */
    private void schedulePingRegistration(Context sysCtx, BroadcastReceiver rx, IntentFilter filter, int attempt) {
        SmsExecutors.maintenance(() -> {
            if (!ModulePlatform.supportsIntegration()) return;
            try {
                ContextCompat.registerReceiver(sysCtx, rx, filter, REQUEST_PERMISSION, null,
                        ContextCompat.RECEIVER_EXPORTED);
            } catch (Throwable t) {
                if (attempt < 20) schedulePingRegistration(sysCtx, rx, filter, attempt + 1);
                else {
                    mSystemContextInitialized.set(false);
                    log(Log.WARN, TAG, "Failed to register ping receiver after retries");
                }
            }
        }, attempt == 1 ? 0 : 2_000L);
    }
    private void mmsLog(int priority, String message) {
        log(priority, TAG, message);
        // 短信 App 进程写不了电话进程的日志目录，转发给电话进程落盘，导出日志才能看到
        try {
            Context ctx = com.linflame.xposedsmscode.xp.hook.mms.MmsUtils.currentApplicationContext();
            if (ctx != null) {
                Intent intent = new Intent(MMS_LOG_ACTION)
                        .setPackage(ANDROID_PHONE_PACKAGE)
                        .putExtra("priority", priority);
                ctx.sendBroadcast(intent, android.Manifest.permission.MODIFY_PHONE_STATE);
            }
        } catch (Throwable ignored) {
        }
    }

    private void registerMmsLogReceiver(Context context) {
        if (!ModulePlatform.supportsIntegration()) return;
        try {
            BroadcastReceiver rx = new BroadcastReceiver() {
                @Override
                public void onReceive(Context ctx, Intent intent) {
                    if (intent == null) {
                        return;
                    }
                    // Do not write arbitrary cross-process strings (including legacy logs) to disk.
                    if (intent.getIntExtra("priority", Log.INFO) >= Log.WARN) XLog.w("[mms] adapter warning");
                    else XLog.d("[mms] adapter event");
                }
            };
            IntentFilter filter = new IntentFilter(MMS_LOG_ACTION);
            ContextCompat.registerReceiver(context, rx, filter, android.Manifest.permission.RECEIVE_SMS,
                    null, ContextCompat.RECEIVER_EXPORTED);
            log(Log.INFO, TAG, "Registered mms log receiver in phone process");
        } catch (Throwable t) {
            log(Log.WARN, TAG, "Failed to register mms log receiver: " + t.getClass().getSimpleName());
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
        if (!ModulePlatform.supportsIntegration()) return;
        if (!mProviderHooked.compareAndSet(false, true)) return;
        try {
            Class<?> transportClass = Class.forName("android.content.ContentProvider$Transport");
            // Android 14+ 是 insert(AttributionSource, Uri, ContentValues, Bundle)；
            // 旧版本是 insert(Uri, ContentValues)。两种都兼容。
            Method insert = null;
            try {
                Class<?> attributionSource = Class.forName("android.content.AttributionSource");
                insert = findDeclaredMethod(transportClass, "insert",
                        attributionSource, Uri.class, ContentValues.class, android.os.Bundle.class);
            } catch (Throwable ignored) {
                // Android 8–11 and some OEM builds use the two-argument insert below.
            }
            int uriIndex = 1;
            int valuesIndex = 2;
            if (insert == null) {
                insert = findDeclaredMethod(transportClass, "insert", Uri.class, ContentValues.class);
                uriIndex = 0;
                valuesIndex = 1;
            }
            if (insert == null) {
                log(Log.WARN, TAG, "ContentProvider$Transport#insert not found");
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
                    log(Log.ERROR, TAG, "Error in provider insert hook: " + t.getClass().getSimpleName());
                }
                return chain.proceed();
            });
            log(Log.INFO, TAG, "Hooked ContentProvider$Transport#insert (" + insert + ")");
        } catch (Throwable t) {
            log(Log.ERROR, TAG, "Failed to hook ContentProvider$Transport: " + t.getClass().getSimpleName());
        }
    }

    /** Only consider explicit inbox operations; a missing type on an arbitrary path is not enough. */
    private boolean shouldBlockProviderInsert(Uri uri, ContentValues values) {
        if (!ModulePlatform.supportsIntegration()) return false;
        if (uri == null || values == null || mPhoneContext == null) return false;
        if (!Telephony.Sms.CONTENT_URI.equals(uri) && !Telephony.Sms.Inbox.CONTENT_URI.equals(uri)) return false;
        Integer type = getIntegerSafe(values, "type");
        if (type == null ? values.containsKey("type") || !Telephony.Sms.Inbox.CONTENT_URI.equals(uri)
                : type != Telephony.Sms.MESSAGE_TYPE_INBOX) return false;
        // Transport is reached before the provider's own authorization checks.
        if (Binder.getCallingUid() != android.os.Process.myUid()
                && mPhoneContext.checkCallingPermission("android.permission.WRITE_SMS")
                != android.content.pm.PackageManager.PERMISSION_GRANTED) return false;
        SharedPreferences sp = getModulePreferences();
        if (!XSPUtils.isEnabled(sp) || !XSPUtils.blockSmsEnabled(sp)) return false;

        String address = values.getAsString("address");
        String body = values.getAsString("body");
        if (TextUtils.isEmpty(address) || TextUtils.isEmpty(body)) {
            return false;
        }

        // SIM 路由：云短信没有 Intent，只能从 ContentValues 里读。
        int subIdRaw = com.linflame.xposedsmscode.core.sms.SmsRoutingUtils.readSubId(values);

        // MIUI/HyperOS 云短信只给 sim_id，它其实是 **subscriptionId**，不是卡槽下标：
        //   电信 subId=1 -> slotIndex 1；广电 subId=2 -> slotIndex 0。
        // 所以拿它当 subId 用，再反查卡槽；当成下标会整个错位。
        if (subIdRaw < 0) {
            Integer simId = com.linflame.xposedsmscode.core.sms.SmsRoutingUtils.readSimId(values);
            if (simId != null && simId >= 0) {
                subIdRaw = simId;
            }
        }

        int slotRaw = com.linflame.xposedsmscode.core.sms.SmsRoutingUtils.readSlot(values);
        if (slotRaw < 0 && subIdRaw >= 0) {
            slotRaw = com.linflame.xposedsmscode.core.sms.SmsRoutingUtils
                    .resolveSlot(mPhoneContext, subIdRaw, null);
        }
        if (subIdRaw < 0 && slotRaw >= 0) {
            subIdRaw = com.linflame.xposedsmscode.core.sms.SmsRoutingUtils
                    .getSubIdForSlot(mPhoneContext, slotRaw);
        }

        // sim_id 的语义在 MIUI 上不可靠（不同通道给的值含义不一致），
        // 超出实际卡槽数就直接判为未知，宁可空着也别标错卡。
        if (slotRaw >= 0) {
            int modemCount = 1;
            try {
                android.telephony.TelephonyManager tm =
                        mPhoneContext.getSystemService(android.telephony.TelephonyManager.class);
                if (tm != null) {
                    modemCount = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R
                            ? Math.max(1, tm.getActiveModemCount())
                            : Math.max(1, tm.getPhoneCount());
                }
            } catch (Throwable ignored) {
            }
            if (slotRaw >= modemCount) {
                XLog.d("Ignoring invalid provider routing metadata");
                slotRaw = -1;
                subIdRaw = -1;
            }
        }

        Integer subId = subIdRaw >= 0 ? subIdRaw : null;
        Integer simSlot = slotRaw >= 0 ? slotRaw : null;
        Long date = getLongSafe(values, "date");
        SmsEnvelope envelope = SmsEnvelope.fromParts(address, body, date != null ? date : 0L, subId, simSlot);
        return SmsPipeline.process(mPluginContext, mPhoneContext, envelope, sp, null).isBlockSms();
    }

    /**
     * 响应 App 的「导出日志」请求：读自己的日志文件，把内容广播回去。
     *
     * <p>App 读不到 com.android.phone 的私有目录，走 su 又要给它 root 授权，
     * 而模块本身不需要 root 就能用，所以改成这条广播通道。</p>
     */
    private void registerLogExportReceiver(Context context) {
        if (!ModulePlatform.supportsIntegration() || mLogExportReceiver != null) return;
        try {
            BroadcastReceiver receiver = new BroadcastReceiver() {
                @Override
                public void onReceive(Context ctx, Intent intent) {
                    if (intent == null || intent.getAction() == null) {
                        return;
                    }
                    String action = intent.getAction();
                    boolean isExport = com.linflame.xposedsmscode.core.log.LogExportProtocol
                            .ACTION_REQUEST.equals(action);
                    boolean isClear = com.linflame.xposedsmscode.core.log.LogExportProtocol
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
                    if (sender != null && !SMSCODE_PACKAGE.equals(sender)) {
                        XLog.i("log request ignored (not %s)", SMSCODE_PACKAGE);
                        return;
                    }
                    try {
                        if (isClear) {
                            boolean ok = XLog.clearFiles();
                            Intent reply = new Intent(
                                    com.linflame.xposedsmscode.core.log.LogExportProtocol.ACTION_CLEAR_RESULT)
                                    .setPackage(SMSCODE_PACKAGE)
                                    .putExtra(
                                            com.linflame.xposedsmscode.core.log.LogExportProtocol.EXTRA_OK,
                                            ok);
                            context.sendBroadcast(reply);
                            // 用框架日志记录，避免清空后又写回文件、重新生成日志
                            log(Log.INFO, TAG, "Cleared log files: " + ok);
                            return;
                        }

                        String text = XLog.readForExport();
                        Intent reply = new Intent(
                                com.linflame.xposedsmscode.core.log.LogExportProtocol.ACTION_RESULT)
                                .setPackage(SMSCODE_PACKAGE)
                                .putExtra(
                                        com.linflame.xposedsmscode.core.log.LogExportProtocol.EXTRA_TEXT,
                                        text);
                        context.sendBroadcast(reply);
                        log(Log.INFO, TAG, "Exported module log");
                    } catch (Throwable t) {
                        log(Log.ERROR, TAG, "Failed to handle log request: " + t.getClass().getSimpleName());
                    }
                }
            };
            IntentFilter filter = new IntentFilter(
                    com.linflame.xposedsmscode.core.log.LogExportProtocol.ACTION_REQUEST);
            filter.addAction(
                    com.linflame.xposedsmscode.core.log.LogExportProtocol.ACTION_CLEAR);
            ContextCompat.registerReceiver(context, receiver, filter, REQUEST_PERMISSION, null,
                    ContextCompat.RECEIVER_EXPORTED);
            mLogExportReceiver = receiver;
            log(Log.INFO, TAG, "Registered log export receiver");
        } catch (Throwable t) {
            log(Log.WARN, TAG, "Failed to register log export receiver: " + t.getClass().getSimpleName());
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
                mPluginContext = mPhoneContext.createPackageContext(SMSCODE_PACKAGE, 0);
            } catch (Throwable t) {
                log(Log.WARN, TAG, "createPackageContext failed, fallback to mPhoneContext: " + t.getClass().getSimpleName());
                mPluginContext = mPhoneContext;
            }
            try {
                initNotificationChannel();
                registerPrefChangeReceiver(mPhoneContext);
                // Subscribe before checking storage so an unlock during startup cannot be missed.
                registerActivationReceivers(mPhoneContext);
                startPreferencesWhenUnlocked();
                if (mDeliveryHookReady) mHeartbeat.send(mPhoneContext, ANDROID_PHONE_PACKAGE);
                registerLogExportReceiver(mPhoneContext);
                registerMmsLogReceiver(mPhoneContext);
                com.linflame.xposedsmscode.xp.hook.mms.MmsCodeBridge.register(
                        mPhoneContext, mPluginContext, this::mmsLog);
                SmsExecutors.maintenance(() -> {
                    java.io.File files = mPhoneContext.getFilesDir();
                    if (files != null) EntityStoreManager.clearLegacyPreviousMessage(new java.io.File(files, "xsmscode"));
                    ProcessedSmsStore.initialize(mPhoneContext);
                }, 0);
                log(Log.INFO, TAG, "Phone context initialized successfully");
            } catch (Throwable t) {
                log(Log.ERROR, TAG, "Failed to initialize phone context / plugin context: " + t.getClass().getSimpleName());
            }
        }
    }

    private void registerPrefChangeReceiver(Context context) {
        if (!ModulePlatform.supportsIntegration()) return;
        try {
            BroadcastReceiver rx = new BroadcastReceiver() {
                @Override
                public void onReceive(Context ctx, Intent intent) {
                    if (intent == null) return;
                    android.os.Bundle extras = intent.getExtras();
                    if (extras != null && PrefBridge.isUserUnlocked(ctx)) {
                        PrefBridge.updateCachedPreferences(extras);
                        SmsExecutors.maintenance(ModernHookEntry.this::registerCopyCodeReceiver, 0);
                        log(Log.INFO, TAG, "Preferences synchronized in real-time in phone process");
                    }
                }
            };
            IntentFilter filter = new IntentFilter(PrefSyncUtils.ACTION_PREF_CHANGED);
            ContextCompat.registerReceiver(context, rx, filter, REQUEST_PERMISSION, null,
                    ContextCompat.RECEIVER_EXPORTED);
            log(Log.INFO, TAG, "Registered pref change receiver in phone process");
        } catch (Throwable t) {
            log(Log.WARN, TAG, "Failed to register pref change receiver: " + t.getClass().getSimpleName());
        }
    }

    private void startPreferencesWhenUnlocked() {
        SmsExecutors.maintenance(() -> {
            if (mPreferencesStarted || !PrefBridge.isUserUnlocked(mPhoneContext)) return;
            mPreferencesStarted = true;
            requestPrefSync(mPhoneContext);
            PrefBridge.clearLegacyCache(mPhoneContext);
            loadInitialPreferences(0);
        }, 0);
    }

    private void loadInitialPreferences(int attempt) {
        // Broadcasts can populate the cache during backoff. Never delay or replay a delivery.
        if (getModulePreferences() != null) {
            registerCopyCodeReceiver();
        } else if (attempt < 2) {
            SmsExecutors.maintenance(() -> loadInitialPreferences(attempt + 1), attempt == 0 ? 500 : 2000);
        }
    }

    private void requestPrefSync(Context context) {
        try {
            Intent req = new Intent(PrefSyncUtils.ACTION_REQUEST_PREF_SYNC);
            req.setPackage(SMSCODE_PACKAGE);
            context.sendBroadcast(req);
            log(Log.INFO, TAG, "Requested pref sync from module app");
        } catch (Throwable ignored) {}
    }

    private void registerActivationReceivers(Context context) {
        if (!ModulePlatform.supportsIntegration()) return;
        try {
            BroadcastReceiver rx = new BroadcastReceiver() {
                @Override
                public void onReceive(Context ctx, Intent intent) {
                    if (intent != null && Intent.ACTION_USER_UNLOCKED.equals(intent.getAction())) {
                        startPreferencesWhenUnlocked();
                    }
                    if (mDeliveryHookReady) mHeartbeat.send(mPhoneContext, ANDROID_PHONE_PACKAGE);
                }
            };
            IntentFilter filter = new IntentFilter();
            filter.addAction("com.linflame.xposedsmscode.ACTION_PING_ACTIVATION");
            filter.addAction(Intent.ACTION_USER_UNLOCKED);
            ContextCompat.registerReceiver(context, rx, filter, REQUEST_PERMISSION, null,
                    ContextCompat.RECEIVER_EXPORTED);
            log(Log.INFO, TAG, "Registered activation ping/unlock receivers in phone process");
        } catch (Throwable t) {
            log(Log.WARN, TAG, "Failed to register activation receivers: " + t.getClass().getSimpleName());
        }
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
        return PrefBridge.loadPreferences(mPhoneContext);
    }

    private void initNotificationChannel() {
        if (mPhoneContext != null && mPluginContext != null) {
            try {
                String channelId = NotificationConst.CHANNEL_ID_SMSCODE_NOTIFICATION;
                String channelName = mPluginContext.getString(R.string.channel_name_smscode_notification);
                NotificationUtils.createNotificationChannel(mPhoneContext, channelId, channelName, NotificationManager.IMPORTANCE_HIGH);
                log(Log.INFO, TAG, "Initialized notification channel");
            } catch (Throwable t) {
                log(Log.ERROR, TAG, "Failed to init notification channel: " + t.getClass().getSimpleName());
            }
        }
    }

    private void registerCopyCodeReceiver() {
        if (mPhoneContext != null) {
            try {
                SharedPreferences sp = PrefBridge.latest(null);
                if (sp == null) return;
                XLog.setLogLevel(XSPUtils.isVerboseLogMode(sp) ? Log.VERBOSE : BuildConfig.LOG_LEVEL);
                if (XSPUtils.isEnabled(sp) && XSPUtils.showCodeNotification(sp)) {
                    CopyCodeReceiver.registerMe(mPhoneContext);
                    log(Log.INFO, TAG, "Registered CopyCodeReceiver");
                } else {
                    CopyCodeReceiver.unregisterMe(mPhoneContext);
                    log(Log.INFO, TAG, "Unregistered CopyCodeReceiver (notification disabled)");
                }
            } catch (Throwable t) {
                log(Log.ERROR, TAG, "Failed to update CopyCodeReceiver: " + t.getClass().getSimpleName());
            }
        }
    }

    private boolean handleSmsDeliver(Object handler, Intent intent, Object receiver) {
        if (mPhoneContext == null) initPhoneContext(getContextFromHandler(handler));
        if (mPhoneContext == null) return false;
        return SmsPipeline.process(mPluginContext, mPhoneContext, SmsEnvelope.fromIntent(intent),
                getModulePreferences(), new SmsPipeline.Delivery(handler, receiver, EVENT_BROADCAST_COMPLETE))
                .isBlockSms();
    }

    private final java.util.concurrent.atomic.AtomicBoolean mSystemServerHooked = new java.util.concurrent.atomic.AtomicBoolean(false);


    private void hookSystemServer(ClassLoader classLoader) {
        if (!mSystemServerHooked.compareAndSet(false, true)) {
            log(Log.INFO, TAG, "System server already hooked, skipping duplicate hook");
            return;
        }

        try {
            com.linflame.xposedsmscode.xp.hook.permission.PermissionManagerServiceHooks.start(classLoader, this);
        } catch (Throwable t) {
            log(Log.WARN, TAG, "Failed to hook system server permissions: " + t.getClass().getSimpleName());
        }
        try {
            com.linflame.xposedsmscode.xp.hook.permission.InputManagerServiceHooks.start(classLoader, this);
        } catch (Throwable t) {
            log(Log.WARN, TAG, "Failed to hook InputManagerService: " + t.getClass().getSimpleName());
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
                            log(Log.WARN, TAG, "Error in systemReady hook: " + t.getClass().getSimpleName());
                        }
                        return res;
                    });
                    log(Log.INFO, TAG, "Hooked ActivityManagerService#systemReady");
                    break;
                }
            }
        } catch (Throwable t) {
            log(Log.WARN, TAG, "Failed to hook ActivityManagerService#systemReady: " + t.getClass().getSimpleName());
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
            BroadcastReceiver rx = new BroadcastReceiver() {
                @Override
                public void onReceive(Context ctx, Intent intent) {
                    mHeartbeat.send(sysCtx, SYSTEM_SERVER_PACKAGE);
                }
            };
            IntentFilter f = new IntentFilter("com.linflame.xposedsmscode.ACTION_PING_ACTIVATION");
            f.addAction(Intent.ACTION_USER_UNLOCKED);
            schedulePingRegistration(sysCtx, rx, f, 1);
            mHeartbeat.send(sysCtx, SYSTEM_SERVER_PACKAGE);
        } catch (Throwable t) {
            mSystemContextInitialized.set(false);
            log(Log.WARN, TAG, "Failed to register ping receiver in system_server: " + t.getClass().getSimpleName());
        }
    }
}
