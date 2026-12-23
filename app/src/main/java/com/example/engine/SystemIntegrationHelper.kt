package com.example.engine

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings

object SystemIntegrationHelper {
  private val freeFirePackages = listOf(
    "com.dts.freefireth",
    "com.dts.freefiremax"
  )

  fun hasOverlayPermission(context: Context): Boolean = Settings.canDrawOverlays(context)

  fun isAccessibilityServiceEnabled(context: Context): Boolean {
    if (EngineRuntimeBridge.isAccessibilityConnected.value) return true
    val expected = ComponentName(context, KeyStrikeAccessibilityService::class.java).flattenToString()
    val enabledServices = Settings.Secure.getString(
      context.contentResolver,
      Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
    ) ?: return false
    return enabledServices.split(':').any { it.equals(expected, ignoreCase = true) }
  }

  fun openOverlaySettings(context: Context) {
    val intent = Intent(
      Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
      Uri.parse("package:${context.packageName}")
    ).apply { flags = Intent.FLAG_ACTIVITY_NEW_TASK }
    runCatching { context.startActivity(intent) }
  }

  fun openAccessibilitySettings(context: Context) {
    val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
      flags = Intent.FLAG_ACTIVITY_NEW_TASK
    }
    runCatching { context.startActivity(intent) }
  }

  fun findInstalledFreeFirePackage(context: Context): String? {
    val pm = context.packageManager
    return freeFirePackages.firstOrNull { pkg ->
      runCatching {
        pm.getPackageInfo(pkg, PackageManager.GET_ACTIVITIES)
      }.isSuccess
    }
  }

  fun launchFreeFire(context: Context): Boolean {
    val pkg = findInstalledFreeFirePackage(context) ?: return false
    val intent = context.packageManager.getLaunchIntentForPackage(pkg) ?: return false
    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    return runCatching {
      context.startActivity(intent)
      true
    }.getOrDefault(false)
  }
}
