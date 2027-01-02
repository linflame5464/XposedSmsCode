package com.linflame.xposedsmscode.core.constant;

import org.junit.Test;
import static org.junit.Assert.*;

public class ModulePlatformTest {
    @Test public void androidEightAndLaterUseModuleIntegration() {
        for (int sdk = 26; sdk <= 37; sdk++) assertTrue(ModulePlatform.supportsIntegration(sdk));
        assertFalse(ModulePlatform.supportsIntegration(25));
    }

    @Test public void runtimeApiMustMeetModuleMinimumWithoutUpperLimit() {
        for (int api : new int[]{102, 103, 104}) assertTrue(ModulePlatform.supportsRuntimeApi(api));
        for (int api : new int[]{-1, 82, 100, 101}) assertFalse(ModulePlatform.supportsRuntimeApi(api));
    }
}
