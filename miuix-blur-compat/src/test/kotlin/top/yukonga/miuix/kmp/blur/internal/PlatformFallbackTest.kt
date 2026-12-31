package top.yukonga.miuix.kmp.blur.internal

import androidx.compose.ui.graphics.OffsetEffect
import androidx.compose.ui.graphics.RenderEffect
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertSame
import org.junit.Test
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import java.util.concurrent.FutureTask

class PlatformFallbackTest {
    // The local Android stub reports SDK 0 and throws on native graphics calls.
    @Test fun unsupportedRuntimeDoesNotCreateNativeEffects() {
        assertFalse(isRuntimeShaderSupported())
        val first = OffsetEffect(1f, 2f)
        val next = OffsetEffect(3f, 4f)
        val empty: RenderEffect? = null
        assertSame(first, first.withTileOrigin(10f, 15f))
        assertSame(next, empty.chain(next))
        assertSame(next, first.chain(next))
        assertSame(first, first.preserveInputBounds(120f, 80f))
    }

    @Test fun recordingStackIsLocalToTheDrawingThread() {
        val stack = activeBackdropRecordings
        assertSame(stack, activeBackdropRecordings)
        val other = FutureTask { activeBackdropRecordings }
        Thread(other).start()
        assertNotSame(stack, other.get())
    }
}
