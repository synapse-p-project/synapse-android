package com.example.synapse.feature.discovery

import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.FilterChip
import androidx.compose.material3.TextButton
import androidx.compose.ui.unit.dp
import com.example.synapse.feature.schedule.rememberDiscardableBack
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.unit.sp
import com.example.synapse.feature.schedule.ScheduleActionButton
import com.example.synapse.feature.schedule.ScheduleDateDialog
import com.example.synapse.feature.schedule.ScheduleTimeDialog
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

private val ReviewDate = DateTimeFormatter.ofPattern("yyyy년 M월 d일 EEEE", Locale.KOREAN)
private enum class ReviewPicker { Date, Time }

@Composable
internal fun TestMessageInputScreen(onBack: () -> Unit, onAnalyze: (String) -> Unit) {
    var message by rememberSaveable { mutableStateOf("") }
    val focus = LocalFocusManager.current
    val requestBack = rememberDiscardableBack(message.isNotEmpty(), onBack)
    BackHandler(onBack = requestBack)
    DiscoveryPage("테스트 메시지 분석", requestBack, actions = {
        ScheduleActionButton("일정 분석하기", enabled = message.isNotBlank(), onClick = {
            focus.clearFocus()
            onAnalyze(message)
        })
    }) {
        Text(
            "이 기능은 기기에서 규칙으로 테스트 메시지를 분석해요. 실제 AI 모델을 사용하지 않아요.",
            color = MaterialTheme.colorScheme.onSurface,
            fontSize = 14.sp,
            lineHeight = 21.sp,
        )
        EditField(
            label = "테스트 메시지",
            value = message,
            onChange = { message = it },
            placeholder = "일정이 포함된 메시지를 입력해 주세요",
            singleLine = false,
            minLines = 5,
        )
    }
}

@Composable
internal fun TestMessageReviewScreen(
    original: String,
    referenceDate: LocalDate,
    onBack: () -> Unit,
    item: DiscoveryItem? = null,
    onSave: suspend (ExtractedSchedule, String, DiscoveryType, String) -> Boolean,
) {
    val scope = rememberCoroutineScope()
    var writing by remember { mutableStateOf(false) }
    val analysis = remember(original, referenceDate) { analyzeTestMessage(original, referenceDate) }
    val result = item?.details ?: analysis.draft
    val initialType = item?.type ?: analysis.type
    var type by rememberSaveable { mutableStateOf(initialType) }
    var memo by rememberSaveable { mutableStateOf(item?.memo.orEmpty()) }
    val isTask = type == DiscoveryType.Task
    var title by rememberSaveable { mutableStateOf(result.title) }
    var day by rememberSaveable { mutableStateOf(result.date?.toEpochDay()) }
    var minuteOfDay by rememberSaveable { mutableStateOf(result.time?.let { it.hour * 60 + it.minute }) }
    var place by rememberSaveable { mutableStateOf(result.place) }
    var reviewed by rememberSaveable { mutableStateOf(original) }
    var picker by rememberSaveable { mutableStateOf<ReviewPicker?>(null) }
    var duplicate by rememberSaveable { mutableStateOf(false) }
    val date = day?.let(LocalDate::ofEpochDay)
    val time = minuteOfDay?.let { LocalTime.of(it / 60, it % 60) }
    val focus = LocalFocusManager.current

    val requestBack = rememberDiscardableBack(
        title != result.title || date != result.date || time != result.time || place != result.place ||
            reviewed != original || type != initialType || memo != item?.memo.orEmpty(),
        onBack,
    )
    BackHandler(onBack = requestBack)
    when (picker) {
        ReviewPicker.Date -> ScheduleDateDialog(date ?: referenceDate, onDismiss = { picker = null }) {
            day = it.toEpochDay()
            picker = null
        }
        ReviewPicker.Time -> ScheduleTimeDialog(time ?: LocalTime.now(), onDismiss = { picker = null }) {
            minuteOfDay = it.hour * 60 + it.minute
            picker = null
        }
        null -> Unit
    }

    DiscoveryPage(if (item == null) "분석 결과 확인" else "발견 정보 수정", requestBack, actions = {
        ScheduleActionButton(
            if (item == null) "AI 발견에 추가" else "저장",
            enabled = title.isNotBlank() && (isTask || date != null && time != null) && !writing,
            onClick = {
                if (isTask || date != null && time != null) {
                    focus.clearFocus()
                    if (!writing) {
                        writing = true
                        scope.launch {
                            try {
                                duplicate = !onSave(ExtractedSchedule(title.trim(), date, time, if (isTask) "" else place.trim()), reviewed, type, memo)
                            } catch (_: java.io.IOException) {
                                duplicate = true
                            } finally {
                                writing = false
                            }
                        }
                    }
                }
            },
        )
    }) {
        Text(
            when {
                duplicate -> "이미 추가된 메시지이거나 저장하지 못했어요. 등록 상태를 확인해 주세요."
                title.isBlank() || !isTask && (date == null || time == null) -> "제목, 날짜, 시간 중 비어 있는 항목을 직접 입력해 주세요."
                else -> "추출한 정보를 확인하고 필요한 내용을 수정해 주세요."
            },
            color = MaterialTheme.colorScheme.onSurface,
            fontSize = 14.sp,
            lineHeight = 21.sp,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DiscoveryType.entries.forEach { option ->
                FilterChip(selected = option == type, onClick = { type = option; duplicate = false }, label = { Text(option.label) })
            }
        }
        EditField("${type.label} 제목", title, { title = it }, placeholder = "제목을 입력해 주세요")
        PickerField(if (isTask) "마감 날짜" else "날짜", date?.format(ReviewDate) ?: "날짜를 선택해 주세요", "calendar") {
            focus.clearFocus()
            picker = ReviewPicker.Date
        }
        PickerField(if (isTask) "마감 시간" else "시간", time?.format(DiscoveryTimeLabel) ?: if (isTask) "시간 미정" else "시간을 선택해 주세요", "clock") {
            focus.clearFocus()
            picker = ReviewPicker.Time
        }
        if (!isTask) EditField("장소", place, { place = it }, icon = "pin", placeholder = "장소를 입력해 주세요 (선택)")
        if (isTask && time != null) TextButton(onClick = { minuteOfDay = null }) { Text("시간 미정으로 변경") }
        if (isTask && date != null) TextButton(onClick = { day = null }) { Text("마감 날짜 지우기") }
        if (isTask || item != null) EditField("메모", memo, { memo = it }, singleLine = false)
        if (item == null) {
            EditField("원본 메시지", reviewed, { reviewed = it }, singleLine = false, minLines = 3)
            Text("여기서 메시지를 수정해도 처음 입력한 원본은 그대로 저장돼요.", color = MaterialTheme.colorScheme.onSurface, fontSize = 13.sp)
        } else {
            Text("원본 메시지")
            Text(original)
        }
    }
}
