package com.sobrou.app

import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sobrou.app.data.preferences.ThemeMode
import com.sobrou.app.ui.*
import com.sobrou.app.ui.onboarding.*
import com.sobrou.app.ui.settings.SettingsViewModel
import com.sobrou.app.ui.theme.SobrouTheme
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first

class MainActivity : FragmentActivity() {
    private var unlocked by mutableStateOf(value = false)
    private var lockEnabled by mutableStateOf<Boolean?>(null)
    private var currency by mutableStateOf("BRL")
    private var hidden by mutableStateOf(value = true)
    private var failed by mutableStateOf(value = false)
    private lateinit var prompt: UnlockPrompt
    private val app get() = application as SobrouApplication

    override fun attachBaseContext(newBase: android.content.Context) {
        super.attachBaseContext(withLanguage(newBase))
    }

    var widgetAdd by mutableStateOf(false)
        private set

    fun consumeAdd() { widgetAdd = false }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        if (intent.action == "com.sobrou.app.ADD") widgetAdd = true
    }

    private var resumed = false
    private val gate = UnlockGate()

    private fun requestUnlock() {
        if (!gate.shouldRequest(resumed, lockEnabled, unlocked, failed)) return
        prompt.confirm { unlocked = true }
    }

    override fun onPostResume() {
        super.onPostResume()
        resumed = true
        requestUnlock()
    }

    override fun onPause() {
        resumed = false
        super.onPause()
    }

    override fun onStop() {
        if (lockEnabled == true && unlocked) {
            findViewById<android.view.View>(android.R.id.content).alpha = 0f
        }
        gate.stopped(prompt.inProgress)
        unlocked = false
        super.onStop()
        if (!isChangingConfigurations) com.sobrou.app.widget.refresh(app)
    }

    private fun applyPreference(write: suspend () -> Unit) {
        lifecycleScope.launch {
            try {
                write()
            } catch (_: java.io.IOException) {
                Toast.makeText(this@MainActivity, R.string.save_failed, Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun readPrivacy() {
        failed = false
        lifecycleScope.launch {
            try {
                val display = app.preferences.display.first()
                currency = display.currency
                hidden = display.hidden
                lockEnabled = display.locked
                requestUnlock()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                failed = true
            }
        }
    }

    @Composable
    private fun ProtectedContent() {
        val holder = androidx.compose.runtime.saveable.rememberSaveableStateHolder()
        val enabled = lockEnabled
        val allowed = (enabled == false) || unlocked
        var ready by remember { mutableStateOf(value = false) }
        var attempt by remember { mutableIntStateOf(0) }
        LaunchedEffect(allowed, attempt) {
            if (allowed && !ready) {
                try {
                    currency = withContext(Dispatchers.IO) { app.database.dao().currency() } ?: currency
                    ready = true
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    failed = true
                }
            }
        }
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            SideEffect { findViewById<android.view.View>(android.R.id.content).alpha = 1f }
            if (allowed && ready && !failed) {
                val privacy =
                    Privacy(
                        lockedOnReturn = enabled == true,
                        hidden = hidden,
                        changeLock = { value ->
                            prompt.confirm {
                                applyPreference {
                                    app.preferences.setLock(value)
                                    if (value) com.sobrou.app.notifications.clearReminders(app)
                                    unlocked = value
                                    lockEnabled = value
                                    com.sobrou.app.widget.refresh(app)
                                }
                            }
                        },
                    ) { value ->
                        applyPreference {
                            app.preferences.setBalanceHidden(value)
                            if (value) com.sobrou.app.notifications.clearReminders(app)
                            hidden = value
                            com.sobrou.app.widget.refresh(app)
                        }
                    }
                holder.SaveableStateProvider("session") {
                    CompositionLocalProvider(
                        LocalPrivacy provides privacy,
                        com.sobrou.app.util.LocalCurrency provides currency,
                    ) { QuickProvider { OnboardingRoute(); com.sobrou.app.ui.backup.FileDialog(this@MainActivity) } }
                }
                com.sobrou.app.notifications.RequestAlerts()
                UpdatePrompt()
            } else {
                Column(
                    Modifier.safeDrawingPadding().padding(24.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    when {
                        failed -> {
                            Text(stringResource(R.string.protected_error))
                            Button(onClick = {
                                readPrivacy()
                                attempt++
                            }) { Text(stringResource(R.string.retry)) }
                        }
                        (enabled == true) && !unlocked -> {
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
        widgetAdd = savedInstanceState == null && intent.action == "com.sobrou.app.ADD"
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        if (Build.VERSION.SDK_INT >= 33) {
            setRecentsScreenshotEnabled(false)
        }
        prompt = UnlockPrompt(this) { Toast.makeText(this, it, Toast.LENGTH_LONG).show() }
        lifecycleScope.launch {
            try {
                app.scheduleUpdates()
            } catch (_: java.io.IOException) {
                // A leitura da preferência será repetida na próxima abertura.
            }
        }
        readPrivacy()
        enableEdgeToEdge()
        setContent {
            val settings: SettingsViewModel = viewModel()
            val palette by settings.palette.collectAsStateWithLifecycle()
            val theme by settings.theme.collectAsStateWithLifecycle()
            val dark =
                when (theme) {
                    ThemeMode.SYSTEM -> isSystemInDarkTheme()
                    ThemeMode.LIGHT -> false
                    ThemeMode.DARK -> true
                }
            LaunchedEffect(dark) {
                enableEdgeToEdge(
                    statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { dark },
                    navigationBarStyle = SystemBarStyle.auto(0xE6FFFFFF.toInt(), 0x80111315.toInt()) { dark },
                )
            }
            SobrouTheme(darkTheme = dark, palette = palette) { com.sobrou.app.ui.backup.FileHost { ProtectedContent() } }
        }
    }
}
