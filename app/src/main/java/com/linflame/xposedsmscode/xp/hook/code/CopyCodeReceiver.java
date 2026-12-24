package com.linflame.xposedsmscode.xp.hook.code;

import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.text.TextUtils;
import android.widget.Toast;

import com.linflame.xposedsmscode.BuildConfig;
import com.linflame.xposedsmscode.R;
import com.linflame.xposedsmscode.core.log.XLog;
import com.linflame.xposedsmscode.core.util.ClipboardUtils;
import com.linflame.xposedsmscode.core.util.CodeNotificationSpec;

/**
 * Receiver for copy code when notification clicked
 */
public class CopyCodeReceiver extends BroadcastReceiver {

    private static final String ACTION_COPY_CODE = BuildConfig.APPLICATION_ID + ".ACTION_COPY_CODE";
    private static final String EXTRA_KEY_CODE = "extra_key_code";

    private static CopyCodeReceiver registeredReceiver;

    /** 使用发通知的包创建 PendingIntent；模块资源 Context 不能代替电话进程的 Context。 */
    public static PendingIntent pendingIntent(Context owner, CodeNotificationSpec spec, String code) {
        Intent intent = new Intent(ACTION_COPY_CODE)
                .setPackage(owner.getPackageName())
                .setIdentifier(spec.tag)
                .putExtra(EXTRA_KEY_CODE, code);
        if (BuildConfig.APPLICATION_ID.equals(owner.getPackageName())) {
            intent.setClass(owner, CopyCodeReceiver.class);
        } else {
            // 电话进程没有本模块的清单组件，只交给该包内已注册的接收器。
            intent.addFlags(Intent.FLAG_RECEIVER_REGISTERED_ONLY);
        }
        return PendingIntent.getBroadcast(owner, spec.id, intent,
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_ONE_SHOT);
    }

    public static synchronized void registerMe(Context context) {
        if (context == null || registeredReceiver != null) return;
        try {
            CopyCodeReceiver receiver = new CopyCodeReceiver();
            context.registerReceiver(receiver, new IntentFilter(ACTION_COPY_CODE),
                    Context.RECEIVER_NOT_EXPORTED);
            registeredReceiver = receiver;
        } catch (RuntimeException e) {
            XLog.w("Copy receiver registration failed (%s)", e.getClass().getSimpleName());
        }
    }

    public static synchronized void unregisterMe(Context context) {
        if (context == null || registeredReceiver == null) return;
        try {
            context.unregisterReceiver(registeredReceiver);
        } catch (IllegalArgumentException ignored) {
            // Android 已移除此接收器。
        }
        registeredReceiver = null;
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent == null || !ACTION_COPY_CODE.equals(intent.getAction())
                || !context.getPackageName().equals(intent.getPackage())) return;
        try {
            String smsCode = intent.getStringExtra(EXTRA_KEY_CODE);
            if (TextUtils.isEmpty(smsCode)) return;
            ClipboardUtils.copyToClipboard(context, smsCode);
            Context resources = BuildConfig.APPLICATION_ID.equals(context.getPackageName())
                    ? context : context.createPackageContext(BuildConfig.APPLICATION_ID, 0);
            String text = resources.getString(R.string.prompt_sms_code_copied, smsCode);
            Toast.makeText(context, text, Toast.LENGTH_LONG).show();
        } catch (Exception e) {
            XLog.w("Notification click failed (%s)", e.getClass().getSimpleName());
        }
    }
}
