package com.example.synapse.feature.discovery

import com.example.synapse.feature.category.*
import com.example.synapse.ui.NoticeSnackbarHost
import com.example.synapse.feature.task.TaskTypeBadge
import com.example.synapse.ui.DiscoveryBadge
import com.example.synapse.ui.navigation.ScreenHeader
import com.example.synapse.ui.theme.synapseColor
import com.example.synapse.ui.theme.SuitFontFamily
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.synapse.feature.schedule.ScheduleActionButton
import com.example.synapse.feature.schedule.ScheduleDateDialog
import com.example.synapse.feature.schedule.ScheduleDeleteDialog
import com.example.synapse.feature.schedule.rememberDiscardableBack
import com.example.synapse.feature.schedule.ScheduleFormInput
import com.example.synapse.feature.schedule.ReminderOption
import com.example.synapse.feature.schedule.canScheduleExactReminders
import com.example.synapse.feature.schedule.ScheduleTimeDialog
import com.example.synapse.feature.today.LineIcon
import com.example.synapse.feature.settings.AppNotificationStatus
import com.example.synapse.feature.settings.ExactAlarmPermissionDescription
import com.example.synapse.feature.settings.ScheduleChannelId
import com.example.synapse.feature.settings.appNotificationStatus
import com.example.synapse.feature.settings.openExactAlarmSettings
import com.example.synapse.ui.rememberDeviceDateTime
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import java.time.ZoneId
import java.time.LocalDate
import java.time.LocalTime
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
private val Gold = Color(0xFFD9A912)
private val PaleGold: Color
    @Composable get() = synapseColor(Color(0xFFFFF6D6), Color(0xFF3E3421))
private val FieldShape = RoundedCornerShape(16.dp)
private val DetailDate = DateTimeFormatter.ofPattern("M월 d일 EEEE", Locale.KOREAN)
private val RegistrationDate = DateTimeFormatter.ofPattern("yyyy년 M월 d일", Locale.KOREAN)
private enum class SchedulePicker { Date, Time }

@Composable
internal fun DiscoveryDetailScreen(
    item: DiscoveryItem,
    onBack: () -> Unit,
    isRegistered: Boolean,
    scheduleInTrash: Boolean,
    onScheduleAction: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val isTask = item.type == DiscoveryType.Task
    val event = item.details
    val source = item.source
    val manual = source == DiscoverySource.TestMessage
    val sms = source == DiscoverySource.Sms
    val sourceLabel = if (manual) "테스트 데이터" else source.label
    var confirmDelete by rememberSaveable(item.id) { mutableStateOf(false) }
    if (confirmDelete) {
        TrashConfirmationDialog(
            title = "발견 정보 삭제",
            message = "삭제한 정보는 휴지통에서 복원할 수 있어요.",
            confirmLabel = "삭제",
            onDismiss = { confirmDelete = false },
            onConfirm = {
                confirmDelete = false
                onDelete()
            },
        )
    }
    DiscoveryPage("발견한 정보", onBack, actions = {
        ScheduleActionButton(
            label = when {
                scheduleInTrash && isTask -> "연결 할 일 휴지통에 있음"
                scheduleInTrash -> "연결 일정이 휴지통에 있어요"
                isRegistered && isTask -> "등록된 할 일"
                isTask -> "할 일 등록"
                isRegistered -> "등록된 일정"
                else -> "일정 등록"
            },
            onClick = onScheduleAction,
            enabled = !scheduleInTrash,
        )
        RecordDeleteButton("발견 정보 삭제") { confirmDelete = true }
    }) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            DiscoveryBadge(when {
                source.isFixture -> source.label
                manual || sms -> "로컬 규칙 분석"
                else -> "AI 분석 완료"
            })
            TaskTypeBadge(isTask)
            Text(event.title, color = Ink, fontSize = 28.sp, fontWeight = FontWeight.Bold)
            Text(
                when (source) {
                    DiscoverySource.Sms -> "문자 알림에서 발견한 ${item.type.label} 후보"
                    DiscoverySource.KakaoTalk -> "카카오톡에서 발견한 ${item.type.label} 정보"
                    DiscoverySource.TestMessage -> sourceLabel
                    DiscoverySource.Example -> "앱에 기본으로 포함된 예시 일정 정보"
                    DiscoverySource.DebugFixture -> "개발·테스트용 일정 정보"
                },
                color = Muted, fontSize = 13.sp,
            )
        }
        Surface(color = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(22.dp), border = BorderStroke(1.dp, Outline)) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp).padding(vertical = 2.dp)) {
                DetailRow(if (isTask) "마감 날짜" else "날짜", event.date?.format(DetailDate) ?: "확인 필요", "calendar")
                DetailRow(if (isTask) "마감 시간" else "시간", event.time?.format(DiscoveryTimeLabel) ?: if (isTask) "시간 미정" else "확인 필요", "clock")
                if (!isTask) DetailRow("장소", if (manual || sms) event.place.ifBlank { "미정" } else event.place, "pin")
                DetailRow("출처", sourceLabel, source.icon, last = true)
            }
        }
        val memo = item.memo
        if (memo.isNotBlank()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                FieldLabel("메모")
                Surface(color = MaterialTheme.colorScheme.surface, shape = FieldShape, border = BorderStroke(1.dp, Outline)) {
                    Text(memo, Modifier.fillMaxWidth().padding(16.dp), color = Ink, fontSize = 14.sp, lineHeight = 24.sp)
                }
            }
        }
        if (!scheduleInTrash) {
            RecordEditButton(
                label = if (isRegistered) "${item.type.label} 수정" else "발견 정보 수정",
                onClick = onEdit,
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            FieldLabel("원본 메시지")
            Surface(color = MaterialTheme.colorScheme.surface, shape = FieldShape, border = BorderStroke(1.dp, Outline)) {
                Row(
                    Modifier.fillMaxWidth().padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Spacer(Modifier.width(3.dp).height(58.dp).background(Accent, CircleShape))
                    Text(
                        item.message,
                        color = Ink,
                        fontSize = 14.sp,
                        lineHeight = 24.sp,
                    )
                }
            }
        }
        item.reviewedMessage?.let { message ->
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                FieldLabel("확인한 메시지")
                Surface(color = MaterialTheme.colorScheme.surface, shape = FieldShape, border = BorderStroke(1.dp, Outline)) {
                    Text(message, Modifier.fillMaxWidth().padding(16.dp), color = Ink, fontSize = 14.sp, lineHeight = 24.sp)
                }
            }
        }
        Text(
            when {
                source.isFixture -> "ⓘ  앱에 포함된 일정 데이터예요."
                sms -> "ⓘ  문자 알림에서 추출한 후보예요. 등록 전에 정보를 확인해 주세요."
                manual -> "ⓘ  기기에서 규칙으로 분석한 테스트 결과예요."
                else -> "ⓘ  AI가 메시지에서 추출한 정보예요. 꼭 확인해 주세요."
            },
            color = Muted, fontSize = 12.sp,
        )
    }
}

@Composable
internal fun DiscoverySecondaryAction(
    label: String,
    onClick: () -> Unit,
    foreground: Color = Accent,
    outline: Color = Accent,
    icon: (@Composable () -> Unit)? = null,
) {
    OutlinedButton(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().heightIn(min = if (icon != null) 52.dp else 50.dp),
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.outlinedButtonColors(containerColor = MaterialTheme.colorScheme.surface, contentColor = foreground),
        border = BorderStroke(1.dp, outline),
    ) {
        if (icon != null) {
            icon()
            Spacer(Modifier.width(8.dp))
        }
        Text(label, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
internal fun DiscoveryRegistrationScreen(
    item: DiscoveryItem,
    registered: Boolean,
    onBack: () -> Unit,
    onSave: (DiscoveredEvent, ReminderOption) -> Unit,
) {
    val source = item.source
    ScheduleForm(
        pageTitle = "일정 등록",
        submitLabel = if (registered) "등록된 일정" else "일정에 등록하기",
        event = item.editedDraft?.let { draft ->
            val date = draft.date
            val time = draft.time
            if (date != null && time != null) DiscoveredEvent(draft.title, date, time, draft.place, item.memo) else null
        } ?: item.editedEvent ?: item.event?.let { event ->
            event.copy(memo = event.memo.ifBlank { item.reviewedMessage.orEmpty().ifBlank { item.message } })
        },
        onBack = onBack,
        onSave = onSave,
        initialReminder = ReminderOption.TenMinutes,
        canSave = !registered,
        draft = item.smsDraft,
        header = {
            DiscoveryBadge(when (source) {
                DiscoverySource.Sms, DiscoverySource.TestMessage -> "로컬 규칙 분석"
                DiscoverySource.KakaoTalk -> "AI 발견 정보"
                DiscoverySource.Example, DiscoverySource.DebugFixture -> source.label
            })
        },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            FieldLabel("출처")
            Surface(color = MaterialTheme.colorScheme.surface, shape = FieldShape, border = BorderStroke(1.dp, Outline)) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (source == DiscoverySource.Sms || source == DiscoverySource.KakaoTalk) {
                        Row(
                            Modifier.background(PaleGold, CircleShape).padding(horizontal = 10.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            LineIcon(source.icon, Gold, Modifier.size(12.dp))
                            Text(source.label, color = synapseColor(Color(0xFF9A7B0A), Color(0xFFE6C76D)), fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                        }
                    } else {
                        DiscoveryBadge(source.label)
                    }
                    if (source == DiscoverySource.Sms) {
                        Text("기본 문자 앱 알림", Modifier.weight(1f), color = Muted, fontSize = 13.sp)
                    }
                }
            }
        }
    }
}

@Composable
internal fun ManualScheduleRegistrationScreen(
    date: LocalDate,
    onBack: () -> Unit,
    onSave: (DiscoveredEvent, ReminderOption) -> Unit,
) {
    ScheduleForm(
        pageTitle = "일정 등록",
        submitLabel = "일정에 등록하기",
        event = null,
        initialDate = date,
        onBack = onBack,
        onSave = onSave,
        initialReminder = ReminderOption.TenMinutes,
    )
}

@Composable
internal fun ScheduleEditScreen(
    event: DiscoveredEvent, reminder: ReminderOption, onBack: () -> Unit,
    onSave: (DiscoveredEvent, ReminderOption) -> Unit,
) {
    ScheduleForm("일정 수정", "수정 완료", event, onBack, onSave, initialReminder = reminder)
}

@Composable
private fun ScheduleForm(
    pageTitle: String,
    submitLabel: String,
    event: DiscoveredEvent?,
    onBack: () -> Unit,
    onSave: (DiscoveredEvent, ReminderOption) -> Unit,
    canSave: Boolean = true,
    draft: ExtractedSchedule? = null,
    initialDate: LocalDate? = null,
    initialReminder: ReminderOption? = null,
    header: @Composable () -> Unit = {},
    footer: @Composable () -> Unit = {},
) {
    val initial = ScheduleFormInput(
        title = event?.title ?: draft?.title.orEmpty(),
        epochDay = (event?.date ?: draft?.date ?: initialDate)?.toEpochDay(),
        minuteOfDay = (event?.time ?: draft?.time)?.let { it.hour * 60 + it.minute },
        place = event?.place ?: draft?.place.orEmpty(),
        memo = event?.memo.orEmpty(),
    )
    var title by rememberSaveable { mutableStateOf(initial.title) }
    var dateValue by rememberSaveable { mutableStateOf(initial.epochDay) }
    var minuteOfDay by rememberSaveable { mutableStateOf(initial.minuteOfDay) }
    var place by rememberSaveable { mutableStateOf(initial.place) }
    var memo by rememberSaveable { mutableStateOf(initial.memo) }
    var reminder by rememberSaveable { mutableStateOf(initialReminder ?: ReminderOption.None) }
    var picker by rememberSaveable { mutableStateOf<SchedulePicker?>(null) }
    val input = ScheduleFormInput(title, dateValue, minuteOfDay, place, memo)
    val date = input.date
    val time = input.time
    var category by rememberSaveable { mutableStateOf(event?.categoryId ?: Other) }
    val validatedEvent = input.toEvent()?.copy(categoryId = category)
    val focusManager = LocalFocusManager.current
    val requestExit = rememberDiscardableBack(
        hasChanges = category != (event?.categoryId ?: Other) || input != initial || reminder != (initialReminder ?: ReminderOption.None),
        onBack = onBack,
    )
    BackHandler(onBack = requestExit)

    when (picker) {
        SchedulePicker.Date -> ScheduleDateDialog(date ?: LocalDate.now(), onDismiss = { picker = null }) {
            dateValue = it.toEpochDay()
            picker = null
        }
        SchedulePicker.Time -> ScheduleTimeDialog(time ?: LocalTime.now(), onDismiss = { picker = null }) {
            minuteOfDay = it.hour * 60 + it.minute
            picker = null
        }
        null -> Unit
    }

    DiscoveryPage(pageTitle, requestExit, actions = {
        ScheduleActionButton(submitLabel, enabled = canSave && validatedEvent != null, onClick = {
            if (canSave && validatedEvent != null) onSave(validatedEvent, reminder)
        })
        DiscoverySecondaryAction("취소", requestExit)
    }) {
        header()
        EditField("일정 제목", title, { title = it }, validationMessage = "제목을 입력해 주세요.".takeIf { title.isBlank() })
        CategoryField(category) { category = it }
        PickerField("날짜", date?.format(RegistrationDate) ?: "날짜를 선택해 주세요", "calendar",
            validationMessage = "날짜는 필수 항목이에요.".takeIf { dateValue == null }
                ?: "유효한 날짜를 선택해 주세요.".takeIf { date == null }) {
            focusManager.clearFocus()
            picker = SchedulePicker.Date
        }
        PickerField("시간", time?.format(DiscoveryTimeLabel) ?: "시간을 선택해 주세요", "clock",
            validationMessage = "시간은 필수 항목이에요.".takeIf { minuteOfDay == null }
                ?: "유효한 시간을 선택해 주세요.".takeIf { time == null }) {
            focusManager.clearFocus()
            picker = SchedulePicker.Time
        }
        EditField("장소", place, { place = it }, icon = "pin")
        if (initialReminder != null) {
            ReminderPicker(reminder, validatedEvent) { reminder = it }
        }
        EditField("메모", memo, { memo = it }, placeholder = "메모를 입력해 주세요", singleLine = false)
        footer()
    }
}

@Composable
private fun ReminderPicker(
    option: ReminderOption,
    event: DiscoveredEvent?,
    onSelect: (ReminderOption) -> Unit,
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    ScheduleField("알림", onClick = { expanded = true }) {
        Text(option.label, Modifier.weight(1f), color = Ink, fontSize = 14.sp, lineHeight = 20.sp)
        DiscoveryIcon("bell", Muted)
        LineIcon("chevron", Muted, Modifier.size(16.dp).rotate(90f))
    }
    if (expanded) {
        ReminderOptionsSheet(
            title = "알림 시간 설정",
            description = "일정 시작 전에 알림을 받을 수 있어요.",
            options = ReminderOption.entries,
            option = option,
            optionLabel = ReminderOption::label,
            onDismiss = { expanded = false },
        ) {
            onSelect(it)
            expanded = false
        }
    }
    if (option == ReminderOption.None) return

    val zone = ZoneId.systemDefault()
    ReminderPermissionNotice(ScheduleChannelId, "일정", event?.let { option.trigger(it, zone) })
}

@Composable
internal fun ReminderPermissionNotice(channelId: String, itemLabel: String, trigger: java.time.Instant?) {
    val zone = ZoneId.systemDefault()
    val now = rememberDeviceDateTime().atZone(zone).toInstant()
    if (trigger != null && trigger <= now) {
        Text("선택한 알림 시각이 지났어요. ${if (itemLabel == "할 일") "할 일은" else "일정은"} 저장할 수 있어요.", color = Muted, fontSize = 13.sp)
        return
    }
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var exactAllowed by remember { mutableStateOf(canScheduleExactReminders(context)) }
    var status by remember { mutableStateOf(appNotificationStatus(context, channelId)) }
    var settingsError by remember { mutableStateOf(false) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        status = appNotificationStatus(context, channelId)
    }
    DisposableEffect(context, lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                exactAllowed = canScheduleExactReminders(context)
                status = appNotificationStatus(context, channelId)
            }
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    fun openSettings(intent: Intent) {
        try {
            context.startActivity(intent)
            settingsError = false
        } catch (_: ActivityNotFoundException) {
            settingsError = true
        } catch (_: SecurityException) {
            settingsError = true
        }
    }
    if (!exactAllowed) {
        Text(ExactAlarmPermissionDescription.replace("일정", itemLabel), color = Muted, fontSize = 13.sp)
        TextButton(onClick = {
            settingsError = !openExactAlarmSettings(context)
        }) { Text("권한 설정하기") }
    }
    if (status != AppNotificationStatus.Allowed) {
        Text("Android 알림이 차단되어 있어요. 저장은 계속할 수 있어요.", color = Muted, fontSize = 13.sp)
        TextButton(onClick = {
            if (status == AppNotificationStatus.PermissionRequired) {
                launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                val intent = if (status == AppNotificationStatus.ChannelBlocked) {
                    Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_CHANNEL_ID, channelId)
                } else Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                openSettings(intent.putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName))
            }
        }) { Text(if (status == AppNotificationStatus.PermissionRequired) "알림 권한 요청" else "$itemLabel 알림 설정 열기") }
    }
    if (settingsError) Text("이 기기에서 알림 설정을 열 수 없어요.", color = Muted, fontSize = 13.sp)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun <T : Enum<T>> ReminderOptionsSheet(
    title: String,
    description: String,
    options: List<T>,
    option: T,
    optionLabel: (T) -> String,
    onDismiss: () -> Unit,
    onConfirm: (T) -> Unit,
) {
    var selection by rememberSaveable { mutableStateOf(option) }
    val checkTint = synapseColor(Accent, Color(0xFFC1CBFF))
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp),
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = Ink,
        tonalElevation = 0.dp,
        dragHandle = { BottomSheetDefaults.DragHandle(color = Outline) },
    ) {
        Column(
            Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Column(
                Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(title, color = Ink, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    Text(description, color = Muted, fontSize = 14.sp, lineHeight = 20.sp)
                }
                Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    options.forEach { choice ->
                        val selected = selection == choice
                        Row(
                            Modifier.fillMaxWidth().heightIn(min = 48.dp).clip(FieldShape)
                                .background(if (selected) Lavender else Color.Transparent)
                                .selectable(selected, role = Role.RadioButton) { selection = choice }
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(optionLabel(choice), Modifier.weight(1f), color = Ink, fontSize = 14.sp, lineHeight = 20.sp,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal)
                            if (selected) DiscoveryIcon("check", checkTint)
                        }
                    }
                }
            }
            ScheduleActionButton("확인", onClick = { onConfirm(selection) })
        }
    }
}

@Composable
internal fun ScheduleDetailScreen(
    event: DiscoveredEvent,
    source: String?,
    reminder: ReminderOption,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    snackbarHostState: SnackbarHostState,
) {
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    if (confirmDelete) {
        ScheduleDeleteDialog(
            onDismiss = { confirmDelete = false },
            onConfirm = {
                confirmDelete = false
                onDelete()
            },
        )
    }
    DiscoveryPage("일정 상세", onBack, snackbarHostState = snackbarHostState, actions = {
        RecordEditButton("일정 수정", onEdit)
        RecordDeleteButton("일정 삭제") { confirmDelete = true }
    }) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Box(Modifier.align(Alignment.End)) { CategoryLabel(event.categoryId, detail = true) }
            if (source == "AI 발견") DiscoveryBadge("AI 발견으로 등록")
            Text(event.title, color = Ink, fontSize = 28.sp, fontWeight = FontWeight.Bold)
        }
        Surface(color = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(22.dp), border = BorderStroke(1.dp, Outline)) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 2.dp)) {
                DetailRow("날짜", event.date.format(DetailDate), "calendar")
                DetailRow("시간", event.time.format(DiscoveryTimeLabel), "clock")
                DetailRow("장소", event.place.ifBlank { "미정" }, "pin")
                DetailRow("알림", reminder.label, "bell", last = source == null)
                if (source != null) DetailRow("출처", source, "chat", last = true)
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            FieldLabel("메모")
            Surface(color = MaterialTheme.colorScheme.surface, shape = FieldShape, border = BorderStroke(1.dp, Outline)) {
                Text(event.memo.ifBlank { "메모가 없어요" }, Modifier.fillMaxWidth().padding(16.dp), color = Ink, fontSize = 14.sp)
            }
        }
    }
}

@Composable
internal fun DiscoveryPage(
    title: String,
    onBack: () -> Unit,
    actions: (@Composable ColumnScope.() -> Unit)? = null,
    snackbarHostState: SnackbarHostState? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Scaffold(
        modifier = Modifier.imePadding(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = { ScreenHeader(title, onBack) },
        snackbarHost = { snackbarHostState?.let { NoticeSnackbarHost(it) } },
        bottomBar = {
            if (actions != null) {
                Column(
                    Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 24.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    content = actions,
                )
            }
        },
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding)
                .verticalScroll(rememberScrollState()).padding(horizontal = 24.dp).padding(top = 2.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            content = content,
        )
    }
}

@Composable
internal fun DetailRow(label: String, value: String, icon: String, last: Boolean = false) {
    val isSource = icon == "chat"
    Row(
        Modifier.fillMaxWidth().heightIn(min = 55.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            Modifier.size(36.dp).background(if (isSource) PaleGold else Lavender, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            DiscoveryIcon(icon, if (isSource) Gold else Accent)
        }
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            FieldLabel(label)
            Text(value, color = Ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
        }
    }
    if (!last) HorizontalDivider(Modifier.padding(start = 48.dp, end = 8.dp), color = Outline)
}

@Composable
internal fun EditField(
    label: String,
    value: String,
    onChange: (String) -> Unit,
    icon: String? = null,
    placeholder: String = "",
    singleLine: Boolean = true,
    minLines: Int = 1,
    validationMessage: String? = null,
    readOnly: Boolean = false,
) {
    ScheduleField(label, icon = icon, validationMessage = validationMessage) {
        BasicTextField(
            value = value,
            onValueChange = onChange,
            readOnly = readOnly,
            singleLine = singleLine,
            minLines = minLines,
            modifier = Modifier.weight(1f).semantics { contentDescription = label },
            textStyle = TextStyle(fontFamily = SuitFontFamily, color = Ink, fontSize = 14.sp, lineHeight = 20.sp),
            cursorBrush = SolidColor(Accent),
            decorationBox = { field ->
                Box {
                    if (value.isEmpty() && placeholder.isNotEmpty()) {
                        Text(placeholder, color = Color(0xFF9AA0B4), fontSize = 14.sp, lineHeight = 20.sp)
                    }
                    field()
                }
            },
        )
    }
}

internal val CategorySelectionBackground: Color
    @Composable get() = Lavender

@Composable
internal fun CategoryPickerField(name: String, icon: String, onClick: () -> Unit) {
    ScheduleField("카테고리", onClick = onClick) {
        LineIcon(icon, MaterialTheme.colorScheme.primary, Modifier.size(18.dp))
        Text(name, Modifier.weight(1f), color = Ink, fontSize = 14.sp, lineHeight = 20.sp,
            maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
        LineIcon("chevron", Muted, Modifier.size(16.dp).rotate(90f))
    }
}

@Composable
internal fun PickerField(label: String, value: String, icon: String, validationMessage: String? = null, onClick: () -> Unit) {
    ScheduleField(label, icon, onClick, validationMessage) {
        Text(value, Modifier.weight(1f), color = Ink, fontSize = 14.sp, lineHeight = 20.sp)
    }
}

@Composable
private fun ScheduleField(
    label: String,
    icon: String? = null,
    onClick: (() -> Unit)? = null,
    validationMessage: String? = null,
    content: @Composable RowScope.() -> Unit,
) {
    val modifier = if (onClick == null) Modifier else Modifier.clip(FieldShape).clickable(
        role = Role.Button,
        onClickLabel = "$label 선택",
        onClick = onClick,
    )
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        FieldLabel(label)
        Surface(
            modifier = if (validationMessage == null) modifier else modifier.semantics { error(validationMessage) },
            color = MaterialTheme.colorScheme.surface,
            shape = FieldShape,
            border = BorderStroke(1.dp, Outline),
        ) {
            Row(
                Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                content()
                if (icon != null) DiscoveryIcon(icon, Muted)
            }
        }
        if (validationMessage != null) {
            Text(validationMessage, color = MaterialTheme.colorScheme.error, fontSize = 12.sp, lineHeight = 16.sp)
        }
    }
}

@Composable
internal fun FieldLabel(label: String) {
    Text(label, color = Muted, fontSize = 12.sp, fontWeight = FontWeight.Medium)
}

@Composable
private fun DiscoveryIcon(icon: String, color: Color) {
    if (icon == "clock") {
        Canvas(Modifier.size(18.dp)) {
            val stroke = 1.4.dp.toPx()
            drawCircle(color, radius = size.minDimension * .39f, style = Stroke(stroke))
            drawLine(color, center, Offset(center.x, size.height * .27f), stroke)
            drawLine(color, center, Offset(size.width * .66f, size.height * .59f), stroke)
        }
    } else {
        LineIcon(icon, color, Modifier.size(18.dp))
    }
}
