package com.glowlauncher.app

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.util.LruCache
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class AppInfo(val pkg: String, val activity: String, val label: String)

class AppRepo(private val ctx: Context) {
    var apps by mutableStateOf<List<AppInfo>>(emptyList())
        private set

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var registered = false

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) { refresh() }
    }

    fun start() {
        if (!registered) {
            val f = IntentFilter().apply {
                addAction(Intent.ACTION_PACKAGE_ADDED)
                addAction(Intent.ACTION_PACKAGE_REMOVED)
                addAction(Intent.ACTION_PACKAGE_CHANGED)
                addAction(Intent.ACTION_PACKAGE_REPLACED)
                addDataScheme("package")
            }
            ContextCompat.registerReceiver(ctx, receiver, f, ContextCompat.RECEIVER_EXPORTED)
            registered = true
        }
        refresh()
    }

    fun stop() {
        if (registered) {
            try { ctx.unregisterReceiver(receiver) } catch (_: Throwable) {}
            registered = false
        }
    }

    fun refresh() {
        scope.launch {
            val list = load()
            withContext(Dispatchers.Main) { apps = list }
        }
    }

    private fun load(): List<AppInfo> {
        val pm = ctx.packageManager
        val i = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        return pm.queryIntentActivities(i, 0)
            .mapNotNull { ri ->
                val ai = ri.activityInfo ?: return@mapNotNull null
                if (ai.packageName == ctx.packageName) null
                else AppInfo(ai.packageName, ai.name, ri.loadLabel(pm).toString())
            }
            .distinctBy { it.pkg }
            .sortedBy { it.label.lowercase() }
    }
}

private val iconCache = LruCache<String, ImageBitmap>(300)

@Composable
fun rememberAppIcon(pkg: String, sizePx: Int): ImageBitmap? {
    val ctx = LocalContext.current
    val key = "$pkg@$sizePx"
    val st = produceState<ImageBitmap?>(iconCache.get(key), key) {
        if (value == null) {
            value = withContext(Dispatchers.IO) {
                try {
                    ctx.packageManager.getApplicationIcon(pkg)
                        .toBitmap(sizePx, sizePx).asImageBitmap()
                        .also { iconCache.put(key, it) }
                } catch (_: Throwable) { null }
            }
        }
    }
    return st.value
}
