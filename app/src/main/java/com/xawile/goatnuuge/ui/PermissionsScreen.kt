package com.xawile.goatnuuge.ui

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.xawile.goatnuuge.engine.Need
import com.xawile.goatnuuge.ui.theme.LocalExtraColors
import com.xawile.goatnuuge.ui.theme.Radius

/** Only what is missing, each with one line on why. */
@Composable
fun PermissionsScreen(vm: MainViewModel) {
    val context = LocalContext.current
    val runtime = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { vm.reload() }
    val muted = LocalExtraColors.current.mutedFg

    fun openAppInfo() = context.startActivity(
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
    )

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.statusBarsPadding().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { vm.go(Screen.HOME) }) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Back") }
            Text("Permissions", style = MaterialTheme.typography.titleLarge)
        }
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (vm.missing.isEmpty()) {
                Card {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.CheckCircle, null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(10.dp))
                        Text("Everything is allowed.", style = MaterialTheme.typography.titleSmall)
                    }
                    Spacer(Modifier.height(12.dp))
                    Button(onClick = { vm.go(Screen.HOME) }, shape = RoundedCornerShape(Radius.base), modifier = Modifier.fillMaxWidth()) {
                        Text("Done")
                    }
                }
            }
            for (need in vm.missing) {
                Card {
                    Text(need.title, style = MaterialTheme.typography.titleMedium)
                    Text(need.why, style = MaterialTheme.typography.bodyMedium, color = muted)
                    Spacer(Modifier.height(12.dp))
                    when (need) {
                        Need.CALL -> AllowButton { runtime.launch(arrayOf(Manifest.permission.CALL_PHONE)) }
                        Need.PHONE_STATE -> AllowButton { runtime.launch(arrayOf(Manifest.permission.READ_PHONE_STATE)) }
                        Need.NOTIFICATIONS -> AllowButton {
                            if (Build.VERSION.SDK_INT >= 33) runtime.launch(arrayOf(Manifest.permission.POST_NOTIFICATIONS))
                        }
                        Need.ACCESSIBILITY -> {
                            if (Build.VERSION.SDK_INT >= 33) {
                                Step(1, "Android blocks this for apps installed from a file. Open App info, tap ⋮ at the top right, then \"Allow restricted settings\".")
                                OutlinedButton(
                                    onClick = ::openAppInfo,
                                    shape = RoundedCornerShape(Radius.base),
                                    modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
                                ) { Text("Open App info") }
                                Step(2, "Then open Accessibility → Installed apps → Goat nuuge, and turn it on.")
                            } else {
                                Step(1, "Open Accessibility → Installed apps (or Downloaded apps) → Goat nuuge, and turn it on.")
                            }
                            AllowButton("Open Accessibility") {
                                context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                            }
                        }
                    }
                    if (need != Need.ACCESSIBILITY) {
                        Text(
                            "If Android doesn't ask any more, allow it in App info → Permissions.",
                            style = MaterialTheme.typography.bodySmall,
                            color = muted,
                            modifier = Modifier.padding(top = 8.dp),
                        )
                    }
                }
            }
            if (vm.missing.any { it != Need.ACCESSIBILITY }) {
                OutlinedButton(onClick = ::openAppInfo, shape = RoundedCornerShape(Radius.base), modifier = Modifier.fillMaxWidth()) {
                    Text("Open App info")
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun AllowButton(label: String = "Allow", onClick: () -> Unit) {
    Button(onClick = onClick, shape = RoundedCornerShape(Radius.base), modifier = Modifier.fillMaxWidth()) { Text(label) }
}

@Composable
private fun Step(n: Int, text: String) {
    Row(Modifier.padding(bottom = 8.dp)) {
        Text("$n.", style = MaterialTheme.typography.titleSmall, modifier = Modifier.size(width = 20.dp, height = 20.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium)
    }
}
