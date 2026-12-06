package com.glowlauncher.app

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.AlarmClock
import android.provider.MediaStore
import android.provider.Settings
import android.widget.Toast

object Actions {
    private fun toast(ctx: Context, msg: String) = Toast.makeText(ctx, msg, Toast.LENGTH_SHORT).show()

    private fun start(ctx: Context, i: Intent, err: String = "Can't open that") {
        try { ctx.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } catch (_: Throwable) { toast(ctx, err) }
    }

    fun launch(ctx: Context, app: AppInfo) {
        start(
            ctx,
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
                .setClassName(app.pkg, app.activity)
                .addFlags(Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED),
            "App can't be opened"
        )
    }

    fun launchPackage(ctx: Context, pkg: String) {
        val i = ctx.packageManager.getLaunchIntentForPackage(pkg)
        if (i != null) start(ctx, i) else toast(ctx, "App not found")
    }

    fun appInfo(ctx: Context, pkg: String) =
        start(ctx, Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$pkg")))

    fun uninstall(ctx: Context, pkg: String) =
        start(ctx, Intent(Intent.ACTION_DELETE, Uri.parse("package:$pkg")))

    fun webSearch(ctx: Context, q: String) =
        start(ctx, Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/search?q=" + Uri.encode(q))))

    fun openClock(ctx: Context) = start(ctx, Intent(AlarmClock.ACTION_SHOW_ALARMS))

    fun openCalendar(ctx: Context) =
        start(ctx, Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_CALENDAR))

    fun openDefaultLauncherSettings(ctx: Context) {
        try {
            ctx.startActivity(Intent(Settings.ACTION_HOME_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (_: Throwable) {
            start(ctx, Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS))
        }
    }

    fun openAccessibilitySettings(ctx: Context) =
        start(ctx, Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))

    fun accessibilityEnabled() = GlowAccessibilityService.instance != null

    fun expandNotifications(ctx: Context) {
        GlowAccessibilityService.instance?.let {
            it.performGlobalAction(AccessibilityService.GLOBAL_ACTION_NOTIFICATIONS); return
        }
        try {
            val sb = ctx.getSystemService("statusbar") ?: throw IllegalStateException("no statusbar service")
            sb.javaClass.getMethod("expandNotificationsPanel").invoke(sb)
        } catch (_: Throwable) {
            toast(ctx, "Enable the accessibility service in Settings for this gesture")
        }
    }

    fun lockScreen(ctx: Context) {
        if (Build.VERSION.SDK_INT < 28) { toast(ctx, "Double-tap lock needs Android 9+"); return }
        val svc = GlowAccessibilityService.instance
        if (svc == null) { toast(ctx, "Enable the accessibility service in Settings first"); return }
        svc.performGlobalAction(AccessibilityService.GLOBAL_ACTION_LOCK_SCREEN)
    }

    /** value: "" default, "none" disabled, otherwise a package name */
    fun swipeLeft(ctx: Context, v: String) = when (v) {
        "none" -> Unit
        "" -> start(ctx, Intent(Intent.ACTION_DIAL))
        else -> launchPackage(ctx, v)
    }

    fun swipeRight(ctx: Context, v: String) = when (v) {
        "none" -> Unit
        "" -> start(ctx, Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA))
        else -> launchPackage(ctx, v)
    }
}
