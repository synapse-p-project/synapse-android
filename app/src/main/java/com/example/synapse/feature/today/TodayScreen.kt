package com.example.synapse.feature.today

import com.example.synapse.feature.task.*
import com.example.synapse.feature.schedule.AgendaCard
import com.example.synapse.ui.theme.synapseColor
import com.example.synapse.ui.theme.SuitFontFamily
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.synapse.ui.theme.SynapseTheme
import com.example.synapse.ui.navigation.BottomBar
import com.example.synapse.ui.navigation.MainTab
import com.example.synapse.feature.discovery.*
import com.example.synapse.feature.schedule.ScheduleActionButton
import com.example.synapse.feature.schedule.ScheduleHighlight
import com.example.synapse.feature.schedule.TaskHighlight
import androidx.compose.foundation.lazy.*
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.platform.LocalDensity
import com.example.synapse.feature.schedule.SampleSchedules
import com.example.synapse.feature.schedule.ScheduleEntry
import com.example.synapse.ui.rememberDeviceDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

private val Accent = Color(0xFF5B6BD6)
private val Ink: Color
    @Composable get() = synapseColor(Color(0xFF1F2433), Color(0xFFF0F1FA))
private val Muted: Color
    @Composable get() = synapseColor(Color(0xFF656B80), Color(0xFFB6BDD3))
private val Lavender: Color
    @Composable get() = synapseColor(Color(0xFFEEF0FF), Color(0xFF282D4B))
private val Outline: Color
    @Composable get() = synapseColor(Color(0xFFE6E9F6), Color(0xFF373C55))
// Text remains real Compose text. The SVG outlines have no recoverable font metadata.
private val ReferenceTextStyle = TextStyle(
    fontFamily = SuitFontFamily,
    letterSpacing = 0.sp,
    platformStyle = PlatformTextStyle(includeFontPadding = false)
)
private val TodayDateLabel = DateTimeFormatter.ofPattern("M월 d일 EEEE", Locale.KOREAN)

@Composable
internal fun TodayScreen(
    bottomBar: @Composable () -> Unit = { BottomBar(MainTab.Today) {} },
    discoveries: List<DiscoveryListEntry> = emptyList(),
    focusDiscoveryId: String? = null,
    onCardFocused: () -> Unit = {},
    onDetail: (String) -> Unit = {},
    onRegister: (DiscoveryItem) -> Unit = {},
    onOpenDiscovery: () -> Unit = {},
    entries: List<ScheduleEntry> = emptyList(),
    onOpenSchedule: (String) -> Unit = {},
    tasks: List<TaskEntry> = emptyList(),
    onOpenTask: (String) -> Unit = {},
    onOpenScheduleTab: () -> Unit = {},
    onOpenDiscoveryCategory: (DiscoverySource?) -> Unit = {},
) {
    val date = if (LocalInspectionMode.current) SampleSchedules.first().event.date else rememberDeviceDate()
    val events = remember(entries, tasks, date) { agenda(entries, tasks).filter { it.date == date } }
    val taskCount = events.count { it is AgendaItem.Task }
    Scaffold(containerColor = MaterialTheme.colorScheme.background, bottomBar = bottomBar) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(horizontal = 24.dp).padding(top = 28.dp, bottom = 32.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(style = ReferenceTextStyle, text = "오늘", color = Ink, fontSize = 28.sp, lineHeight = 36.sp, fontWeight = FontWeight.Bold)
                    Text(style = ReferenceTextStyle, text = date.format(TodayDateLabel), color = Muted, fontSize = 12.sp, lineHeight = 20.sp)
                }
                DiscoverySlider(discoveries, focusDiscoveryId, onCardFocused, onOpenDiscovery, onDetail, onRegister)
            }
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SectionTitle("카테고리")
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Category("AI 발견", "spark", Accent, Lavender, Modifier.weight(1f)) { onOpenDiscoveryCategory(null) }
                    Category("카카오톡", "chat", Color(0xFFD9A912), synapseColor(Color(0xFFFFF6D6), Color(0xFF3E3421)), Modifier.weight(1f)) {
                        onOpenDiscoveryCategory(DiscoverySource.KakaoTalk)
                    }
                    Category("SMS", "message", synapseColor(Color(0xFF2E9E8A), Color(0xFF63C8B6)), synapseColor(Color(0xFFE4F5F1), Color(0xFF193B36)), Modifier.weight(1f)) {
                        onOpenDiscoveryCategory(DiscoverySource.Sms)
                    }
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                HorizontalDivider(color = Outline)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f).padding(end = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        SectionTitle("오늘의 흐름")
                        Text("일정 ${events.size - taskCount}개 · 할 일 ${taskCount}개", color = Muted, fontSize = 12.sp)
                    }
                    CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides 0.dp) {
                        TextButton(onClick = onOpenScheduleTab, modifier = Modifier.height(20.dp), contentPadding = PaddingValues(0.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(style = ReferenceTextStyle, text = "전체 일정 보기", fontSize = 12.sp, lineHeight = 16.sp, color = Accent)
                                LineIcon("chevron", Accent, Modifier.size(12.dp))
                            }
                        }
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (events.isEmpty()) {
                        Column(
                            Modifier.fillMaxWidth().padding(vertical = 16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            LineIcon("calendar-check", Muted.copy(alpha = .75f), Modifier.size(30.dp))
                            Text("오늘 등록된 일정과 할 일이 없어요.", style = ReferenceTextStyle,
                                color = Muted, fontSize = 13.sp, lineHeight = 20.sp, textAlign = TextAlign.Center)
                        }
                    }
                    events.forEach { item ->
                        AgendaCard(item, showSchedulePlace = false, onOpenSchedule = onOpenSchedule, onOpenTask = onOpenTask)
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionTitle(label: String) { Text(style = ReferenceTextStyle, text = label, color = Ink, fontSize = 16.sp, lineHeight = 20.sp, fontWeight = FontWeight.Bold) }

internal fun pendingDiscoveryCount(entries: List<DiscoveryListEntry>) =
    entries.count { it.status == DiscoveryStatus.New }

@Composable
private fun DiscoverySlider(
    entries: List<DiscoveryListEntry>,
    focusId: String?,
    onFocused: () -> Unit,
    onOpen: () -> Unit,
    onDetail: (String) -> Unit,
    onRegister: (DiscoveryItem) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            val pending = pendingDiscoveryCount(entries)
            Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("AI 발견", style = ReferenceTextStyle, color = Ink, fontSize = 20.sp,
                    lineHeight = 26.sp, fontWeight = FontWeight.Bold)
                if (pending > 0) {
                    Text(pending.toString(), Modifier.background(Lavender, CircleShape)
                        .padding(horizontal = 7.dp, vertical = 2.dp)
                        .semantics { contentDescription = "미등록 발견 정보 " + pending + "개" },
                        style = ReferenceTextStyle, color = DiscoveryAccent, fontWeight = FontWeight.SemiBold,
                        fontSize = 12.sp, lineHeight = 16.sp)
                }
            }
            TextButton(onClick = onOpen) {
                Text("전체 보기")
                Spacer(Modifier.width(4.dp))
                LineIcon("chevron", MaterialTheme.colorScheme.primary, Modifier.size(12.dp))
            }
        }
        if (entries.isEmpty()) {
            Text("새로 발견한 정보가 없어요", color = Muted, fontSize = 14.sp)
            return@Column
        }
        val state = rememberLazyListState()
        LaunchedEffect(focusId) {
            if (focusId == null) return@LaunchedEffect
            val index = entries.indexOfFirst { it.item.id == focusId }
            if (index >= 0) state.scrollToItem(index)
            onFocused()
        }
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val density = LocalDensity.current
            val widths = with(density) {
                discoveryWidths(entries.size, constraints.maxWidth, 10.dp.roundToPx(), 128.dp.roundToPx())
            }
            val sizes = rememberCardSizes(entries, widths.first)
            LazyRow(state = state, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                itemsIndexed(entries, key = { _, entry -> entry.item.id }) { index, entry ->
                    val width = with(density) { (if (index == 1) widths.second else widths.first).toDp() }
                    DiscoveryCard(entry, Modifier.width(width), sizes, onDetail, onRegister)
                }
            }
        }
        if (entries.size > 2) DiscoveryIndicator(state, Modifier.align(Alignment.CenterHorizontally))
    }
}

internal data class DiscoveryPosition(val count: Int, val selected: Int)

internal fun discoveryPosition(
    itemCount: Int, itemWidth: Int, gap: Int, viewport: Int, firstIndex: Int, firstOffset: Int,
): DiscoveryPosition? {
    if (itemCount <= 2 || itemWidth <= 0 || viewport <= 0) return null
    // The final card often travels less than a full stride. Include that partial step.
    val stride = itemWidth.toLong() + gap
    val range = stride * itemCount - gap - viewport
    if (range <= 0) return null
    val steps = ((range + stride - 1) / stride).coerceAtMost(4).toInt()
    val offset = (firstIndex * stride - firstOffset).coerceIn(0L, range)
    return DiscoveryPosition(steps + 1, (offset.toDouble() / range * steps).roundToInt())
}

@Composable
private fun DiscoveryIndicator(state: LazyListState, modifier: Modifier) {
    val position by remember(state) {
        derivedStateOf {
            val layout = state.layoutInfo
            val first = layout.visibleItemsInfo.firstOrNull() ?: return@derivedStateOf null
            discoveryPosition(layout.totalItemsCount, first.size, layout.mainAxisItemSpacing,
                layout.viewportSize.width, first.index, first.offset)
        }
    }
    val visible = position ?: return
    Row(modifier.height(5.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        repeat(visible.count) { index ->
            val emphasis by animateFloatAsState(
                targetValue = if (index == visible.selected) 1f else 0f,
                animationSpec = tween(160), label = "발견 카드 위치",
            )
            Spacer(Modifier.width(5.dp + 12.dp * emphasis).fillMaxHeight()
                .background(lerp(Lavender, MaterialTheme.colorScheme.primary, emphasis), CircleShape))
        }
    }
}

private val CardDate = DateTimeFormatter.ofPattern("M월 d일 (E)", Locale.KOREAN)

// Split the remaining pixel between the two cards instead of rounding both up.
internal fun discoveryWidths(count: Int, available: Int, gap: Int, minimum: Int): Pair<Int, Int> {
    if (count == 0) return 0 to 0
    if (count == 2) {
        val space = (available - gap).coerceAtLeast(0)
        return space / 2 to space - space / 2
    }
    val width = ((available - 2 * gap) / 2.16f).roundToInt().coerceAtLeast(minimum)
    return width to width
}

private val DiscoveryAccent: Color
    @Composable get() = synapseColor(Accent, Color(0xFFBFC8F6))
private val CardPadding = 12.dp
private val CardTitleStyle = ReferenceTextStyle.copy(
    fontSize = 16.sp, lineHeight = 21.sp, fontWeight = FontWeight.SemiBold,
)
private val CardInfoStyle = ReferenceTextStyle.copy(fontSize = 12.sp, lineHeight = 16.sp)
private val CardDateStyle = CardInfoStyle.copy(fontSize = 13.sp, lineHeight = 17.sp)

private val DiscoveryItem.cardDate get() = details.date?.format(CardDate) ?: "날짜 확인 필요"
private val DiscoveryItem.cardTime get() = details.time?.format(DiscoveryTimeLabel)
    ?: if (type == DiscoveryType.Task) "시간 미정" else "시간 확인 필요"
private val DiscoveryItem.cardSource get() =
    if (source == DiscoverySource.TestMessage) "테스트 메시지" else source.label

private val DiscoveryListEntry.actionLabel get() = when {
    taskInTrash -> "할 일 휴지통"
    scheduleInTrash -> "일정 휴지통"
    status == DiscoveryStatus.Registered -> "등록 완료"
    else -> "등록하기"
}

private data class CardSizes(val body: Dp, val buttonLines: Int)

@Composable
private fun rememberCardSizes(entries: List<DiscoveryListEntry>, width: Int): CardSizes {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val buttonStyle = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
    return remember(entries, width, measurer, density, buttonStyle) {
        with(density) {
            val inner = width - 2 * CardPadding.roundToPx()
            val sourceBounds = Constraints(maxWidth = (inner - 13.dp.roundToPx() - 4.dp.roundToPx()).coerceAtLeast(1))
            val bounds = Constraints(maxWidth = inner.coerceAtLeast(1))
            // Match the tallest content at the current font scale, without reserving a second title line.
            val body = entries.maxOf { entry ->
                val title = measurer.measure(entry.item.details.title, CardTitleStyle, maxLines = 2,
                    overflow = TextOverflow.Ellipsis, constraints = bounds)
                val date = measurer.measure(entry.item.cardDate, CardDateStyle, constraints = bounds)
                val time = measurer.measure(entry.item.cardTime, CardInfoStyle, constraints = bounds)
                val source = measurer.measure(entry.item.cardSource, CardInfoStyle, constraints = sourceBounds)
                title.size.height + date.size.height + time.size.height + maxOf(source.size.height, 13.dp.roundToPx())
            }
            val lines = entries.distinctBy { it.actionLabel }.maxOf { entry ->
                val icon = if (entry.taskInTrash || entry.scheduleInTrash) 0 else 14.dp.roundToPx() + 4.dp.roundToPx()
                val labelWidth = (inner - 2 * 2.dp.roundToPx() - icon).coerceAtLeast(1)
                measurer.measure(entry.actionLabel, buttonStyle, constraints = Constraints(maxWidth = labelWidth)).lineCount
            }
            CardSizes((body + 4 * 4.dp.roundToPx()).toDp(), lines)
        }
    }
}

@Composable
private fun DiscoveryCard(entry: DiscoveryListEntry, modifier: Modifier, sizes: CardSizes,
    onDetail: (String) -> Unit, onRegister: (DiscoveryItem) -> Unit) {
    val item = entry.item
    val task = item.type == DiscoveryType.Task
    val highlight = if (task) TaskHighlight else ScheduleHighlight
    val tint = if (task) synapseColor(TaskMint, Color(0xFF8FDBC4)) else Accent
    val trash = entry.taskInTrash || entry.scheduleInTrash
    val registered = entry.status == DiscoveryStatus.Registered
    Surface(onClick = { onDetail(item.id) }, modifier = modifier,
        shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surface) {
        Column(Modifier.padding(CardPadding)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                LineIcon(if (task) "checklist" else "calendar", tint, Modifier.size(15.dp))
                Spacer(Modifier.width(5.dp))
                Text(item.type.label, Modifier.drawBehind {
                    drawRoundRect(highlight, Offset(0f, size.height - 4.dp.toPx()),
                        Size(size.width, 5.dp.toPx()), CornerRadius(3.dp.toPx()))
                }, style = ReferenceTextStyle, fontSize = 13.sp, lineHeight = 15.sp,
                    fontWeight = FontWeight.SemiBold, maxLines = 1, color = Ink)
                Spacer(Modifier.weight(1f))
                LineIcon("arrow-up-right", Muted, Modifier.size(15.dp))
            }
            Column(Modifier.padding(top = 8.dp, bottom = 12.dp).heightIn(min = sizes.body),
                verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(item.details.title, Modifier.padding(bottom = 4.dp), style = CardTitleStyle, color = Ink,
                    maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(item.cardDate, style = CardDateStyle, color = Muted)
                Text(item.cardTime, style = CardInfoStyle, color = Muted.copy(alpha = .88f))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    LineIcon("message", Muted, Modifier.size(13.dp))
                    Text(item.cardSource, style = CardInfoStyle, color = Muted)
                }
            }
            ScheduleActionButton(
                label = entry.actionLabel, compactLines = sizes.buttonLines,
                onClick = { onRegister(item) }, enabled = !registered && !trash,
                compact = true, done = registered && !trash,
                container = Lavender, foreground = DiscoveryAccent,
            )
        }
    }
}

@Composable
private fun Category(label: String, icon: String, tint: Color, background: Color, modifier: Modifier, onClick: () -> Unit) {
    Surface(onClick = onClick, modifier = modifier, color = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(16.dp), border = BorderStroke(1.dp, Outline)) {
        Column(Modifier.padding(horizontal = 2.dp, vertical = 10.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Box(Modifier.size(32.dp).background(background, CircleShape), contentAlignment = Alignment.Center) { LineIcon(icon, tint, Modifier.size(18.dp)) }
            Text(style = ReferenceTextStyle, text = label, color = Ink, fontSize = 12.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
        }
    }
}

// Original icon paths from the first SVG frame; text and cards remain Compose components.
private data class IconOutline(val x: Float, val y: Float, val viewport: Float, val paths: List<Pair<String, Float>>)
private fun lineOutline(path: String) = IconOutline(0f, 0f, 24f, listOf(path to 1.8f))

private val iconOutlines = mapOf(
    "heart" to lineOutline(
        "M12 21L4 13C-1 8 4 1 9 4Q11 5 12 7Q13 5 15 4C20 1 25 8 20 13Z",
    ),
    "shopping-bag" to lineOutline(
        "M5 7H19L21 19Q21 21 19 21H5Q3 21 3 19ZM9 10V6A3 3 0 0 1 15 6V10",
    ),
    "airplane" to lineOutline(
        "M9 15L3 12L5 10L12 11L18 5Q20 3 21 4Q22 5 20 7L14 13L15 20L13 22L10 16L6 19L4 18Z",
    ),
    "arrow-up-right" to lineOutline("M5 19L19 5M6 5H19V18"),
    "plus" to lineOutline("M4 12H20M12 4V20"),
    "document-edit" to lineOutline(
        "M10 21H5Q3 21 3 19V5Q3 3 5 3H13L18 8V10M13 3V8H18M7 11H12M7 15H9" +
            "M13 18L20 11L23 14L16 21L12 22ZM18 13L21 16",
    ),
    "person" to lineOutline(
        "M16 7A4 4 0 1 1 8 7A4 4 0 1 1 16 7ZM4 21V19C4 12 20 12 20 19V21",
    ),
    "school" to lineOutline(
        "M2 9L12 4L22 9L12 14ZM6 11V17Q12 22 18 17V11M22 9V16",
    ),
    "briefcase" to lineOutline(
        "M4 7H20Q22 7 22 9V18Q22 20 20 20H4Q2 20 2 18V9Q2 7 4 7ZM8 7V5Q8 3 10 3H14Q16 3 16 5V7M2 12Q12 16 22 12M12 13V15",
    ),
    "people" to lineOutline(
        "M12.5 7.5A3.5 3.5 0 1 1 5.5 7.5A3.5 3.5 0 1 1 12.5 7.5ZM2 20V18C2 12 16 12 16 18V20M16 4.2C20 5 20 10 16 11M18 14C21 14.5 22 16 22 18V20",
    ),
    "more-horizontal" to lineOutline(
        "M6 12A1 1 0 1 1 4 12A1 1 0 1 1 6 12ZM13 12A1 1 0 1 1 11 12A1 1 0 1 1 13 12ZM20 12A1 1 0 1 1 18 12A1 1 0 1 1 20 12Z",
    ),
    "bell" to IconOutline(0f, 0f, 24f, listOf(
        "M5 17H19L17 14V10A5 5 0 0 0 7 10V14ZM10 20C10.5 21.4 13.5 21.4 14 20" to 1.8f,
    )),
    "check" to IconOutline(0f, 0f, 24f, listOf(
        "M5 12L10 17L19 8" to 2f,
    )),
    "chevron" to IconOutline(295.438f, 343.996f, 8.64f, listOf(
        "M298.498 345.798L301.017 348.316L298.498 350.835" to 0.923472f,
    )),
    "spark" to IconOutline(73.68f, 140.24f, 11.52f, listOf(
        "M78.9628 141.681L79.8752 144.13L82.3244 145.042L79.8752 145.955L78.9628 148.404L78.0503 145.955L75.6011 145.042L78.0503 144.13L78.9628 141.681Z" to 0.96048f,
        "M82.8046 147.443V148.644M82.8046 148.644V149.845M82.8046 148.644H81.604M82.8046 148.644H84.0052" to 0.96048f,
    )),
    "calendar-check" to IconOutline(0f, 0f, 24f, listOf(
        "M5 5H19Q21 5 21 7V19Q21 21 19 21H5Q3 21 3 19V7Q3 5 5 5ZM8 3V7M16 3V7M3 10H21M8.5 15L11 17.5L15.5 13" to 1.75f,
    )),
    "calendar" to IconOutline(90.96f, 283.52f, 12.96f, listOf(
        "M94.2001 286.22H100.68C101.575 286.22 102.3 286.945 102.3 287.84V293.24C102.3 294.134 101.575 294.86 100.68 294.86H94.2001C93.3054 294.86 92.5801 294.134 92.5801 293.24V287.84C92.5801 286.945 93.3054 286.22 94.2001 286.22Z" to 1.08f,
        "M95.2801 285.14V287.3M99.6001 285.14V287.3M92.5801 288.92H102.3" to 1.08f,
    )),
    "message" to IconOutline(175.92f, 283.52f, 12.96f, listOf(
        "M187.26 291.62C187.26 291.906 187.146 292.181 186.944 292.383C186.741 292.586 186.466 292.7 186.18 292.7H180.24L177.54 294.86V286.22C177.54 285.933 177.654 285.659 177.856 285.456C178.059 285.253 178.334 285.14 178.62 285.14H186.18C186.466 285.14 186.741 285.253 186.944 285.456C187.146 285.659 187.26 285.933 187.26 286.22V291.62Z" to 1.08f,
    )),
    "chat" to IconOutline(260.88f, 283.52f, 12.96f, listOf(
        "M267.36 285.14C264.552 285.14 262.5 286.868 262.5 289.028C262.5 290.378 263.364 291.566 264.66 292.268L264.12 294.32L266.442 292.97C266.766 293.024 267.036 293.024 267.36 293.024C270.168 293.024 272.22 291.296 272.22 289.028C272.22 286.76 270.168 285.14 267.36 285.14Z" to 1.08f,
    )),
    "home" to IconOutline(80.88f, 600.32f, 15.84f, listOf(
        "M82.8608 607.252L88.803 602.3L94.7452 607.252V613.524C94.7452 613.699 94.6756 613.867 94.5518 613.991C94.428 614.115 94.26 614.184 94.0849 614.184H90.7837V610.223H86.8223V614.184H83.5211C83.346 614.184 83.178 614.115 83.0542 613.991C82.9304 613.867 82.8608 613.699 82.8608 613.524V607.252Z" to 1.32048f,
    )),
    "settings" to IconOutline(268.08f, 600.32f, 15.84f, listOf(
        "M270.721 604.941H276.663M280.624 604.941H281.285M270.721 611.544H271.381M275.342 611.544H281.285" to 1.32048f,
        "M280.294 604.942C280.294 605.853 279.555 606.592 278.644 606.592C277.732 606.592 276.993 605.853 276.993 604.942C276.993 604.03 277.732 603.291 278.644 603.291C279.555 603.291 280.294 604.03 280.294 604.942Z" to 1.32048f,
        "M275.012 611.544C275.012 612.456 274.273 613.195 273.362 613.195C272.45 613.195 271.711 612.456 271.711 611.544C271.711 610.633 272.45 609.894 273.362 609.894C274.273 609.894 275.012 610.633 275.012 611.544Z" to 1.32048f,
    )),
    "pin" to IconOutline(115.44f, 398.24f, 8.64f, listOf(
        "M119.763 406.555C119.763 406.555 122.495 404.135 122.495 402.262C122.495 401.537 122.207 400.843 121.695 400.33C121.182 399.818 120.487 399.53 119.763 399.53C119.038 399.53 118.344 399.818 117.831 400.33C117.319 400.843 117.031 401.537 117.031 402.262C117.031 404.135 119.763 406.555 119.763 406.555Z" to 0.78048f,
        "M120.738 402.262C120.738 402.801 120.302 403.237 119.763 403.237C119.224 403.237 118.787 402.801 118.787 402.262C118.787 401.723 119.224 401.286 119.763 401.286C120.302 401.286 120.738 401.723 120.738 402.262Z" to 0.78048f,
    )),

)

@Composable
internal fun LineIcon(kind: String, tint: Color, modifier: Modifier) {
    if (kind == "checklist") {
        Canvas(modifier) {
            val stroke = size.width / 12f
            for (y in listOf(.28f, .5f, .72f)) {
                val joint = Offset(size.width * .24f, size.height * (y + .055f))
                drawLine(tint, Offset(size.width * .15f, size.height * y), joint, stroke, StrokeCap.Round)
                drawLine(tint, joint, Offset(size.width * .37f, size.height * (y - .07f)), stroke, StrokeCap.Round)
                drawLine(tint, Offset(size.width * .51f, size.height * y), Offset(size.width * .86f, size.height * y), stroke, StrokeCap.Round)
            }
        }
        return
    }
    val outline = iconOutlines.getValue(kind)
    val paths = remember(kind) {
        outline.paths.map { (data, width) -> PathParser().parsePathString(data).toPath() to width }
    }
    Canvas(modifier) {
        withTransform({
            scale(size.minDimension / outline.viewport, size.minDimension / outline.viewport, pivot = Offset.Zero)
            translate(-outline.x, -outline.y)
        }) {
            paths.forEach { (path, width) ->
                drawPath(path, tint, style = Stroke(width, cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
        }
    }
}

@Preview(name = "Pixel 7 · 오늘", showBackground = true, widthDp = 412, heightDp = 915)
@Composable
private fun TodayPreview() { SynapseTheme(darkTheme = false) { TodayScreen(entries = SampleSchedules) } }
