package com.tazkir.app

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import com.tazkir.app.data.SqliteTaskRepository
import com.tazkir.app.reminder.AndroidReminderScheduler
import com.tazkir.app.reminder.NotificationHelper
import com.tazkir.app.ui.MainScreen
import com.tazkir.app.ui.MainViewModel
import com.tazkir.app.ui.theme.TazkirTheme

class MainActivity : ComponentActivity() {

    private var hasNotificationPermission by mutableStateOf(true)
    private var askedPermissionOnce = false

    private val viewModel: MainViewModel by viewModels {
        MainViewModel.Factory(
            storage = SqliteTaskRepository.getInstance(applicationContext),
            scheduler = AndroidReminderScheduler(applicationContext)
        )
    }

    private val notificationPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            hasNotificationPermission = granted || NotificationHelper.hasNotificationPermission(this)
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        NotificationHelper.ensureChannel(this)
        hasNotificationPermission = NotificationHelper.hasNotificationPermission(this)

        if (!hasNotificationPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            askedPermissionOnce = true
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }

        setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                TazkirTheme {
                    MainScreen(
                        viewModel = viewModel,
                        hasNotificationPermission = hasNotificationPermission,
                        onRequestNotificationPermission = { requestOrOpenNotificationSettings() }
                    )
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        hasNotificationPermission = NotificationHelper.hasNotificationPermission(this)
        viewModel.refreshFromStorage()
    }

    private fun requestOrOpenNotificationSettings() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (!askedPermissionOnce || shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS)) {
                askedPermissionOnce = true
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                    data = Uri.fromParts("package", packageName, null)
                }
                startActivity(intent)
            }
        }
    }
}
