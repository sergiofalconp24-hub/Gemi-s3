package com.example.permissions

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.PowerManager
import android.provider.Settings
import androidx.core.content.ContextCompat
import com.example.contracts.BridgeDiagnostics
import java.io.File
import rikka.shizuku.Shizuku

data class PermissionStatusSnapshot(
  val notificationsGranted: Boolean,
  val sharedStorageGranted: Boolean,
  val allFilesExternalGranted: Boolean,
  val cameraGranted: Boolean,
  val audioRecordGranted: Boolean,
  val batteryUnrestrictedGranted: Boolean,
  val systemConfigAccessible: Boolean,
  val termuxInstalled: Boolean,
  val termuxRunCommandGranted: Boolean,
  val shizukuInstalled: Boolean,
  val shizukuBinderAlive: Boolean,
  val shizukuGranted: Boolean,
  val rootAvailable: Boolean,
)

object PermissionInspector {
  const val TERMUX_PACKAGE = "com.termux"
  const val SHIZUKU_PACKAGE = "moe.shizuku.privileged.api"
  const val TERMUX_RUN_PERMISSION = "com.termux.permission.RUN_COMMAND"

  fun inspect(context: Context, bridgeDiagnostics: BridgeDiagnostics? = null): PermissionStatusSnapshot {
    val pm = context.packageManager

    val notificationsGranted =
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
          PackageManager.PERMISSION_GRANTED
      } else {
        true
      }

    val sharedStorageGranted =
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        true
      } else {
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_EXTERNAL_STORAGE) ==
          PackageManager.PERMISSION_GRANTED
      }

    val allFilesExternalGranted =
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        Environment.isExternalStorageManager()
      } else {
        ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_EXTERNAL_STORAGE) ==
          PackageManager.PERMISSION_GRANTED
      }

    val cameraGranted =
      ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
        PackageManager.PERMISSION_GRANTED

    val audioGranted =
      ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
        PackageManager.PERMISSION_GRANTED

    val powerManager = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
    val batteryUnrestricted =
      powerManager?.isIgnoringBatteryOptimizations(context.packageName) ?: false

    val termuxInstalled = isPackageInstalled(pm, TERMUX_PACKAGE)
    val termuxRunGranted =
      termuxInstalled && (
        try {
          ContextCompat.checkSelfPermission(context, TERMUX_RUN_PERMISSION) == PackageManager.PERMISSION_GRANTED
        } catch (_: Throwable) {
          true
        }
      )

    val shizukuInstalled = isPackageInstalled(pm, SHIZUKU_PACKAGE)
    val shizukuBinderAlive =
      try {
        Shizuku.pingBinder()
      } catch (_: Throwable) {
        false
      }
    val shizukuGranted =
      shizukuBinderAlive &&
        try {
          Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
        } catch (_: Throwable) {
          true
        }

    val rootAvailable = bridgeDiagnostics?.rootAvailable ?: false
    val sysConfigReadable =
      File("/system/build.prop").canRead() || shizukuGranted || rootAvailable

    return PermissionStatusSnapshot(
      notificationsGranted = notificationsGranted,
      sharedStorageGranted = sharedStorageGranted,
      allFilesExternalGranted = allFilesExternalGranted,
      cameraGranted = cameraGranted,
      audioRecordGranted = audioGranted,
      batteryUnrestrictedGranted = batteryUnrestricted,
      systemConfigAccessible = sysConfigReadable,
      termuxInstalled = termuxInstalled,
      termuxRunCommandGranted = termuxRunGranted,
      shizukuInstalled = shizukuInstalled,
      shizukuBinderAlive = shizukuBinderAlive,
      shizukuGranted = shizukuGranted,
      rootAvailable = rootAvailable,
    )
  }

  private fun isPackageInstalled(pm: PackageManager, pkg: String): Boolean {
    return try {
      pm.getPackageInfo(pkg, 0)
      true
    } catch (_: Exception) {
      false
    }
  }

  fun buildAllFilesAccessIntent(context: Context): Intent {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
      Intent(
        Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
        Uri.parse("package:${context.packageName}"),
      )
    } else {
      Intent(
        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
        Uri.parse("package:${context.packageName}"),
      )
    }
  }

  fun buildIgnoreBatteryOptimizationIntent(context: Context): Intent {
    return Intent(
      Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
      Uri.parse("package:${context.packageName}"),
    )
  }
}
