package com.xawile.goatnuuge.ui

import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xawile.goatnuuge.engine.LogWriter
import com.xawile.goatnuuge.ui.theme.LocalExtraColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** The last 3 days of steps, with Share (to send to the owner) and Clear. */
@Composable
fun LogScreen(vm: MainViewModel) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var entries by remember { mutableStateOf<List<LogWriter.Entry>?>(null) }
    var reload by remember { mutableIntStateOf(0) }
    var confirmClear by remember { mutableStateOf(false) }
    val time = remember { SimpleDateFormat("MMM d HH:mm:ss.SSS", Locale.US) }
    val muted = LocalExtraColors.current.mutedFg

    LaunchedEffect(reload) {
        entries = withContext(Dispatchers.IO) { LogWriter.entries(context) }
    }

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.statusBarsPadding().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { vm.go(Screen.HOME) }) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Back") }
            Text("Activity log", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
            IconButton(onClick = { reload++ }) { Icon(Icons.Outlined.Refresh, "Refresh") }
            IconButton(onClick = {
                scope.launch {
                    val text = withContext(Dispatchers.IO) { LogWriter.exportText(context) }
                    val send = Intent(Intent.ACTION_SEND)
                        .setType("text/plain")
                        .putExtra(Intent.EXTRA_SUBJECT, "Goat nuuge log")
                        .putExtra(Intent.EXTRA_TEXT, text.ifEmpty { "(log is empty)" })
                    context.startActivity(Intent.createChooser(send, "Share log"))
                }
            }) { Icon(Icons.Outlined.Share, "Share") }
            IconButton(onClick = { confirmClear = true }) { Icon(Icons.Outlined.DeleteOutline, "Clear") }
        }
        val list = entries
        when {
            list == null -> Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
                CircularProgressIndicator(Modifier.padding(32.dp))
            }
            list.isEmpty() -> Text(
                "Nothing logged in the last 3 days.",
                color = muted,
                modifier = Modifier.padding(24.dp),
            )
            else -> LazyColumn(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(0.dp),
            ) {
                items(list) { e ->
                    Column(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                        Text(
                            "${time.format(Date(e.at))} · ${e.tag}",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace, fontSize = 11.sp),
                            color = when (e.level) {
                                "error" -> MaterialTheme.colorScheme.error
                                "warn" -> LocalExtraColors.current.partial
                                else -> muted
                            },
                        )
                        Text(e.message, style = MaterialTheme.typography.bodySmall)
                    }
                    HorizontalDivider(color = LocalExtraColors.current.border)
                }
            }
        }
    }

    if (confirmClear) {
        AppDialog(
            title = "Clear the log?",
            onDismiss = { confirmClear = false },
            confirmLabel = "Clear",
            destructive = true,
            onConfirm = {
                confirmClear = false
                scope.launch {
                    withContext(Dispatchers.IO) { LogWriter.clear(context) }
                    reload++
                }
            },
        ) { Text("The last 3 days of steps are deleted from this phone.") }
    }
}
