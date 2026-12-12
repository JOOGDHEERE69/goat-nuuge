package com.xawile.goatnuuge.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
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
import com.xawile.goatnuuge.engine.StopReason
import com.xawile.goatnuuge.engine.Store
import com.xawile.goatnuuge.ui.theme.LocalExtraColors
import com.xawile.goatnuuge.ui.theme.Radius
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private enum class Sheet { AMOUNT, SIM, PIN, NUMBER }

@Composable
fun HomeScreen(vm: MainViewModel, status: LoopStatus) {
    val running = status.running
    var sheet by rememberSaveable { mutableStateOf<Sheet?>(null) }
    var numberPos by rememberSaveable { mutableStateOf(-1) } // -1 = add
    var confirmSignOut by rememberSaveable { mutableStateOf(false) }
    var confirmDelete by rememberSaveable { mutableStateOf<Int?>(null) }
    val muted = LocalExtraColors.current.mutedFg

    Column(Modifier.fillMaxSize()) {
        AppBar(vm, running, onSignOut = { confirmSignOut = true })
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
        ) {
            if (vm.missing.isNotEmpty()) {
                item {
                    Notice(
                        if (vm.missing.size == 1) "1 permission is missing" else "${vm.missing.size} permissions are missing",
                        action = "Fix",
                        onClick = { vm.go(Screen.PERMISSIONS) },
                    )
                }
            }
            vm.licence?.takeIf { !it.allowed && !it.signedOut }?.let { l ->
                item { Notice(l.message) }
            }
            item { StatusPanel(status, vm.simLabel) }

            item { SectionHeader("Buy", Modifier.padding(top = 20.dp)) }
            item {
                Group {
                    val amount = Numbers.parseAmount(vm.amountText)
                    SettingRow(
                        "Amount per buy",
                        amount?.let { "${Numbers.formatThousands(it)} SLSH" } ?: "Not set",
                        onClick = { sheet = Sheet.AMOUNT },
                        locked = running,
                        valueColor = if (amount == null) MaterialTheme.colorScheme.error else Color.Unspecified,
                        valueStyle = MaterialTheme.typography.bodyLarge.tabular(),
                    )
                    GroupDivider()
                    SettingRow(
                        "SIM",
                        vm.simLabel ?: if (vm.sims.isEmpty()) "No SIM found" else "Choose",
                        onClick = { sheet = Sheet.SIM },
                        locked = running,
                        valueColor = if (vm.simLabel == null) MaterialTheme.colorScheme.error else Color.Unspecified,
                    )
                    GroupDivider()
                    SettingRow(
                        "eDahab PIN",
                        if (vm.hasPin) "Saved" else "Not set",
                        onClick = { sheet = Sheet.PIN },
                        locked = running,
                        valueColor = if (vm.hasPin) Color.Unspecified else MaterialTheme.colorScheme.error,
                    )
                }
            }

            item {
                SectionHeader(
                    if (vm.numbers.isEmpty()) "Exchangers" else "Exchangers · ${vm.numbers.size}",
                    Modifier.padding(top = 20.dp),
                ) {
                    TextButton(
                        onClick = {
                            numberPos = -1
                            sheet = Sheet.NUMBER
                        },
                        enabled = !running,
                    ) {
                        Icon(Icons.Rounded.Add, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Add")
                    }
                }
            }
            item {
                Group {
                    if (vm.numbers.isEmpty()) {
                        Text(
                            "Add the numbers to buy from. They're tried in this order, round and round.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = muted,
                            modifier = Modifier.padding(16.dp),
                        )
                    }
                    vm.numbers.forEachIndexed { i, n ->
                        if (i > 0) GroupDivider(inset = 52.dp)
                        ExchangerRow(
                            index = i,
                            number = n,
                            last = i == vm.numbers.lastIndex,
                            locked = running,
                            active = running && status.number == n,
                            onEdit = {
                                numberPos = i
                                sheet = Sheet.NUMBER
                            },
                            onMove = { by -> vm.moveNumber(i, by) },
                            onDelete = { confirmDelete = i },
                        )
                    }
                }
            }

            item { SectionHeader("Recent buys", Modifier.padding(top = 20.dp)) }
            if (vm.buys.isEmpty()) {
                item {
                    Group {
                        Text(
                            "Buys show up here with their Tix, newest first.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = muted,
                            modifier = Modifier.padding(16.dp),
                        )
                    }
                }
            }
            if (vm.buys.isNotEmpty()) {
                item {
                    Group {
                        vm.buys.forEachIndexed { i, buy ->
                            if (i > 0) GroupDivider()
                            BuyRow(buy)
                        }
                    }
                }
            }
        }
        StartStopBar(vm, status)
    }

    when (sheet) {
        Sheet.AMOUNT -> AmountSheet(vm.amountText, onDismiss = { sheet = null }) {
            vm.setAmount(it)
            sheet = null
        }
        Sheet.SIM -> SimSheet(vm, onDismiss = { sheet = null })
        Sheet.PIN -> PinSheet(
            changing = vm.hasPin,
            onDismiss = { sheet = null },
            onSave = { a, b -> vm.savePin(a, b).also { if (it == null) sheet = null } },
        )
        Sheet.NUMBER -> NumberSheet(
            initial = vm.numbers.getOrNull(numberPos).orEmpty(),
            adding = numberPos < 0,
            onDismiss = { sheet = null },
            onSave = { input -> vm.saveNumber(numberPos.takeIf { it >= 0 }, input).also { if (it == null) sheet = null } },
        )
        null -> Unit
    }
    confirmDelete?.let { pos ->
        AppDialog(
            title = "Remove ${prettyNumber(vm.numbers.getOrNull(pos).orEmpty())}?",
            onDismiss = { confirmDelete = null },
            confirmLabel = "Remove",
            destructive = true,
            onConfirm = {
                vm.deleteNumber(pos)
                confirmDelete = null
            },
        )
    }
    if (confirmSignOut) {
        AppDialog(
            title = "Sign out of this phone?",
            onDismiss = { confirmSignOut = false },
            confirmLabel = "Sign out",
            destructive = true,
            onConfirm = {
                confirmSignOut = false
                vm.signOut()
            },
        ) { Text("Xawile system stays signed in on your other phone.") }
    }
}

// ------------------------------------------------------------------ top

@Composable
private fun AppBar(vm: MainViewModel, running: Boolean, onSignOut: () -> Unit) {
    var menu by remember { mutableStateOf(false) }
    Row(
        Modifier.fillMaxWidth().statusBarsPadding().padding(start = 20.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MarkTile(30.dp)
        Spacer(Modifier.width(12.dp))
        Text("Goat nuuge", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
        Box {
            IconButton(onClick = { menu = true }) {
                Box {
                    Icon(Icons.Outlined.MoreVert, "Menu")
                    if (vm.missing.isNotEmpty()) {
                        Box(
                            Modifier.align(Alignment.TopEnd).size(8.dp)
                                .background(MaterialTheme.colorScheme.error, CircleShape),
                        )
                    }
                }
            }
            DropdownMenu(
                expanded = menu,
                onDismissRequest = { menu = false },
                shape = RoundedCornerShape(Radius.base),
                containerColor = MaterialTheme.colorScheme.surface,
            ) {
                if (vm.email.isNotEmpty()) {
                    Text(
                        vm.email,
                        style = MaterialTheme.typography.bodySmall,
                        color = LocalExtraColors.current.mutedFg,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    )
                }
                DropdownMenuItem(
                    text = {
                        Text(if (vm.missing.isEmpty()) "Permissions" else "Permissions · ${vm.missing.size} missing")
                    },
                    onClick = {
                        menu = false
                        vm.go(Screen.PERMISSIONS)
                    },
                )
                DropdownMenuItem(text = { Text("Activity log") }, onClick = {
                    menu = false
                    vm.go(Screen.LOG)
                })
                DropdownMenuItem(
                    text = { Text("Sign out", color = if (running) Color.Unspecified else MaterialTheme.colorScheme.error) },
                    enabled = !running,
                    onClick = {
                        menu = false
                        onSignOut()
                    },
                )
            }
        }
    }
}

@Composable
private fun Notice(text: String, action: String? = null, onClick: (() -> Unit)? = null) {
    Surface(
        shape = RoundedCornerShape(Radius.base),
        color = MaterialTheme.colorScheme.errorContainer,
        modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp)
            .let { if (onClick != null) it.clickable(onClick = onClick) else it },
    ) {
        Row(Modifier.padding(start = 16.dp, end = 8.dp).heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                text,
                color = MaterialTheme.colorScheme.onErrorContainer,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f).padding(vertical = 12.dp),
            )
            if (action != null) {
                Text(
                    action,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.padding(horizontal = 8.dp),
                )
            }
        }
    }
}

// --------------------------------------------------------------- status

/**
 * The instrument: what the loop is doing, and how many of the 20 daily buys
 * this buyer SIM has used, as 20 segments.
 */
@Composable
private fun StatusPanel(s: LoopStatus, simLabel: String?) {
    val extra = LocalExtraColors.current
    val primary = MaterialTheme.colorScheme.primary
    val warn = extra.partial
    val (stateText, stateColor) = when {
        s.stopping -> "Stopping, reading the last answer" to warn
        s.paused -> "Paused, unlock the phone" to warn
        s.running && s.bought -> "Bought" to primary
        s.running -> "Trying ${s.number?.let(::prettyNumber) ?: ""}" to primary
        s.lastStop != null && s.lastStop != StopReason.USER -> "Stopped · ${s.lastStop.message}" to MaterialTheme.colorScheme.error
        else -> "Stopped" to extra.mutedFg
    }
    val pulse = rememberInfiniteTransition(label = "pulse")
    val beat by pulse.animateFloat(
        initialValue = 1f, targetValue = 0.25f,
        animationSpec = infiniteRepeatable(tween(700), RepeatMode.Reverse), label = "beat",
    )
    val full = s.today >= Store.DAILY_LIMIT

    Group {
        Column(Modifier.padding(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                val dot by animateColorAsState(stateColor, tween(200), label = "dot")
                Box(
                    Modifier.size(8.dp).alpha(if (s.running && !s.paused) beat else 1f).background(dot, CircleShape),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    stateText,
                    style = MaterialTheme.typography.titleSmall.tabular(),
                    color = if (s.running) MaterialTheme.colorScheme.onSurface else stateColor,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.height(14.dp))
            Row(verticalAlignment = Alignment.Bottom) {
                Text("${s.today}", style = MaterialTheme.typography.displayMedium.tabular())
                Text(
                    "/${Store.DAILY_LIMIT}",
                    style = MaterialTheme.typography.titleLarge.tabular(),
                    color = extra.mutedFg,
                    modifier = Modifier.padding(start = 4.dp, bottom = 7.dp),
                )
                Spacer(Modifier.weight(1f))
                Text(
                    if (full) "Limit reached" else "${Store.DAILY_LIMIT - s.today} left today",
                    style = MaterialTheme.typography.labelLarge.tabular(),
                    color = if (full) MaterialTheme.colorScheme.error else extra.mutedFg,
                    modifier = Modifier.padding(bottom = 9.dp),
                )
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                repeat(Store.DAILY_LIMIT) { i ->
                    val done = i < s.today
                    val next = i == s.today && s.running && !s.paused
                    Box(
                        Modifier
                            .weight(1f)
                            .height(10.dp)
                            .alpha(if (next) beat * 0.9f + 0.1f else 1f)
                            .background(
                                when {
                                    done && full -> MaterialTheme.colorScheme.error
                                    done -> primary
                                    next -> primary.copy(alpha = 0.45f)
                                    else -> extra.muted
                                },
                                RoundedCornerShape(3.dp),
                            ),
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            Text(
                "Buys today on ${simLabel ?: "this SIM"}",
                style = MaterialTheme.typography.bodySmall,
                color = extra.mutedFg,
            )
            if (s.tries > 0 || s.balance >= 0) {
                Text(
                    listOfNotNull(
                        if (s.tries > 0) "${s.tries} ${if (s.tries == 1) "try" else "tries"} this run" else null,
                        if (s.balance >= 0) "${Numbers.formatThousands(s.balance)} SLSH left" else null,
                    ).joinToString("  ·  "),
                    style = MaterialTheme.typography.bodySmall.tabular(),
                    color = extra.mutedFg,
                )
            }
        }
    }
}

// ------------------------------------------------------------ exchangers

@Composable
private fun ExchangerRow(
    index: Int,
    number: String,
    last: Boolean,
    locked: Boolean,
    active: Boolean,
    onEdit: () -> Unit,
    onMove: (Int) -> Unit,
    onDelete: () -> Unit,
) {
    var menu by remember { mutableStateOf(false) }
    val extra = LocalExtraColors.current
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clickable(enabled = !locked, onClick = onEdit)
            .padding(start = 16.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            "%02d".format(index + 1),
            style = MaterialTheme.typography.labelMedium.tabular(),
            color = if (active) MaterialTheme.colorScheme.primary else extra.mutedFg,
            modifier = Modifier.width(36.dp),
        )
        Text(
            prettyNumber(number),
            style = MaterialTheme.typography.titleMedium.tabular(),
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.weight(1f),
        )
        if (active) {
            Surface(shape = RoundedCornerShape(Radius.sm), color = MaterialTheme.colorScheme.primaryContainer) {
                Text(
                    "Trying",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                )
            }
        }
        Box {
            IconButton(onClick = { menu = true }, enabled = !locked) {
                Icon(Icons.Outlined.MoreVert, "Options for ${prettyNumber(number)}", modifier = Modifier.alpha(if (locked) 0.3f else 0.7f))
            }
            DropdownMenu(
                expanded = menu,
                onDismissRequest = { menu = false },
                shape = RoundedCornerShape(Radius.base),
                containerColor = MaterialTheme.colorScheme.surface,
            ) {
                DropdownMenuItem(text = { Text("Edit") }, onClick = {
                    menu = false
                    onEdit()
                })
                if (index > 0) {
                    DropdownMenuItem(text = { Text("Move up") }, onClick = {
                        menu = false
                        onMove(-1)
                    })
                }
                if (!last) {
                    DropdownMenuItem(text = { Text("Move down") }, onClick = {
                        menu = false
                        onMove(1)
                    })
                }
                DropdownMenuItem(
                    text = { Text("Remove", color = MaterialTheme.colorScheme.error) },
                    onClick = {
                        menu = false
                        onDelete()
                    },
                )
            }
        }
    }
}

// --------------------------------------------------------------- buys

private val timeFormat = SimpleDateFormat("HH:mm:ss", Locale.US)
private val dayFormat = SimpleDateFormat("MMM d", Locale.US)

private fun whenText(at: Long): String {
    val day = Calendar.getInstance().apply { timeInMillis = at }
    val now = Calendar.getInstance()
    val sameDay = day.get(Calendar.YEAR) == now.get(Calendar.YEAR) && day.get(Calendar.DAY_OF_YEAR) == now.get(Calendar.DAY_OF_YEAR)
    return if (sameDay) timeFormat.format(Date(at)) else "${dayFormat.format(Date(at))}, ${timeFormat.format(Date(at))}"
}

@Composable
private fun BuyRow(buy: Buy) {
    val extra = LocalExtraColors.current
    Column {
        run {
            Row(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(prettyNumber(buy.exchanger), style = MaterialTheme.typography.bodyLarge.tabular(), maxLines = 1)
                    Text(
                        "${whenText(buy.at)}  ·  ${buy.tix}",
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace, fontSize = 11.sp),
                        color = extra.mutedFg,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.width(12.dp))
                Text(
                    Numbers.formatThousands(buy.shillings),
                    style = MaterialTheme.typography.titleMedium.tabular(),
                )
            }
        }
    }
}

// ----------------------------------------------------------- start/stop

@Composable
private fun StartStopBar(vm: MainViewModel, s: LoopStatus) {
    Surface(color = MaterialTheme.colorScheme.background) {
        Box(Modifier.fillMaxWidth().navigationBarsPadding().padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 12.dp)) {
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
                modifier = Modifier.fillMaxWidth().height(58.dp),
            ) {
                if (vm.busy) {
                    CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                    Spacer(Modifier.width(12.dp))
                    Text("Checking licence", style = MaterialTheme.typography.titleMedium)
                } else {
                    Text(
                        when {
                            s.stopping -> "Stopping"
                            stop -> "Stop"
                            else -> "Start buying"
                        },
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
            }
        }
    }
}

// --------------------------------------------------------------- sheets

@Composable
private fun AmountSheet(current: String, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var text by rememberSaveable { mutableStateOf(current) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    EditSheet(
        title = "Amount per buy",
        subtitle = "Shillings sent on every try, to every number.",
        onDismiss = onDismiss,
        actionLabel = "Save",
        onAction = if ((Numbers.parseAmount(text) ?: 0L) > 0L) ({ onSave(text) }) else null,
    ) {
        OutlinedTextField(
            value = text,
            onValueChange = { text = it.filter(Char::isDigit).take(12).trimStart('0') },
            singleLine = true,
            suffix = { Text("SLSH") },
            placeholder = { Text("22,000") },
            visualTransformation = ThousandsTransformation,
            textStyle = MaterialTheme.typography.headlineSmall.tabular(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            shape = RoundedCornerShape(Radius.base),
            modifier = Modifier.fillMaxWidth().focusRequester(focus),
        )
    }
}

@Composable
private fun SimSheet(vm: MainViewModel, onDismiss: () -> Unit) {
    val extra = LocalExtraColors.current
    EditSheet(
        title = "Buy with",
        subtitle = "Each SIM has its own ${Store.DAILY_LIMIT} buys a day. When one is full, switch to another.",
        onDismiss = onDismiss,
        actionLabel = "Done",
        onAction = onDismiss,
    ) {
        if (vm.sims.isEmpty()) {
            Text("No SIM found. Put in your Somtel SIM, or allow Phone state in Permissions.", color = extra.mutedFg)
        }
        Group {
            vm.sims.forEachIndexed { i, sim ->
                if (i > 0) GroupDivider()
                val count = vm.simCounts[sim.subId] ?: 0
                Row(
                    Modifier
                        .fillMaxWidth()
                        .selectable(selected = vm.subId == sim.subId, role = Role.RadioButton) { vm.chooseSim(sim.subId) }
                        .padding(start = 4.dp, end = 16.dp)
                        .heightIn(min = 60.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(selected = vm.subId == sim.subId, onClick = null, modifier = Modifier.padding(12.dp))
                    Text(sim.label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        if (count >= Store.DAILY_LIMIT) "Full" else "$count/${Store.DAILY_LIMIT}",
                        style = MaterialTheme.typography.labelLarge.tabular(),
                        color = if (count >= Store.DAILY_LIMIT) MaterialTheme.colorScheme.error else extra.mutedFg,
                    )
                }
            }
        }
    }
}

@Composable
private fun NumberSheet(initial: String, adding: Boolean, onDismiss: () -> Unit, onSave: (String) -> String?) {
    var text by rememberSaveable { mutableStateOf(if (initial.isEmpty()) "" else "0$initial") }
    var error by remember { mutableStateOf<String?>(null) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    EditSheet(
        title = if (adding) "Add exchanger" else "Edit exchanger",
        onDismiss = onDismiss,
        actionLabel = if (adding) "Add" else "Save",
        onAction = if (text.isBlank()) null else ({ error = onSave(text) }),
    ) {
        OutlinedTextField(
            value = text,
            onValueChange = {
                text = it.filter { c -> c.isDigit() || c == '+' || c == ' ' }.take(16)
                error = null
            },
            placeholder = { Text("0657 450 000") },
            singleLine = true,
            isError = error != null,
            supportingText = { Text(error ?: "0657…, 252657…, +252657… or 657…") },
            textStyle = MaterialTheme.typography.headlineSmall.tabular(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
            shape = RoundedCornerShape(Radius.base),
            modifier = Modifier.fillMaxWidth().focusRequester(focus),
        )
    }
}

@Composable
private fun PinSheet(changing: Boolean, onDismiss: () -> Unit, onSave: (String, String) -> String?) {
    var pin by remember { mutableStateOf("") }
    var again by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    EditSheet(
        title = if (changing) "Change eDahab PIN" else "Set eDahab PIN",
        subtitle = "Kept on this phone only, encrypted. Typed into the eDahab pop-up for you.",
        onDismiss = onDismiss,
        actionLabel = "Save PIN",
        onAction = if (pin.isEmpty() || again.isEmpty()) null else ({ error = onSave(pin, again) }),
    ) {
        listOf("PIN" to pin, "PIN again" to again).forEachIndexed { i, (label, value) ->
            OutlinedTextField(
                value = value,
                onValueChange = { v ->
                    val digits = v.filter(Char::isDigit).take(8)
                    if (i == 0) pin = digits else again = digits
                    error = null
                },
                label = { Text(label) },
                singleLine = true,
                isError = error != null,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                shape = RoundedCornerShape(Radius.base),
                modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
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
