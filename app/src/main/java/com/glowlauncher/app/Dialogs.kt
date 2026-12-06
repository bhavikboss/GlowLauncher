package com.glowlauncher.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog

@Composable
private fun MenuItem(label: String, onClick: () -> Unit) {
    Text(
        label, color = Color.White, fontSize = 17.sp,
        modifier = Modifier.fillMaxWidth().pressable(onClick).padding(horizontal = 24.dp, vertical = 13.dp)
    )
}

@Composable
fun AppMenu(
    app: AppInfo,
    fromHome: Boolean,
    onDismiss: () -> Unit,
    onRename: () -> Unit
) {
    val cfg = LocalCfg.current
    val ctx = LocalContext.current
    val isFav = app.pkg in cfg.favoriteList()
    val isHidden = app.pkg in cfg.hiddenSet()

    Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier.clip(RoundedCornerShape(24.dp)).background(Color(0xF2101418)).padding(vertical = 14.dp)
        ) {
            GlowText(
                cfg.labelFor(app), 22.sp, align = 0, glowScale = 0.7f,
                modifier = Modifier.padding(start = 24.dp, end = 24.dp, bottom = 8.dp)
            )
            MenuItem(if (isFav) "Remove from home" else "Add to home") { cfg.toggleFavorite(app.pkg); onDismiss() }
            if (fromHome) {
                MenuItem("Move up") { cfg.moveFavorite(app.pkg, -1) }
                MenuItem("Move down") { cfg.moveFavorite(app.pkg, 1) }
            }
            MenuItem("Rename") { onRename() }
            MenuItem(if (isHidden) "Unhide" else "Hide from drawer") {
                cfg.setHidden(app.pkg, !isHidden)
                if (!isHidden && isFav) cfg.toggleFavorite(app.pkg)
                onDismiss()
            }
            MenuItem("App info") { Actions.appInfo(ctx, app.pkg); onDismiss() }
            MenuItem("Uninstall") { Actions.uninstall(ctx, app.pkg); onDismiss() }
        }
    }
}

@Composable
fun RenameDialog(app: AppInfo, onDismiss: () -> Unit) {
    val cfg = LocalCfg.current
    var text by remember { mutableStateOf(cfg.labelFor(app)) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Rename") },
        text = { OutlinedTextField(value = text, onValueChange = { text = it }, singleLine = true) },
        confirmButton = { TextButton(onClick = { cfg.setRename(app.pkg, text); onDismiss() }) { Text("Save") } },
        dismissButton = { TextButton(onClick = { cfg.setRename(app.pkg, ""); onDismiss() }) { Text("Reset") } }
    )
}
