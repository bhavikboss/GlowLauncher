package com.glowlauncher.app

import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs

@Composable
fun ClockBlock() {
    val cfg = LocalCfg.current
    val ctx = LocalContext.current
    val now by rememberNow(cfg.showSeconds)
    Column(Modifier.fillMaxWidth(), horizontalAlignment = hAlign(cfg.align)) {
        if (cfg.showClock) {
            GlowText(
                timeText(now, cfg), cfg.clockSize.sp, glowScale = 1.25f,
                modifier = Modifier.fillMaxWidth().pressable({ Actions.openClock(ctx) })
            )
        }
        if (cfg.showDate) {
            GlowText(
                dateText(now, cfg), (cfg.textSize * 0.55f).sp, glowScale = 0.6f,
                color = Color(cfg.textColor).copy(alpha = 0.85f),
                modifier = Modifier.fillMaxWidth().pressable({ Actions.openCalendar(ctx) })
            )
        }
        if (cfg.showBattery) {
            val b by rememberBattery()
            GlowText(
                (if (b.charging) "⚡ " else "") + "${b.level}%", (cfg.textSize * 0.45f).sp,
                glowScale = 0.5f, color = Color(cfg.textColor).copy(alpha = 0.6f),
                modifier = Modifier.fillMaxWidth().padding(top = 2.dp)
            )
        }
    }
}

@Composable
fun HomeScreen(
    repo: AppRepo,
    onOpenDrawer: () -> Unit,
    onOpenSettings: () -> Unit,
    onMenu: (AppInfo) -> Unit
) {
    val cfg = LocalCfg.current
    val ctx = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val openDrawer by rememberUpdatedState(onOpenDrawer)
    val openSettings by rememberUpdatedState(onOpenSettings)

    val favs = remember(repo.apps, cfg.favorites) {
        val list = cfg.favoriteList()
        list.mapNotNull { p -> repo.apps.firstOrNull { it.pkg == p } }
    }

    Box(
        Modifier
            .fillMaxSize()
            // swipe gestures: fire the moment the threshold is crossed, so it feels instant
            .pointerInput(Unit) {
                var dx = 0f
                var dy = 0f
                var fired = false
                val th = 70.dp.toPx()
                detectDragGestures(
                    onDragStart = { dx = 0f; dy = 0f; fired = false },
                    onDragEnd = { fired = false },
                    onDragCancel = { fired = false },
                    onDrag = { change, drag ->
                        change.consume()
                        dx += drag.x; dy += drag.y
                        if (!fired) {
                            if (abs(dy) >= abs(dx)) {
                                if (dy < -th) { fired = true; openDrawer() }
                                else if (dy > th) {
                                    fired = true
                                    if (cfg.swipeDown == "notifications") Actions.expandNotifications(ctx)
                                }
                            } else {
                                if (dx < -th) { fired = true; Actions.swipeLeft(ctx, cfg.swipeLeft) }
                                else if (dx > th) { fired = true; Actions.swipeRight(ctx, cfg.swipeRight) }
                            }
                        }
                    }
                )
            }
            .pointerInput(Unit) {
                detectTapGestures(
                    onDoubleTap = { if (cfg.doubleTap == "lock") Actions.lockScreen(ctx) },
                    onLongPress = {
                        if (cfg.haptics) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        openSettings()
                    }
                )
            }
    ) {
        Column(
            Modifier.fillMaxSize().systemBarsPadding().padding(horizontal = 28.dp, vertical = 20.dp),
            horizontalAlignment = hAlign(cfg.align)
        ) {
            ClockBlock()
            if (cfg.homeVertical != 0) Spacer(Modifier.weight(1f))

            Column(Modifier.fillMaxWidth(), horizontalAlignment = hAlign(cfg.align)) {
                if (favs.isEmpty()) {
                    GlowText(
                        "Swipe up for apps · long-press for settings", 15.sp, glow = false,
                        color = Color(cfg.textColor).copy(alpha = 0.5f), maxLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                favs.forEach { app ->
                    GlowText(
                        cfg.labelFor(app), cfg.textSize.sp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .pressable(
                                onClick = { Actions.launch(ctx, app) },
                                onLong = {
                                    if (cfg.haptics) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onMenu(app)
                                }
                            )
                            .padding(vertical = cfg.lineGap.dp)
                    )
                }
            }

            if (cfg.homeVertical != 2) Spacer(Modifier.weight(1f))
        }
    }
}
