package com.sobrou.app

import androidx.work.NetworkType
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = TestApplication::class)
class UpdateCheckTest {
    @Test fun schedule() {
        val spec = UpdateCheck.request().workSpec
        assertEquals(43200000L, spec.intervalDuration)
        assertEquals(NetworkType.CONNECTED, spec.constraints.requiredNetworkType)
        assertTrue(UpdateCheck.due(0, null))
        assertFalse(UpdateCheck.due(43200000, 1))
        assertTrue(UpdateCheck.due(43200001, 1))
    }

    @Test fun versions() {
        assertTrue(UpdateCheck.newer("v0.0.10-beta", "0.0.9-beta"))
        assertTrue(UpdateCheck.newer("v0.0.6", "0.0.6-beta"))
        assertFalse(UpdateCheck.newer("v0.0.6-beta", "0.0.6-beta"))
        assertFalse(UpdateCheck.newer("v0.0.5-beta", "0.0.6-beta"))
        assertFalse(UpdateCheck.newer("v1.0.0/other", "0.0.6-beta"))
    }

    @Test fun onlyPublishedApks() {
        fun release(version: String, draft: Boolean = false) =
            """{"tag_name":"v$version","draft":$draft,"assets":[{"state":"uploaded","name":"Sobrou-$version.apk"}]}"""
        val data = listOf(release("0.0.9-beta"), release("0.0.10-beta"), release("1.0.0", true), """{"tag_name":"v2.0.0"}""")
        assertEquals("v0.0.10-beta", UpdateCheck.latest(data.joinToString(",", "[", "]")))
        assertNull(UpdateCheck.latest("[]"))
    }
}
