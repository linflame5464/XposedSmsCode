package com.linflame.xposedsmscode.core.util;

import android.app.NotificationManager;
import org.junit.Test;
import static com.linflame.xposedsmscode.core.util.AppNotificationAccess.*;
import static org.junit.Assert.*;

public class AppNotificationAccessTest {
    @Test public void appSwitchTakesPrecedenceOverChannel() {
        assertEquals(APP_DISABLED, resolve(false, NotificationManager.IMPORTANCE_HIGH));
        assertEquals(APP_DISABLED, resolve(false, NotificationManager.IMPORTANCE_NONE));
        assertEquals(APP_DISABLED, resolve(false, null));
    }

    @Test public void missingOrDisabledChannelIsNotReady() {
        assertEquals(UNAVAILABLE, resolve(true, null));
        assertEquals(UNAVAILABLE, resolve(true, NotificationManager.IMPORTANCE_UNSPECIFIED));
        assertEquals(CHANNEL_DISABLED, resolve(true, NotificationManager.IMPORTANCE_NONE));
        assertEquals(READY, resolve(true, NotificationManager.IMPORTANCE_LOW));
        assertEquals(READY, resolve(true, NotificationManager.IMPORTANCE_HIGH));
    }
}
