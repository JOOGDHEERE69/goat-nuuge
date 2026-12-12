package com.xawile.goatnuuge.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.xawile.goatnuuge.R
import com.xawile.goatnuuge.ui.theme.EaseOutStrong
import com.xawile.goatnuuge.ui.theme.LocalExtraColors
import com.xawile.goatnuuge.ui.theme.Radius

/** Tabular figures: counts and money don't jitter as they change. */
fun TextStyle.tabular() = copy(fontFeatureSettings = "tnum")

/** 657450000 → 0657 450 000, the way customers write it. One line, always. */
fun prettyNumber(n: String) = if (n.length == 9) "0${n.substring(0, 3)} ${n.substring(3, 6)} ${n.substring(6)}" else n

/** The Goat nuuge mark (the USSD # that lands) on a brand tile. */
@Composable
fun MarkTile(size: Dp = 32.dp) {
    Box(
        Modifier.size(size).background(MaterialTheme.colorScheme.primary, RoundedCornerShape(size * 0.28f)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painterResource(R.drawable.ic_mark),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier.size(size * 0.62f),
        )
    }
}

/**
 * Xawile's one dialog layout: title, body, and two equal-width buttons
 * (Cancel left, the action right). Fades and scales in from 0.95 in 220 ms.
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
                    CompositionLocalProvider(
                        LocalTextStyle provides MaterialTheme.typography.bodyMedium.copy(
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

/** A bottom sheet with a title and one primary action. Editing happens here, not in dialogs. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditSheet(
    title: String,
    onDismiss: () -> Unit,
    actionLabel: String,
    onAction: (() -> Unit)?,
    subtitle: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = state,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = Radius.xxl, topEnd = Radius.xxl),
    ) {
        Column(Modifier.padding(horizontal = 24.dp).padding(bottom = 16.dp).navigationBarsPadding()) {
            Text(title, style = MaterialTheme.typography.titleLarge)
            if (subtitle != null) {
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = LocalExtraColors.current.mutedFg,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
            Spacer(Modifier.height(20.dp))
            content()
            Spacer(Modifier.height(20.dp))
            Button(
                onClick = { onAction?.invoke() },
                enabled = onAction != null,
                shape = RoundedCornerShape(Radius.base),
                modifier = Modifier.fillMaxWidth().height(52.dp),
            ) { Text(actionLabel, style = MaterialTheme.typography.titleMedium) }
        }
    }
}

/** Section label above a group: sentence case, quiet, with an optional action on the right. */
@Composable
fun SectionHeader(title: String, modifier: Modifier = Modifier, trailing: (@Composable RowScope.() -> Unit)? = null) {
    Row(
        modifier.fillMaxWidth().padding(start = 4.dp, end = 0.dp).heightIn(min = 40.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            title,
            style = MaterialTheme.typography.titleSmall,
            color = LocalExtraColors.current.mutedFg,
            modifier = Modifier.weight(1f),
        )
        trailing?.invoke(this)
    }
}

/** Rows that belong together on one surface, divided by inset hairlines. */
@Composable
fun Group(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(Radius.xl),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, LocalExtraColors.current.border),
    ) { Column(content = content) }
}

@Composable
fun GroupDivider(inset: Dp = 16.dp) =
    HorizontalDivider(Modifier.padding(start = inset), color = LocalExtraColors.current.border)

/**
 * One setting: label on the left, its value on the right, a chevron when it
 * opens something. Locked rows show a lock and don't respond.
 */
@Composable
fun SettingRow(
    label: String,
    value: String,
    onClick: () -> Unit,
    locked: Boolean = false,
    valueColor: Color = Color.Unspecified,
    valueStyle: TextStyle = MaterialTheme.typography.bodyLarge,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clickable(enabled = !locked, onClick = onClick)
            .padding(start = 16.dp, end = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge, maxLines = 1, modifier = Modifier.padding(end = 12.dp))
        Text(
            value,
            style = valueStyle,
            color = if (valueColor == Color.Unspecified) LocalExtraColors.current.mutedFg else valueColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(4.dp))
        Icon(
            if (locked) Icons.Outlined.Lock else Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = LocalExtraColors.current.mutedFg,
            modifier = Modifier.size(if (locked) 16.dp else 22.dp).alpha(if (locked) 0.8f else 0.6f),
        )
    }
}
