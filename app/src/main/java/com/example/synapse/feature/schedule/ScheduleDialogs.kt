package com.example.synapse.feature.schedule

import com.example.synapse.feature.discovery.TrashConfirmationDialog
import androidx.compose.ui.platform.LocalFocusManager
import com.example.synapse.ui.theme.synapseColor
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.TextButton
import androidx.compose.ui.text.style.TextAlign
import com.example.synapse.feature.task.TaskMint
import com.example.synapse.feature.today.LineIcon
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogWindowProvider
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

private val Lavender: Color
    @Composable get() = synapseColor(Color(0xFFEEF0FF), Color(0xFF282D4B))
private val Outline: Color
    @Composable get() = synapseColor(Color(0xFFE6E9F6), Color(0xFF373C55))
private val Muted: Color
    @Composable get() = synapseColor(Color(0xFF656B80), Color(0xFFB6BDD3))
private val Neutral: Color
    @Composable get() = synapseColor(Color(0xFFF0F1F5), Color(0xFF303446))
private val DateSummary = DateTimeFormatter.ofPattern("M월 d일 EEEE", Locale.KOREAN)
private val TimeSummary = DateTimeFormatter.ofPattern("a h:mm", Locale.KOREAN)

@Composable
internal fun ScheduleDateDialog(value: LocalDate, onDismiss: () -> Unit, onConfirm: (LocalDate) -> Unit) {
    var draftDay by rememberSaveable { mutableLongStateOf(value.toEpochDay()) }
    var displayedMonth by rememberSaveable { mutableLongStateOf(value.withDayOfMonth(1).toEpochDay()) }
    val date = LocalDate.ofEpochDay(draftDay)
    val month = YearMonth.from(LocalDate.ofEpochDay(displayedMonth))

    ScheduleDialog("날짜 선택", onDismiss, "확인", { onConfirm(date) }) {
        Text(date.format(DateSummary), color = MaterialTheme.colorScheme.primary, fontSize = 14.sp)
        MonthCalendar(
            month = month,
            selectedDay = date.dayOfMonth.takeIf { YearMonth.from(date) == month },
            markedDays = emptySet(),
            onSelectDay = { draftDay = month.atDay(it).toEpochDay() },
            onChangeMonth = { displayedMonth = month.plusMonths(it).atDay(1).toEpochDay() },
        )
    }
}

@Composable
internal fun ScheduleTimeDialog(value: LocalTime, onDismiss: () -> Unit, onConfirm: (LocalTime) -> Unit) {
    var afternoon by rememberSaveable { mutableStateOf(value.hour >= 12) }
    var hour by rememberSaveable { mutableIntStateOf((value.hour + 11) % 12 + 1) }
    var minute by rememberSaveable { mutableIntStateOf(value.minute) }
    val time = LocalTime.of(hour % 12 + if (afternoon) 12 else 0, minute)
    val primary = MaterialTheme.colorScheme.primary
    val segmentShape = RoundedCornerShape(12.dp)

    ScheduleDialog("시간 선택", onDismiss, "확인", { onConfirm(time) }) {
        Text(time.format(TimeSummary), color = primary, fontSize = 14.sp)
        Row(
            Modifier.fillMaxWidth().background(Lavender, segmentShape).padding(4.dp).selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            for (pm in listOf(false, true)) {
                val selected = afternoon == pm
                Box(
                    Modifier.weight(1f).heightIn(min = 44.dp).clip(segmentShape)
                        .background(if (selected) primary else Color.Transparent)
                        .selectable(selected, role = Role.RadioButton, onClick = { afternoon = pm }),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(if (pm) "오후" else "오전", color = if (selected) Color.White else Muted, fontWeight = FontWeight.SemiBold)
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            TimeChoices("시", 1..12, hour, { hour = it }, Modifier.weight(1f))
            TimeChoices("분", 0..59, minute, { minute = it }, Modifier.weight(1f))
        }
    }
}

@Composable
private fun TimeChoices(label: String, choices: IntRange, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    val itemShape = RoundedCornerShape(10.dp)
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(label, color = Muted, fontSize = 12.sp, fontWeight = FontWeight.Medium)
        Surface(
            color = colors.surface,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, Outline),
        ) {
            LazyColumn(
                Modifier.fillMaxWidth().height(166.dp).selectableGroup(),
                state = rememberLazyListState((selected - choices.first - 1).coerceAtLeast(0)),
                contentPadding = PaddingValues(4.dp),
            ) {
                items(choices.toList()) { value ->
                    val active = value == selected
                    Box(
                        Modifier.fillMaxWidth().height(44.dp).clip(itemShape)
                            .background(if (active) Lavender else Color.Transparent)
                            .selectable(active, role = Role.RadioButton, onClick = { onSelect(value) })
                            .semantics { contentDescription = "$value$label" },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(value.toString().padStart(2, '0'), color = if (active) colors.primary else colors.onSurface)
                    }
                }
            }
        }
    }
}

@Composable
internal fun ScheduleDeleteDialog(onDismiss: () -> Unit, onConfirm: () -> Unit) {
    TrashConfirmationDialog(
        title = "일정 삭제",
        message = "삭제한 일정은 휴지통에서 복원할 수 있어요.",
        confirmLabel = "삭제",
        onDismiss = onDismiss,
        onConfirm = onConfirm,
    )
}

@Composable
internal fun rememberDiscardableBack(hasChanges: Boolean, onBack: () -> Unit): () -> Unit {
    var confirmDiscard by rememberSaveable { mutableStateOf(false) }
    val focus = LocalFocusManager.current
    if (confirmDiscard) {
        ScheduleDiscardDialog(
            onKeepEditing = { confirmDiscard = false },
            onDiscard = {
                confirmDiscard = false
                onBack()
            },
        )
    }
    return {
        if (hasChanges) {
            focus.clearFocus()
            confirmDiscard = true
        } else {
            onBack()
        }
    }
}

@Composable
internal fun ScheduleDiscardDialog(onKeepEditing: () -> Unit, onDiscard: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    ScheduleDialogFrame(onKeepEditing) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(24.dp)) {
            Box(Modifier.size(44.dp).background(Lavender, RoundedCornerShape(14.dp)),
                contentAlignment = Alignment.Center) {
                LineIcon("document-edit", colors.primary, Modifier.size(24.dp))
            }
            Spacer(Modifier.height(12.dp))
            Text("작성을 그만할까요?", color = colors.onSurface, fontSize = 20.sp,
                lineHeight = 26.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            Text("작성 중인 내용은 저장되지 않아요.", color = Muted, fontSize = 14.sp,
                lineHeight = 21.sp, fontWeight = FontWeight.Normal)
            Spacer(Modifier.height(20.dp))
            DialogAction("저장하지 않고 나가기", onDiscard, primary = true)
            Spacer(Modifier.height(8.dp))
            DialogAction("계속 작성하기", onKeepEditing)
        }
    }
}

@Composable
internal fun ScheduleDialog(
    title: String,
    onDismiss: () -> Unit,
    confirmLabel: String,
    onConfirm: () -> Unit,
    confirmColor: Color = MaterialTheme.colorScheme.primary,
    dismissLabel: String = "취소",
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    ScheduleDialogSurface(title, onDismiss) {
        content()
        Row(
            Modifier.fillMaxWidth().padding(top = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            ScheduleActionButton(dismissLabel, onDismiss, Modifier.weight(1f), container = Neutral, foreground = colors.onSurface)
            ScheduleActionButton(confirmLabel, onConfirm, Modifier.weight(1f), container = confirmColor)
        }
    }
}

@Composable
private fun ScheduleDialogSurface(
    title: String,
    onDismiss: () -> Unit,
    centerTitle: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    ScheduleDialogFrame(onDismiss) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(title, Modifier.fillMaxWidth(), color = colors.onSurface, fontSize = 20.sp,
                fontWeight = FontWeight.Bold, textAlign = if (centerTitle) TextAlign.Center else TextAlign.Start)
            content()
        }
    }
}

@Composable
internal fun ScheduleDialogFrame(onDismiss: () -> Unit, content: @Composable () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Dialog(onDismissRequest = onDismiss) {
        val window = (LocalView.current.parent as? DialogWindowProvider)?.window
        SideEffect { window?.setDimAmount(0.45f) }
        Surface(
            modifier = Modifier.widthIn(max = 400.dp).fillMaxWidth(),
            color = colors.surface,
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(1.dp, Outline),
        ) {
            content()
        }
    }
}

@Composable
internal fun RegistrationTypeDialog(onDismiss: () -> Unit, onSchedule: () -> Unit, onTask: () -> Unit) {
    ScheduleDialogSurface("새로 등록하기", onDismiss, centerTitle = true) {
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            RegistrationChoice("일정", "calendar", MaterialTheme.colorScheme.primary,
                synapseColor(Color(0xFFEBEDFC), Color(0xFF282D4B)), Modifier.weight(1f), onSchedule)
            RegistrationChoice("할 일", "checklist", TaskMint,
                synapseColor(Color(0xFFE3F4ED), Color(0xFF203C34)), Modifier.weight(1f), onTask)
        }
        DialogAction("취소", onDismiss, shape = RoundedCornerShape(14.dp))
    }
}

@Composable
internal fun DialogAction(
    label: String,
    onClick: () -> Unit,
    primary: Boolean = false,
    shape: RoundedCornerShape = RoundedCornerShape(12.dp),
) {
    val colors = MaterialTheme.colorScheme
    TextButton(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        shape = shape,
        colors = ButtonDefaults.textButtonColors(
            containerColor = if (primary) colors.primary else Neutral,
            contentColor = if (primary) colors.onPrimary else colors.onSurface,
        ),
    ) {
        Text(label, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
    }
}

@Composable
private fun RegistrationChoice(
    label: String,
    icon: String,
    tint: Color,
    iconBackground: Color,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        modifier = modifier.fillMaxHeight(),
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, Outline),
    ) {
        Column(
            Modifier.padding(horizontal = 8.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
        ) {
            Box(Modifier.size(56.dp).background(iconBackground, CircleShape), contentAlignment = Alignment.Center) {
                LineIcon(icon, tint, Modifier.size(28.dp))
            }
            Text(label, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
        }
    }
}

@Composable
internal fun ScheduleActionButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier.fillMaxWidth(),
    enabled: Boolean = true,
    compact: Boolean = false,
    compactLines: Int = 1,
    done: Boolean = false,
    container: Color = MaterialTheme.colorScheme.primary,
    foreground: Color = Color.White,
    dialog: Boolean = false,
    leadingIcon: String? = null,
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.heightIn(min = when {
            compact -> 42.dp
            dialog -> 48.dp
            else -> 52.dp
        }),
        shape = RoundedCornerShape(if (compact || dialog) 12.dp else 14.dp),
        contentPadding = if (compact) PaddingValues(2.dp) else ButtonDefaults.ContentPadding,
        colors = if (compact && !enabled) ButtonDefaults.buttonColors(
            disabledContainerColor = container, disabledContentColor = foreground,
        ) else ButtonDefaults.buttonColors(containerColor = container, contentColor = foreground),
    ) {
        if (leadingIcon != null) {
            LineIcon(leadingIcon, foreground, Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
        }
        if (compact && (enabled || done)) {
            LineIcon(if (done) "check" else "plus", foreground, Modifier.size(14.dp))
            Spacer(Modifier.width(4.dp))
        }
        if (compact) Text(label, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
            minLines = compactLines, textAlign = TextAlign.Center)
        else Text(label, fontWeight = FontWeight.SemiBold)
    }
}
