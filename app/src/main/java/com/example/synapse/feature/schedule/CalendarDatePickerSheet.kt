package com.example.synapse.feature.schedule

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.SnapPosition
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.synapse.feature.settings.SettingsAccent
import com.example.synapse.feature.settings.SettingsLavender
import com.example.synapse.feature.settings.SettingsMuted
import com.example.synapse.feature.settings.SettingsOutline
import java.time.LocalDate
import java.time.YearMonth
import kotlin.math.abs
import kotlinx.coroutines.launch

private const val FirstYear = 1900
private const val LastYear = 2100
private val FirstDate = LocalDate.of(FirstYear, 1, 1)
private val LastDate = LocalDate.of(LastYear, 12, 31)

internal fun calendarPickerStart(date: LocalDate): LocalDate = date.coerceIn(FirstDate, LastDate)

internal fun calendarPickerDate(month: YearMonth, day: Int): LocalDate =
    month.atDay(day.coerceIn(1, month.lengthOfMonth()))

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun CalendarDatePickerSheet(
    initialDate: LocalDate,
    onDismiss: () -> Unit,
    onConfirm: (LocalDate) -> Unit,
) {
    val start = calendarPickerStart(initialDate)
    val years = rememberLazyListState(start.year - FirstYear)
    val months = rememberLazyListState(start.monthValue - 1)
    val days = rememberLazyListState(start.dayOfMonth - 1)
    val yearIndex by remember(years) { derivedStateOf { years.centeredIndex() } }
    val monthIndex by remember(months) { derivedStateOf { months.centeredIndex() } }
    val dayIndex by remember(days) { derivedStateOf { days.centeredIndex() } }
    val month = YearMonth.of(FirstYear + yearIndex, monthIndex + 1)
    val date = calendarPickerDate(month, dayIndex + 1)
    val dayCount = month.lengthOfMonth()
    val rowHeight = maxOf(52.dp, with(LocalDensity.current) { 30.sp.toDp() } + 12.dp)
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    LaunchedEffect(dayCount) {
        if (days.centeredIndex() >= dayCount) days.scrollToItem(dayCount - 1)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        sheetGesturesEnabled = false,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = MaterialTheme.colorScheme.surface,
        tonalElevation = 0.dp,
        scrimColor = Color.Black.copy(alpha = .42f),
        dragHandle = null,
    ) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
                .padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("${date.year}년 ${date.monthValue}월", Modifier.semantics { heading() },
                fontSize = 20.sp, lineHeight = 26.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                Box(Modifier.fillMaxWidth().height(rowHeight).background(SettingsLavender, RoundedCornerShape(14.dp)))
                Row(Modifier.fillMaxWidth()) {
                    DateWheel(years, LastYear - FirstYear + 1, yearIndex, "연도", rowHeight, Modifier.weight(1.3f)) {
                        "${FirstYear + it}년"
                    }
                    DateWheel(months, 12, monthIndex, "월", rowHeight, Modifier.weight(1f)) { "${it + 1}월" }
                    DateWheel(days, dayCount, date.dayOfMonth - 1, "일", rowHeight, Modifier.weight(1f)) { "${it + 1}일" }
                }
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onDismiss, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
                    Text("취소", color = SettingsMuted, fontWeight = FontWeight.SemiBold)
                }
                VerticalDivider(Modifier.height(24.dp), color = SettingsOutline)
                TextButton(
                    onClick = { onConfirm(date) },
                    enabled = !years.isScrollInProgress && !months.isScrollInProgress && !days.isScrollInProgress,
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                    colors = ButtonDefaults.textButtonColors(contentColor = SettingsAccent),
                ) {
                    Text("완료", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun DateWheel(
    state: LazyListState,
    count: Int,
    selectedIndex: Int,
    label: String,
    rowHeight: Dp,
    modifier: Modifier,
    valueLabel: (Int) -> String,
) {
    val scope = rememberCoroutineScope()
    LazyColumn(
        modifier.height(rowHeight * 3).semantics { contentDescription = label },
        state = state,
        contentPadding = PaddingValues(vertical = rowHeight),
        flingBehavior = rememberSnapFlingBehavior(state, snapPosition = SnapPosition.Center),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        items(count) { index ->
            val active = index == selectedIndex
            Box(
                Modifier.fillMaxWidth().height(rowHeight)
                    .semantics { selected = active }
                    .clickable(role = Role.Button) { scope.launch { state.animateScrollToItem(index) } },
                contentAlignment = Alignment.Center,
            ) {
                Text(valueLabel(index), color = if (active) SettingsAccent else SettingsMuted,
                    fontSize = if (active) 24.sp else 20.sp, lineHeight = 30.sp,
                    maxLines = 1, fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                    textAlign = TextAlign.Center)
            }
        }
    }
}

private fun LazyListState.centeredIndex(): Int {
    val layout = layoutInfo
    val center = (layout.viewportStartOffset + layout.viewportEndOffset) / 2
    return layout.visibleItemsInfo.minByOrNull { abs(it.offset + it.size / 2 - center) }?.index ?: firstVisibleItemIndex
}
