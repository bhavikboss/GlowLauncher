package com.glowlauncher.app

import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private fun letterOf(label: String): Char {
    val c = label.trim().firstOrNull()?.uppercaseChar() ?: '#'
    return if (c.isLetter()) c else '#'
}

private fun isSubsequence(text: String, q: String): Boolean {
    var i = 0
    for (ch in text) { if (i < q.length && ch == q[i]) i++ }
    return i == q.length
}

private fun rank(label: String, q: String): Int {
    val l = label.lowercase()
    return when {
        l.startsWith(q) -> 0
        l.split(' ', '-', '_').any { it.startsWith(q) } -> 1
        l.contains(q) -> 2
        q.length >= 2 && isSubsequence(l, q) -> 3
        else -> -1
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DrawerScreen(
    repo: AppRepo,
    onClose: () -> Unit,
    onLaunch: (AppInfo) -> Unit,
    onMenu: (AppInfo) -> Unit,
    onOpenSettings: () -> Unit
) {
    val cfg = LocalCfg.current
    val ctx = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    val focus = remember { FocusRequester() }
    var query by rememberSaveable { mutableStateOf("") }
    var activeLetter by remember { mutableStateOf<Char?>(null) }
    val closeNow by rememberUpdatedState(onClose)

    val shown = remember(repo.apps, cfg.hidden, cfg.renames, query) {
        val hidden = cfg.hiddenSet()
        val renames = cfg.renameMap
        val q = query.trim().lowercase()
        val base = repo.apps.filter { it.pkg !in hidden }.map { it to (renames[it.pkg] ?: it.label) }
        if (q.isEmpty()) base.sortedBy { it.second.lowercase() }.map { it.first }
        else base.map { Triple(it.first, it.second, rank(it.second, q)) }
            .filter { it.third >= 0 }
            .sortedWith(compareBy({ it.third }, { it.second.lowercase() }))
            .map { it.first }
    }

    LaunchedEffect(Unit) { if (cfg.keyboardOnOpen) focus.requestFocus() }

    LaunchedEffect(query) {
        if (cfg.autoLaunch && query.trim().length >= 2 && shown.size == 1) {
            delay(380)
            onLaunch(shown[0])
        }
    }

    // pull down at the top of the list to close the drawer
    val pullToClose = remember {
        object : NestedScrollConnection {
            var acc = 0f
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (available.y < 0) acc = 0f
                return Offset.Zero
            }
            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (available.y > 0) {
                    acc += available.y
                    if (acc > 320f) { acc = 0f; closeNow() }
                }
                return Offset.Zero
            }
        }
    }

    val letters = remember(shown, query) {
        if (query.isNotBlank()) emptyList()
        else shown.map { letterOf(cfg.labelFor(it)) }.distinct()
    }

    Box(
        Modifier
            .fillMaxSize()
            .background0(if (cfg.bgMode == 0) cfg.drawerDim else 0f)
            // swallow touches so nothing underneath (home gestures) reacts
            .pointerInput(Unit) { detectTapGestures { } }
    ) {
        Column(Modifier.fillMaxSize().systemBarsPadding().imePadding()) {
            Row(
                Modifier.fillMaxWidth().padding(start = 28.dp, end = 20.dp, top = 12.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                BasicTextField(
                    value = query,
                    onValueChange = { query = it },
                    singleLine = true,
                    textStyle = TextStyle(
                        color = Color(cfg.textColor),
                        fontSize = (cfg.drawerTextSize * 0.8f).sp,
                        fontFamily = remember(cfg.fontName) { fontFamilyFor(ctx, cfg.fontName) }
                    ),
                    cursorBrush = SolidColor(Color(cfg.glowColor)),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                    keyboardActions = KeyboardActions(onGo = {
                        shown.firstOrNull()?.let(onLaunch)
                            ?: if (query.isNotBlank()) Actions.webSearch(ctx, query.trim()) else Unit
                    }),
                    modifier = Modifier.weight(1f).focusRequester(focus),
                    decorationBox = { inner ->
                        Box(Modifier.padding(vertical = 10.dp)) {
                            if (query.isEmpty()) {
                                GlowText(
                                    "Search apps", (cfg.drawerTextSize * 0.8f).sp, glow = false,
                                    color = Color(cfg.textColor).copy(alpha = 0.4f), align = 0
                                )
                            }
                            inner()
                        }
                    }
                )
                GlowText(
                    "Settings", 14.sp, glow = false, color = Color(cfg.textColor).copy(alpha = 0.55f), align = 2,
                    modifier = Modifier.pressable(onOpenSettings).padding(8.dp)
                )
            }

            Box(Modifier.weight(1f).fillMaxWidth().nestedScroll(pullToClose)) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = 28.dp, end = if (letters.isEmpty()) 28.dp else 44.dp, top = 8.dp, bottom = 40.dp
                    )
                ) {
                    items(shown, key = { it.pkg }, contentType = { "app" }) { app ->
                        val iconPx = with(LocalDensity.current) { cfg.iconSize.dp.roundToPx() }
                        Row(
                            Modifier
                                .animateItem()
                                .fillMaxWidth()
                                .pressable(
                                    onClick = { onLaunch(app) },
                                    onLong = {
                                        if (cfg.haptics) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        onMenu(app)
                                    }
                                )
                                .padding(vertical = (cfg.lineGap + 4f).dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = when (cfg.align) {
                                0 -> Arrangement.Start; 1 -> Arrangement.Center; else -> Arrangement.End
                            }
                        ) {
                            if (cfg.showIcons) {
                                val icon = rememberAppIcon(app.pkg, iconPx)
                                if (icon != null) {
                                    Image(icon, null, Modifier.size(cfg.iconSize.dp))
                                } else Spacer(Modifier.size(cfg.iconSize.dp))
                                Spacer(Modifier.width(16.dp))
                            }
                            GlowText(cfg.labelFor(app), cfg.drawerTextSize.sp, glowScale = 0.8f)
                        }
                    }
                    if (shown.isEmpty() && query.isNotBlank()) {
                        item {
                            GlowText(
                                "Search the web for “${query.trim()}”", (cfg.drawerTextSize * 0.8f).sp,
                                maxLines = 2, modifier = Modifier.fillMaxWidth()
                                    .pressable({ Actions.webSearch(ctx, query.trim()) }).padding(vertical = 14.dp)
                            )
                        }
                    }
                }

                if (cfg.fastScroller && letters.size > 1) {
                    LetterRail(
                        letters = letters,
                        active = activeLetter,
                        onActive = { activeLetter = it },
                        onPick = { c ->
                            val idx = shown.indexOfFirst { letterOf(cfg.labelFor(it)) == c }
                            if (idx >= 0) scope.launch { listState.scrollToItem(idx) }
                            if (cfg.haptics) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        },
                        modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight().width(36.dp)
                            .padding(vertical = 8.dp)
                    )
                    activeLetter?.let {
                        GlowText(
                            it.toString(), 72.sp, glowScale = 1.5f, align = 1,
                            modifier = Modifier.align(Alignment.Center)
                        )
                    }
                }
            }
        }
    }
}

private fun Modifier.background0(alpha: Float): Modifier =
    this.then(Modifier.background(Color.Black.copy(alpha = alpha)))

@Composable
private fun LetterRail(
    letters: List<Char>,
    active: Char?,
    onActive: (Char?) -> Unit,
    onPick: (Char) -> Unit,
    modifier: Modifier
) {
    val cfg = LocalCfg.current
    var h by remember { mutableIntStateOf(1) }
    var last by remember { mutableStateOf<Char?>(null) }

    fun pickAt(y: Float) {
        if (letters.isEmpty()) return
        val i = ((y / h) * letters.size).toInt().coerceIn(0, letters.lastIndex)
        val c = letters[i]
        if (c != last) { last = c; onActive(c); onPick(c) }
    }

    Column(
        modifier
            .onSizeChanged { h = it.height.coerceAtLeast(1) }
            .pointerInput(letters) {
                detectTapGestures(onTap = { pickAt(it.y); last = null; onActive(null) })
            }
            .pointerInput(letters) {
                detectVerticalDragGestures(
                    onDragStart = { pickAt(it.y) },
                    onDragEnd = { last = null; onActive(null) },
                    onDragCancel = { last = null; onActive(null) },
                    onVerticalDrag = { change, _ -> change.consume(); pickAt(change.position.y) }
                )
            },
        verticalArrangement = Arrangement.SpaceEvenly,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        letters.forEach { c ->
            GlowText(
                c.toString(), 12.sp, glow = c == active, align = 1,
                color = if (c == active) Color(cfg.glowColor) else Color(cfg.textColor).copy(alpha = 0.55f)
            )
        }
    }
}
