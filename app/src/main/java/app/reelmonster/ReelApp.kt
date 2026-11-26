package app.reelmonster

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.text.KeyboardOptions
import kotlinx.coroutines.launch
import java.time.format.DateTimeFormatter
import java.util.Locale

private enum class Tab(val label: String) { HOME("Home"), STATISTICS("Statistics"), SETTINGS("Settings") }
private val panel = RoundedCornerShape(26.dp)
private val dayFormat get() = DateTimeFormatter.ofPattern("EEE, MMM d", Locale.getDefault())
private val dayShort get() = DateTimeFormatter.ofPattern("EEEEE", Locale.getDefault())

private fun reelLabel(count: Long) = if (count == 1L) "1 reel" else "$count reels"

@Composable
fun ReelApp(
    snapshot: Snapshot, overlay: OverlayState, allowed: Boolean, error: String?,
    dismissError: () -> Unit, grant: () -> Unit, show: () -> Unit, hide: () -> Unit,
    stop: () -> Unit, add: () -> String?, update: ((Preferences) -> Preferences) -> Unit,
    reset: () -> Unit, clear: () -> Unit, firstRun: Boolean, finishSetup: () -> Unit
) {
    var tab by rememberSaveable { mutableStateOf(Tab.HOME) }
    var setup by rememberSaveable { mutableStateOf(firstRun) }
    val closeSetup = {
        finishSetup()
        setup = false
    }
    BackHandler(setup || tab != Tab.HOME) {
        if (setup) closeSetup() else tab = Tab.HOME
    }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    LaunchedEffect(error) {
        if (error != null) {
            snackbar.showSnackbar(error)
            dismissError()
        }
    }
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = {
            if (!setup) NavigationBar(containerColor = MaterialTheme.colorScheme.surface, tonalElevation = 0.dp) {
                Tab.entries.forEach { item ->
                    NavigationBarItem(selected = tab == item, onClick = { tab = item },
                        icon = { TabIcon(item, tab == item) }, label = { Text(item.label) })
                }
            }
        }
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.TopCenter) {
            key(tab, setup) {
                Column(
                    Modifier.widthIn(max = 620.dp).fillMaxSize().verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp).padding(top = 16.dp, bottom = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    if (setup) {
                        ScreenHeader("ReelMonster", "Your scroll companion", brand = true)
                        Monster(Stage.BABY, Modifier.size(140.dp).align(Alignment.CenterHorizontally))
                        OverlayPanel(overlay, allowed, grant, show, hide, stop)
                        OutlinedButton(onClick = closeSetup, modifier = Modifier.fillMaxWidth()) {
                            Text("Go to dashboard")
                        }
                    } else when (tab) {
                        Tab.HOME -> Home(snapshot, overlay, allowed, {
                            add()?.let { message ->
                                snackbar.currentSnackbarData?.dismiss()
                                scope.launch { snackbar.showSnackbar(message) }
                            }
                        }, { if (allowed) tab = Tab.SETTINGS else setup = true })
                        Tab.STATISTICS -> Statistics(snapshot)
                        Tab.SETTINGS -> SettingsScreen(snapshot, overlay, allowed, grant, show, hide, stop,
                            update, reset, clear)
                    }
                }
            }
        }
    }
}

@Composable
private fun TabIcon(tab: Tab, selected: Boolean) {
    val ink = if (selected) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
    Canvas(Modifier.size(22.dp)) {
        val u = size.width / 24
        val width = 1.8f * u
        fun line(x: Float, y: Float, a: Float, b: Float) =
            drawLine(ink, Offset(x * u, y * u), Offset(a * u, b * u), width, StrokeCap.Round)
        when (tab) {
            Tab.HOME -> {
                val roof = Path().apply {
                    moveTo(3 * u, 11 * u); lineTo(12 * u, 3 * u); lineTo(21 * u, 11 * u)
                    lineTo(19 * u, 11 * u); lineTo(19 * u, 21 * u); lineTo(5 * u, 21 * u)
                    lineTo(5 * u, 11 * u); close()
                }
                drawPath(roof, ink, style = Stroke(width))
                line(12f, 15f, 12f, 20f)
            }
            Tab.STATISTICS -> {
                line(5f, 20f, 5f, 12f); line(12f, 20f, 12f, 5f); line(19f, 20f, 19f, 9f)
            }
            Tab.SETTINGS -> {
                listOf(5f to 8f, 12f to 16f, 19f to 11f).forEach { (y, x) ->
                    line(3f, y, x - 3, y); line(x + 3, y, 21f, y)
                    drawCircle(ink, 2.4f * u, Offset(x * u, y * u), style = Stroke(width))
                }
            }
        }
    }
}

@Composable
private fun ScreenHeader(title: String, subtitle: String, brand: Boolean = false) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        if (brand) {
            Box(Modifier.size(48.dp).clip(RoundedCornerShape(15.dp)).background(Color(0xFF35224A)),
                contentAlignment = Alignment.Center) {
                Monster(Stage.BABY, Modifier.size(42.dp))
            }
        }
        Column {
            Text(title, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold,
                letterSpacing = (-1).sp)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun SurfacePanel(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Surface(modifier.fillMaxWidth(), shape = panel, color = MaterialTheme.colorScheme.surface,
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp), content = content)
    }
}

@Composable
private fun Monster(stage: Stage, modifier: Modifier = Modifier) {
    val art = remember { MonsterArt() }
    Canvas(modifier) {
        val length = minOf(size.width, size.height)
        drawIntoCanvas { art.draw(it.nativeCanvas, (size.width - length) / 2,
            (size.height - length) / 2, length, stage) }
    }
}

@Composable
private fun Home(s: Snapshot, overlay: OverlayState, allowed: Boolean, add: () -> Unit, settings: () -> Unit) {
    ScreenHeader("ReelMonster", "Your scroll companion", brand = true)
    Hero(s, add)
    SurfacePanel {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            val active = overlay == OverlayState.VISIBLE
            Box(Modifier.size(10.dp).background(if (active) Color(0xFF6FC4A4)
                else MaterialTheme.colorScheme.outline, CircleShape))
            Column(Modifier.weight(1f)) {
                Text("Floating monster", fontWeight = FontWeight.SemiBold)
                Text(when (overlay) {
                    OverlayState.VISIBLE -> "Active over other apps"
                    OverlayState.HIDDEN -> "Hidden until resumed"
                    OverlayState.OFF -> if (allowed) "Ready to enable" else "Set up overlay permission"
                }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            TextButton(onClick = settings) { Text(if (allowed) "Manage" else "Set up") }
        }
    }
    val progress by animateFloatAsState((s.today.toFloat() / s.preferences.limit).coerceIn(0f, 1f), label = "goal")
    SurfacePanel {
        Text("Daily goal", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Text("${s.today} of ${reelLabel(s.preferences.limit.toLong())}", style = MaterialTheme.typography.bodyMedium)
        LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth().height(8.dp)
            .clip(CircleShape), trackColor = MaterialTheme.colorScheme.primaryContainer)
        Text(if (s.today >= s.preferences.limit) "Daily limit reached"
            else "${reelLabel((s.preferences.limit - s.today).toLong())} left today",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Metric("Estimated today", duration(s.estimate(s.today.toLong())), Modifier.weight(1f))
        Metric("Daily best", reelLabel(s.record.toLong()), Modifier.weight(1f))
    }
    ActivityChart(s, "Last 7 days")
    Metric("All-time count", reelLabel(s.total))
}

@Composable
private fun Hero(s: Snapshot, add: () -> Unit) {
    val stage = Stage.forCount(s.today)
    val count by animateIntAsState(s.today, label = "today’s count")
    val pale = Color(0xFFE7CFF7)
    BoxWithConstraints(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(30.dp))
            .background(Brush.linearGradient(listOf(Color(0xFF312043), Color(0xFF49266B), Color(0xFF572E76))))
    ) {
        val artSize = (maxWidth * .37f).coerceIn(75.dp, 185.dp)
        Canvas(Modifier.matchParentSize()) {
            val center = Offset(size.width * .76f, size.height * .41f)
            val unit = minOf(size.height, size.width)
            drawCircle(Color(0x29D8A0FF), unit * .31f, center)
            drawCircle(Color(0x33F2D6FF), unit * .32f, center, style = Stroke(1.dp.toPx()))
            for ((x, y) in listOf(.64f to .16f, .89f to .21f, .91f to .55f, .58f to .54f)) {
                val point = Offset(size.width * x, size.height * y)
                val arm = 4.dp.toPx()
                drawLine(Color(0x99F6CCFF), point - Offset(arm, 0f), point + Offset(arm, 0f), 1.5.dp.toPx(), StrokeCap.Round)
                drawLine(Color(0x99F6CCFF), point - Offset(0f, arm), point + Offset(0f, arm), 1.5.dp.toPx(), StrokeCap.Round)
            }
        }
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(s.date.format(dayFormat), color = pale, style = MaterialTheme.typography.labelLarge)
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(count.toString(), color = Color.White, fontWeight = FontWeight.ExtraBold,
                        fontSize = if (count < 10000) 58.sp else 30.sp, lineHeight = 60.sp)
                    Text("Reels today", color = pale, style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(9.dp))
                    Surface(color = Color(0xFF654386), shape = CircleShape) {
                        Text(stage.title, color = Color(0xFFFFEFFF), modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            style = MaterialTheme.typography.labelMedium)
                    }
                }
                Monster(stage, Modifier.size(artSize))
            }
            Button(onClick = add, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(
                containerColor = Color(0xFFF7D9FA), contentColor = Color(0xFF36194F))) {
                Text("+  Count a reel", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun Metric(label: String, value: String, modifier: Modifier = Modifier) {
    SurfacePanel(modifier) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun ActivityChart(s: Snapshot, title: String) {
    SurfacePanel {
        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        val week = s.week
        val peak = (week.maxOfOrNull(Day::count) ?: 0).coerceAtLeast(1)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            week.forEach { day ->
                val latest = day.date == s.date
                Column(Modifier.weight(1f).semantics(mergeDescendants = true) {
                    contentDescription = "${day.date.format(dayFormat)}, ${reelLabel(day.count.toLong())}"
                }, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text(day.count.toString(), style = MaterialTheme.typography.labelSmall, maxLines = 1)
                    val fraction by animateFloatAsState(day.count.toFloat() / peak, label = "daily bar")
                    val tip = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 4.dp, bottomEnd = 4.dp)
                    Box(Modifier.widthIn(max = 24.dp).fillMaxWidth(.70f).height(74.dp)
                        .clip(tip).background(MaterialTheme.colorScheme.surfaceVariant),
                        contentAlignment = Alignment.BottomCenter) {
                        if (day.count > 0) Box(Modifier.fillMaxWidth().height((74 * fraction).dp.coerceAtLeast(4.dp))
                            .clip(tip).background(if (latest) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.secondary))
                    }
                    Text(day.date.format(dayShort), fontWeight = if (latest) FontWeight.Bold else FontWeight.Normal,
                        style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

@Composable
private fun Statistics(s: Snapshot) {
    ScreenHeader("Statistics", "Your last seven days of scrolling")
    val first = s.week.first().date.format(dayFormat)
    ActivityChart(s, "$first – ${s.date.format(dayFormat)}")
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Metric("Reels in 7 days", s.weeklyTotal.toString(), Modifier.weight(1f))
        Metric("Daily average", String.format(Locale.getDefault(), "%.1f", s.weeklyTotal / 7.0), Modifier.weight(1f))
    }
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Metric("Estimated time", duration(s.estimate(s.weeklyTotal)), Modifier.weight(1f))
        Metric("Most active day", s.mostActive?.date?.format(dayFormat) ?: "No activity", Modifier.weight(1f))
    }
    Text("Estimated time uses ${s.preferences.seconds} seconds per reel. Change this in Settings.",
        modifier = Modifier.padding(horizontal = 4.dp), style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun SettingsScreen(
    s: Snapshot, overlay: OverlayState, allowed: Boolean, grant: () -> Unit, show: () -> Unit,
    hide: () -> Unit, stop: () -> Unit, update: ((Preferences) -> Preferences) -> Unit,
    reset: () -> Unit, clear: () -> Unit
) {
    var confirm by rememberSaveable { mutableStateOf<String?>(null) }
    var number by rememberSaveable { mutableStateOf<String?>(null) }
    ScreenHeader("Settings", "Make the monster yours")
    OverlayPanel(overlay, allowed, grant, show, hide, stop)
    SurfacePanel {
        Text("Counting", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        SettingValue("Daily reel limit", reelLabel(s.preferences.limit.toLong())) { number = "limit" }
        SettingValue("Average reel duration", "${s.preferences.seconds} sec") { number = "duration" }
        Toggle("Funny milestone messages", s.preferences.messages) { value -> update { it.copy(messages = value) } }
        Toggle("Vibration feedback", s.preferences.vibration) { value -> update { it.copy(vibration = value) } }
    }
    SurfacePanel {
        Text("Appearance", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Choice("Bubble size", BubbleSize.entries, s.preferences.bubble, BubbleSize::label) { value ->
            update { it.copy(bubble = value) }
        }
        Choice("Theme", ThemeMode.entries, s.preferences.theme, ThemeMode::label) { value ->
            update { it.copy(theme = value) }
        }
    }
    SurfacePanel {
        Text("Local data", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        TextButton(onClick = { confirm = "today" }) { Text("Reset today's count") }
        TextButton(onClick = { confirm = "all" }) { Text("Clear all statistics", color = MaterialTheme.colorScheme.error) }
    }
    confirm?.let { target ->
        val todayOnly = target == "today"
        AlertDialog(onDismissRequest = { confirm = null },
            title = { Text(if (todayOnly) "Reset today’s count?" else "Clear all statistics?") },
            text = { Text(if (todayOnly) "This removes today’s reel count." else "This deletes your entire reel history.") },
            confirmButton = {
                TextButton(onClick = {
                    if (todayOnly) reset() else clear()
                    confirm = null
                }) { Text(if (todayOnly) "Reset" else "Clear statistics") }
            }, dismissButton = { TextButton(onClick = { confirm = null }) { Text("Cancel") } })
    }
    number?.let { field ->
        val limit = field == "limit"
        NumberDialog(if (limit) "Daily reel limit" else "Average reel duration",
            if (limit) s.preferences.limit else s.preferences.seconds, if (limit) 9999 else 3600,
            if (limit) "Reels per day" else "Seconds per reel", { number = null }) { value ->
            update { if (limit) it.copy(limit = value) else it.copy(seconds = value) }
            number = null
        }
    }
}

@Composable
private fun OverlayPanel(
    overlay: OverlayState, allowed: Boolean, grant: () -> Unit, show: () -> Unit,
    hide: () -> Unit, stop: () -> Unit
) {
    SurfacePanel {
        Text("Floating monster", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Text("Allow display over other apps so you can tap the monster while watching Reels or Shorts.")
        Text(if (allowed) "Overlay permission granted" else "Overlay permission required",
            color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
        if (!allowed) {
            Button(onClick = grant, modifier = Modifier.fillMaxWidth()) { Text("Grant overlay permission") }
            Text("You can also open Android Settings, search for “Display over other apps”, and allow ReelMonster.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (overlay != OverlayState.VISIBLE) {
            FilledTonalButton(onClick = show, enabled = allowed, modifier = Modifier.fillMaxWidth()) {
                Text(if (overlay == OverlayState.HIDDEN) "Show monster" else "Enable monster")
            }
        }
        if (overlay != OverlayState.OFF) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (overlay == OverlayState.VISIBLE) OutlinedButton(onClick = hide) { Text("Hide") }
                TextButton(onClick = stop) { Text("Disable monster") }
            }
        }
        Text("Tap to count, drag to move, or hold the monster for hide and stop controls.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun SettingValue(label: String, value: String, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        TextButton(onClick = onClick) { Text(value) }
    }
}

@Composable
private fun Toggle(label: String, checked: Boolean, toggle: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        Switch(checked = checked, onCheckedChange = toggle,
            modifier = Modifier.semantics { contentDescription = label })
    }
}

@Composable
private fun <T> Choice(label: String, items: List<T>, selected: T, name: (T) -> String, choose: (T) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        SettingValue(label, name(selected)) { expanded = true }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false },
            modifier = Modifier.align(Alignment.TopEnd)) {
            items.forEach { item ->
                DropdownMenuItem(text = { Text(name(item)) }, onClick = { choose(item); expanded = false })
            }
        }
    }
}

@Composable
private fun NumberDialog(title: String, initial: Int, max: Int, label: String, dismiss: () -> Unit, save: (Int) -> Unit) {
    var input by rememberSaveable { mutableStateOf(initial.toString()) }
    val valid = input.toIntOrNull()?.takeIf { it in 1..max }
    AlertDialog(onDismissRequest = dismiss, title = { Text(title) }, text = {
        OutlinedTextField(value = input, onValueChange = { input = it.filter(Char::isDigit).take(5) },
            label = { Text(label) }, singleLine = true, isError = valid == null,
            supportingText = { Text("Enter a number from 1 to $max") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
    }, confirmButton = { TextButton(enabled = valid != null, onClick = { valid?.let(save) }) { Text("Save") } },
        dismissButton = { TextButton(onClick = dismiss) { Text("Cancel") } })
}
