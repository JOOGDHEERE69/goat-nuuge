package com.xawile.goatnuuge.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xawile.goatnuuge.core.Numbers
import com.xawile.goatnuuge.engine.Buy
import com.xawile.goatnuuge.engine.LoopStatus
import com.xawile.goatnuuge.engine.Store
import com.xawile.goatnuuge.ui.theme.LocalExtraColors
import com.xawile.goatnuuge.ui.theme.Radius
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HomeScreen(vm: MainViewModel, status: LoopStatus) {
    val running = status.running
    var editNumber by rememberSaveable { mutableStateOf<Int?>(null) } // -1 = add
    var editPin by rememberSaveable { mutableStateOf(false) }
    var confirmSignOut by rememberSaveable { mutableStateOf(false) }
    var confirmDelete by rememberSaveable { mutableStateOf<Int?>(null) }

    Column(Modifier.fillMaxSize()) {
        TopBar(vm, running, onSignOut = { confirmSignOut = true })
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item { Hero(status) }
            vm.licence?.takeIf { !it.allowed && !it.signedOut }?.let { l ->
                item { Banner(l.message) }
            }
            if (vm.missing.isNotEmpty()) {
                item { Banner("Some permissions are missing. Tap to allow them.", onClick = { vm.go(Screen.PERMISSIONS) }) }
            }
            item {
                Card {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        SectionTitle("Exchanger numbers", Modifier.weight(1f))
                        TextButton(onClick = { editNumber = -1 }, enabled = !running) {
                            Icon(Icons.Outlined.Add, null, Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Add")
                        }
                    }
                    if (vm.numbers.isEmpty()) {
                        Text(
                            "No numbers yet. Add the exchanger numbers to buy from; they are tried in this order, round and round.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = LocalExtraColors.current.mutedFg,
                        )
                    }
                    vm.numbers.forEachIndexed { i, n ->
                        if (i > 0) HorizontalDivider(color = LocalExtraColors.current.border)
                        NumberRow(
                            index = i, number = n, count = vm.numbers.size, enabled = !running,
                            active = running && status.number == n,
                            onUp = { vm.moveNumber(i, -1) },
                            onDown = { vm.moveNumber(i, 1) },
                            onEdit = { editNumber = i },
                            onDelete = { confirmDelete = i },
                        )
                    }
                }
            }
            item {
                Card {
                    SectionTitle("Amount per buy")
                    OutlinedTextField(
                        value = vm.amountText,
                        onValueChange = vm::setAmount,
                        enabled = !running,
                        singleLine = true,
                        suffix = { Text("Shillings") },
                        placeholder = { Text("e.g. 22,000") },
                        visualTransformation = ThousandsTransformation,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        shape = RoundedCornerShape(Radius.base),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text(
                        "One amount for every number.",
                        style = MaterialTheme.typography.bodySmall,
                        color = LocalExtraColors.current.mutedFg,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }
            }
            item {
                Card {
                    if (vm.sims.size >= 2) {
                        SectionTitle("SIM")
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            vm.sims.forEach { sim ->
                                FilterChip(
                                    selected = vm.subId == sim.subId,
                                    onClick = { vm.chooseSim(sim.subId) },
                                    enabled = !running,
                                    label = { Text(sim.label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                    shape = RoundedCornerShape(Radius.md),
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    ),
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                        Spacer(Modifier.height(14.dp))
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.Lock, null, tint = LocalExtraColors.current.mutedFg, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text("eDahab PIN", style = MaterialTheme.typography.titleSmall)
                            Text(
                                if (vm.hasPin) "Saved on this phone, encrypted" else "Not set",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (vm.hasPin) LocalExtraColors.current.mutedFg else MaterialTheme.colorScheme.error,
                            )
                        }
                        OutlinedButton(
                            onClick = { editPin = true },
                            enabled = !running,
                            shape = RoundedCornerShape(Radius.base),
                            border = BorderStroke(1.dp, LocalExtraColors.current.border),
                        ) { Text(if (vm.hasPin) "Change" else "Set") }
                    }
                }
            }
            item {
                Card {
                    SectionTitle("Recent buys")
                    if (vm.buys.isEmpty()) {
                        Text("No buys yet.", style = MaterialTheme.typography.bodyMedium, color = LocalExtraColors.current.mutedFg)
                    }
                }
            }
            itemsIndexed(vm.buys, key = { i, b -> "${b.tix}-$i" }) { _, buy -> BuyRow(buy) }
        }
        StartStopBar(vm, status)
    }

    editNumber?.let { pos ->
        NumberDialog(
            initial = if (pos >= 0) vm.numbers.getOrNull(pos).orEmpty() else "",
            adding = pos < 0,
            onDismiss = { editNumber = null },
            onSave = { input -> vm.saveNumber(pos.takeIf { it >= 0 }, input).also { if (it == null) editNumber = null } },
        )
    }
    confirmDelete?.let { pos ->
        AppDialog(
            title = "Delete ${vm.numbers.getOrNull(pos).orEmpty()}?",
            onDismiss = { confirmDelete = null },
            confirmLabel = "Delete",
            destructive = true,
            onConfirm = {
                vm.deleteNumber(pos)
                confirmDelete = null
            },
        )
    }
    if (editPin) {
        PinDialog(
            changing = vm.hasPin,
            onDismiss = { editPin = false },
            onSave = { a, b -> vm.savePin(a, b).also { if (it == null) editPin = false } },
        )
    }
    if (confirmSignOut) {
        AppDialog(
            title = "Sign out?",
            onDismiss = { confirmSignOut = false },
            confirmLabel = "Sign out",
            destructive = true,
            onConfirm = {
                confirmSignOut = false
                vm.signOut()
            },
        ) { Text("Only this phone is signed out. Xawile system stays signed in on your other phone.") }
    }
}

@Composable
private fun TopBar(vm: MainViewModel, running: Boolean, onSignOut: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().statusBarsPadding().padding(start = 20.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text("Goat nuuge", style = MaterialTheme.typography.titleLarge)
            if (vm.email.isNotEmpty()) {
                Text(vm.email, style = MaterialTheme.typography.bodySmall, color = LocalExtraColors.current.mutedFg, maxLines = 1)
            }
        }
        Box {
            IconButton(onClick = { vm.go(Screen.PERMISSIONS) }) { Icon(Icons.Outlined.Shield, "Permissions") }
            if (vm.missing.isNotEmpty()) {
                Box(
                    Modifier.padding(top = 10.dp, start = 28.dp).size(8.dp)
                        .background(MaterialTheme.colorScheme.error, CircleShape),
                )
            }
        }
        IconButton(onClick = { vm.go(Screen.LOG) }) { Icon(Icons.AutoMirrored.Outlined.ReceiptLong, "Log") }
        IconButton(onClick = onSignOut, enabled = !running) { Icon(Icons.AutoMirrored.Outlined.Logout, "Sign out") }
    }
}

@Composable
private fun Hero(s: LoopStatus) {
    val hero = LocalExtraColors.current.hero
    val state = when {
        s.stopping -> "Stopping: waiting for the last answer"
        s.paused -> "Paused: unlock the phone"
        s.running && s.bought -> "Bought"
        s.running -> "Trying ${s.number ?: ""}"
        s.lastStop != null -> "Stopped · ${s.lastStop.message}"
        else -> "Stopped"
    }
    Surface(shape = RoundedCornerShape(Radius.xxl), color = hero, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                val dot by animateColorAsState(
                    if (s.running) Color(0xFFBBF7D0) else Color.White.copy(alpha = 0.45f),
                    tween(200), label = "dot",
                )
                Box(Modifier.size(8.dp).background(dot, CircleShape))
                Spacer(Modifier.width(8.dp))
                Text(state, color = Color.White, style = MaterialTheme.typography.titleSmall, maxLines = 2)
            }
            Spacer(Modifier.height(14.dp))
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    "${s.today}",
                    color = Color.White,
                    style = MaterialTheme.typography.displayMedium.copy(fontFeatureSettings = "tnum"),
                )
                Text(
                    " / ${Store.DAILY_LIMIT} today",
                    color = Color.White.copy(alpha = 0.8f),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(bottom = 8.dp),
                )
            }
            Spacer(Modifier.height(12.dp))
            Row {
                HeroStat("Tries this run", if (s.running || s.tries > 0) "${s.tries}" else "–", Modifier.weight(1f))
                HeroStat("Shillings left", if (s.balance >= 0) Numbers.formatThousands(s.balance) else "–", Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun HeroStat(label: String, value: String, modifier: Modifier) {
    Column(modifier) {
        Text(label, color = Color.White.copy(alpha = 0.75f), style = MaterialTheme.typography.labelMedium)
        Text(value, color = Color.White, style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"))
    }
}

@Composable
private fun Banner(text: String, onClick: (() -> Unit)? = null) {
    Surface(
        shape = RoundedCornerShape(Radius.xl),
        color = MaterialTheme.colorScheme.errorContainer,
        modifier = Modifier.fillMaxWidth().let { if (onClick != null) it.clickable(onClick = onClick) else it },
    ) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.WarningAmber, null, tint = MaterialTheme.colorScheme.onErrorContainer)
            Spacer(Modifier.width(10.dp))
            Text(text, color = MaterialTheme.colorScheme.onErrorContainer, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun NumberRow(
    index: Int,
    number: String,
    count: Int,
    enabled: Boolean,
    active: Boolean,
    onUp: () -> Unit,
    onDown: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.size(28.dp).background(
                if (active) MaterialTheme.colorScheme.primary else LocalExtraColors.current.muted,
                CircleShape,
            ),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                "${index + 1}",
                style = MaterialTheme.typography.labelMedium,
                color = if (active) MaterialTheme.colorScheme.onPrimary else LocalExtraColors.current.mutedFg,
            )
        }
        Spacer(Modifier.width(12.dp))
        Text(
            pretty(number),
            style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
            modifier = Modifier.weight(1f),
        )
        IconButton(onClick = onUp, enabled = enabled && index > 0) { Icon(Icons.Outlined.KeyboardArrowUp, "Move up") }
        IconButton(onClick = onDown, enabled = enabled && index < count - 1) { Icon(Icons.Outlined.KeyboardArrowDown, "Move down") }
        IconButton(onClick = onEdit, enabled = enabled) { Icon(Icons.Outlined.Edit, "Edit") }
        IconButton(onClick = onDelete, enabled = enabled) { Icon(Icons.Outlined.Delete, "Delete") }
    }
}

/** 657250000 → 65 725 0000 */
private fun pretty(n: String) = if (n.length == 9) "${n.substring(0, 2)} ${n.substring(2, 5)} ${n.substring(5)}" else n

private val timeFormat = SimpleDateFormat("MMM d, HH:mm:ss", Locale.US)

@Composable
private fun BuyRow(buy: Buy) {
    Surface(
        shape = RoundedCornerShape(Radius.base),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, LocalExtraColors.current.border),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(pretty(buy.exchanger), style = MaterialTheme.typography.titleSmall)
                Text(
                    "${timeFormat.format(Date(buy.at))} · Tix ${buy.tix}",
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace, fontSize = 11.sp),
                    color = LocalExtraColors.current.mutedFg,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(8.dp))
            Text(
                Numbers.formatThousands(buy.shillings),
                style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

@Composable
private fun StartStopBar(vm: MainViewModel, s: LoopStatus) {
    Surface(color = MaterialTheme.colorScheme.background) {
        Box(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 16.dp, vertical = 12.dp)) {
            val stop = s.running
            Button(
                onClick = { if (stop) vm.stop() else vm.start() },
                enabled = !vm.busy && !s.stopping,
                shape = RoundedCornerShape(Radius.xl),
                colors = if (stop) {
                    ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError,
                    )
                } else {
                    ButtonDefaults.buttonColors()
                },
                modifier = Modifier.fillMaxWidth().height(60.dp),
            ) {
                if (vm.busy) {
                    CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                    Spacer(Modifier.width(10.dp))
                    Text("Checking licence…", style = MaterialTheme.typography.titleMedium)
                } else {
                    Text(
                        when {
                            s.stopping -> "Stopping…"
                            stop -> "Stop"
                            else -> "Start"
                        },
                        style = MaterialTheme.typography.titleLarge,
                    )
                }
            }
        }
    }
}

@Composable
private fun NumberDialog(initial: String, adding: Boolean, onDismiss: () -> Unit, onSave: (String) -> String?) {
    var text by rememberSaveable { mutableStateOf(initial) }
    var error by remember { mutableStateOf<String?>(null) }
    AppDialog(
        title = if (adding) "Add exchanger number" else "Edit exchanger number",
        onDismiss = onDismiss,
        confirmLabel = "Save",
        onConfirm = if (text.isBlank()) null else ({ error = onSave(text) }),
    ) {
        OutlinedTextField(
            value = text,
            onValueChange = {
                text = it.filter { c -> c.isDigit() || c == '+' || c == ' ' }.take(16)
                error = null
            },
            label = { Text("Number") },
            placeholder = { Text("0657 250 000") },
            singleLine = true,
            isError = error != null,
            supportingText = { Text(error ?: "0657…, 252657…, +252657… or 657…") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
            shape = RoundedCornerShape(Radius.base),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun PinDialog(changing: Boolean, onDismiss: () -> Unit, onSave: (String, String) -> String?) {
    var pin by remember { mutableStateOf("") }
    var again by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    AppDialog(
        title = if (changing) "Change eDahab PIN" else "Set eDahab PIN",
        onDismiss = onDismiss,
        confirmLabel = "Save",
        onConfirm = if (pin.isEmpty() || again.isEmpty()) null else ({ error = onSave(pin, again) }),
    ) {
        Text("Kept on this phone only, encrypted. It is typed into the eDahab pop-up for you.")
        Spacer(Modifier.height(12.dp))
        listOf("PIN" to pin, "PIN again" to again).forEachIndexed { i, (label, value) ->
            OutlinedTextField(
                value = value,
                onValueChange = { v ->
                    val digits = v.filter { it.isDigit() }.take(8)
                    if (i == 0) pin = digits else again = digits
                    error = null
                },
                label = { Text(label) },
                singleLine = true,
                isError = error != null,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                shape = RoundedCornerShape(Radius.base),
                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
            )
        }
        error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
    }
}

/** Shows "22000" as "22,000" while the field holds digits only. */
private object ThousandsTransformation : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val digits = text.text
        val out = Numbers.formatThousands(digits.toLongOrNull() ?: return TransformedText(text, OffsetMapping.Identity))
        // A comma goes before digit k when (n - k) % 3 == 0; count those left of the cursor.
        fun commasBefore(i: Int): Int {
            val n = digits.length
            var c = 0
            for (k in 1 until i.coerceAtMost(n)) if ((n - k) % 3 == 0) c++
            return c
        }
        val mapping = object : OffsetMapping {
            override fun originalToTransformed(offset: Int): Int =
                (offset + commasBefore(offset)).coerceIn(0, out.length)

            override fun transformedToOriginal(offset: Int): Int =
                out.take(offset.coerceIn(0, out.length)).count { it != ',' }
        }
        return TransformedText(AnnotatedString(out), mapping)
    }
}
