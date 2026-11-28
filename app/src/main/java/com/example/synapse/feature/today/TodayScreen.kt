package com.example.synapse.feature.today

import com.example.synapse.ui.theme.synapseColor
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.synapse.ui.theme.SynapseTheme
import com.example.synapse.ui.navigation.BottomBar
import com.example.synapse.ui.navigation.MainTab
import com.example.synapse.feature.schedule.SampleSchedules
import com.example.synapse.feature.schedule.ScheduleEntry
import com.example.synapse.feature.schedule.todaySchedules
import com.example.synapse.ui.rememberDeviceDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.launch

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
    fontFamily = FontFamily.SansSerif,
    letterSpacing = 0.sp,
    platformStyle = PlatformTextStyle(includeFontPadding = false)
)
private val TimelineTime = DateTimeFormatter.ofPattern("h:mm", Locale.KOREAN)
private val TodayDateLabel = DateTimeFormatter.ofPattern("M월 d일 EEEE", Locale.KOREAN)

@Composable
internal fun TodayScreen(
    bottomBar: @Composable () -> Unit = { BottomBar(MainTab.Today) {} },
    discoveryCount: Int = 1,
    onOpenDiscovery: () -> Unit = {},
    onOpenArchive: () -> Unit = {},
    entries: List<ScheduleEntry> = SampleSchedules,
    onOpenSchedule: (String) -> Unit = {},
    onOpenScheduleTab: () -> Unit = {},
    onOpenSmsSettings: () -> Unit = {},
) {
    val date = if (LocalInspectionMode.current) SampleSchedules.first().event.date else rememberDeviceDate()
    val events = remember(entries, date) { todaySchedules(entries, date) }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    Scaffold(containerColor = MaterialTheme.colorScheme.background, snackbarHost = { SnackbarHost(snackbar) }, bottomBar = bottomBar) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(horizontal = 24.dp).padding(top = 28.dp, bottom = 32.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(style = ReferenceTextStyle, text = "오늘", color = Ink, fontSize = 28.sp, lineHeight = 36.sp, fontWeight = FontWeight.Bold)
                    Text(style = ReferenceTextStyle, text = date.format(TodayDateLabel), color = Muted, fontSize = 12.sp, lineHeight = 20.sp)
                }
                DiscoveryCard(discoveryCount, onOpenDiscovery, onOpenArchive)
            }
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SectionTitle("카테고리")
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Category("일정", "calendar", Accent, Lavender, Modifier.weight(1f), onOpenScheduleTab)
                    Category("SMS", "message", synapseColor(Color(0xFF2E9E8A), Color(0xFF63C8B6)), synapseColor(Color(0xFFE4F5F1), Color(0xFF193B36)), Modifier.weight(1f), onOpenSmsSettings)
                    Category("카카오톡", "chat", Color(0xFFD9A912), synapseColor(Color(0xFFFFF6D6), Color(0xFF3E3421)), Modifier.weight(1f)) {
                        if (snackbar.currentSnackbarData == null) {
                            scope.launch { snackbar.showSnackbar("카카오톡 화면은 준비 중입니다.") }
                        }
                    }
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    SectionTitle("오늘의 흐름")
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
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            color = MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, Outline),
                        ) {
                            Text(
                                text = "오늘 등록된 일정이 없어요.",
                                modifier = Modifier.padding(16.dp),
                                style = ReferenceTextStyle,
                                color = Muted,
                                fontSize = 13.sp,
                                lineHeight = 20.sp,
                            )
                        }
                    }
                    events.forEachIndexed { index, entry ->
                        TimelineRow(entry, index == 0, index == events.lastIndex) { onOpenSchedule(entry.id) }
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionTitle(label: String) { Text(style = ReferenceTextStyle, text = label, color = Ink, fontSize = 16.sp, lineHeight = 20.sp, fontWeight = FontWeight.Bold) }

// The first SVG frame is 280.8 x 607.68 at 72% scale (390 x 844 logical units).
// Its AI card is 342 x 152, with 24-unit corners and 16-unit inner side padding.
@Composable
private fun DiscoveryCard(count: Int, onOpen: () -> Unit, onOpenArchive: () -> Unit) {
    Surface(onClick = onOpen, color = Lavender, shape = RoundedCornerShape(24.dp), border = BorderStroke(1.dp, synapseColor(Color(0xFFDDE2F8), Color(0xFF373C55)))) {
        Box(Modifier.fillMaxWidth()) {
            Canvas(Modifier.matchParentSize()) {
                // The two clipped decorative circles retain the SVG's radius and edge offsets.
                drawCircle(Accent.copy(alpha = .07f), 84.dp.toPx(), Offset(size.width - 26.dp.toPx(), 8.dp.toPx()))
                drawCircle(Accent.copy(alpha = .06f), 58.dp.toPx(), Offset(size.width + 12.dp.toPx(), 126.dp.toPx()))
            }
            Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                Row(Modifier.height(28.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(28.dp).background(MaterialTheme.colorScheme.surface, CircleShape), contentAlignment = Alignment.Center) {
                        LineIcon("spark", Accent, Modifier.size(16.dp))
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(style = ReferenceTextStyle, text = "AI 발견", color = Accent, fontSize = 13.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold)
                }
                Spacer(Modifier.height(4.dp))
                Text(style = ReferenceTextStyle, text = if (count == 0) "새로 발견한 정보가 없어요" else "중요한 일정과 할 일을\n대화에서 정리했어요.", color = Ink, fontSize = 18.sp, lineHeight = 24.sp, fontWeight = FontWeight.Bold, minLines = 2)
                Spacer(Modifier.height(12.dp))
                CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides 0.dp) {
                    Button(onClick = if (count == 0) onOpenArchive else onOpen, modifier = Modifier.fillMaxWidth().height(36.dp), shape = RoundedCornerShape(12.dp), colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.surface, contentColor = Accent), contentPadding = PaddingValues(0.dp)) {
                        Text(style = ReferenceTextStyle, text = if (count == 0) "보관함 보기" else "발견한 정보 ${count}개 확인", fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
            IconButton(onClick = onOpenArchive, modifier = Modifier.align(Alignment.TopEnd).padding(top = 2.dp, end = 4.dp).size(48.dp)) {
                LineIcon("archive", Muted, Modifier.size(16.dp).semantics { contentDescription = "보관함 열기" })
            }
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

@Composable
private fun TimelineRow(entry: ScheduleEntry, isFirst: Boolean, isLast: Boolean, onClick: () -> Unit) {
    val cardSurface = MaterialTheme.colorScheme.surface
    val timelineOutline = Outline
    val badgeHighlight = Lavender
    val event = entry.event
    Row(Modifier.fillMaxWidth().heightIn(min = 76.dp).height(IntrinsicSize.Min), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.width(40.dp)) {
            Text(style = ReferenceTextStyle, text = if (event.time.hour < 12) "오전" else "오후", color = Muted, fontSize = 11.sp, lineHeight = 14.sp)
            Text(style = ReferenceTextStyle, text = event.time.format(TimelineTime), color = Ink, fontSize = 13.sp, lineHeight = 16.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
        }
        Canvas(Modifier.width(6.dp).fillMaxHeight()) {
            drawLine(timelineOutline, Offset(center.x, if (isFirst) 4.dp.toPx() else 0f), Offset(center.x, size.height + if (isLast) -2.dp.toPx() else 12.dp.toPx()), 2.dp.toPx())
            drawCircle(cardSurface, 6.dp.toPx())
            drawCircle(Accent, 6.dp.toPx(), style = Stroke(3.dp.toPx()))
        }
        Spacer(Modifier.width(16.dp))
        Surface(onClick = onClick, modifier = Modifier.weight(1f).heightIn(min = 76.dp), color = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(16.dp), border = BorderStroke(1.dp, Outline)) {
            Row(Modifier.padding(horizontal = 16.dp, vertical = 14.dp).heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(style = ReferenceTextStyle, text = event.title, color = Ink, fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.Bold)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        LineIcon("pin", Muted, Modifier.size(12.dp))
                        Text(style = ReferenceTextStyle, text = entry.todayPlace, color = Muted, fontSize = 12.sp, lineHeight = 18.sp)
                    }
                }
                if (entry.isSample) {
                    Text(
                        style = ReferenceTextStyle,
                        text = "예시",
                        modifier = Modifier.background(Lavender, CircleShape).padding(horizontal = 8.dp, vertical = 4.dp),
                        color = Ink,
                        fontSize = 11.sp,
                        lineHeight = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                } else if (entry.source == "AI 발견") {
                    Box(Modifier.width(51.dp).height(24.dp)) {
                        Canvas(Modifier.matchParentSize()) {
                            drawRoundRect(
                                brush = Brush.linearGradient(
                                    listOf(badgeHighlight, Accent),
                                    start = Offset.Zero,
                                    end = Offset(18.46.dp.toPx(), 39.33.dp.toPx())
                                ),
                                cornerRadius = androidx.compose.ui.geometry.CornerRadius(12.dp.toPx())
                            )
                        }
                        Row(Modifier.align(Alignment.Center), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                            LineIcon("spark", Color.White, Modifier.size(12.dp))
                            Text(style = ReferenceTextStyle, text = "AI", color = Color.White, fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

// Original icon paths from the first SVG frame; text and cards remain Compose components.
private data class IconOutline(val x: Float, val y: Float, val viewport: Float, val paths: List<Pair<String, Float>>)
private val iconOutlines = mapOf(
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
    "archive" to IconOutline(0f, 0f, 16f, listOf(
        "M1.5 2.5H14.5V6H1.5Z M3 6V13.5H13V6 M6.25 8.5H9.75" to 1.25f,
    )),
    "pin" to IconOutline(115.44f, 398.24f, 8.64f, listOf(
        "M119.763 406.555C119.763 406.555 122.495 404.135 122.495 402.262C122.495 401.537 122.207 400.843 121.695 400.33C121.182 399.818 120.487 399.53 119.763 399.53C119.038 399.53 118.344 399.818 117.831 400.33C117.319 400.843 117.031 401.537 117.031 402.262C117.031 404.135 119.763 406.555 119.763 406.555Z" to 0.78048f,
        "M120.738 402.262C120.738 402.801 120.302 403.237 119.763 403.237C119.224 403.237 118.787 402.801 118.787 402.262C118.787 401.723 119.224 401.286 119.763 401.286C120.302 401.286 120.738 401.723 120.738 402.262Z" to 0.78048f,
    )),

)

@Composable
internal fun LineIcon(kind: String, tint: Color, modifier: Modifier) {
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
private fun TodayPreview() { SynapseTheme(darkTheme = false) { TodayScreen() } }
