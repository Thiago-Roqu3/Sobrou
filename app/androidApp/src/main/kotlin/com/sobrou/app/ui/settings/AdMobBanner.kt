package com.sobrou.app.ui.settings

import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.viewinterop.AndroidView
import com.google.android.gms.ads.*
import com.google.android.ump.ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED
import com.google.android.ump.ConsentRequestParameters
import com.google.android.ump.UserMessagingPlatform
import com.sobrou.app.BuildConfig
import com.sobrou.app.MainActivity
import com.sobrou.app.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
internal fun AdMobBanner() {
    val activity = LocalActivity.current as? MainActivity ?: return
    if (activity.packageName.endsWith(".isolatedtests")) return
    val consent = remember(activity) { UserMessagingPlatform.getConsentInformation(activity) }
    var allowed by remember { mutableStateOf(false) }
    var options by remember { mutableStateOf(false) }
    var ready by remember { mutableStateOf(false) }

    fun refresh() {
        options = consent.privacyOptionsRequirementStatus == REQUIRED
        allowed = consent.canRequestAds()
    }

    DisposableEffect(activity) {
        var active = true
        consent.requestConsentInfoUpdate(activity, ConsentRequestParameters.Builder().build(), {
            if (active) UserMessagingPlatform.loadAndShowConsentFormIfRequired(activity) {
                if (active) refresh()
            }
        }, { if (active) refresh() })
        onDispose { active = false }
    }

    if (options) {
        TextButton(onClick = {
            allowed = false
            UserMessagingPlatform.showPrivacyOptionsForm(activity) { refresh() }
        }) { Text(stringResource(R.string.ad_options)) }
    }
    if (!allowed) return
    LaunchedEffect(activity) {
        withContext(Dispatchers.IO) { MobileAds.initialize(activity.applicationContext) {} }
        ready = true
    }
    if (!ready) return
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val width = maxWidth.value.toInt()
        if (width > 0) key(width) {
            AndroidView(
                factory = { context ->
                    AdView(context).apply {
                        adUnitId = BuildConfig.BANNER_ID
                        setAdSize(AdSize.getCurrentOrientationAnchoredAdaptiveBannerAdSize(activity, width))
                        loadAd(AdRequest.Builder().build())
                    }
                },
                onRelease = { it.destroy() },
            )
        }
    }
}
