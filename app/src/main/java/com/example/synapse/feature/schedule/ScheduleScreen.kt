package com.example.synapse.feature.schedule

import com.example.synapse.ui.NoticeSnackbarHost
import com.example.synapse.ui.DiscoveryBadge
import com.example.synapse.ui.navigation.ScreenHeader
import com.example.synapse.ui.theme.synapseColor
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.synapse.feature.discovery.DiscoveryTimeLabel
import com.example.synapse.ui.rememberDeviceDateTime
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

private val Accent = Color(0xFF5B6BD6)
private val Ink: Color
    @Composable get() = synapseColor(Color(0xFF1F2433), Color(0xFFF0F1FA))
private val Muted: Color
    @Composable get() = synapseColor(Color(0xFF656B80), Color(0xFFB6BDD3))
private val Lavender: Color
    @Composable get() = synapseColor(Color(0xFFEEF0FF), Color(0xFF282D4B))
private val Outline: Color
    @Composable get() = synapseColor(Color(0xFFE6E9F6), Color(0xFF373C55))
private val DateLabel = DateTimeFormatter.ofPattern("M월 d일 EEEE", Locale.KOREAN)

@Composable
internal fun ScheduleScreen(
    bottomBar: @Composable () -> Unit,
    entries: List<ScheduleEntry>,
    focusEpochDay: Long?,
    onFocusHandled: () -> Unit,
    onBack: () -> Unit,
    onOpenSchedule: (String) -> Unit,
    onAddSchedule: (LocalDate) -> Unit,
    snackbarHostState: SnackbarHostState,
) {
    val now = rememberDeviceDateTime()
    val today = now.toLocalDate()
    var showList by rememberSaveable { mutableStateOf(false) }
    // With no explicit selection, the calendar follows the device date.
    var selectedEpochDay by rememberSaveable { mutableStateOf<Long?>(null) }
    var datePickerStart by rememberSaveable { mutableStateOf<Long?>(null) }
    LaunchedEffect(focusEpochDay) {
        if (focusEpochDay != null) {
            selectedEpochDay = focusEpochDay
            showList = false
            onFocusHandled()
        }
    }
    val selectedDate = selectedEpochDay?.let(LocalDate::ofEpochDay) ?: today
    val month = YearMonth.from(selectedDate)
    val calendarDay = remember(entries, selectedDate) { scheduleCalendarDay(entries, selectedDate) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            ScreenHeader("일정", onBack, action = {
                IconButton(
                    onClick = { onAddSchedule(selectedDate) },
                    colors = IconButtonDefaults.iconButtonColors(containerColor = Lavender, contentColor = Accent),
                    modifier = Modifier.semantics { contentDescription = "일정 추가" },
                ) {
                    Text("+", fontSize = 24.sp, fontWeight = FontWeight.Medium)
                }
            })
        },
        bottomBar = {
            Column {
                NoticeSnackbarHost(snackbarHostState)
                bottomBar()
            }
        },
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp).padding(top = 24.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            Row(
                Modifier.width(192.dp).background(Lavender, CircleShape).padding(4.dp),
            ) {
                listOf("캘린더", "목록").forEachIndexed { index, label ->
                    val active = showList == (index == 1)
                    Surface(
                        onClick = { showList = index == 1 },
                        modifier = Modifier.weight(1f).height(32.dp).semantics { selected = active },
                        color = if (active) Accent else Color.Transparent,
                        shape = CircleShape,
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(label, color = if (active) Color.White else Muted, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
            if (showList) {
                val upcoming = remember(entries, now) { upcomingSchedules(entries, now) }
                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    Text("다가오는 일정", color = Ink, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    if (upcoming.isEmpty()) Text("다가오는 일정이 없어요.", color = Muted, fontSize = 13.sp)
                    upcoming.groupBy { it.event.date }.forEach { (date, items) ->
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            val suffix = if (date == today) " · 오늘" else ""
                            Text("${date.monthValue}월 ${date.dayOfMonth}일$suffix", color = Muted, fontSize = 12.sp)
                            items.forEach { entry -> ScheduleCard(entry) { onOpenSchedule(entry.id) } }
                        }
                    }
                }
            } else {
                MonthCalendar(
                    month = month,
                    selectedDay = selectedDate.dayOfMonth,
                    markedDays = calendarDay.markedDays,
                    onSelectDay = { selectedEpochDay = month.atDay(it).toEpochDay() },
                    onAddSchedule = onAddSchedule,
                    onChangeMonth = { selectedEpochDay = month.plusMonths(it).atDay(1).toEpochDay() },
                    todayDay = today.dayOfMonth.takeIf { YearMonth.from(today) == month },
                    onToday = { selectedEpochDay = null },
                    datePickerExpanded = datePickerStart != null,
                    onOpenDatePicker = { datePickerStart = selectedDate.toEpochDay() },
                )
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    val suffix = if (selectedDate == today) " · 오늘" else ""
                    Text(selectedDate.format(DateLabel) + suffix, color = Ink, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    val items = calendarDay.entries
                    if (items.isEmpty()) Text("등록된 일정이 없어요.", color = Muted, fontSize = 13.sp)
                    items.forEach { entry -> ScheduleCard(entry) { onOpenSchedule(entry.id) } }
                }
            }
        }
    }
    datePickerStart?.let { epochDay ->
        CalendarDatePickerSheet(
            initialDate = LocalDate.ofEpochDay(epochDay),
            onDismiss = { datePickerStart = null },
            onConfirm = { date ->
                selectedEpochDay = date.toEpochDay()
                datePickerStart = null
            },
        )
    }
}

@Composable
internal fun MonthCalendar(
    month: YearMonth,
    selectedDay: Int?,
    markedDays: Set<Int>,
    onSelectDay: (Int) -> Unit,
    onChangeMonth: (Long) -> Unit,
    todayDay: Int? = null,
    onToday: (() -> Unit)? = null,
    datePickerExpanded: Boolean = false,
    onOpenDatePicker: (() -> Unit)? = null,
    onAddSchedule: ((LocalDate) -> Unit)? = null,
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            val monthTitle = "${month.year}년 ${month.monthValue}월"
            if (onOpenDatePicker == null) {
                Text(monthTitle, Modifier.weight(1f), color = Ink, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            } else {
                Row(
                    Modifier.weight(1f).heightIn(min = 48.dp)
                        .semantics { stateDescription = if (datePickerExpanded) "날짜 선택 열림" else "날짜 선택 닫힘" }
                        .clickable(role = Role.Button, onClickLabel = "날짜 선택", onClick = onOpenDatePicker),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(monthTitle, Modifier.weight(1f, fill = false), color = Ink,
                        fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    val arrowColor = Muted
                    Canvas(Modifier.size(14.dp).rotate(if (datePickerExpanded) 180f else 0f)) {
                        val point = Offset(size.width * .5f, size.height * .65f)
                        val stroke = 1.5.dp.toPx()
                        drawLine(arrowColor, Offset(size.width * .24f, size.height * .38f), point, stroke, StrokeCap.Round)
                        drawLine(arrowColor, point, Offset(size.width * .76f, size.height * .38f), stroke, StrokeCap.Round)
                    }
                }
            }
            if (onToday != null) {
                TextButton(onClick = onToday) {
                    Text("오늘", color = Accent, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
            }
            IconButton(onClick = { onChangeMonth(-1) }, modifier = Modifier.size(36.dp)) {
                Text("‹", Modifier.semantics { contentDescription = "이전 달" }, color = Muted, fontSize = 24.sp)
            }
            IconButton(onClick = { onChangeMonth(1) }, modifier = Modifier.size(36.dp)) {
                Text("›", Modifier.semantics { contentDescription = "다음 달" }, color = Muted, fontSize = 24.sp)
            }
        }
        Row(Modifier.fillMaxWidth()) {
            listOf("일", "월", "화", "수", "목", "금", "토").forEach { weekday ->
                Box(Modifier.weight(1f).height(24.dp), contentAlignment = Alignment.Center) {
                    Text(weekday, color = Muted, fontSize = 11.sp)
                }
            }
        }
        val weeks = remember(month) { calendarWeeks(month) }
        key(month) {
            weeks.forEach { week ->
                Row(Modifier.fillMaxWidth()) {
                    week.forEach { date ->
                        Box(Modifier.weight(1f).height(42.dp), contentAlignment = Alignment.Center) {
                            if (date != null) {
                                val day = date.dayOfMonth
                                val active = day == selectedDay
                                val isToday = day == todayDay
                                val interactionSource = remember { MutableInteractionSource() }
                                val selectDay = { onSelectDay(day) }
                                val touch = if (onAddSchedule == null) {
                                    Modifier.clickable(
                                        interactionSource = interactionSource,
                                        indication = null,
                                        role = Role.Button,
                                        onClick = selectDay,
                                    )
                                } else {
                                    val addForDate = { onAddSchedule(date) }
                                    Modifier.combinedClickable(
                                        interactionSource = interactionSource,
                                        indication = null,
                                        role = Role.Button,
                                        onLongClickLabel = "이 날짜에 일정 추가",
                                        onLongClick = addForDate,
                                        onDoubleClick = addForDate,
                                        hapticFeedbackEnabled = true,
                                        onClick = selectDay,
                                    )
                                }
                                Column(
                                    Modifier.fillMaxSize().semantics {
                                        selected = active
                                        if (isToday) contentDescription = "${day}일, 오늘"
                                    }.then(touch),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                ) {
                                    Box(
                                        Modifier.size(34.dp)
                                            .background(if (active) Accent else Color.Transparent, CircleShape)
                                            .then(if (isToday && !active) Modifier.border(1.dp, Accent, CircleShape) else Modifier),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(day.toString(), color = if (active) Color.White else Ink, fontSize = 14.sp)
                                    }
                                    if (day in markedDays) Spacer(Modifier.size(4.dp).background(Accent, CircleShape))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

internal fun calendarWeeks(month: YearMonth): List<List<LocalDate?>> {
    val offset = month.atDay(1).dayOfWeek.value % 7
    val daysInMonth = month.lengthOfMonth()
    val weekCount = (offset + daysInMonth + 6) / 7
    return List(weekCount) { week ->
        List(7) { column ->
            val day = week * 7 + column - offset + 1
            if (day in 1..daysInMonth) month.atDay(day) else null
        }
    }
}

@Composable
private fun ScheduleCard(item: ScheduleEntry, onClick: () -> Unit) {
    val modifier = Modifier.clickable(role = Role.Button, onClick = onClick)
    Surface(modifier = modifier, color = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(16.dp), border = BorderStroke(1.dp, Outline)) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Spacer(Modifier.width(4.dp).height(36.dp).background(Accent, CircleShape))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(item.event.title, color = Ink, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                val subtitle = listOf(item.event.time.format(DiscoveryTimeLabel), item.event.place)
                    .filter { it.isNotBlank() }.joinToString(" · ")
                Text(subtitle, color = Muted, fontSize = 12.sp)
            }
            val source = item.displaySource
            if (source == "AI 발견") {
                DiscoveryBadge(source, Modifier.widthIn(max = 116.dp))
            } else if (source != null) {
                val isSms = source == "SMS"
                val badge = if (isSms) {
                    Modifier.background(synapseColor(Color(0xFFE4F5F1), Color(0xFF193B36)), CircleShape)
                } else {
                    Modifier.background(Brush.linearGradient(listOf(Lavender, Accent)), CircleShape)
                }
                Text(
                    source,
                    badge.padding(horizontal = 10.dp, vertical = 3.dp),
                    color = if (isSms) synapseColor(Color(0xFF2E9E8A), Color(0xFF63C8B6)) else Color.White,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}
