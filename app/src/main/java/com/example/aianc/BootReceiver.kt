package com.example.aianc

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat

/**
 * Broadcast receiver that automatically starts the AI ANC service
 * when the device boots up (if the service was running before).
 */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) {
            Log.d(TAG, "Boot completed, starting AI ANC service")

            // Check if auto-start is enabled in preferences
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val autoStart = prefs.getBoolean(KEY_AUTO_START, false)

            if (autoStart) {
                // #6: on Android 14+ a microphone foreground service cannot be
                // started from BOOT_COMPLETED (ForegroundServiceStartNotAllowed).
                // Try it anyway, but degrade to a one-tap notification instead of
                // crashing the receiver.
                val serviceIntent = Intent(context, AudioService::class.java)
                val started = try {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        context.startForegroundService(serviceIntent)
                    } else {
                        context.startService(serviceIntent)
                    }
                    true
                } catch (e: Exception) {
                    Log.w(TAG, "Auto-start blocked on boot: ${e.message}")
                    false
                }

                if (started) {
                    Log.d(TAG, "AI ANC service started on boot")
                } else {
                    notifyBootStart(context)
                }
            }
        }
    }

    private fun notifyBootStart(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            manager.createNotificationChannel(
                NotificationChannel(
                    BOOT_CHANNEL_ID,
                    "AI ANC boot start",
                    NotificationManager.IMPORTANCE_DEFAULT
                ).apply { description = "Tap to restart noise cancellation after reboot" }
            )
        }

        val launch = Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        val pending = PendingIntent.getActivity(
            context,
            0,
            launch,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, BOOT_CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setContentTitle("AI ANC is ready to start")
            .setContentText("Tap to restart noise cancellation after reboot")
            .setContentIntent(pending)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()

        try {
            manager.notify(BOOT_NOTIFICATION_ID, notification)
        } catch (e: SecurityException) {
            // POST_NOTIFICATIONS denied — nothing else we can do from a receiver.
            Log.w(TAG, "Cannot post boot notification: ${e.message}")
        }
    }

    companion object {
        private const val TAG = "BootReceiver"
        const val PREFS_NAME = "ai_anc_prefs"
        const val KEY_AUTO_START = "auto_start_enabled"
        private const val BOOT_CHANNEL_ID = "AI_ANC_BOOT_CHANNEL"
        private const val BOOT_NOTIFICATION_ID = 2
    }
}
