package com.example.synapse.feature.discovery

import androidx.activity.compose.BackHandler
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
    onSave: (DiscoveredEvent, String) -> Boolean,
) {
    val result = remember(original, referenceDate) { extractSchedule(original, referenceDate) }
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
        title != result.title || date != result.date || time != result.time || place != result.place || reviewed != original,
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

    DiscoveryPage("분석 결과 확인", requestBack, actions = {
        ScheduleActionButton(
            "AI 발견에 추가",
            enabled = title.isNotBlank() && date != null && time != null && !duplicate,
            onClick = {
                if (date != null && time != null) {
                    focus.clearFocus()
                    duplicate = !onSave(DiscoveredEvent(title.trim(), date, time, place.trim()), reviewed)
                }
            },
        )
    }) {
        Text(
            when {
                duplicate -> "이미 추가된 메시지예요. 기존 발견 정보와 등록 상태를 유지했어요."
                title.isBlank() || date == null || time == null -> "제목, 날짜, 시간 중 비어 있는 항목을 직접 입력해 주세요."
                else -> "추출한 정보를 확인하고 필요한 내용을 수정해 주세요."
            },
            color = MaterialTheme.colorScheme.onSurface,
            fontSize = 14.sp,
            lineHeight = 21.sp,
        )
        EditField("일정 제목", title, { title = it }, placeholder = "일정 제목을 입력해 주세요")
        PickerField("날짜", date?.format(ReviewDate) ?: "날짜를 선택해 주세요", "calendar") {
            focus.clearFocus()
            picker = ReviewPicker.Date
        }
        PickerField("시간", time?.format(DiscoveryTimeLabel) ?: "시간을 선택해 주세요", "clock") {
            focus.clearFocus()
            picker = ReviewPicker.Time
        }
        EditField("장소", place, { place = it }, icon = "pin", placeholder = "장소를 입력해 주세요 (선택)")
        EditField("원본 메시지", reviewed, { reviewed = it }, singleLine = false, minLines = 3)
        Text("여기서 메시지를 수정해도 처음 입력한 원본은 그대로 저장돼요.", color = MaterialTheme.colorScheme.onSurface, fontSize = 13.sp)
    }
}
