package app.reelmonster

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.core.content.edit
import androidx.core.net.toUri
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen

class MainActivity : ComponentActivity() {
    private val overlayPermission = mutableStateOf(false)
    private val error = mutableStateOf<String?>(null)
    private var dateObserver: LocalDateObserver? = null
    private val monsterIntent by lazy { Intent(this, MonsterService::class.java) }
    private var requestNotificationsAfterStart = false
    private val notificationRequest = registerForActivityResult(ActivityResultContracts.RequestPermission()) {}
    private val permissionRequest = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        refreshPermission()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        val store = ReelStore.get(this)
        refreshPermission()
        setContent {
            val snapshot by store.snapshots.collectAsState()
            val overlay by MonsterService.state.collectAsState()
            val dark = when (snapshot.preferences.theme) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            SideEffect {
                enableEdgeToEdge(
                    statusBarStyle = if (dark) SystemBarStyle.dark(0) else SystemBarStyle.light(0, 0),
                    navigationBarStyle = if (dark) SystemBarStyle.dark(0) else SystemBarStyle.light(0, 0)
                )
            }
            LaunchedEffect(overlay) {
                if (overlay == OverlayState.VISIBLE && requestNotificationsAfterStart &&
                    Build.VERSION.SDK_INT >= 33
                ) {
                    requestNotificationsAfterStart = false
                    notificationRequest.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            }
            ReelTheme(dark) {
                ReelApp(
                    snapshot = snapshot,
                    overlay = overlay,
                    allowed = overlayPermission.value,
                    error = error.value,
                    dismissError = { error.value = null },
                    grant = ::openPermission,
                    show = ::enableMonster,
                    hide = { serviceAction(MonsterService.HIDE) },
                    stop = { stopService(monsterIntent) },
                    add = {
                        val count = store.add()
                        if (store.snapshots.value.preferences.vibration) vibrate(this)
                        if (store.snapshots.value.preferences.messages) Stage.milestone(count) else null
                    },
                    update = store::update,
                    reset = store::resetToday,
                    clear = store::clearCounts,
                    firstRun = !getPreferences(MODE_PRIVATE).getBoolean("finished_setup", false),
                    finishSetup = {
                        getPreferences(MODE_PRIVATE).edit { putBoolean("finished_setup", true) }
                    }
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        refreshPermission()
        ReelStore.get(this).refresh()
    }

    override fun onStart() {
        super.onStart()
        dateObserver = LocalDateObserver(this, ReelStore.get(this)::refresh)
    }

    override fun onStop() {
        dateObserver?.close()
        dateObserver = null
        super.onStop()
    }

    private fun refreshPermission() {
        overlayPermission.value = Settings.canDrawOverlays(this)
        if (!overlayPermission.value) stopService(monsterIntent)
    }

    private fun openPermission() {
        try {
            permissionRequest.launch(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, "package:$packageName".toUri()))
        } catch (_: ActivityNotFoundException) {
            error.value = "Open Android Settings, find Display over other apps, then allow ReelMonster."
        }
    }

    private fun enableMonster() {
        refreshPermission()
        if (!overlayPermission.value) {
            error.value = "Allow display over other apps before enabling the monster."
            return
        }
        try {
            if (MonsterService.state.value == OverlayState.OFF) {
                if (Build.VERSION.SDK_INT >= 33 &&
                    checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED
                ) {
                    val prompts = getPreferences(MODE_PRIVATE)
                    requestNotificationsAfterStart = !prompts.getBoolean("asked_notifications", false)
                    if (requestNotificationsAfterStart) prompts.edit { putBoolean("asked_notifications", true) }
                }
                startForegroundService(Intent(monsterIntent).setAction(MonsterService.SHOW))
            } else {
                serviceAction(MonsterService.SHOW)
            }
        } catch (_: IllegalStateException) {
            error.value = "Android couldn’t start the floating monster. Try again with ReelMonster open."
        } catch (_: SecurityException) {
            error.value = "Android blocked the floating monster. Check its overlay permission."
        }
    }

    private fun serviceAction(action: String) {
        if (MonsterService.state.value != OverlayState.OFF) {
            startService(Intent(monsterIntent).setAction(action))
        }
    }
}
