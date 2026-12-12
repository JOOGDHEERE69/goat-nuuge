package com.xawile.goatnuuge.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.xawile.goatnuuge.ui.theme.EaseOutStrong
import com.xawile.goatnuuge.ui.theme.LocalExtraColors
import com.xawile.goatnuuge.ui.theme.Radius

/**
 * Xawile's one dialog layout (app_dialog.dart): title, body, and two
 * equal-width buttons (Cancel left, the action right). Fades and scales in
 * from 0.95 in 220 ms. Destructive actions confirm in the error colour.
 * With [cancelLabel] null, only the action button shows.
 */
@Composable
fun AppDialog(
    title: String,
    onDismiss: () -> Unit,
    confirmLabel: String,
    onConfirm: (() -> Unit)?,
    cancelLabel: String? = "Cancel",
    destructive: Boolean = false,
    dismissible: Boolean = true,
    body: (@Composable ColumnScope.() -> Unit)? = null,
) {
    Dialog(
        onDismissRequest = { if (dismissible) onDismiss() },
        properties = DialogProperties(dismissOnBackPress = dismissible, dismissOnClickOutside = dismissible),
    ) {
        val progress = remember { Animatable(0f) }
        LaunchedEffect(Unit) { progress.animateTo(1f, tween(220, easing = EaseOutStrong)) }
        Surface(
            shape = RoundedCornerShape(Radius.xxl),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.graphicsLayer {
                alpha = progress.value
                val s = 0.95f + 0.05f * progress.value
                scaleX = s
                scaleY = s
            },
        ) {
            Column(Modifier.padding(start = 24.dp, top = 24.dp, end = 24.dp, bottom = 20.dp)) {
                Text(title, style = MaterialTheme.typography.titleLarge)
                if (body != null) {
                    Spacer(Modifier.height(8.dp))
                    androidx.compose.runtime.CompositionLocalProvider(
                        androidx.compose.material3.LocalTextStyle provides MaterialTheme.typography.bodyMedium.copy(
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        ),
                    ) { body() }
                }
                Spacer(Modifier.height(24.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (cancelLabel != null) {
                        OutlinedButton(
                            onClick = onDismiss,
                            modifier = Modifier.weight(1f).height(48.dp),
                            shape = RoundedCornerShape(Radius.base),
                            border = BorderStroke(1.dp, LocalExtraColors.current.border),
                        ) { Text(cancelLabel) }
                    }
                    Button(
                        onClick = { onConfirm?.invoke() },
                        enabled = onConfirm != null,
                        modifier = Modifier.weight(1f).height(48.dp),
                        shape = RoundedCornerShape(Radius.base),
                        colors = if (destructive) {
                            ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.error,
                                contentColor = MaterialTheme.colorScheme.onError,
                            )
                        } else {
                            ButtonDefaults.buttonColors()
                        },
                    ) { Text(confirmLabel) }
                }
            }
        }
    }
}

/** A white card with a 1 px border: Xawile's one elevation style. */
@Composable
fun Card(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(Radius.xl),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, LocalExtraColors.current.border),
    ) {
        Column(Modifier.padding(16.dp), content = content)
    }
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text.uppercase(),
        style = MaterialTheme.typography.labelMedium,
        color = LocalExtraColors.current.mutedFg,
        modifier = modifier.padding(bottom = 10.dp),
    )
}

@Composable
fun Gap(size: Int) = Spacer(Modifier.height(size.dp).width(size.dp))
