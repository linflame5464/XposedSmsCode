package com.linflame.xposedsmscode.xp;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;

import com.linflame.xposedsmscode.BuildConfig;
import com.linflame.xposedsmscode.core.prefs.PrefBridge;
import com.linflame.xposedsmscode.data.db.DBProvider;
import com.linflame.xposedsmscode.xp.hook.sms.SmsExecutors;

import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.IntSupplier;

/** Each process reports only its own identity, without writing global system settings. */
final class ActivationHeartbeat {
    private final AtomicBoolean pending = new AtomicBoolean();
    private final IntSupplier runtimeApi;

    ActivationHeartbeat(IntSupplier runtimeApi) {
        this.runtimeApi = runtimeApi;
    }

    void send(Context context, String source) {
        if (context == null || !pending.compareAndSet(false, true)) return;
        try {
            SmsExecutors.maintenance(() -> {
                try {
                    publish(context, source);
                } finally {
                    pending.set(false);
                }
            }, 0);
        } catch (RuntimeException rejected) {
            pending.set(false);
        }
    }

    private void publish(Context context, String source) {
        Bundle extras = new Bundle();
        extras.putInt("apiVersion", runtimeApi.getAsInt());
        extras.putInt("moduleVersion", BuildConfig.MODULE_VERSION);
        extras.putString("hookSignature", BuildConfig.HOOK_SIGNATURE);
        extras.putString("fromPackage", source);
        extras.putLong("timestamp", System.currentTimeMillis());
        try {
            context.sendBroadcast(new Intent(BuildConfig.APPLICATION_ID + ".ACTION_PONG_ACTIVATION")
                    .setPackage(BuildConfig.APPLICATION_ID).putExtras(extras));
        } catch (RuntimeException ignored) {
            // A phone heartbeat can still be delivered to the provider.
        }
        if ("com.android.phone".equals(source) && PrefBridge.isUserUnlocked(context)) {
            try {
                context.getContentResolver().call(DBProvider.AUTHORITY_URI, "heartbeat", null, extras);
            } catch (RuntimeException ignored) {
                // The application may not be available this early during boot.
            }
        }
    }
}
