package com.glowlauncher.app

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

enum class Screen { Home, Drawer, Settings }

class MainActivity : ComponentActivity() {
    private lateinit var cfg: Cfg
    private lateinit var repo: AppRepo
    private var screen by mutableStateOf(Screen.Home)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        super.onCreate(savedInstanceState)
        cfg = Cfg(this)
        repo = AppRepo(this)

        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                CompositionLocalProvider(LocalCfg provides cfg) {
                    LauncherRoot(screen, { screen = it }, repo)
                }
            }
        }
    }

    override fun onStart() { super.onStart(); repo.start() }
    override fun onStop() { super.onStop(); repo.stop() }

    // Home button pressed while we're already open -> go back to the home screen
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.action == Intent.ACTION_MAIN && intent.hasCategory(Intent.CATEGORY_HOME)) {
            screen = Screen.Home
        }
    }
}

@Composable
fun LauncherRoot(screen: Screen, setScreen: (Screen) -> Unit, repo: AppRepo) {
    val cfg = LocalCfg.current
    val ctx = LocalContext.current
    val view = LocalView.current
    var menu by remember { mutableStateOf<Pair<AppInfo, Boolean>?>(null) }
    var renaming by remember { mutableStateOf<AppInfo?>(null) }

    // dark or light status-bar icons depending on the background
    val lightBg = when (cfg.bgMode) {
        3, 4 -> Color(cfg.bgColor).luminance() > 0.5f
        else -> false
    }
    SideEffect {
        (ctx as? Activity)?.window?.let {
            WindowCompat.getInsetsController(it, view).apply {
                isAppearanceLightStatusBars = lightBg
                isAppearanceLightNavigationBars = lightBg
            }
        }
    }

    val ms = cfg.animMs
    val progress by animateFloatAsState(if (screen == Screen.Home) 0f else 1f, tween(ms), label = "homeFade")

    Box(Modifier.fillMaxSize()) {
        BackgroundLayer(Modifier.fillMaxSize())

        Box(
            Modifier.fillMaxSize().graphicsLayer {
                alpha = 1f - progress
                val sc = 1f - 0.06f * progress
                scaleX = sc; scaleY = sc
            }
        ) {
            HomeScreen(
                repo = repo,
                onOpenDrawer = { setScreen(Screen.Drawer) },
                onOpenSettings = { setScreen(Screen.Settings) },
                onMenu = { menu = it to true }
            )
        }

        AnimatedVisibility(
            visible = screen == Screen.Drawer,
            enter = fadeIn(tween(ms)) + slideInVertically(tween(ms)) { it / 8 },
            exit = fadeOut(tween(ms)) + slideOutVertically(tween(ms)) { it / 8 }
        ) {
            DrawerScreen(
                repo = repo,
                onClose = { setScreen(Screen.Home) },
                onLaunch = { app -> Actions.launch(ctx, app); setScreen(Screen.Home) },
                onMenu = { menu = it to false },
                onOpenSettings = { setScreen(Screen.Settings) }
            )
        }

        AnimatedVisibility(
            visible = screen == Screen.Settings,
            enter = fadeIn(tween(ms)) + slideInVertically(tween(ms)) { it / 8 },
            exit = fadeOut(tween(ms)) + slideOutVertically(tween(ms)) { it / 8 }
        ) {
            SettingsScreen(repo) { setScreen(Screen.Home) }
        }
    }

    menu?.let { (app, fromHome) ->
        AppMenu(app, fromHome, onDismiss = { menu = null }, onRename = { renaming = app; menu = null })
    }
    renaming?.let { RenameDialog(it) { renaming = null } }

    BackHandler(enabled = screen != Screen.Home) { setScreen(Screen.Home) }
}
