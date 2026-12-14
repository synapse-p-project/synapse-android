package com.example.synapse.feature.task

import com.example.synapse.feature.category.*
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import kotlinx.coroutines.launch
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.synapse.feature.discovery.*
import com.example.synapse.feature.schedule.ScheduleActionButton
import com.example.synapse.feature.schedule.ScheduleModeSwitch
import com.example.synapse.feature.schedule.ScheduleDateDialog
import com.example.synapse.feature.schedule.ScheduleTimeDialog
import com.example.synapse.feature.schedule.rememberDiscardableBack
import com.example.synapse.feature.today.LineIcon
import com.example.synapse.ui.DiscoveryBadge
import com.example.synapse.ui.NoticeSnackbarHost
import com.example.synapse.ui.navigation.ScreenHeader
import com.example.synapse.ui.rememberDeviceDateTime
import com.example.synapse.ui.theme.synapseColor
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

internal val TaskMint = Color(0xFF459B83)
private val TaskPrimary = Color(0xFF5B6BD6)
private val TaskOutline @Composable get() = synapseColor(Color(0xFFE6E9F6), Color(0xFF373C55))
private val TaskMuted @Composable get() = MaterialTheme.colorScheme.onSurfaceVariant
private val TaskDateFormat = DateTimeFormatter.ofPattern("yyyy년 M월 d일")

@Composable
internal fun TaskTypeBadge(isTask: Boolean = true) {
    val tint = if (isTask) synapseColor(TaskMint, Color(0xFF8FDBC4)) else MaterialTheme.colorScheme.primary
    val background = if (isTask) synapseColor(Color(0xFFE3F4ED), Color(0xFF203C34))
        else synapseColor(Color(0xFFEBEDFC), Color(0xFF282D4B))
    Row(Modifier.background(background, CircleShape).padding(horizontal = 8.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
        LineIcon(if (isTask) "checklist" else "calendar", tint, Modifier.size(12.dp))
        Text(if (isTask) "할 일" else "일정", color = tint, fontSize = 11.sp)
    }
}

@Composable
private fun TaskCheck(completed: Boolean, onClick: () -> Unit) {
    val label = if (completed) "완료 취소" else "완료하기"
    val emptyOutline = synapseColor(Color(0xFFBFC5DD), Color(0xFF8993B7))
    IconButton(onClick, Modifier.size(48.dp).semantics { contentDescription = label }) {
        Box(Modifier.size(25.dp)
            .background(if (completed) TaskPrimary else Color.Transparent, CircleShape)
            .border(1.5.dp, if (completed) TaskPrimary else emptyOutline, CircleShape),
            contentAlignment = Alignment.Center) {
            if (completed) Canvas(Modifier.size(14.dp)) {
                val middle = Offset(size.width * .42f, size.height * .72f)
                drawLine(Color.White, Offset(size.width * .12f, size.height * .48f), middle, 2.dp.toPx(), StrokeCap.Round)
                drawLine(Color.White, middle, Offset(size.width * .89f, size.height * .24f), 2.dp.toPx(), StrokeCap.Round)
            }
        }
    }
}

private fun TaskEntry.dateLabel(today: LocalDate) = listOfNotNull(
    if (date == today) "오늘" else date.format(TaskDateFormat),
    if (completed) "완료" else time?.format(DiscoveryTimeLabel) ?: "시간 미정",
).joinToString(" · ")

@Composable
internal fun TaskCard(task: TaskEntry, now: java.time.LocalDateTime, onOpen: () -> Unit, onToggle: () -> Unit,
    showType: Boolean = false) {
    Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, TaskOutline)) {
        Row(Modifier.fillMaxWidth().padding(start = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            TaskCheck(task.completed, onToggle)
            Row(Modifier.weight(1f).clickable(onClick = onOpen).heightIn(min = 64.dp)
                .padding(vertical = 12.dp, horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text(task.title, fontSize = 15.sp, fontWeight = FontWeight.SemiBold,
                        color = if (task.completed) TaskMuted else MaterialTheme.colorScheme.onSurface,
                        textDecoration = if (task.completed) TextDecoration.LineThrough else TextDecoration.None)
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                        LineIcon("calendar", TaskMuted, Modifier.size(13.dp))
                        Text(task.dateLabel(now.toLocalDate()), color = TaskMuted, fontSize = 12.sp)
                    }
                    if (task.overdue(now.toLocalDate(), now.toLocalTime())) {
                        Text("기한 지남", color = MaterialTheme.colorScheme.error, fontSize = 11.sp)
                    }
                    if (showType) TaskTypeBadge()
                    if (task.source != null) DiscoveryBadge("AI 발견")
                }
                CategoryLabel(task.categoryId)
                LineIcon("chevron", TaskMuted, Modifier.padding(horizontal = 4.dp).size(15.dp))
            }
        }
    }
}

internal fun TaskProgress.summaryText(): String = when {
    total == 0 -> "오늘 등록된 할 일이 없어요."
    remaining == 0 -> "오늘의 할 일을 모두 완료했어요!"
    else -> "아직 ${remaining}개의 할 일이 남았어요."
}

@Composable
private fun ProgressCard(progress: TaskProgress) {
    Surface(color = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, TaskOutline)) {
        BoxWithConstraints(Modifier.fillMaxWidth().padding(16.dp)) {
            val stack = maxWidth < 235.dp || androidx.compose.ui.platform.LocalDensity.current.fontScale > 1.35f
            val track = synapseColor(Color(0xFFE3E5F0), Color(0xFF414762))
            val ring: @Composable () -> Unit = {
                Box(Modifier.sizeIn(minWidth = 100.dp, minHeight = 100.dp).semantics {
                    progressBarRangeInfo = ProgressBarRangeInfo(progress.percent.toFloat(), 0f..100f)
                }, contentAlignment = Alignment.Center) {
                    Canvas(Modifier.matchParentSize()) {
                        val diameter = size.minDimension - 8.dp.toPx()
                        val style = Stroke(8.dp.toPx(), cap = StrokeCap.Round)
                        drawCircle(track, diameter / 2, style = style)
                        if (progress.total > 0 && progress.completed == progress.total) {
                            drawCircle(TaskPrimary, diameter / 2, style = style)
                        } else if (progress.completed > 0) {
                            drawArc(TaskPrimary, -90f, 360f * progress.completed / progress.total, false,
                                topLeft = Offset((size.width - diameter) / 2, (size.height - diameter) / 2),
                                size = Size(diameter, diameter), style = style)
                        }
                    }
                    Column(Modifier.padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("${progress.completed} / ${progress.total}", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        Text("완료", fontSize = 11.sp, color = TaskMuted)
                    }
                }
            }
            val summary: @Composable () -> Unit = {
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text("오늘의 진행 상황", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    Text("${progress.completed}개 완료 · ${progress.remaining}개 남음", fontSize = 14.sp)
                    Text(if (progress.total == 0) "오늘 등록된 할 일이 없어요."
                        else "총 ${progress.total}개 중 ${progress.percent}%를 완료했어요.", color = TaskMuted, fontSize = 12.sp)
                }
            }
            if (stack) Column(verticalArrangement = Arrangement.spacedBy(12.dp)) { ring(); summary() }
            else Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                ring()
                Box(Modifier.weight(1f)) { summary() }
            }
        }
    }
}

private enum class TaskFilter(val label: String) { All("전체"), Pending("미완료"), Complete("완료") }

@Composable
internal fun TaskListScreen(tasks: List<TaskEntry>, snackbar: SnackbarHostState, bottomBar: @Composable () -> Unit,
    onCategories: () -> Unit, onBack: () -> Unit, onAdd: () -> Unit, onTrash: () -> Unit, onOpen: (String) -> Unit, onToggle: (String) -> Unit) {
    val now = rememberDeviceDateTime()
    var filter by rememberSaveable { mutableStateOf(TaskFilter.All) }
    var category by rememberCategoryFilter()
    val visible = remember(tasks, category) { tasksInCategory(tasks, category) }
    val pending = remember(visible) { pendingTasks(visible) }
    val completed = remember(visible) { completedTasks(visible) }
    Scaffold(topBar = {
        ScreenHeader("할 일", onBack, action = {
            IconButton(onAdd, Modifier.semantics { contentDescription = "할 일 추가" },
                colors = IconButtonDefaults.iconButtonColors(
                    containerColor = synapseColor(Color(0xFFEBEDFC), Color(0xFF282D4B)), contentColor = TaskPrimary)) {
                Text("+", fontSize = 24.sp)
            }
        })
    }, bottomBar = { Column { NoticeSnackbarHost(snackbar); bottomBar() } }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            ProgressCard(taskProgress(tasks, now.toLocalDate()))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween) {
                CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides 0.dp) {
                    ScheduleModeSwitch(
                        labels = TaskFilter.entries.map { it.label },
                        selectedIndex = filter.ordinal,
                        modifier = Modifier.weight(1f, fill = false).width(228.dp),
                        allowWrapping = true,
                    ) { filter = TaskFilter.entries[it] }
                }
                IconButton(onTrash, Modifier.size(48.dp).semantics { contentDescription = "휴지통" }) {
                    TrashIcon(MaterialTheme.colorScheme.primary, Modifier.size(20.dp))
                }
            }
            CategoryFilters(category, { category = it }, onCategories)
            val empty = filter == TaskFilter.All && pending.isEmpty() && completed.isEmpty()
            if (empty) {
                TaskEmptyState("등록된 할 일이 없어요.")
            }
            if (filter != TaskFilter.Complete) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("목록", fontWeight = FontWeight.Bold)
                    Text("마감일순", color = TaskMuted, fontSize = 12.sp)
                }
                if (pending.isEmpty() && !empty) TaskEmptyState("남은 할 일이 없어요.")
                pending.forEach { task -> TaskCard(task, now, { onOpen(task.id) }, { onToggle(task.id) }) }
            }
            if (filter != TaskFilter.Pending) {
                Text("완료", fontWeight = FontWeight.Bold)
                if (completed.isEmpty() && !empty) TaskEmptyState("완료한 할 일이 없어요.")
                completed.forEach { task -> TaskCard(task, now, { onOpen(task.id) }, { onToggle(task.id) }) }
            }
        }
    }
}

@Composable
private fun TaskEmptyState(title: String) {
    DiscoveryEmptyState(title) { LineIcon("checklist", TaskMint, Modifier.size(24.dp)) }
}

@Composable
internal fun TaskForm(initial: TaskInput, editing: Boolean, onBack: () -> Unit, onSave: suspend (TaskInput) -> Boolean) {
    val saveScope = rememberCoroutineScope()
    var writing by remember { mutableStateOf(false) }
    var title by rememberSaveable { mutableStateOf(initial.title) }
    var day by rememberSaveable { mutableStateOf(initial.date?.toEpochDay()) }
    var minute by rememberSaveable { mutableStateOf(initial.time?.toSecondOfDay()?.div(60)) }
    var memo by rememberSaveable { mutableStateOf(initial.memo) }
    var reminder by rememberSaveable { mutableStateOf(initial.reminder) }
    var picker by rememberSaveable { mutableStateOf<String?>(null) }
    var warning by rememberSaveable { mutableStateOf<String?>(null) }
    var saved by rememberSaveable { mutableStateOf(false) }
    val date = day?.let(LocalDate::ofEpochDay)
    val time = minute?.let { LocalTime.of(it / 60, it % 60) }
    var category by rememberSaveable { mutableStateOf(initial.categoryId) }
    val input = TaskInput(title, date, time, reminder, memo, category)
    val back = rememberDiscardableBack(input != initial && !saved, onBack)
    val focus = LocalFocusManager.current
    BackHandler(onBack = back)
    fun changeTime(value: LocalTime?) {
        minute = value?.toSecondOfDay()?.div(60)
        if (!reminder.supports(value)) {
            reminder = TaskReminder.None
            warning = "마감 시간 설정이 바뀌었어요. 알림 옵션을 다시 선택해 주세요."
        }
    }
    when (picker) {
        "date" -> ScheduleDateDialog(date ?: LocalDate.now(), onDismiss = { picker = null }) {
            day = it.toEpochDay()
            picker = null
        }
        "time" -> ScheduleTimeDialog(time ?: LocalTime.now(), { picker = null }) {
            changeTime(it)
            picker = null
        }
        "reminder" -> ReminderOptionsSheet(
            title = "알림 시간 설정",
            description = if (time != null) "할 일 마감 전에 알림을 받을 수 있어요."
                else "할 일 마감일에 맞춰 알림을 받을 수 있어요.",
            options = TaskReminder.entries.filter { it.supports(time) },
            option = reminder,
            optionLabel = TaskReminder::label,
            onDismiss = { picker = null },
        ) { confirmed ->
            reminder = confirmed
            warning = null
            picker = null
        }
    }
    DiscoveryPage(if (editing) "할 일 수정" else "할 일 등록", back, actions = {
        ScheduleActionButton("저장", enabled = input.valid && !saved, onClick = {
            if (!saved && !writing) {
                focus.clearFocus()
                writing = true
                saveScope.launch {
                    saved = onSave(input)
                    writing = false
                    if (!saved) warning = "저장하지 못했어요. 입력이나 등록 상태를 확인해 주세요."
                }
            }
        })
    }) {
        EditField("할 일 제목", title, { title = it }, validationMessage = "제목을 입력해 주세요.".takeIf { title.isBlank() })
        CategoryField(category) { category = it }
        PickerField("마감 날짜", date?.format(TaskDateFormat) ?: "날짜를 선택해 주세요", "calendar",
            validationMessage = "마감 날짜를 입력해 주세요.".takeIf { date == null }) { focus.clearFocus(); picker = "date" }
        PickerField("마감 시간", time?.format(DiscoveryTimeLabel) ?: "시간 미정", "clock") { focus.clearFocus(); picker = "time" }
        if (time != null) TextButton(onClick = { changeTime(null) }) { Text("시간 미정으로 변경") }
        PickerField("알림", reminder.label, "clock") { focus.clearFocus(); picker = "reminder" }
        if (reminder != TaskReminder.None) {
            ReminderPermissionNotice(TaskChannelId, "할 일", date?.let { reminder.trigger(it, time, ZoneId.systemDefault()) })
        }
        warning?.let { Text(it, color = MaterialTheme.colorScheme.error, fontSize = 12.sp) }
        EditField("메모", memo, { memo = it }, placeholder = "메모를 입력해 주세요", singleLine = false)
    }
}

@Composable
internal fun TaskDetail(task: TaskEntry, snackbar: SnackbarHostState, onBack: () -> Unit, onToggle: () -> Unit,
    onEdit: () -> Unit, onDelete: () -> Unit) {
    var confirm by rememberSaveable { mutableStateOf(false) }
    if (confirm) TrashConfirmationDialog("할 일 삭제", "삭제한 할 일은 휴지통에서 복원할 수 있어요.", "삭제",
        onDismiss = { confirm = false }, onConfirm = { confirm = false; onDelete() })
    DiscoveryPage("할 일 상세", onBack, snackbarHostState = snackbar, actions = {
        val foreground = if (task.completed) synapseColor(Color(0xFF626A80), Color(0xFFCAD0E2))
            else synapseColor(Color(0xFF287D65), Color(0xFF96E1C9))
        val background = if (task.completed) synapseColor(Color(0xFFEFF0F4), Color(0xFF303446))
            else synapseColor(Color(0xFFE0F2EB), Color(0xFF203C34))
        RecordActionButton(
            label = if (task.completed) "완료 취소" else "완료하기",
            onClick = onToggle,
            container = background,
            foreground = foreground,
        ) {
            if (task.completed) TrashRestoreIcon(foreground, Modifier.size(16.dp))
            else LineIcon("check", foreground, Modifier.size(16.dp))
        }
        RecordEditButton("할 일 수정", onEdit)
        RecordDeleteButton("할 일 삭제") { confirm = true }
    }) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            TaskTypeBadge()
            CategoryLabel(task.categoryId, detail = true)
        }
        if (task.source != null) DiscoveryBadge("AI 발견")
        Text(task.title, fontSize = 23.sp, fontWeight = FontWeight.Bold,
            textDecoration = if (task.completed) TextDecoration.LineThrough else TextDecoration.None)
        Text(if (task.completed) "완료" else "미완료", color = TaskMuted)
        Surface(color = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, TaskOutline)) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
                DetailRow("마감 날짜", task.date.format(TaskDateFormat), "calendar")
                DetailRow("마감 시간", task.time?.format(DiscoveryTimeLabel) ?: "시간 미정", "clock")
                DetailRow("알림", task.reminder.label, "bell")
                DetailRow("출처", task.sourceLabel, task.source?.icon ?: "chat", last = true)
            }
        }
        Text("메모")
        Text(task.memo.ifBlank { "메모 없음" }, color = TaskMuted)
    }
}

@Composable
internal fun TaskTrash(tasks: List<TaskEntry>, snackbar: SnackbarHostState, onBack: () -> Unit, onRestore: (String) -> Unit,
    onDelete: (String) -> Unit, onEmpty: () -> Unit) {
    val trash = tasks.filter { it.deleted }.sortedByDescending { it.deletedAt }
    val date = rememberDeviceDateTime().toLocalDate()
    var confirm by rememberSaveable { mutableStateOf<String?>(null) }
    confirm?.let { target ->
        TrashConfirmationDialog(if (target.isEmpty()) "휴지통 비우기" else "할 일 영구 삭제",
            if (target.isEmpty()) "삭제된 할 일을 모두 영구 삭제해요. 이 작업은 되돌릴 수 없어요."
            else "이 할 일을 영구 삭제해요. 이 작업은 되돌릴 수 없어요.",
            if (target.isEmpty()) "비우기" else "삭제",
            { confirm = null }, { confirm = null; if (target.isEmpty()) onEmpty() else onDelete(target) })
    }
    DiscoveryPage("휴지통", onBack, snackbarHostState = snackbar) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Text("삭제된 할 일 ${trash.size}개", fontWeight = FontWeight.Bold)
            if (trash.isNotEmpty()) TextButton({ confirm = "" }) { Text("비우기") }
        }
        if (trash.isEmpty()) DiscoveryEmptyState("휴지통이 비어 있어요.") {
            TrashIcon(TaskPrimary, Modifier.size(24.dp))
        }
        trash.forEach { task ->
            TrashCard(task.trashEntry(), date.year, { onRestore(task.id) }, { confirm = task.id })
        }
    }
}
