package com.aegisvault.app.core.firewall

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.VpnService
import android.os.Build
import android.os.ParcelFileDescriptor
import androidx.core.app.NotificationCompat
import com.aegisvault.app.MainActivity
import com.aegisvault.app.R
import com.aegisvault.app.core.security.AppPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Local 100% offline VpnService firewall (no INTERNET permission required).
 * Routes traffic of blocked apps into an on-device TUN sinkhole so those apps
 * cannot reach Wi-Fi or mobile data while the firewall is active.
 */
class FirewallVpnService : VpnService() {
    private var tunInterface: ParcelFileDescriptor? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopFirewall()
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_START, ACTION_RELOAD, null -> {
                startOrReloadFirewall()
            }
        }
        return START_STICKY
    }

    private fun startOrReloadFirewall() {
        createNotificationChannel()
        val repo = FirewallRepository(this)
        val blocked = repo.getBlockedPackages()

        val notification = buildNotification(blocked.size)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }

        closeTun()

        if (blocked.isEmpty()) {
            // Keep service running with no apps routed until user blocks at least one app
            _isRunning.value = true
            _blockedCount.value = 0
            AppPreferences(this).firewallActive = true
            return
        }

        runCatching {
            val builder = Builder()
                .setSession(getString(R.string.app_name))
                .addAddress("10.111.222.1", 32)
                .addAddress("fd00:1:fd00:1:fd00:1:fd00:1", 128)
                .addRoute("0.0.0.0", 0)
                .addRoute("::", 0)
                .setMtu(1500)
                .setBlocking(false)

            for (pkg in blocked) {
                runCatching { builder.addAllowedApplication(pkg) }
            }

            tunInterface = builder.establish()
            _isRunning.value = tunInterface != null
            _blockedCount.value = blocked.size
            AppPreferences(this).firewallActive = _isRunning.value
        }.onFailure {
            _isRunning.value = false
            AppPreferences(this).firewallActive = false
        }
    }

    private fun stopFirewall() {
        closeTun()
        _isRunning.value = false
        _blockedCount.value = 0
        AppPreferences(this).firewallActive = false
    }

    private fun closeTun() {
        runCatching { tunInterface?.close() }
        tunInterface = null
    }

    private fun buildNotification(count: Int): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val stopIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, FirewallVpnService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(getString(R.string.firewall_notification_title))
            .setContentText(getString(R.string.firewall_notification_body, count))
            .setContentIntent(openIntent)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .addAction(0, getString(R.string.firewall_stop), stopIntent)
            .build()
    }

    private fun createNotificationChannel() {
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.firewall_channel_name),
            NotificationManager.IMPORTANCE_LOW
        )
        manager.createNotificationChannel(channel)
    }

    override fun onDestroy() {
        stopFirewall()
        super.onDestroy()
    }

    override fun onRevoke() {
        stopFirewall()
        super.onRevoke()
    }

    companion object {
        const val ACTION_START = "com.aegisvault.app.firewall.START"
        const val ACTION_STOP = "com.aegisvault.app.firewall.STOP"
        const val ACTION_RELOAD = "com.aegisvault.app.firewall.RELOAD"
        private const val CHANNEL_ID = "aegisvault_firewall"
        private const val NOTIFICATION_ID = 4201

        private val _isRunning = MutableStateFlow(false)
        val isRunning: StateFlow<Boolean> = _isRunning

        private val _blockedCount = MutableStateFlow(0)
        val blockedCount: StateFlow<Int> = _blockedCount

        fun start(context: Context) {
            val intent = Intent(context, FirewallVpnService::class.java).apply { action = ACTION_START }
            context.startForegroundService(intent)
        }

        fun reload(context: Context) {
            if (_isRunning.value) {
                val intent = Intent(context, FirewallVpnService::class.java).apply { action = ACTION_RELOAD }
                context.startForegroundService(intent)
            }
        }

        fun stop(context: Context) {
            val intent = Intent(context, FirewallVpnService::class.java).apply { action = ACTION_STOP }
            context.startService(intent)
        }
    }
}
