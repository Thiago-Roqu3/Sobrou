package com.sobrou.app

import androidx.work.NetworkType
import com.sobrou.app.updates.GitHubReleases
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
        assertTrue(GitHubReleases.newer("v0.0.10-beta", "0.0.9-beta"))
        assertTrue(GitHubReleases.newer("v0.0.6", "0.0.6-beta"))
        assertFalse(GitHubReleases.newer("v0.0.6-beta", "0.0.6-beta"))
        assertFalse(GitHubReleases.newer("v0.0.5-beta", "0.0.6-beta"))
        assertFalse(GitHubReleases.newer("v1.0.0/other", "0.0.6-beta"))
    }

    @Test fun pendingUploadDoesNotTriggerAnUpdate() {
        val release = """[{"tag_name":"v1.0.0","assets":[{"state":"new","name":"Sobrou-1.0.0.apk"}]}]"""
        assertNull(GitHubReleases.latest(release))
    }

    @Test fun onlyPublishedApks() {
        fun release(version: String, draft: Boolean = false) =
            """{"tag_name":"v$version","draft":$draft,"assets":[{"state":"uploaded","name":"Sobrou-$version.apk"}]}"""
        val data = listOf(release("0.0.9-beta"), release("0.0.10-beta"), release("1.0.0", true), """{"tag_name":"v2.0.0"}""")
        assertEquals("v0.0.10-beta", GitHubReleases.latest(data.joinToString(",", "[", "]")))
        assertNull(GitHubReleases.latest("[]"))
    }
}
