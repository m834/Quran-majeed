package app.quranmajeed.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.quranmajeed.data.DayStats
import app.quranmajeed.data.DailyGoal
import app.quranmajeed.data.GoalUnit
import app.quranmajeed.data.KhatmProgress
import app.quranmajeed.data.QuranRepository
import app.quranmajeed.data.ReadingSummary
import app.quranmajeed.ui.LocalApp
import app.quranmajeed.ui.components.AppIcons
import app.quranmajeed.ui.components.IconAction
import app.quranmajeed.ui.components.Pill
import app.quranmajeed.ui.components.StarPattern
import app.quranmajeed.ui.theme.Palette
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.TextStyle
import java.time.temporal.TemporalAdjusters
import java.util.Locale
import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimeInput
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.mutableStateOf
import app.quranmajeed.reminders.ReminderSettings
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/** Ring that fills as today's goal is reached. */
@Composable
fun GoalRing(progress: Float, size: Dp, stroke: Dp, modifier: Modifier = Modifier, content: @Composable () -> Unit = {}) {
    val accent = Palette.Emerald
    val track = Palette.Line
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.matchParentSize()) {
            val w = stroke.toPx()
            val box = Size(this.size.width - w, this.size.height - w)
            drawArc(track, 0f, 360f, false, Offset(w / 2, w / 2), box, style = Stroke(w))
            if (progress > 0f) drawArc(accent, -90f, 360f * progress, false, Offset(w / 2, w / 2), box, style = Stroke(w, cap = StrokeCap.Round))
        }
        content()
    }
}

private fun goalText(s: ReadingSummary): String {
    val done = s.today.amount(s.goal.unit)
    val unit = s.goal.unit.label.lowercase()
    return if (s.goalMet) "Goal met today. Masha'Allah." else "${s.goal.amount - done} $unit to go"
}

/** The home screen's daily card: goal ring, streak and the khatm portion. */
@Composable
fun TodayCard(onOpen: () -> Unit, modifier: Modifier = Modifier) {
    val app = LocalApp.current
    val s by app.reading.summary.collectAsState()
    val shape = RoundedCornerShape(22.dp)
    Column(
        modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Palette.Page)
            .border(1.dp, Palette.Line, shape)
            .clickable(role = Role.Button, onClickLabel = "Open your reading progress", onClick = onOpen)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            GoalRing(s.goalProgress, 64.dp, 7.dp) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("${s.today.amount(s.goal.unit)}", fontSize = 18.sp, fontWeight = FontWeight.Bold, lineHeight = 18.sp)
                    Text("of ${s.goal.amount}", fontSize = 10.sp, color = Palette.Muted, lineHeight = 11.sp)
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("Today's goal · ${s.goal.amount} ${s.goal.unit.label.lowercase()}", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Text(goalText(s), fontSize = 13.sp, color = if (s.goalMet) Palette.Emerald else Palette.Muted)
            }
            StreakBadge(s.streak)
        }
        s.khatm?.takeIf { !it.done }?.let { k -> KhatmLine(k) }
    }
}

@Composable
private fun StreakBadge(days: Int) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(40.dp).clip(CircleShape).background(Color(0xFFF3E7C9)), contentAlignment = Alignment.Center) {
            Icon(AppIcons.Flame, null, tint = Color(0xFFB0661A), modifier = Modifier.size(22.dp))
        }
        Text(if (days == 1) "1 day" else "$days days", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = Palette.InkSoft)
    }
}

@Composable
private fun KhatmLine(k: KhatmProgress) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row {
            Text("Khatm · day ${k.dayNumber} of ${k.plan.days}", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            Text("${k.pagesRead} of ${QuranRepository.PAGE_COUNT} pages", fontSize = 12.sp, color = Palette.Muted)
        }
        Bar(k.fraction)
        val left = (k.todayTarget - k.readToday).coerceAtLeast(0)
        Text(
            if (left == 0) "Today's portion is done." else "Today: $left more pages, from page ${k.nextPage}",
            fontSize = 12.sp, color = Palette.Muted,
        )
    }
}

@Composable
private fun Bar(fraction: Float) {
    Box(Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)).background(Palette.Line)) {
        Box(Modifier.fillMaxWidth(fraction.coerceIn(0f, 1f)).height(6.dp).clip(RoundedCornerShape(3.dp)).background(Palette.Emerald))
    }
}

/** Full progress: today's goal and its setting, streaks, a calendar of reading days and the khatm plan. */
@Composable
fun ProgressScreen(onBack: () -> Unit, onOpenPage: (Int) -> Unit, today: LocalDate = LocalDate.now()) {
    val app = LocalApp.current
    val s by app.reading.summary.collectAsState()
    Box(Modifier.fillMaxSize().background(Palette.Paper)) {
        StarPattern(Modifier.fillMaxWidth().height(260.dp))
        Column(
            Modifier.fillMaxSize().statusBarsPadding().verticalScroll(rememberScrollState())
                .padding(start = 20.dp, end = 20.dp, bottom = 40.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(Modifier.padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                IconAction(AppIcons.Back, "Back", onBack, Modifier.padding(end = 4.dp))
                Text("Your reading", fontSize = 24.sp, fontWeight = FontWeight.Bold)
            }
            Card {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                    GoalRing(s.goalProgress, 104.dp, 10.dp) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("${s.today.amount(s.goal.unit)}", fontSize = 28.sp, fontWeight = FontWeight.Bold, lineHeight = 28.sp)
                            Text("of ${s.goal.amount} ${s.goal.unit.short}", fontSize = 11.sp, color = Palette.Muted)
                        }
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Today", fontSize = 13.sp, color = Palette.Muted)
                        Text(goalText(s), fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                        Text("${s.today.minutes} min · ${s.today.pages} pages · ${s.today.ayahs} ayahs", fontSize = 12.sp, color = Palette.Muted)
                    }
                }
                GoalEditor(s.goal) { app.reading.setGoal(it) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                val week = (0L..6L).sumOf { s.days[today.minusDays(it)]?.minutes ?: 0 }
                Stat("Streak", if (s.streak == 1) "1 day" else "${s.streak} days", Modifier.weight(1f))
                Stat("Best", if (s.bestStreak == 1) "1 day" else "${s.bestStreak} days", Modifier.weight(1f))
                Stat("Last 7 days", "$week min", Modifier.weight(1f))
            }
            Card {
                Text("Reading days", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Heatmap(s.days, today, s.goal)
            }
            RemindersCard()
            Card {
                Text("Khatm plan", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                val k = s.khatm
                if (k != null) {
                    KhatmLine(k)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Pill(if (k.done) "Khatm complete" else "Continue from page ${k.nextPage}", true, { if (!k.done) onOpenPage(k.nextPage) })
                        Pill("End plan", false, { app.reading.stopKhatm() })
                    }
                } else {
                    Text("Finish the whole Quran in a set number of days. Each day shows the pages left for today.", fontSize = 13.sp, color = Palette.Muted)
                    var days by remember { mutableIntStateOf(30) }
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(7, 15, 30, 60, 90).forEach { d -> Pill("$d days", days == d, { days = d }) }
                    }
                    Text("About ${(QuranRepository.PAGE_COUNT + days - 1) / days} pages a day", fontSize = 12.sp, color = Palette.Muted)
                    Pill("Start plan", true, { app.reading.startKhatm(days) })
                }
            }
        }
    }
}

@Composable
private fun Card(content: @Composable () -> Unit) {
    val shape = RoundedCornerShape(22.dp)
    Column(
        Modifier.fillMaxWidth().clip(shape).background(Palette.Page).border(1.dp, Palette.Line, shape).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) { content() }
}

@Composable
private fun Stat(label: String, value: String, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(18.dp)
    Column(modifier.clip(shape).background(Palette.Page).border(1.dp, Palette.Line, shape).padding(12.dp)) {
        Text(label, fontSize = 12.sp, color = Palette.Muted)
        Text(value, fontSize = 17.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun GoalEditor(goal: DailyGoal, onChange: (DailyGoal) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Daily goal", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Palette.Muted)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            GoalUnit.entries.forEach { u ->
                Pill(u.label, goal.unit == u, {
                    if (u != goal.unit) onChange(DailyGoal(u, u.presets[u.presets.size / 2 - 1]))
                })
            }
        }
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            goal.unit.presets.forEach { n -> Pill("$n", goal.amount == n, { onChange(goal.copy(amount = n)) }) }
        }
    }
}

/** Last 17 weeks, a column per week, shaded by how much of the goal each day reached. */
@Composable
private fun Heatmap(days: Map<LocalDate, DayStats>, today: LocalDate, goal: DailyGoal) {
    val weeks = 17
    val firstMonday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).minusWeeks((weeks - 1).toLong())
    val readCount = (0 until weeks * 7).count { days[firstMonday.plusDays(it.toLong())]?.read == true }
    Row(
        Modifier.fillMaxWidth().semantics { contentDescription = "Read on $readCount of the last ${weeks * 7} days" },
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            listOf("M", "", "W", "", "F", "", "S").forEach { Text(it, Modifier.height(14.dp).width(12.dp), fontSize = 9.sp, color = Palette.Muted, lineHeight = 14.sp) }
        }
        for (w in 0 until weeks) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                for (d in 0 until 7) {
                    val date = firstMonday.plusWeeks(w.toLong()).plusDays(d.toLong())
                    val stats = days[date]
                    val level = when {
                        date.isAfter(today) -> -1f
                        stats == null || !stats.read -> 0f
                        else -> (stats.amount(goal.unit) / goal.amount.toFloat()).coerceIn(0.25f, 1f)
                    }
                    Box(
                        Modifier.fillMaxWidth().height(14.dp).clip(RoundedCornerShape(3.dp)).background(
                            when {
                                level < 0f -> Color.Transparent
                                level == 0f -> Palette.Line.copy(alpha = 0.6f)
                                else -> Palette.Emerald.copy(alpha = 0.25f + 0.75f * level)
                            },
                        ),
                    )
                }
            }
        }
    }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        val from = firstMonday.month.getDisplayName(TextStyle.SHORT, Locale.getDefault())
        Text("Since $from ${firstMonday.dayOfMonth}", fontSize = 11.sp, color = Palette.Muted, modifier = Modifier.weight(1f))
        Text("Less", fontSize = 11.sp, color = Palette.Muted)
        listOf(0.25f, 0.5f, 0.75f, 1f).forEach { Box(Modifier.size(10.dp).clip(RoundedCornerShape(2.dp)).background(Palette.Emerald.copy(alpha = 0.25f + 0.75f * it))) }
        Text("Goal met", fontSize = 11.sp, color = Palette.Muted)
        Spacer(Modifier.width(1.dp))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
/** Daily, streak and Friday Al-Kahf reminders. Asks for notification permission the first time one is turned on. */
@Composable
private fun RemindersCard() {
    val app = LocalApp.current
    val r by app.reminders.settings.collectAsState()
    var pending by remember { mutableStateOf<((ReminderSettings) -> ReminderSettings)?>(null) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        pending?.let { if (granted) app.reminders.update(it) }
        pending = null
    }
    fun turn(change: (ReminderSettings) -> ReminderSettings, on: Boolean) {
        if (on && !app.reminders.canNotify() && Build.VERSION.SDK_INT >= 33) {
            pending = change
            permission.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            app.reminders.update(change)
        }
    }
    var pickTime by remember { mutableStateOf(false) }
    Card {
        Text("Reminders", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
        val time = LocalTime.of(r.dailyMinutes / 60, r.dailyMinutes % 60).format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT))
        ReminderRow("Daily reading", "At $time, unless today's goal is met", r.daily, { on -> turn({ it.copy(daily = on) }, on) }) {
            if (r.daily) Pill("Change time", false, { pickTime = true })
        }
        ReminderRow("Keep my streak", "At 9:30 pm if you haven't read today", r.streak, { on -> turn({ it.copy(streak = on) }, on) })
        ReminderRow("Friday Al-Kahf", "Friday at 10 am", r.kahf, { on -> turn({ it.copy(kahf = on) }, on) })
    }
    if (pickTime) {
        val state = rememberTimePickerState(r.dailyMinutes / 60, r.dailyMinutes % 60)
        AlertDialog(
            onDismissRequest = { pickTime = false },
            confirmButton = {
                TextButton({ app.reminders.update { it.copy(dailyMinutes = state.hour * 60 + state.minute) }; pickTime = false }) { Text("Save") }
            },
            dismissButton = { TextButton({ pickTime = false }) { Text("Cancel") } },
            title = { Text("Daily reminder time") },
            text = { TimeInput(state) },
            containerColor = Palette.Page,
        )
    }
}

@Composable
private fun ReminderRow(title: String, subtitle: String, on: Boolean, onChange: (Boolean) -> Unit, extra: @Composable () -> Unit = {}) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                Text(subtitle, fontSize = 12.sp, color = Palette.Muted)
            }
            Switch(
                on, onChange,
                colors = SwitchDefaults.colors(checkedTrackColor = Palette.Emerald, uncheckedTrackColor = Palette.Line, uncheckedBorderColor = Palette.Border),
            )
        }
        extra()
    }
}
