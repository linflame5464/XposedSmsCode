package com.linflame.xposedsmscode.core.system

import android.content.pm.ApplicationInfo
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SystemAppModuleTest {
    @Test fun systemAppIdentityComesFromPackageManagerFlags() {
        assertTrue(isSystemAppFlags(ApplicationInfo.FLAG_SYSTEM))
        assertTrue(isSystemAppFlags(ApplicationInfo.FLAG_UPDATED_SYSTEM_APP))
        assertTrue(
            isSystemAppFlags(
                ApplicationInfo.FLAG_SYSTEM or ApplicationInfo.FLAG_UPDATED_SYSTEM_APP,
            ),
        )
        assertFalse(isSystemAppFlags(0))
        assertFalse(isSystemAppFlags(ApplicationInfo.FLAG_DEBUGGABLE))
    }

    @Test fun installedModuleOnlyCountsAsActiveWhenSystemIdentityIsEffective() {
        assertTrue(isSystemAppActive(true, ApplicationInfo.FLAG_SYSTEM))
        assertTrue(isSystemAppActive(true, ApplicationInfo.FLAG_UPDATED_SYSTEM_APP))
        assertFalse("installed but not mounted", isSystemAppActive(true, 0))
        assertFalse("mounted externally only", isSystemAppActive(false, ApplicationInfo.FLAG_SYSTEM))
    }

    @Test fun systemAppFromThirdPartyModuleIsNotOurModuleState() {
        assertTrue(isExternalSystemApp(installed = false, systemApp = true))
        assertFalse(isExternalSystemApp(installed = true, systemApp = true))
        assertFalse(isExternalSystemApp(installed = false, systemApp = false))
    }
}
