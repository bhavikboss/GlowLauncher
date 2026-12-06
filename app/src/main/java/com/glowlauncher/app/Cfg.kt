package com.glowlauncher.app

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.staticCompositionLocalOf
import kotlin.properties.ReadWriteProperty
import kotlin.reflect.KProperty

/** A SharedPreferences-backed value that is also Compose state, so the UI updates live. */
class Pref<T : Any>(
    private val sp: SharedPreferences,
    private val key: String,
    private val def: T
) : ReadWriteProperty<Any?, T> {

    private val state = mutableStateOf(load())

    @Suppress("UNCHECKED_CAST")
    private fun load(): T = when (def) {
        is Boolean -> sp.getBoolean(key, def) as T
        is Int -> sp.getInt(key, def) as T
        is Float -> sp.getFloat(key, def) as T
        is String -> (sp.getString(key, def) ?: def) as T
        else -> def
    }

    override fun getValue(thisRef: Any?, property: KProperty<*>): T = state.value

    override fun setValue(thisRef: Any?, property: KProperty<*>, value: T) {
        state.value = value
        sp.edit().also { e ->
            when (value) {
                is Boolean -> e.putBoolean(key, value)
                is Int -> e.putInt(key, value)
                is Float -> e.putFloat(key, value)
                is String -> e.putString(key, value)
                else -> {}
            }
        }.apply()
    }
}

val LocalCfg = staticCompositionLocalOf<Cfg> { error("Cfg not provided") }

class Cfg(ctx: Context) {
    private val sp = ctx.applicationContext.getSharedPreferences("glow_cfg", Context.MODE_PRIVATE)

    // ---- text ----
    var fontName by Pref(sp, "fontName", "sans-serif-light")
    var textSize by Pref(sp, "textSize", 30f)
    var drawerTextSize by Pref(sp, "drawerTextSize", 24f)
    var clockSize by Pref(sp, "clockSize", 84f)
    var letterSpacing by Pref(sp, "letterSpacing", 0f)
    var lineGap by Pref(sp, "lineGap", 6f)
    var align by Pref(sp, "align", 0)                       // 0 left, 1 center, 2 right
    var textColor by Pref(sp, "textColor", 0xFFFFFFFF.toInt())

    // ---- glow ----
    var glowOn by Pref(sp, "glowOn", true)
    var glowColor by Pref(sp, "glowColor", 0xFF00E5FF.toInt())
    var glowRadius by Pref(sp, "glowRadius", 16f)
    var glowAlpha by Pref(sp, "glowAlpha", 0.9f)
    var glowBoost by Pref(sp, "glowBoost", false)

    // ---- background ----
    var bgMode by Pref(sp, "bgMode", 0)                     // 0 wallpaper, 1 black, 2 gray, 3 gradient, 4 color
    var bgColor by Pref(sp, "bgColor", 0xFF0B0F14.toInt())
    var bgColor2 by Pref(sp, "bgColor2", 0xFF000000.toInt())
    var dim by Pref(sp, "dim", 0.35f)
    var drawerDim by Pref(sp, "drawerDim", 0.8f)

    // ---- clock ----
    var showClock by Pref(sp, "showClock", true)
    var clock24 by Pref(sp, "clock24", true)
    var showSeconds by Pref(sp, "showSeconds", false)
    var showAmPm by Pref(sp, "showAmPm", true)
    var showDate by Pref(sp, "showDate", true)
    var dateFormat by Pref(sp, "dateFormat", "EEEE, d MMMM")
    var showBattery by Pref(sp, "showBattery", true)

    // ---- home ----
    var homeVertical by Pref(sp, "homeVertical", 2)         // 0 top, 1 center, 2 bottom
    var favorites by Pref(sp, "favorites", "")
    var hidden by Pref(sp, "hidden", "")
    var renames by Pref(sp, "renames", "")

    // ---- drawer ----
    var showIcons by Pref(sp, "showIcons", false)
    var iconSize by Pref(sp, "iconSize", 40f)
    var fastScroller by Pref(sp, "fastScroller", true)
    var autoLaunch by Pref(sp, "autoLaunch", true)
    var keyboardOnOpen by Pref(sp, "keyboardOnOpen", false)

    // ---- gestures ("" = default app, "none" = disabled, else package name) ----
    var swipeLeft by Pref(sp, "swipeLeft", "")
    var swipeRight by Pref(sp, "swipeRight", "")
    var swipeDown by Pref(sp, "swipeDown", "notifications")
    var doubleTap by Pref(sp, "doubleTap", "lock")

    // ---- general ----
    var haptics by Pref(sp, "haptics", true)
    var animSpeed by Pref(sp, "animSpeed", 2)               // 0 off, 1 fast, 2 normal, 3 slow

    val animMs: Int get() = when (animSpeed) { 0 -> 0; 1 -> 150; 2 -> 260; else -> 420 }

    // ---- list helpers ----
    fun favoriteList(): List<String> = favorites.split("\n").filter { it.isNotBlank() }
    fun setFavorites(l: List<String>) { favorites = l.joinToString("\n") }
    fun hiddenSet(): Set<String> = hidden.split("\n").filter { it.isNotBlank() }.toSet()

    fun setHidden(pkg: String, hide: Boolean) {
        val s = hiddenSet().toMutableSet()
        if (hide) s.add(pkg) else s.remove(pkg)
        hidden = s.joinToString("\n")
    }

    fun toggleFavorite(pkg: String) {
        val l = favoriteList().toMutableList()
        if (!l.remove(pkg)) l.add(pkg)
        setFavorites(l)
    }

    fun moveFavorite(pkg: String, delta: Int) {
        val l = favoriteList().toMutableList()
        val i = l.indexOf(pkg)
        val j = i + delta
        if (i >= 0 && j in l.indices) {
            l.removeAt(i); l.add(j, pkg); setFavorites(l)
        }
    }

    private var cachedRaw: String? = null
    private var cachedMap: Map<String, String> = emptyMap()

    val renameMap: Map<String, String>
        get() {
            val raw = renames
            if (raw != cachedRaw) {
                cachedRaw = raw
                cachedMap = raw.lines().mapNotNull { l ->
                    val i = l.indexOf('\t')
                    if (i > 0) l.substring(0, i) to l.substring(i + 1) else null
                }.toMap()
            }
            return cachedMap
        }

    fun setRename(pkg: String, label: String) {
        val m = renameMap.toMutableMap()
        val clean = label.replace('\n', ' ').replace('\t', ' ').trim()
        if (clean.isEmpty()) m.remove(pkg) else m[pkg] = clean
        renames = m.entries.joinToString("\n") { "${it.key}\t${it.value}" }
    }

    fun labelFor(app: AppInfo): String = renameMap[app.pkg] ?: app.label
}

/** One-tap looks. Each lambda just sets properties. */
private fun preset(name: String, f: Cfg.() -> Unit): Pair<String, Cfg.() -> Unit> = name to f

val PRESETS: List<Pair<String, Cfg.() -> Unit>> = listOf(
    preset("Default") {
        fontName = "sans-serif-light"; textSize = 30f; drawerTextSize = 24f; clockSize = 84f
        letterSpacing = 0f; lineGap = 6f; align = 0; textColor = 0xFFFFFFFF.toInt()
        glowOn = true; glowColor = 0xFF00E5FF.toInt(); glowRadius = 16f; glowAlpha = 0.9f; glowBoost = false
        bgMode = 0; dim = 0.35f
    },
    preset("Neon") {
        fontName = "sans-serif-medium"; textColor = 0xFFE0FFFF.toInt()
        glowOn = true; glowColor = 0xFF00E5FF.toInt(); glowRadius = 22f; glowAlpha = 1f; glowBoost = true
        bgMode = 1
    },
    preset("Matrix") {
        fontName = "monospace"; textColor = 0xFF39FF14.toInt(); letterSpacing = 1f
        glowOn = true; glowColor = 0xFF39FF14.toInt(); glowRadius = 14f; glowAlpha = 0.9f; glowBoost = false
        bgMode = 1
    },
    preset("Synthwave") {
        fontName = "sans-serif-condensed"; textColor = 0xFFFFD6F5.toInt()
        glowOn = true; glowColor = 0xFFFF2D95.toInt(); glowRadius = 20f; glowAlpha = 1f; glowBoost = true
        bgMode = 3; bgColor = 0xFF2A0A4A.toInt(); bgColor2 = 0xFF000000.toInt()
    },
    preset("Amber CRT") {
        fontName = "monospace"; textColor = 0xFFFFB000.toInt(); letterSpacing = 0.5f
        glowOn = true; glowColor = 0xFFFF8C00.toInt(); glowRadius = 12f; glowAlpha = 0.85f; glowBoost = false
        bgMode = 1
    },
    preset("Sunset") {
        fontName = "sans-serif-thin"; textColor = 0xFFFFFFFF.toInt()
        glowOn = true; glowColor = 0xFFFF8A65.toInt(); glowRadius = 18f; glowAlpha = 0.9f; glowBoost = false
        bgMode = 3; bgColor = 0xFF2B1055.toInt(); bgColor2 = 0xFF7A3E65.toInt()
    },
    preset("Pure Minimal") {
        fontName = "sans-serif-light"; textColor = 0xFFFFFFFF.toInt(); align = 1
        glowOn = false; bgMode = 1
    }
)
