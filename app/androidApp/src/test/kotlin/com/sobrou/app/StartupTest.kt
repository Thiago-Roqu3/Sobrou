package com.sobrou.app

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = TestApplication::class)
class StartupTest {
    @Test
    fun opensAndRecreatesActivity() {
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        try {
            assertTrue(controller.get().application is SobrouApplication)
            controller.recreate()
            assertFalse(controller.get().isFinishing)
            assertTrue(
                controller
                    .get()
                    .window.decorView.isAttachedToWindow,
            )
        } finally {
            controller.pause().stop().destroy()
        }
    }
}
