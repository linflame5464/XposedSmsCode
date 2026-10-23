package com.linflame.xposedsmscode.xp.hook.code;

import android.app.NotificationManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;
import android.os.Bundle;
import android.os.UserHandle;
import android.provider.Telephony;

import com.linflame.xposedsmscode.BuildConfig;
import com.linflame.xposedsmscode.R;
import com.linflame.xposedsmscode.common.constant.NotificationConst;
import com.linflame.xposedsmscode.common.constant.PrefConst;
import com.linflame.xposedsmscode.common.utils.NotificationUtils;
import com.linflame.xposedsmscode.common.utils.PrefBridge;
import com.linflame.xposedsmscode.common.utils.XLog;
import com.linflame.xposedsmscode.common.utils.XSPUtils;
import com.linflame.xposedsmscode.xp.helper.XposedWrapper;
import com.linflame.xposedsmscode.xp.hook.BaseHook;

import java.lang.reflect.Method;

import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XSharedPreferences;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage;

/**
 * Hook class com.android.internal.telephony.InBoundSmsHandler
 */
public class SmsHandlerHook extends BaseHook {

    public static final String ANDROID_PHONE_PACKAGE = "com.android.phone";

    private static final String TELEPHONY_PACKAGE = "com.android.internal.telephony";
    private static final String SMS_HANDLER_CLASS = TELEPHONY_PACKAGE + ".InboundSmsHandler";
    private static final String SMS_BROADCAST_UNDELIVERED_CLASS = TELEPHONY_PACKAGE + ".SmsBroadcastUndelivered";
    private static final String SMSCODE_PACKAGE = BuildConfig.APPLICATION_ID;

    // Host App Context
    private Context mPhoneContext;
    // Plugin App Context
    private Context mPluginContext;

    @Override
    public void onLoadPackage(XC_LoadPackage.LoadPackageParam lpparam) {
        if (ANDROID_PHONE_PACKAGE.equals(lpparam.packageName)) {
            XLog.i("SmsCode initializing");
            printDeviceInfo();
            try {
                hookSmsHandler(lpparam.classLoader);
            } catch (Throwable e) {
                XLog.e("Failed to hook SmsHandler", e);
            }
            XLog.i("SmsCode initialize completely");
        }
    }

    @SuppressWarnings("deprecation")
    private static void printDeviceInfo() {
        XLog.i("Phone manufacturer: %s", Build.MANUFACTURER);
        XLog.i("Phone model: %s", Build.MODEL);
        XLog.i("Android version: %s", Build.VERSION.RELEASE);
        int xposedVersion;
        try {
            xposedVersion = XposedBridge.getXposedVersion();
        } catch (Throwable e) {
            xposedVersion = XposedBridge.XPOSED_BRIDGE_VERSION;
        }
        XLog.i("Xposed bridge version: %d", xposedVersion);
        XLog.i("SmsCode version: %s (%d)", BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE);
    }

    private void hookSmsHandler(ClassLoader classloader) {
        hookConstructor(classloader);
        hookDispatchIntent(classloader);
        hookSmsBroadcastUndelivered(classloader);
    }

    /**
     * 开机时系统会用 SmsBroadcastUndelivered 重新派发 raw 表中未完成的短信。
     * 在它开始扫描之前，先把上个版本残留的验证码短信清掉，避免开机瞬间
     * 所有历史验证码被重新派发出来。
     */
    private void hookSmsBroadcastUndelivered(ClassLoader classloader) {
        Class<?> undeliveredClass = XposedWrapper.findClass(SMS_BROADCAST_UNDELIVERED_CLASS, classloader);
        if (undeliveredClass == null) {
            return;
        }
        XposedWrapper.hookAllConstructors(undeliveredClass, new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) {
                try {
                    for (Object arg : param.args) {
                        if (arg instanceof Context) {
                            Context context = (Context) arg;
                            SmsRawTableCleaner.purgePendingCodeSms(context, PrefBridge.loadPreferences(context));
                            return;
                        }
                    }
                } catch (Throwable t) {
                    XLog.w("Purge stale raw SMS before SmsBroadcastUndelivered failed: %s", t.getMessage());
                }
            }
        });
        XLog.d("Hooked SmsBroadcastUndelivered for raw table cleanup");
    }

    private void hookConstructor(ClassLoader classloader) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            // Android 14+
            hookConstructor34(classloader);
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            // Android 11+
            hookConstructor30(classloader);
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            // Android 7.0 ~ 10 (api 24 - 29)
            hookConstructor24(classloader);
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.KITKAT) {
            // Android 4.4 ~ 6.1 (api 19 - 23)
            hookConstructor19(classloader);
        }
    }

    // Android 14+
    private void hookConstructor34(ClassLoader classLoader) {
        XLog.i("Hooking InboundSmsHandler constructor for android v34+");
//        XposedHelpers.findAndHookConstructor(SMS_HANDLER_CLASS, classLoader,
//                /* name                 */ String.class,
//                /* context              */ Context.class,
//                /* storageMonitor       */ TELEPHONY_PACKAGE + ".SmsStorageMonitor",
//                /* phone                */ TELEPHONY_PACKAGE + ".Phone",
//                /* cellBroadcastHandler */ TELEPHONY_PACKAGE + ".CellBroadcastHandler",
//                /* smsDispatchersController */ TELEPHONY_PACKAGE + ".SmsDispatchersController",
//                new ConstructorHook());
        Class<?> smsHandlerClazz = XposedWrapper.findClass(SMS_HANDLER_CLASS, classLoader);
        if (smsHandlerClazz != null) {
            XposedBridge.hookAllConstructors(smsHandlerClazz, new ConstructorHook());
        }
    }

    // Android 11+
    private void hookConstructor30(ClassLoader classloader) {
        XLog.i("Hooking InboundSmsHandler constructor for android v30+");
        XposedHelpers.findAndHookConstructor(SMS_HANDLER_CLASS, classloader,
                /* name                 */ String.class,
                /* context              */ Context.class,
                /* storageMonitor       */ TELEPHONY_PACKAGE + ".SmsStorageMonitor",
                /* phone                */ TELEPHONY_PACKAGE + ".Phone",
                new ConstructorHook());
    }

    // Android N+
    private void hookConstructor24(ClassLoader classloader) {
        XLog.i("Hooking InboundSmsHandler constructor for android v24+");
        XposedHelpers.findAndHookConstructor(SMS_HANDLER_CLASS, classloader,
                /* name                 */ String.class,
                /* context              */ Context.class,
                /* storageMonitor       */ TELEPHONY_PACKAGE + ".SmsStorageMonitor",
                /* phone                */ TELEPHONY_PACKAGE + ".Phone",
                /* cellBroadcastHandler */ TELEPHONY_PACKAGE + ".CellBroadcastHandler",
                new ConstructorHook());
    }

    // Android KitKat+
    private void hookConstructor19(ClassLoader classloader) {
        XLog.i("Hooking InboundSmsHandler constructor for Android v19+");
        XposedHelpers.findAndHookConstructor(SMS_HANDLER_CLASS, classloader,
                /*                 name */ String.class,
                /*              context */ Context.class,
                /*       storageMonitor */ TELEPHONY_PACKAGE + ".SmsStorageMonitor",
                /*                phone */ TELEPHONY_PACKAGE + ".PhoneBase",
                /* cellBroadcastHandler */ TELEPHONY_PACKAGE + ".CellBroadcastHandler",
                new ConstructorHook());
    }

    private void hookDispatchIntent(ClassLoader classloader) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            hookDispatchIntent29(classloader);
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            hookDispatchIntent23(classloader);
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            hookDispatchIntent21(classloader);
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.KITKAT) {
            hookDispatchIntent19(classloader);
        }
    }

    // Android K
    private void hookDispatchIntent19(ClassLoader classloader) {
        XLog.d("Hooking dispatchIntent() for Android v19+");
        XposedHelpers.findAndHookMethod(SMS_HANDLER_CLASS, classloader, "dispatchIntent",
                /*         intent */ Intent.class,
                /*     permission */ String.class,
                /*          appOp */ int.class,
                /* resultReceiver */ BroadcastReceiver.class,
                new DispatchIntentHook(3));
    }

    // Android L+
    private void hookDispatchIntent21(ClassLoader classloader) {
        XLog.d("Hooking dispatchIntent() for Android v21+");
        XposedHelpers.findAndHookMethod(SMS_HANDLER_CLASS, classloader, "dispatchIntent",
                /*         intent */ Intent.class,
                /*     permission */ String.class,
                /*          appOp */ int.class,
                /* resultReceiver */ BroadcastReceiver.class,
                /*           user */ UserHandle.class,
                new DispatchIntentHook(3));
    }

    // Android M+
    private void hookDispatchIntent23(ClassLoader classloader) {
        XLog.d("Hooking dispatchIntent() for Android v23+");
        XposedHelpers.findAndHookMethod(SMS_HANDLER_CLASS, classloader, "dispatchIntent",
                /*         intent */ Intent.class,
                /*     permission */ String.class,
                /*          appOp */ int.class,
                /*           opts */ Bundle.class,
                /* resultReceiver */ BroadcastReceiver.class,
                /*           user */ UserHandle.class,
                new DispatchIntentHook(4));
    }

    // Android 10+
    private void hookDispatchIntent29(ClassLoader classLoader) {
        XLog.d("Hooking dispatchIntent() for Android v29+");
        // 实际上这是一个通用的方式，不再使用精确匹配来找到对应的 Method，而使用模糊搜索的方式
        // 但是之前分 API 匹配的逻辑在以往 Android 版本的系统之中已经验证通过，故而保留原有逻辑

        Class<?> inboundSmsHandlerClass = XposedWrapper.findClass(SMS_HANDLER_CLASS, classLoader);
        if (inboundSmsHandlerClass == null) {
            XLog.e("Class: %s cannot found", SMS_HANDLER_CLASS);
            return;
        }

        Method[] methods = inboundSmsHandlerClass.getDeclaredMethods();
        Method exactMethod = null;
        final String DISPATCH_INTENT = "dispatchIntent";
        int receiverIndex = 0;
        for (Method method : methods) {
            String methodName = method.getName();
            if (DISPATCH_INTENT.equals(methodName)) {
                exactMethod = method;

                Class<?>[] parameterTypes = method.getParameterTypes();
                for (int i = 0; i < parameterTypes.length; i++) {
                    Class<?> parameterType = parameterTypes[i];
                    if (BroadcastReceiver.class.isAssignableFrom(parameterType)) {
                        // 是否是 BroadcastReceiver 或者其 子类
                        receiverIndex = i;
                    }
                }

                break;
            }
        }

        if (exactMethod == null) {
            XLog.e("Method %s for Class %s cannot found", DISPATCH_INTENT, SMS_HANDLER_CLASS);
            return;
        }

        XposedWrapper.hookMethod(exactMethod, new DispatchIntentHook(receiverIndex));
    }

    private class ConstructorHook extends XC_MethodHook {
        @Override
        protected void afterHookedMethod(MethodHookParam param) throws Throwable {
            try {
                afterConstructorHandler(param);
            } catch (Throwable e) {
                XLog.e("Error occurred in constructor hook", e);
                throw e;
            }
        }
    }

    private void afterConstructorHandler(XC_MethodHook.MethodHookParam param) {
        Context context = (Context) param.args[1];
        if (mPhoneContext == null) {
            mPhoneContext = context;
            try {
                mPluginContext = mPhoneContext.createPackageContext(SMSCODE_PACKAGE,
                        Context.CONTEXT_IGNORE_SECURITY);
                initNotificationChannel();
                registerCopyCodeReceiver();
                sendHeartbeat(mPhoneContext, ANDROID_PHONE_PACKAGE);
            } catch (Exception e) {
                XLog.e("Create plugin context failed: %s", e);
            }
            purgeStaleRawSms();
        }
    }

    /**
     * 兜底清理：如果 SmsBroadcastUndelivered 的 hook 没有生效（部分 ROM 改了类名），
     * 至少在这里把 raw 表中残留的验证码短信清掉，避免开机时被重新派发。
     */
    private void purgeStaleRawSms() {
        if (mPhoneContext == null) {
            return;
        }
        try {
            SharedPreferences sp = PrefBridge.loadPreferences(mPhoneContext);
            SmsRawTableCleaner.purgePendingCodeSms(mPhoneContext, sp);
        } catch (Throwable t) {
            XLog.w("Purge stale raw SMS at startup failed: %s", t.getMessage());
        }
    }

    private void sendHeartbeat(Context context, String fromPkg) {
        if (context == null) return;
        new Thread(() -> {
            try {
                android.os.Bundle extras = new android.os.Bundle();
                extras.putInt("apiVersion", 82);
                extras.putInt("moduleVersion", BuildConfig.MODULE_VERSION);
                extras.putString("fromPackage", fromPkg);
                extras.putLong("timestamp", System.currentTimeMillis());
                context.getContentResolver().call(com.linflame.xposedsmscode.data.db.DBProvider.AUTHORITY_URI, "heartbeat", null, extras);
                XLog.i("Sent legacy activation heartbeat from " + fromPkg);
            } catch (Throwable t) {
                XLog.w("Failed to send legacy activation heartbeat: " + t.getMessage());
            }
        }, "xsmscode-legacy-heartbeat").start();
    }

    private void initNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            String channelId = NotificationConst.CHANNEL_ID_SMSCODE_NOTIFICATION;
            String channelName = getPluginContext().getString(R.string.channel_name_smscode_notification);
            NotificationUtils.createNotificationChannel(mPhoneContext,
                    channelId, channelName, NotificationManager.IMPORTANCE_HIGH);
            XLog.d("Init notification channel succeed");
        }
    }

    private void registerCopyCodeReceiver() {
        XSharedPreferences xsp = new XSharedPreferences(BuildConfig.APPLICATION_ID, PrefConst.PREF_NAME);
        if (XSPUtils.showCodeNotification(xsp)) {
            CopyCodeReceiver.registerMe(mPhoneContext);
            XLog.d("Register copy code receiver");
        }
    }

    private class DispatchIntentHook extends XC_MethodHook {
        private final int mReceiverIndex;

        DispatchIntentHook(int receiverIndex) {
            mReceiverIndex = receiverIndex;
        }

        @Override
        protected void beforeHookedMethod(MethodHookParam param) throws Throwable {
            try {
                beforeDispatchIntentHandler(param, mReceiverIndex);
            } catch (Throwable e) {
                XLog.e("Error occurred in dispatchIntent() hook, ", e);
                throw e;
            }
        }
    }

    private void beforeDispatchIntentHandler(XC_MethodHook.MethodHookParam param, int receiverIndex) {
        Intent intent = (Intent) param.args[0];
        String action = intent.getAction();

        // We only care about the initial SMS_DELIVER intent,
        // the rest are irrelevant
        if (!Telephony.Sms.Intents.SMS_DELIVER_ACTION.equals(action)) {
            return;
        }

        ParseResult parseResult = new CodeWorker(getPluginContext(), mPhoneContext, intent).parse();
        if (parseResult != null) {// parse succeed
            if (parseResult.isBlockSms()) {
                XLog.d("Blocking code SMS...");
                deleteRawTableAndSendMessage(param.thisObject, param.args[receiverIndex], intent);
                param.setResult(null);
            }
        }
    }

    private static final int EVENT_BROADCAST_COMPLETE = 3;

    private void deleteRawTableAndSendMessage(Object inboundSmsHandler, Object smsReceiver, Intent intent) {
        try {
            int rows = SmsRawTableCleaner.purgeBlockedSms(mPhoneContext, smsReceiver, intent);
            XLog.i("Blocked code SMS, %d row(s) purged from SMS database", rows);
        } catch (Throwable e) {
            XLog.e("Error occurs when purging the blocked SMS", e);
        }
        sendEventBroadcastComplete(inboundSmsHandler);
    }

    private void sendEventBroadcastComplete(Object inboundSmsHandler) {
        XLog.d("Send event(EVENT_BROADCAST_COMPLETE)");
        XposedHelpers.callMethod(inboundSmsHandler, "sendMessage", EVENT_BROADCAST_COMPLETE);
    }

    private Context getPluginContext() {
        if (mPluginContext == null) {
            try {
                mPluginContext = mPhoneContext.createPackageContext(SMSCODE_PACKAGE,
                        Context.CONTEXT_IGNORE_SECURITY);
            } catch (Exception e) {
                XLog.e("Create plugin context failed: %s", e);
            }
        }
        return mPluginContext;
    }

}
