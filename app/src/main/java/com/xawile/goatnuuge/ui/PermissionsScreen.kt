package com.xawile.goatnuuge.ui

import android.Manifest
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.rounded.CheckCircle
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
import androidx.core.net.toUri
import com.xawile.goatnuuge.engine.Need
import com.xawile.goatnuuge.ui.theme.LocalExtraColors
import com.xawile.goatnuuge.ui.theme.Radius

/** Only what is missing, each with one line on why and one button. */
@Composable
fun PermissionsScreen(vm: MainViewModel) {
    val context = LocalContext.current
    val runtime = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { vm.reload() }
    val extra = LocalExtraColors.current

    fun openAppInfo() = context.startActivity(
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, "package:${context.packageName}".toUri())
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
    )

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.statusBarsPadding().padding(start = 4.dp, end = 16.dp, top = 4.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { vm.go(Screen.HOME) }) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Back") }
            Text("Permissions", style = MaterialTheme.typography.titleLarge)
        }
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).navigationBarsPadding(),
        ) {
            if (vm.missing.isEmpty()) {
                Group {
                    Column(Modifier.padding(20.dp)) {
                        Icon(Icons.Rounded.CheckCircle, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(28.dp))
                        Spacer(Modifier.height(10.dp))
                        Text("Everything is allowed", style = MaterialTheme.typography.titleMedium)
                        Text("Goat nuuge can dial, read the eDahab pop-ups and alert you.", style = MaterialTheme.typography.bodyMedium, color = extra.mutedFg)
                        Spacer(Modifier.height(16.dp))
                        Button(onClick = { vm.go(Screen.HOME) }, shape = RoundedCornerShape(Radius.base), modifier = Modifier.fillMaxWidth().height(48.dp)) {
                            Text("Done")
                        }
                    }
                }
            } else {
                Text(
                    "${vm.missing.size} left. Each one is needed for the loop to run on its own.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = extra.mutedFg,
                    modifier = Modifier.padding(start = 4.dp, bottom = 12.dp),
                )
            }
            for (need in vm.missing) {
                Group(Modifier.padding(bottom = 12.dp)) {
                    Column(Modifier.padding(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 18.dp)) {
                        Text(need.title, style = MaterialTheme.typography.titleMedium)
                        Text(need.why, style = MaterialTheme.typography.bodyMedium, color = extra.mutedFg, modifier = Modifier.padding(top = 2.dp))
                        Spacer(Modifier.height(14.dp))
                        when (need) {
                            Need.CALL -> Allow { runtime.launch(arrayOf(Manifest.permission.CALL_PHONE)) }
                            Need.PHONE_STATE -> Allow { runtime.launch(arrayOf(Manifest.permission.READ_PHONE_STATE)) }
                            Need.NOTIFICATIONS -> Allow {
                                if (Build.VERSION.SDK_INT >= 33) runtime.launch(arrayOf(Manifest.permission.POST_NOTIFICATIONS))
                            }
                            Need.ACCESSIBILITY -> {
                                if (Build.VERSION.SDK_INT >= 33) {
                                    Step(1, "Android blocks this for apps installed from a file. Open App info, tap ⋮ at the top right, then Allow restricted settings.")
                                    OutlinedButton(
                                        onClick = ::openAppInfo,
                                        shape = RoundedCornerShape(Radius.base),
                                        border = BorderStroke(1.dp, extra.border),
                                        modifier = Modifier.fillMaxWidth().height(48.dp),
                                    ) { Text("Open App info") }
                                    Spacer(Modifier.height(14.dp))
                                    Step(2, "Then open Accessibility → Installed apps → Goat nuuge, and turn it on.")
                                } else {
                                    Step(1, "Open Accessibility → Installed apps → Goat nuuge, and turn it on.")
                                }
                                Allow("Open Accessibility") {
                                    context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                                }
                            }
                        }
                        if (need != Need.ACCESSIBILITY) {
                            Text(
                                "Android stopped asking? Allow it in App info → Permissions.",
                                style = MaterialTheme.typography.bodySmall,
                                color = extra.mutedFg,
                                modifier = Modifier.padding(top = 10.dp),
                            )
                        }
                    }
                }
            }
            if (vm.missing.any { it != Need.ACCESSIBILITY }) {
                OutlinedButton(
                    onClick = ::openAppInfo,
                    shape = RoundedCornerShape(Radius.base),
                    border = BorderStroke(1.dp, extra.border),
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                ) { Text("Open App info") }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun Allow(label: String = "Allow", onClick: () -> Unit) {
    Button(onClick = onClick, shape = RoundedCornerShape(Radius.base), modifier = Modifier.fillMaxWidth().height(48.dp)) { Text(label) }
}

@Composable
private fun Step(n: Int, text: String) {
    Row(Modifier.padding(bottom = 10.dp)) {
        Text("$n", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, modifier = Modifier.width(20.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium)
    }
}
