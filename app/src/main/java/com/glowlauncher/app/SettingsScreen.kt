package com.glowlauncher.app

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.io.File

private enum class Page { Main, HomeApps, HiddenApps, PickLeft, PickRight }

private val SWATCHES = listOf(
    0xFFFFFFFF, 0xFF00E5FF, 0xFF39FF14, 0xFFFF2D95, 0xFFFFC400,
    0xFFB388FF, 0xFFFF5252, 0xFF448AFF, 0xFFFF8A65, 0xFF000000
).map { it.toInt() }

// ---------- small building blocks ----------

@Composable
private fun T(text: String, size: Int = 16, color: Color = Color.White, modifier: Modifier = Modifier) =
    Text(text, color = color, fontSize = size.sp, modifier = modifier)

@Composable
private fun SectionTitle(title: String) {
    val accent = Color(LocalCfg.current.glowColor)
    T(title.uppercase(), 12, accent, Modifier.padding(start = 20.dp, top = 28.dp, bottom = 6.dp))
}

@Composable
private fun SwitchRow(title: String, sub: String? = null, checked: Boolean, onChange: (Boolean) -> Unit) {
    val accent = Color(LocalCfg.current.glowColor)
    Row(
        Modifier.fillMaxWidth().clickable { onChange(!checked) }.padding(horizontal = 20.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            T(title)
            if (sub != null) T(sub, 12, Color.White.copy(alpha = 0.55f))
        }
        Switch(
            checked = checked, onCheckedChange = onChange,
            colors = SwitchDefaults.colors(checkedTrackColor = accent, checkedThumbColor = Color.White)
        )
    }
}

@Composable
private fun SliderRow(
    title: String, value: Float, range: ClosedFloatingPointRange<Float>,
    fmt: (Float) -> String = { it.toInt().toString() }, onChange: (Float) -> Unit
) {
    val accent = Color(LocalCfg.current.glowColor)
    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp)) {
        Row {
            T(title, modifier = Modifier.weight(1f))
            T(fmt(value), 14, Color.White.copy(alpha = 0.6f))
        }
        Slider(
            value = value.coerceIn(range), onValueChange = onChange, valueRange = range,
            colors = SliderDefaults.colors(thumbColor = accent, activeTrackColor = accent)
        )
    }
}

@Composable
private fun Chip(label: String, selected: Boolean, onClick: () -> Unit) {
    val accent = Color(LocalCfg.current.glowColor)
    val shape = RoundedCornerShape(50)
    Box(
        Modifier.clip(shape)
            .background(if (selected) accent.copy(alpha = 0.28f) else Color.White.copy(alpha = 0.08f))
            .border(1.dp, if (selected) accent else Color.Transparent, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp)
    ) { T(label, 14) }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChoiceRow(title: String, options: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp)) {
        T(title, modifier = Modifier.padding(bottom = 8.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            options.forEachIndexed { i, o -> Chip(o, i == selected) { onSelect(i) } }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ColorRow(title: String, selected: Int, onPick: (Int) -> Unit) {
    var hexDialog by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp)) {
        T(title, modifier = Modifier.padding(bottom = 10.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            SWATCHES.forEach { c ->
                val sel = c == selected
                Box(
                    Modifier.size(34.dp).clip(CircleShape).background(Color(c))
                        .border(if (sel) 2.5.dp else 1.dp, if (sel) Color.White else Color.White.copy(alpha = 0.3f), CircleShape)
                        .clickable { onPick(c) }
                )
            }
            Chip("Custom…", SWATCHES.none { it == selected }) { hexDialog = true }
        }
    }
    if (hexDialog) {
        var hex by remember { mutableStateOf(String.format("%06X", selected and 0xFFFFFF)) }
        AlertDialog(
            onDismissRequest = { hexDialog = false },
            title = { Text("Hex colour") },
            text = { OutlinedTextField(value = hex, onValueChange = { hex = it.take(6) }, singleLine = true, prefix = { Text("#") }) },
            confirmButton = {
                TextButton(onClick = {
                    try { onPick(android.graphics.Color.parseColor("#$hex")) } catch (_: Throwable) {}
                    hexDialog = false
                }) { Text("Apply") }
            },
            dismissButton = { TextButton(onClick = { hexDialog = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun ActionRow(title: String, sub: String? = null, onClick: () -> Unit) {
    Column(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 20.dp, vertical = 12.dp)) {
        T(title)
        if (sub != null) T(sub, 12, Color.White.copy(alpha = 0.55f))
    }
}

@Composable
private fun Header(title: String, onBack: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().background(Color(0xF0080A0C)).padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        TextButton(onClick = onBack) { Text("‹ Back", color = Color.White, fontSize = 16.sp) }
        T(title, 18, modifier = Modifier.padding(start = 6.dp))
    }
}

// ---------- screens ----------

@Composable
fun SettingsScreen(repo: AppRepo, onClose: () -> Unit) {
    val cfg = LocalCfg.current
    var page by remember { mutableStateOf(Page.Main) }
    BackHandler(enabled = page != Page.Main) { page = Page.Main }

    Column(
        Modifier.fillMaxSize().systemBarsPadding()
            .pointerInput(Unit) { detectTapGestures { } } // block touches reaching layers below
    ) {
        Header(
            when (page) {
                Page.Main -> "Customize"
                Page.HomeApps -> "Home apps"
                Page.HiddenApps -> "Hidden apps"
                Page.PickLeft -> "Swipe left opens"
                Page.PickRight -> "Swipe right opens"
            }
        ) { if (page == Page.Main) onClose() else page = Page.Main }

        when (page) {
            Page.Main -> MainSettings(repo) { page = it }
            Page.HomeApps -> {
                val favs = cfg.favoriteList()
                AppSwitchList(repo, { it in favs }) { cfg.toggleFavorite(it) }
            }
            Page.HiddenApps -> {
                val hid = cfg.hiddenSet()
                AppSwitchList(repo, { it in hid }) { cfg.setHidden(it, it !in hid) }
            }
            Page.PickLeft -> PickApp(repo, cfg.swipeLeft, "Phone dialer (default)") { cfg.swipeLeft = it; page = Page.Main }
            Page.PickRight -> PickApp(repo, cfg.swipeRight, "Camera (default)") { cfg.swipeRight = it; page = Page.Main }
        }
    }
}

@Composable
private fun ListBackdrop(content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxSize().background(Color(0xF0080A0C)), content = content)
}

@Composable
private fun AppSwitchList(repo: AppRepo, checked: (String) -> Boolean, onToggle: (String) -> Unit) {
    val cfg = LocalCfg.current
    ListBackdrop {
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 40.dp)) {
            items(repo.apps, key = { it.pkg }) { app ->
                SwitchRow(cfg.labelFor(app), null, checked(app.pkg)) { onToggle(app.pkg) }
            }
        }
    }
}

@Composable
private fun PickApp(repo: AppRepo, current: String, defaultLabel: String, onPick: (String) -> Unit) {
    val cfg = LocalCfg.current
    ListBackdrop {
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 40.dp)) {
            item { ChoiceMark(defaultLabel, current == "") { onPick("") } }
            item { ChoiceMark("Do nothing", current == "none") { onPick("none") } }
            items(repo.apps, key = { it.pkg }) { app ->
                ChoiceMark(cfg.labelFor(app), current == app.pkg) { onPick(app.pkg) }
            }
        }
    }
}

@Composable
private fun ChoiceMark(label: String, selected: Boolean, onClick: () -> Unit) {
    val accent = Color(LocalCfg.current.glowColor)
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 20.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        T(label, modifier = Modifier.weight(1f))
        if (selected) T("●", 14, accent)
    }
}

@Composable
private fun Preview() {
    val cfg = LocalCfg.current
    Column(
        Modifier.fillMaxWidth().height(210.dp).padding(horizontal = 28.dp, vertical = 8.dp),
        horizontalAlignment = hAlign(cfg.align),
        verticalArrangement = Arrangement.Center
    ) {
        if (cfg.showClock) GlowText(
            if (cfg.clock24) "12:34" else "12:34 PM", cfg.clockSize.sp * 0.7f, glowScale = 1.25f,
            modifier = Modifier.fillMaxWidth()
        )
        GlowText("Messages", cfg.textSize.sp, modifier = Modifier.fillMaxWidth().padding(top = 6.dp))
        GlowText("Browser", cfg.textSize.sp, modifier = Modifier.fillMaxWidth())
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MainSettings(repo: AppRepo, go: (Page) -> Unit) {
    val cfg = LocalCfg.current
    val ctx = LocalContext.current

    val fontPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            try {
                ctx.contentResolver.openInputStream(uri)?.use { input ->
                    File(ctx.filesDir, "custom_font.ttf").outputStream().use { input.copyTo(it) }
                }
                cfg.fontName = "custom:" + System.currentTimeMillis()
            } catch (_: Throwable) {
                android.widget.Toast.makeText(ctx, "Couldn't load that font", android.widget.Toast.LENGTH_SHORT).show()
            }
        }
    }

    val dateFormats = listOf("EEEE, d MMMM", "EEE, d MMM", "d MMMM yyyy", "dd/MM/yyyy", "MMM d")
    val dateLabels = listOf("Monday, 7 December", "Mon, 7 Dec", "7 December 2026", "07/12/2026", "Dec 7")

    Column(Modifier.fillMaxSize()) {
        Preview()
        LazyColumn(
            Modifier.weight(1f).fillMaxWidth().background(Color(0xF0080A0C)),
            contentPadding = PaddingValues(bottom = 60.dp)
        ) {
            // ---- presets ----
            item { SectionTitle("Quick looks") }
            item {
                FlowRow(
                    Modifier.padding(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) { PRESETS.forEach { (name, preset) -> Chip(name, false) { cfg.preset() } } }
            }

            // ---- text ----
            item { SectionTitle("Text") }
            item {
                val idx = FONT_CHOICES.indexOfFirst { it.second == cfg.fontName }
                ChoiceRow("Font", FONT_CHOICES.map { it.first } + "Custom file…", if (idx >= 0) idx else FONT_CHOICES.size) { i ->
                    if (i < FONT_CHOICES.size) cfg.fontName = FONT_CHOICES[i].second
                    else fontPicker.launch(arrayOf("font/ttf", "font/otf", "application/x-font-ttf", "application/octet-stream"))
                }
            }
            item { SliderRow("Home app size", cfg.textSize, 16f..52f) { cfg.textSize = it } }
            item { SliderRow("Drawer app size", cfg.drawerTextSize, 14f..42f) { cfg.drawerTextSize = it } }
            item { SliderRow("Clock size", cfg.clockSize, 40f..150f) { cfg.clockSize = it } }
            item { SliderRow("Letter spacing", cfg.letterSpacing, -1f..10f, { "%.1f".format(it) }) { cfg.letterSpacing = it } }
            item { SliderRow("Line gap", cfg.lineGap, 0f..28f) { cfg.lineGap = it } }
            item { ChoiceRow("Alignment", listOf("Left", "Center", "Right"), cfg.align) { cfg.align = it } }
            item { ColorRow("Text colour", cfg.textColor) { cfg.textColor = it } }

            // ---- glow ----
            item { SectionTitle("Glow") }
            item { SwitchRow("Glow text", null, cfg.glowOn) { cfg.glowOn = it } }
            if (cfg.glowOn) {
                item { ColorRow("Glow colour", cfg.glowColor) { cfg.glowColor = it } }
                item { SliderRow("Glow size", cfg.glowRadius, 2f..40f) { cfg.glowRadius = it } }
                item { SliderRow("Glow strength", cfg.glowAlpha, 0.2f..1f, { "${(it * 100).toInt()}%" }) { cfg.glowAlpha = it } }
                item { SwitchRow("Extra punch", "Adds a second, wider halo", cfg.glowBoost) { cfg.glowBoost = it } }
            }

            // ---- background ----
            item { SectionTitle("Background") }
            item {
                ChoiceRow("Style", listOf("Wallpaper", "Black", "Dark gray", "Gradient", "Colour"), cfg.bgMode) { cfg.bgMode = it }
            }
            if (cfg.bgMode == 0) {
                item { SliderRow("Wallpaper dim (home)", cfg.dim, 0f..0.85f, { "${(it * 100).toInt()}%" }) { cfg.dim = it } }
                item { SliderRow("Wallpaper dim (drawer)", cfg.drawerDim, 0f..0.95f, { "${(it * 100).toInt()}%" }) { cfg.drawerDim = it } }
            }
            if (cfg.bgMode == 3) {
                item { ColorRow("Gradient top", cfg.bgColor) { cfg.bgColor = it } }
                item { ColorRow("Gradient bottom", cfg.bgColor2) { cfg.bgColor2 = it } }
            }
            if (cfg.bgMode == 4) item { ColorRow("Background colour", cfg.bgColor) { cfg.bgColor = it } }

            // ---- clock ----
            item { SectionTitle("Clock & info") }
            item { SwitchRow("Show clock", null, cfg.showClock) { cfg.showClock = it } }
            item { SwitchRow("24-hour time", null, cfg.clock24) { cfg.clock24 = it } }
            if (!cfg.clock24) item { SwitchRow("Show AM/PM", null, cfg.showAmPm) { cfg.showAmPm = it } }
            item { SwitchRow("Show seconds", null, cfg.showSeconds) { cfg.showSeconds = it } }
            item { SwitchRow("Show date", null, cfg.showDate) { cfg.showDate = it } }
            if (cfg.showDate) {
                item {
                    ChoiceRow("Date format", dateLabels, dateFormats.indexOf(cfg.dateFormat).coerceAtLeast(0)) {
                        cfg.dateFormat = dateFormats[it]
                    }
                }
            }
            item { SwitchRow("Show battery", null, cfg.showBattery) { cfg.showBattery = it } }

            // ---- home ----
            item { SectionTitle("Home screen") }
            item { ChoiceRow("App list position", listOf("Top", "Middle", "Bottom"), cfg.homeVertical) { cfg.homeVertical = it } }
            item { ActionRow("Home apps", "${cfg.favoriteList().size} selected · long-press an app to reorder") { go(Page.HomeApps) } }

            // ---- drawer ----
            item { SectionTitle("App drawer") }
            item { SwitchRow("Show icons", null, cfg.showIcons) { cfg.showIcons = it } }
            if (cfg.showIcons) item { SliderRow("Icon size", cfg.iconSize, 24f..72f) { cfg.iconSize = it } }
            item { SwitchRow("A–Z fast scroller", null, cfg.fastScroller) { cfg.fastScroller = it } }
            item { SwitchRow("Auto-open when one match", "Type 2+ letters, single result launches", cfg.autoLaunch) { cfg.autoLaunch = it } }
            item { SwitchRow("Keyboard on open", null, cfg.keyboardOnOpen) { cfg.keyboardOnOpen = it } }
            item { ActionRow("Hidden apps", "${cfg.hiddenSet().size} hidden") { go(Page.HiddenApps) } }

            // ---- gestures ----
            item { SectionTitle("Gestures") }
            item { ActionRow("Swipe left", gestureLabel(repo, cfg.swipeLeft, "Phone dialer")) { go(Page.PickLeft) } }
            item { ActionRow("Swipe right", gestureLabel(repo, cfg.swipeRight, "Camera")) { go(Page.PickRight) } }
            item {
                ChoiceRow("Swipe down", listOf("Notifications", "Nothing"), if (cfg.swipeDown == "notifications") 0 else 1) {
                    cfg.swipeDown = if (it == 0) "notifications" else "none"
                }
            }
            item {
                ChoiceRow("Double-tap", listOf("Lock screen", "Nothing"), if (cfg.doubleTap == "lock") 0 else 1) {
                    cfg.doubleTap = if (it == 0) "lock" else "none"
                }
            }
            item {
                ActionRow(
                    "Accessibility service",
                    (if (Actions.accessibilityEnabled()) "Enabled ✓" else "Not enabled") +
                        " · needed for double-tap lock (Android 9+). Reads nothing."
                ) { Actions.openAccessibilitySettings(ctx) }
            }

            // ---- general ----
            item { SectionTitle("General") }
            item { SwitchRow("Haptic feedback", null, cfg.haptics) { cfg.haptics = it } }
            item { ChoiceRow("Animation speed", listOf("Off", "Fast", "Normal", "Slow"), cfg.animSpeed) { cfg.animSpeed = it } }
            item { ActionRow("Set as default launcher", "Opens Android's home-app chooser") { Actions.openDefaultLauncherSettings(ctx) } }
        }
    }
}

private fun gestureLabel(repo: AppRepo, v: String, def: String): String = when (v) {
    "" -> "$def (default)"
    "none" -> "Nothing"
    else -> repo.apps.firstOrNull { it.pkg == v }?.label ?: v
}
