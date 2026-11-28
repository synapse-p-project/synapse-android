package com.example.synapse.feature.discovery

import com.example.synapse.ui.theme.synapseColor
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.synapse.feature.today.LineIcon
import java.time.format.DateTimeFormatter
import java.util.Locale

private val Accent = Color(0xFF5B6BD6)
private val Ink: Color
    @Composable get() = synapseColor(Color(0xFF1F2433), Color(0xFFF0F1FA))
private val Muted: Color
    @Composable get() = synapseColor(Color(0xFF656B80), Color(0xFFB6BDD3))
private val Outline: Color
    @Composable get() = synapseColor(Color(0xFFE6E9F6), Color(0xFF373C55))
private val Lavender: Color
    @Composable get() = synapseColor(Color(0xFFEEF0FF), Color(0xFF282D4B))
private val DiscoveryTextStyle = TextStyle(
    fontFamily = FontFamily.SansSerif,
    letterSpacing = 0.sp,
    platformStyle = PlatformTextStyle(includeFontPadding = false),
)
private val EventDate = DateTimeFormatter.ofPattern("M월 d일", Locale.KOREAN)
private val FoundDate = DateTimeFormatter.ofPattern("M월 d일 H:mm", Locale.KOREAN)

internal enum class DiscoveryFilter(val label: String, val status: DiscoveryStatus?) {
    All("전체", null),
    New("새로운 발견", DiscoveryStatus.New),
    Registered("등록 완료", DiscoveryStatus.Registered),
    Archived("보관함", DiscoveryStatus.Archived),
}

internal fun discoveriesForFilter(
    entries: List<DiscoveryListEntry>,
    filter: DiscoveryFilter,
): List<DiscoveryListEntry> {
    val activeEntries = entries.filterNot { it.status == DiscoveryStatus.Archived }
    return if (filter == DiscoveryFilter.All) activeEntries else entries.filter { it.status == filter.status }
}

@Composable
internal fun AiDiscoveryListScreen(
    entries: List<DiscoveryListEntry>,
    initialFilter: DiscoveryFilter,
    bottomBar: @Composable () -> Unit,
    snackbarHostState: SnackbarHostState,
    onOpen: (String) -> Unit,
    onRestoreTest: (() -> Unit)?,
    onAnalyzeMessage: () -> Unit,
) {
    var filter by rememberSaveable(initialFilter) { mutableStateOf(initialFilter) }
    val activeEntries = discoveriesForFilter(entries, DiscoveryFilter.All)
    val visible = discoveriesForFilter(entries, filter)
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = bottomBar,
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            Column(
                Modifier.padding(start = 24.dp, top = 28.dp, end = 24.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text("AI 발견", style = DiscoveryTextStyle, color = Ink, fontSize = 32.sp, lineHeight = 40.sp, fontWeight = FontWeight.Bold)
                Text("메시지에서 발견한 일정 정보를 확인하세요.", style = DiscoveryTextStyle, color = Muted, fontSize = 15.sp, lineHeight = 22.sp)
                OutlinedButton(
                    onClick = onAnalyzeMessage,
                    border = BorderStroke(1.dp, Outline),
                    colors = ButtonDefaults.outlinedButtonColors(containerColor = MaterialTheme.colorScheme.surface, contentColor = Accent),
                ) {
                    Text("테스트 메시지 분석", style = DiscoveryTextStyle, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                }
            }
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 24.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                DiscoveryFilter.entries.forEach { option ->
                    val label = if (option == DiscoveryFilter.All) "전체 ${activeEntries.size}" else option.label
                    DiscoveryFilterChip(label, filter == option) { filter = option }
                }
            }
            if (filter == DiscoveryFilter.Archived && onRestoreTest != null) {
                TextButton(onClick = onRestoreTest, modifier = Modifier.padding(horizontal = 24.dp)) {
                    Text("테스트 발견 다시 표시", color = Accent)
                }
            }
            if (visible.isEmpty()) {
                Box(
                    Modifier.weight(1f).fillMaxWidth().padding(horizontal = 24.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(Modifier.verticalScroll(rememberScrollState())) {
                        FilterEmptyState(filter)
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentPadding = PaddingValues(start = 24.dp, top = 18.dp, end = 24.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    item {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            val heading = when (filter) {
                                DiscoveryFilter.All -> "발견한 정보"
                                DiscoveryFilter.New -> "새로운 발견"
                                DiscoveryFilter.Registered -> "등록된 정보"
                                DiscoveryFilter.Archived -> "보관한 정보"
                            }
                            Text(heading, Modifier.weight(1f).padding(end = 12.dp), style = DiscoveryTextStyle, color = Ink, fontSize = 18.sp, lineHeight = 25.sp, fontWeight = FontWeight.Bold)
                            Text("최신순", style = DiscoveryTextStyle, color = Muted, fontSize = 14.sp)
                        }
                    }
                    items(visible, key = { it.item.id }) { entry ->
                        DiscoveryListCard(entry) { onOpen(entry.item.id) }
                    }
                }
            }
        }
    }
}

@Composable
private fun DiscoveryFilterChip(label: String, active: Boolean, onClick: () -> Unit) {
    val bringIntoView = remember { BringIntoViewRequester() }
    LaunchedEffect(active) {
        if (active) {
            withFrameNanos { }
            bringIntoView.bringIntoView()
        }
    }
    Surface(
        onClick = onClick,
        modifier = Modifier.bringIntoViewRequester(bringIntoView).semantics { selected = active },
        color = if (active) Accent else MaterialTheme.colorScheme.surface,
        shape = CircleShape,
        border = if (active) null else BorderStroke(1.dp, Outline),
    ) {
        Box(Modifier.heightIn(min = 48.dp).padding(horizontal = 16.dp, vertical = 10.dp), contentAlignment = Alignment.Center) {
            Text(label, style = DiscoveryTextStyle, color = if (active) Color.White else Muted, fontSize = 15.sp, lineHeight = 21.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
@OptIn(ExperimentalLayoutApi::class)
private fun DiscoveryListCard(entry: DiscoveryListEntry, onClick: () -> Unit) {
    val item = entry.item
    val event = item.details
    val badgeLabel = when (entry.status) {
        DiscoveryStatus.New -> "미등록"
        DiscoveryStatus.Registered -> "등록 완료"
        DiscoveryStatus.Archived -> "보관됨"
    }
    val badgeColor = if (entry.status == DiscoveryStatus.Registered) synapseColor(Color(0xFF2F8F6B), Color(0xFF76CDA6)) else Accent
    Surface(onClick = onClick, color = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(16.dp), border = BorderStroke(1.dp, Outline)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            FlowRow(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    badgeLabel,
                    Modifier.padding(end = 8.dp)
                        .background(if (entry.status == DiscoveryStatus.Registered) synapseColor(Color(0xFFE6F4EE), Color(0xFF203B34)) else Lavender, CircleShape)
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                    style = DiscoveryTextStyle,
                    color = badgeColor,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(item.discoveredAt.format(FoundDate), Modifier.align(Alignment.CenterVertically), style = DiscoveryTextStyle, color = Muted, fontSize = 13.sp)
            }
            Text(event.title, style = DiscoveryTextStyle, color = Ink, fontSize = 19.sp, lineHeight = 26.sp, fontWeight = FontWeight.Bold)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    LineIcon("calendar", Muted, Modifier.size(14.dp))
                    val date = event.date?.format(EventDate) ?: "날짜 확인 필요"
                    val time = event.time?.format(DiscoveryTimeLabel) ?: "시간 확인 필요"
                    Text("$date · $time", style = DiscoveryTextStyle, color = Muted, fontSize = 15.sp, lineHeight = 22.sp)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    val tint = when (item.source) {
                        DiscoverySource.Sms -> synapseColor(Color(0xFF2F8F6B), Color(0xFF76CDA6))
                        DiscoverySource.KakaoTalk -> synapseColor(Color(0xFF9A7B0A), Color(0xFFE6C76D))
                        DiscoverySource.TestMessage, DiscoverySource.Example, DiscoverySource.DebugFixture -> Accent
                    }
                    LineIcon(item.source.icon, tint, Modifier.size(14.dp))
                    Text(item.source.label, style = DiscoveryTextStyle, color = Muted, fontSize = 14.sp, lineHeight = 20.sp)
                }
            }
        }
    }
}

@Composable
private fun FilterEmptyState(filter: DiscoveryFilter) {
    val title = when (filter) {
        DiscoveryFilter.All -> "발견한 정보가 없어요"
        DiscoveryFilter.Archived -> "보관한 정보가 없어요"
        DiscoveryFilter.Registered -> "등록 완료된 정보가 없어요"
        DiscoveryFilter.New -> "새로운 발견 정보가 없어요"
    }
    val description = when (filter) {
        DiscoveryFilter.Archived -> "발견 상세에서 보관한 정보를 여기서 다시 확인할 수 있어요."
        DiscoveryFilter.Registered -> "발견 정보에서 일정에 등록한 항목을 여기서 확인할 수 있어요."
        else -> "메시지에서 새로운 일정이 발견되면 여기에 표시돼요."
    }
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
    ) {
        Box(Modifier.size(56.dp).background(Lavender, CircleShape), contentAlignment = Alignment.Center) {
            LineIcon(if (filter == DiscoveryFilter.Archived) "archive" else "spark", Accent, Modifier.size(24.dp))
        }
        Text(title, style = DiscoveryTextStyle, color = Ink, fontSize = 19.sp, lineHeight = 26.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
        Text(description, style = DiscoveryTextStyle, color = Muted, fontSize = 15.sp, lineHeight = 22.sp, textAlign = TextAlign.Center)
    }
}
