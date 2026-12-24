package dev.meloda.fast.presentation

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.ContentResolver
import android.content.Intent
import android.net.Uri
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.ContextCompat
import androidx.core.content.IntentCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.withResumed
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import dev.meloda.fast.MainViewModel
import dev.meloda.fast.common.AppConstants
import dev.meloda.fast.common.share.ShareInbox
import dev.meloda.fast.common.share.SharedContent
import dev.meloda.fast.datastore.AppSettings
import dev.meloda.fast.domain.LongPollEventsHandler
import dev.meloda.fast.logger.FastLogger
import dev.meloda.fast.service.OnlineService
import dev.meloda.fast.service.longpolling.LongPollingService
import dev.meloda.fast.ui.R
import dev.meloda.fast.ui.common.LocalLogger
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.koin.android.ext.android.get
import org.koin.androidx.compose.koinViewModel
import org.koin.compose.koinInject
import kotlin.time.Duration.Companion.seconds

class MainActivity : AppCompatActivity() {

    @SuppressLint("HardwareIds", "InlinedApi")
    @OptIn(ExperimentalPermissionsApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        AppSettings.deviceId = Settings.Secure.getString(
            contentResolver,
            Settings.Secure.ANDROID_ID
        )

        val currentNightMode = resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
        val systemBarStyle = when (currentNightMode) {
            Configuration.UI_MODE_NIGHT_NO -> SystemBarStyle.light(
                Color.Transparent.toArgb(),
                if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
                    Color.Gray.copy(alpha = 0.85f).toArgb()
                } else {
                    Color.Transparent.toArgb()
                }
            )

            Configuration.UI_MODE_NIGHT_YES -> SystemBarStyle.dark(Color.Transparent.toArgb())
            else -> error("Illegal State, current mode is $currentNightMode")
        }
        enableEdgeToEdge(
            statusBarStyle = systemBarStyle,
            navigationBarStyle = systemBarStyle,
        )

        createNotificationChannels()
        requestNotificationPermissions()

        if (savedInstanceState == null) handleShareIntent(intent)

        setContent {
            val logger: FastLogger = koinInject()

            val viewModel: MainViewModel = koinViewModel()
            LifecycleResumeEffect(true) {
                viewModel.onAppResumed(intent)
                onPauseOrDispose {}
            }

            CompositionLocalProvider(LocalLogger provides logger) {
                RootScreen(
                    toggleLongPollService = { enable, inBackground ->
                        toggleLongPollService(
                            enable = enable,
                            inBackground = inBackground
                                ?: AppSettings.Experimental.longPollInBackground
                        )
                    },
                    toggleOnlineService = ::toggleOnlineService
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleShareIntent(intent)
    }

    /** Keeps what another app shared until the user picks a chat for it. */
    private fun handleShareIntent(intent: Intent?) {
        if (intent == null) return

        val uris: List<Uri> = when (intent.action) {
            Intent.ACTION_SEND -> listOfNotNull(
                IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)
            )

            Intent.ACTION_SEND_MULTIPLE -> IntentCompat.getParcelableArrayListExtra(
                intent, Intent.EXTRA_STREAM, Uri::class.java
            ).orEmpty()

            else -> return
        }.filter(::isSafeToShare)
        val text = intent.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString()
            ?.takeIf { it.isNotBlank() }

        // VK allows up to 10 attachments per message.
        val files = uris.take(10).map { uri ->
            SharedContent.SharedFile(
                uri = uri.toString(),
                mimeType = contentResolver.getType(uri) ?: intent.type
            )
        }
        if (files.isEmpty() && text == null) return

        ShareInbox.offer(SharedContent(files = files, text = text))
    }

    /**
     * The app opens shared files with its own rights, so another app could name a private
     * file of Fast here. Only content from providers is taken, and from our own provider
     * nothing but the pictures the photo viewer shares.
     */
    private fun isSafeToShare(uri: Uri): Boolean {
        if (uri.scheme != ContentResolver.SCHEME_CONTENT) return false

        // The authority can carry a user id: "10@authority"
        val authority = uri.authority?.substringAfterLast('@') ?: return false
        val owner = packageManager.resolveContentProvider(authority, 0)?.packageName

        return owner != packageName || uri.pathSegments.firstOrNull() == "shared_images"
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val noCategoryName = getString(R.string.notification_channel_no_category_name)
            val noCategoryDescriptionText =
                getString(R.string.notification_channel_no_category_description)
            val noCategoryChannel =
                NotificationChannel(
                    AppConstants.NOTIFICATION_CHANNEL_UNCATEGORIZED,
                    noCategoryName,
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = noCategoryDescriptionText
                }

            val longPollName = getString(R.string.notification_channel_long_polling_service_name)
            val longPollDescriptionText =
                getString(R.string.notification_channel_long_polling_service_description)
            val longPollChannel =
                NotificationChannel(
                    AppConstants.NOTIFICATION_CHANNEL_LONG_POLLING,
                    longPollName,
                    NotificationManager.IMPORTANCE_NONE
                ).apply {
                    description = longPollDescriptionText
                }

            val notificationManager: NotificationManager =
                getSystemService(NOTIFICATION_SERVICE) as NotificationManager

            notificationManager.createNotificationChannels(
                listOf(
                    noCategoryChannel,
                    longPollChannel
                )
            )
        }
    }

    private fun requestNotificationPermissions() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            requestPermissions(
                arrayOf(Manifest.permission.POST_NOTIFICATIONS),
                REQUEST_NOTIFICATION_PERMISSION_CODE
            )
        }
    }

    private val longPollingServiceIntent by lazy {
        Intent(this, LongPollingService::class.java)
    }
    private val onlineServiceIntent by lazy {
        Intent(this, OnlineService::class.java)
    }

    private var longPollStartJob: Job? = null
    private var onlineStartJob: Job? = null

    /**
     * The activity can be resumed while the device sleeps. The system treats the app as a
     * background one then and forbids starting services, so the start is repeated until it is
     * allowed. The first attempt is made right away.
     */
    private fun startServiceWhenAllowed(start: () -> Unit): Job = lifecycleScope.launch {
        while (true) {
            try {
                start()
                return@launch
            } catch (e: IllegalStateException) {
                // BackgroundServiceStartNotAllowedException and its foreground counterpart
                // exist only since API 31, both extend IllegalStateException.
                get<FastLogger>().error(
                    this@MainActivity::class, "Service start is not allowed now", e
                )
            }

            delay(1.seconds)
            lifecycle.withResumed {}
        }
    }

    private fun toggleLongPollService(
        enable: Boolean,
        inBackground: Boolean = AppSettings.Experimental.longPollInBackground
    ) {
        if (enable) {
            val longPollIntent = longPollingServiceIntent

            longPollStartJob?.cancel()
            longPollStartJob = startServiceWhenAllowed {
                if (inBackground) {
                    ContextCompat.startForegroundService(this, longPollIntent)
                } else {
                    startService(longPollIntent)
                }
            }
        } else {
            longPollStartJob?.cancel()
            stopService(longPollingServiceIntent)
        }
    }

    private fun toggleOnlineService(enable: Boolean) {
        onlineStartJob?.cancel()
        if (enable) {
            onlineStartJob = startServiceWhenAllowed { startService(onlineServiceIntent) }
        } else {
            stopService(onlineServiceIntent)
        }
    }

    private fun stopServices() {
        toggleOnlineService(enable = false)

        val asForeground = AppSettings.Experimental.longPollInBackground

        if (!asForeground) {
            toggleLongPollService(enable = false)
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        stopServices()
        get<LongPollEventsHandler>().onDestroy()
    }

    companion object {
        private const val REQUEST_NOTIFICATION_PERMISSION_CODE = 1
    }
}
