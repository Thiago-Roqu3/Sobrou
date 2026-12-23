package com.sobrou.app

import android.os.Bundle
import android.graphics.Color
import androidx.activity.SystemBarStyle
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sobrou.app.data.preferences.ThemeMode
import com.sobrou.app.ui.settings.SettingsViewModel
import androidx.fragment.app.FragmentActivity
import android.os.Build
import android.view.WindowManager
import android.widget.Toast
import androidx.compose.runtime.*
import androidx.compose.material3.*
import androidx.compose.foundation.layout.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import com.sobrou.app.ui.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.sobrou.app.ui.onboarding.*
import com.sobrou.app.ui.theme.SobrouTheme

class MainActivity : FragmentActivity() {
    private var unlocked by mutableStateOf(false)
    private var lockEnabled by mutableStateOf<Boolean?>(null)
    private var hidden by mutableStateOf(true)
    private var failed by mutableStateOf(false)
    private lateinit var prompt: UnlockPrompt
    private val app get() = application as SobrouApplication

    override fun onStop() {
        unlocked = false
        super.onStop()
    }

    private fun applyPreference(write: suspend () -> Unit) {
        lifecycleScope.launch {
            try {
                write()
            } catch (e: java.io.IOException) {
                Toast.makeText(this@MainActivity, R.string.save_failed, Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun readPrivacy() {
        failed = false
        lifecycleScope.launch {
            try {
                hidden = app.preferences.balanceHidden.first()
                lockEnabled = app.preferences.lockEnabled.first()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                failed = true
            }
        }
    }

    @Composable
    private fun ProtectedContent() {
        val enabled = lockEnabled
        val allowed = enabled == false || unlocked
        var ready by remember { mutableStateOf(false) }
        var attempt by remember { mutableIntStateOf(0) }
        LaunchedEffect(allowed, attempt) {
            if (allowed && !ready) {
                try {
                    withContext(Dispatchers.IO) { app.database }
                    ready = true
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    failed = true
                }
            }
        }
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            if (allowed && ready && !failed) {
                val privacy = Privacy(enabled == true, hidden, changeLock = { value ->
                    prompt.confirm {
                        applyPreference {
                            app.preferences.setLock(value)
                            unlocked = value
                            lockEnabled = value
                        }
                    }
                }, changeHidden = { value ->
                    applyPreference {
                        app.preferences.setBalanceHidden(value)
                        hidden = value
                    }
                })
                CompositionLocalProvider(LocalPrivacy provides privacy) { OnboardingRoute() }
            } else {
                Column(Modifier.safeDrawingPadding().padding(24.dp),
                    verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                    when {
                        failed -> {
                            Text(stringResource(R.string.protected_error))
                            Button(onClick = { readPrivacy(); attempt++ }) { Text(stringResource(R.string.retry)) }
                        }
                        enabled == true && !unlocked -> {
                            Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineMedium)
                            Button(onClick = { prompt.confirm { unlocked = true } }) { Text(stringResource(R.string.unlock)) }
                        }
                        else -> CircularProgressIndicator()
                    }
                }
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= 33) setRecentsScreenshotEnabled(false)
        else window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        prompt = UnlockPrompt(this) { Toast.makeText(this, it, Toast.LENGTH_LONG).show() }
        readPrivacy()
        enableEdgeToEdge()
        setContent {
            val settings: SettingsViewModel = viewModel()
            val theme by settings.theme.collectAsStateWithLifecycle()
            val dark = when (theme) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            LaunchedEffect(dark) {
                enableEdgeToEdge(
                    statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { dark },
                    navigationBarStyle = SystemBarStyle.auto(0xE6FFFFFF.toInt(), 0x80111315.toInt()) { dark }
                )
            }
            SobrouTheme(darkTheme = dark) { ProtectedContent() }
        }
    }
}

@Preview(name = "Claro", locale = "pt-rBR")
@Composable
private fun LightPreview() {
    SobrouTheme(darkTheme = false) { OnboardingScreen(SetupState(loading = false)) { } }
}

@Preview(name = "Escuro", locale = "pt-rBR")
@Composable
private fun DarkPreview() {
    SobrouTheme(darkTheme = true) { OnboardingScreen(SetupState(loading = false)) { } }
}
