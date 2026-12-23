package com.example.engine

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import com.example.data.local.DefaultProfiles
import com.example.data.model.InstalledAppInfo

object SystemIntegrationHelper {
  private val freeFirePackages = listOf(
    DefaultProfiles.FREE_FIRE_PKG,
    DefaultProfiles.FREE_FIRE_MAX_PKG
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

  fun isPackageInstalled(context: Context, packageName: String): Boolean {
    if (packageName == DefaultProfiles.FREE_FIRE_PKG) {
      return findInstalledFreeFirePackage(context) != null
    }
    return runCatching {
      context.packageManager.getPackageInfo(packageName, PackageManager.GET_ACTIVITIES)
    }.isSuccess
  }

  fun queryInstalledLauncherApps(context: Context): List<InstalledAppInfo> {
    val pm = context.packageManager
    val launcherIntent = Intent(Intent.ACTION_MAIN).apply {
      addCategory(Intent.CATEGORY_LAUNCHER)
    }
    val resolved = runCatching {
      pm.queryIntentActivities(launcherIntent, 0)
    }.getOrDefault(emptyList())

    return resolved
      .mapNotNull { info ->
        val pkg = info.activityInfo?.packageName ?: return@mapNotNull null
        if (pkg == context.packageName) return@mapNotNull null
        val label = info.loadLabel(pm).toString().ifBlank { pkg }
        InstalledAppInfo(packageName = pkg, label = label)
      }
      .distinctBy { it.packageName }
      .sortedBy { it.label.lowercase() }
  }

  fun launchPackage(context: Context, packageName: String): Boolean {
    val actualPkg = if (packageName == DefaultProfiles.FREE_FIRE_PKG) {
      findInstalledFreeFirePackage(context) ?: packageName
    } else packageName
    val intent = context.packageManager.getLaunchIntentForPackage(actualPkg) ?: return false
    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    return runCatching {
      context.startActivity(intent)
      true
    }.getOrDefault(false)
  }

  fun launchFreeFire(context: Context): Boolean {
    val pkg = findInstalledFreeFirePackage(context) ?: return false
    return launchPackage(context, pkg)
  }
}
