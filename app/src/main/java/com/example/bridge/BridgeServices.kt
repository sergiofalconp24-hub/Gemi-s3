package com.example.bridge

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.example.R
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CompletableDeferred

data class TermuxExecResult(
  val exitCode: Int,
  val stdout: String,
  val stderr: String,
  val errorMessage: String? = null,
)

object TermuxResultRegistry {
  private val pending = ConcurrentHashMap<String, CompletableDeferred<TermuxExecResult>>()

  fun register(jobId: String): CompletableDeferred<TermuxExecResult> {
    val deferred = CompletableDeferred<TermuxExecResult>()
    pending[jobId] = deferred
    return deferred
  }

  fun complete(jobId: String, result: TermuxExecResult) {
    pending.remove(jobId)?.complete(result)
  }

  fun cancel(jobId: String) {
    pending.remove(jobId)?.cancel()
  }
}

class TermuxResultService : Service() {
  override fun onBind(intent: Intent?): IBinder? = null

  override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
    val jobId = intent?.getStringExtra(EXTRA_JOB_ID)
    if (jobId != null) {
      val resultBundle = intent.getBundleExtra("result")
      val stdout = resultBundle?.getString("stdout").orEmpty()
      val stderr = resultBundle?.getString("stderr").orEmpty()
      val exitCode = resultBundle?.getInt("exitCode", -1) ?: -1
      val errMsg = resultBundle?.getString("errmsg")
      TermuxResultRegistry.complete(
        jobId,
        TermuxExecResult(
          exitCode = exitCode,
          stdout = stdout,
          stderr = stderr,
          errorMessage = errMsg,
        ),
      )
    }
    stopSelf(startId)
    return START_NOT_STICKY
  }

  companion object {
    const val EXTRA_JOB_ID = "gemi_termux_job_id"
  }
}

class BuildForegroundService : Service() {
  override fun onBind(intent: Intent?): IBinder? = null

  override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
    val action = intent?.action
    if (action == ACTION_STOP) {
      stopForeground(STOP_FOREGROUND_REMOVE)
      stopSelf()
      return START_NOT_STICKY
    }

    ensureChannel()
    val label = intent?.getStringExtra(EXTRA_LABEL) ?: "Running workspace task..."

    val notification =
      try {
        buildNotification(label)
      } catch (_: Throwable) {
        null
      }
    if (notification == null) {
      stopSelf(startId)
      return START_NOT_STICKY
    }

    // startForeground can throw on OEM ROMs (dataSync rejected, notification blocked, background
    // start restrictions). Never let that kill the process: the work itself can still run.
    val started =
      try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
          startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
          startForeground(NOTIFICATION_ID, notification)
        }
        true
      } catch (_: Throwable) {
        try {
          startForeground(NOTIFICATION_ID, notification)
          true
        } catch (_: Throwable) {
          false
        }
      }

    if (!started) {
      stopSelf(startId)
    }
    return START_NOT_STICKY
  }

  private fun ensureChannel() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
      if (nm.getNotificationChannel(CHANNEL_ID) == null) {
        val channel =
          NotificationChannel(
            CHANNEL_ID,
            "Gemi s3 Workspace Builds",
            NotificationManager.IMPORTANCE_LOW,
          )
        nm.createNotificationChannel(channel)
      }
    }
  }

  private fun buildNotification(text: String): Notification {
    return NotificationCompat.Builder(this, CHANNEL_ID)
      .setSmallIcon(R.drawable.ic_launcher_foreground)
      .setContentTitle("Gemi s3")
      .setContentText(text)
      .setOngoing(true)
      .setSilent(true)
      .build()
  }

  companion object {
    private const val CHANNEL_ID = "gemi_build_channel"
    private const val NOTIFICATION_ID = 3042
    const val ACTION_START = "com.example.action.START_BUILD_FG"
    const val ACTION_STOP = "com.example.action.STOP_BUILD_FG"
    const val EXTRA_LABEL = "extra_label"

    fun start(context: Context, label: String) {
      val intent =
        Intent(context, BuildForegroundService::class.java).apply {
          action = ACTION_START
          putExtra(EXTRA_LABEL, label)
        }
      try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
          context.startForegroundService(intent)
        } else {
          context.startService(intent)
        }
      } catch (_: Exception) {
        // Ignore if background restriction prevents startForegroundService
      }
    }

    fun stop(context: Context) {
      try {
        context.stopService(Intent(context, BuildForegroundService::class.java))
      } catch (_: Exception) {
      }
    }
  }
}
