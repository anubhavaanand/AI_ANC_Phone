package com.example.aianc

import android.app.*
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.*
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import kotlin.concurrent.thread

class AudioService : Service() {
    @Volatile
    private var isRunning = false
    @Volatile
    private var monitorMode = false
    private var rnNoise: RNNoise? = null
    private var audioRecord: AudioRecord? = null
    private var audioTrack: AudioTrack? = null
    private val cleanupLock = Any()

    private val sampleRate = 48000
    private val frameSize = RNNoise.FRAME_SIZE
    private val channelConfigIn = AudioFormat.CHANNEL_IN_MONO
    private val channelConfigOut = AudioFormat.CHANNEL_OUT_MONO
    private val audioFormat = AudioFormat.ENCODING_PCM_FLOAT

    override fun onCreate() {
        super.onCreate()
        started = true
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // Entering the foreground is idempotent and must happen before any early return.
        // A service started with startForegroundService() has a few seconds to call
        // startForeground(); otherwise the system kills it with
        // ForegroundServiceDidNotStartInTimeException. Handling ACTION_STOP first would
        // break that contract, so every delivered intent enters the foreground first (#5).
        if (!enterForeground()) {
            stopSelf()
            return START_NOT_STICKY
        }

        if (intent?.action == ACTION_STOP) {
            stopService()
            return START_NOT_STICKY
        }

        monitorMode = intent?.getBooleanExtra(EXTRA_MONITOR_MODE, false) ?: false
        // Live transition: the pipeline may already be running from an earlier intent.
        // The audio thread must never reach write() on a track that is not playing (#7).
        applyMonitorMode()
        startAudioPipeline()
        return START_STICKY
    }

    // Runs on the main thread and is null-safe until the pipeline exists.
    private fun applyMonitorMode() {
        val track = audioTrack ?: return
        val isPlaying = track.playState == AudioTrack.PLAYSTATE_PLAYING
        if (monitorMode && isRunning && !isPlaying) {
            track.play()
        } else if (!monitorMode && isPlaying) {
            // pause() is safe while the audio thread may be mid-write()
            // (write() on a PAUSED track still buffers); flush() is NOT:
            // it is unspecified against a concurrent WRITE_BLOCKING write.
            // The loop's monitorMode gate already stops new writes.
            track.pause()
        }
    }

    private fun enterForeground(): Boolean {
        val stopIntent = Intent(this, AudioService::class.java).apply {
            action = ACTION_STOP
        }
        val stopPendingIntent = PendingIntent.getService(this, 0, stopIntent, PendingIntent.FLAG_IMMUTABLE)

        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(getString(R.string.notification_title))
            .setContentText(getString(R.string.notification_content))
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, getString(R.string.stop), stopPendingIntent)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .build()

        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE)
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
            true
        } catch (e: Exception) {
            // Failing to enter the foreground is fatal for a microphone service:
            // Android 14 rejects microphone foreground starts from the background.
            Log.e(TAG, "Unable to enter the foreground; stopping service", e)
            false
        }
    }

    private fun startAudioPipeline() {
        if (isRunning) return
        isRunning = true
        rnNoise = RNNoise()

        val minBufSize = AudioRecord.getMinBufferSize(sampleRate, channelConfigIn, audioFormat)
        val bufferSize = minBufSize.coerceAtLeast(frameSize * 4)

        try {
            val record = AudioRecord(
                MediaRecorder.AudioSource.MIC,
                sampleRate,
                channelConfigIn,
                audioFormat,
                bufferSize
            )
            audioRecord = record

            val track = AudioTrack.Builder()
                .setAudioAttributes(AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build())
                .setAudioFormat(AudioFormat.Builder()
                    .setEncoding(audioFormat)
                    .setSampleRate(sampleRate)
                    .setChannelMask(channelConfigOut)
                    .build())
                .setBufferSizeInBytes(bufferSize)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()
            audioTrack = track

            // The constructors do not throw when the device refuses the format or the
            // microphone is unavailable: they hand back STATE_UNINITIALIZED (#15).
            if (record.state != AudioRecord.STATE_INITIALIZED ||
                track.state != AudioTrack.STATE_INITIALIZED) {
                Log.e(
                    TAG,
                    "Audio objects uninitialized (record state=${record.state}, " +
                        "track state=${track.state}); stopping service"
                )
                stopService()
                return
            }

            applyMonitorMode()

            // Only the audio thread stops/releases these objects (#10).
            thread(name = "AudioProcessingThread") { runPipeline(record, track) }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to initialize audio pipeline", e)
            stopService()
        }
    }

    private fun runPipeline(record: AudioRecord, track: AudioTrack) {
        val buffer = FloatArray(frameSize)
        try {
            record.startRecording()
            while (isRunning) {
                // A blocking read may return a short frame. The tail still holds the
                // previous frame, so finish filling the buffer instead of feeding
                // RNNoise stale samples (#8).
                var read = 0
                while (read < frameSize && isRunning) {
                    val n = record.read(buffer, read, frameSize - read, AudioRecord.READ_BLOCKING)
                    if (n < 0) {
                        Log.e(TAG, "AudioRecord.read failed: $n")
                        return
                    }
                    if (n == 0) break
                    read += n
                }
                if (read < frameSize) continue

                rnNoise?.process(buffer)
                // Only play back if monitor mode is enabled.
                if (monitorMode) {
                    // Re-check playState: the track may have been paused by a monitor-mode
                    // toggle between the flag read and this write. Writing to a paused
                    // track with WRITE_BLOCKING would block indefinitely (#7).
                    if (track.playState == AudioTrack.PLAYSTATE_PLAYING) {
                        track.write(buffer, 0, frameSize, AudioTrack.WRITE_BLOCKING)
                    }
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error in audio pipeline", e)
        } finally {
            stopService()
        }
    }

    private fun cleanupResources() {
        synchronized(cleanupLock) {
            try {
                audioRecord?.apply {
                    if (state == AudioRecord.STATE_INITIALIZED) stop()
                    release()
                }
                audioTrack?.apply {
                    if (playState == AudioTrack.PLAYSTATE_PLAYING) stop()
                    release()
                }
                rnNoise?.release()
            } catch (e: Exception) {
                Log.e(TAG, "Error cleaning up resources", e)
            }
            audioRecord = null
            audioTrack = null
            rnNoise = null
        }
    }

    private fun stopService() {
        isRunning = false
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val serviceChannel = NotificationChannel(
                CHANNEL_ID,
                "AI ANC Service Channel",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Real-time noise cancellation status"
            }
            val manager = getSystemService(NotificationManager::class.java)
            manager?.createNotificationChannel(serviceChannel)
        }
    }

    override fun onDestroy() {
        started = false
        isRunning = false
        cleanupResources()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        private const val TAG = "AudioService"
        private const val CHANNEL_ID = "AI_ANC_CHANNEL"
        private const val NOTIFICATION_ID = 1
        const val ACTION_STOP = "STOP"
        const val EXTRA_MONITOR_MODE = "monitor_mode"

        @Volatile
        private var started = false

        fun isServiceRunning(): Boolean = started
    }
}
