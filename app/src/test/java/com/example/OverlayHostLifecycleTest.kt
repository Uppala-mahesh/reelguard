package com.example

import android.app.Application
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.findViewTreeLifecycleOwner
import androidx.lifecycle.findViewTreeViewModelStoreOwner
import androidx.savedstate.findViewTreeSavedStateRegistryOwner
import com.example.service.ReelService
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertNotSame
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = Application::class)
class OverlayHostLifecycleTest {
    @Test fun bothWindowRootsAndChildrenResolveTheirOwnOwnersBeforeAttachment() {
        val context: Application = RuntimeEnvironment.getApplication()
        val bubble = ReelService.HostComposeLayout(context)
        val cooldown = ReelService.HostComposeLayout(context)
        assertNotSame(bubble.viewModelStore, cooldown.viewModelStore)
        try {
            for (host in listOf(bubble, cooldown)) {
                assertSame(host, host.findViewTreeLifecycleOwner())
                assertSame(host, host.findViewTreeSavedStateRegistryOwner())
                assertSame(host, host.findViewTreeViewModelStoreOwner())
                assertEquals(Lifecycle.State.RESUMED, host.lifecycle.currentState)
                val child = ComposeView(context)
                host.addView(child)
                assertSame(host, child.findViewTreeLifecycleOwner())
                assertSame(host, child.findViewTreeSavedStateRegistryOwner())
                assertSame(host, child.findViewTreeViewModelStoreOwner())
            }
        } finally {
            bubble.handleDestroy()
            cooldown.handleDestroy()
        }
        assertEquals(Lifecycle.State.DESTROYED, bubble.lifecycle.currentState)
        assertEquals(Lifecycle.State.DESTROYED, cooldown.lifecycle.currentState)
        bubble.handleDestroy()
        cooldown.handleDestroy()
    }
}
