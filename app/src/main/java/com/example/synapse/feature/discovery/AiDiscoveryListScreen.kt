package com.example.synapse.feature.discovery

import com.example.synapse.feature.category.CategoryLabel
import com.example.synapse.feature.task.TaskTypeBadge
import com.example.synapse.ui.DiscoveryBadge
import com.example.synapse.ui.NoticeSnackbarHost
import com.example.synapse.ui.rememberDeviceDate
import androidx.compose.foundation.lazy.rememberLazyListState
import com.example.synapse.ui.navigation.ScreenHeader
import com.example.synapse.ui.theme.synapseColor
import com.example.synapse.ui.theme.SuitFontFamily
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.synapse.feature.today.LineIcon
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.launch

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
    fontFamily = SuitFontFamily,
    letterSpacing = 0.sp,
    platformStyle = PlatformTextStyle(includeFontPadding = false),
)
private val EventDate = DateTimeFormatter.ofPattern("M월 d일", Locale.KOREAN)
private val DeletedThisYear = DateTimeFormatter.ofPattern("M월 d일 · a h:mm", Locale.KOREAN)
private val DeletedOtherYear = DateTimeFormatter.ofPattern("yyyy년 M월 d일 · a h:mm", Locale.KOREAN)
private val FoundDate = DateTimeFormatter.ofPattern("M월 d일 H:mm", Locale.KOREAN)

internal fun formatTrashDeletionDate(date: ZonedDateTime, currentYear: Int): String =
    date.format(if (date.year == currentYear) DeletedThisYear else DeletedOtherYear)

internal enum class DiscoveryFilter(val label: String, val status: DiscoveryStatus?) {
    All("전체", null),
    New("새로운 발견", DiscoveryStatus.New),
    Registered("등록 완료", DiscoveryStatus.Registered),
}

internal fun discoveriesForFilter(
    entries: List<DiscoveryListEntry>,
    filter: DiscoveryFilter,
    source: DiscoverySource? = null,
): List<DiscoveryListEntry> {
    return entries.filter { entry ->
        (source == null || entry.item.source == source) &&
            (filter.status == null || entry.status == filter.status)
    }
}

@Composable
internal fun AiDiscoveryListScreen(
    entries: List<DiscoveryListEntry>,
    initialFilter: DiscoveryFilter,
    source: DiscoverySource?,
    bottomBar: @Composable () -> Unit,
    onBack: () -> Unit,
    onOpen: (String) -> Unit,
    onAnalyzeMessage: (() -> Unit)?,
    trashEntries: List<TrashEntry>,
    onRestore: suspend (TrashKey) -> Boolean,
    onPermanentlyDelete: (TrashKey) -> Unit,
    onEmptyTrash: () -> Unit,
) {
    var filter by rememberSaveable(initialFilter) { mutableStateOf(initialFilter) }
    var showTrash by rememberSaveable { mutableStateOf(false) }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    val activeEntries = discoveriesForFilter(entries, DiscoveryFilter.All, source)
    val visible = discoveriesForFilter(entries, filter, source)
    val description = when (source) {
        DiscoverySource.KakaoTalk -> "카카오톡에서 발견한 일정과 할 일을 확인하세요."
        DiscoverySource.Sms -> "SMS에서 발견한 일정과 할 일을 확인하세요."
        else -> "메시지에서 발견한 일정과 할 일을 확인하세요."
    }
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            val title = when (source) {
                DiscoverySource.KakaoTalk, DiscoverySource.Sms -> source.label
                else -> "AI 발견"
            }
            ScreenHeader(title, onBack)
        },
        bottomBar = bottomBar,
        snackbarHost = { NoticeSnackbarHost(snackbar) },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            Column(
                Modifier.padding(start = 24.dp, top = 24.dp, end = 24.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(description, style = DiscoveryTextStyle, color = Muted, fontSize = 15.sp, lineHeight = 22.sp)
                if (onAnalyzeMessage != null) OutlinedButton(
                    onClick = onAnalyzeMessage,
                    border = BorderStroke(1.dp, Outline),
                    colors = ButtonDefaults.outlinedButtonColors(containerColor = MaterialTheme.colorScheme.surface, contentColor = Accent),
                ) {
                    Text("테스트 메시지 분석", style = DiscoveryTextStyle, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                }
            }
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val compact = maxWidth < 400.dp
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
                        .padding(horizontal = if (compact) 16.dp else 24.dp),
                    horizontalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 10.dp),
                ) {
                    DiscoveryFilter.entries.forEach { option ->
                        val label = if (option == DiscoveryFilter.All) "전체 ${activeEntries.size}" else option.label
                        DiscoveryFilterChip(label, !showTrash && filter == option, compact) {
                            filter = option
                            showTrash = false
                        }
                    }
                    TrashFilterChip(showTrash) { showTrash = true }
                }
            }
            if (showTrash) {
                TrashContent(
                    entries = trashEntries,
                    source = source,
                    modifier = Modifier.weight(1f),
                    onRestore = { key ->
                        scope.launch {
                            val restored = onRestore(key)
                            snackbar.currentSnackbarData?.dismiss()
                            snackbar.showSnackbar(if (restored) "복원했어요." else "복원하지 못했어요.")
                        }
                    },
                    onPermanentlyDelete = onPermanentlyDelete,
                    onEmptyTrash = onEmptyTrash,
                )
            } else if (visible.isEmpty()) {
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
                    state = listState,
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
internal fun DiscoveryFilterChip(
    label: String,
    active: Boolean,
    compact: Boolean,
    modifier: Modifier = Modifier,
    constrained: Boolean = false,
    small: Boolean = false,
    onClick: () -> Unit,
) {
    val bringIntoView = remember { BringIntoViewRequester() }
    // Restoring a category row must not scroll it back to a previously selected chip.
    var wasSelected by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(active) {
        val reveal = active && (!small || !wasSelected)
        wasSelected = active
        if (reveal) {
            withFrameNanos { }
            bringIntoView.bringIntoView()
        }
    }
    Surface(
        onClick = onClick,
        modifier = modifier.bringIntoViewRequester(bringIntoView).semantics { selected = active },
        color = if (active) Accent else MaterialTheme.colorScheme.surface,
        shape = CircleShape,
        border = if (active) null else BorderStroke(1.dp, Outline),
    ) {
        Box(
            Modifier.heightIn(min = if (small) 32.dp else 48.dp).padding(horizontal = if (constrained) 4.dp else if (compact) 12.dp else 16.dp, vertical = if (small) 5.dp else 10.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(label, style = DiscoveryTextStyle, color = if (active) Color.White else Muted, fontSize = if (small) 13.sp else 15.sp, lineHeight = 21.sp, fontWeight = FontWeight.SemiBold, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, maxLines = if (constrained) Int.MAX_VALUE else 1, textAlign = TextAlign.Center)
        }
    }
}

@Composable
@OptIn(ExperimentalLayoutApi::class)
private fun DiscoveryListCard(entry: DiscoveryListEntry, onClick: () -> Unit) {
    val item = entry.item
    val event = item.details
    val badgeLabel = when {
        entry.taskInTrash -> "연결 할 일 휴지통에 있음"
        entry.scheduleInTrash -> "연결 일정 휴지통에 있음"
        entry.status == DiscoveryStatus.Registered -> "등록 완료"
        else -> "미등록"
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
                    val time = event.time?.format(DiscoveryTimeLabel) ?: if (item.type == DiscoveryType.Task) "시간 미정" else "시간 확인 필요"
                    Text("$date · $time", style = DiscoveryTextStyle, color = Muted, fontSize = 15.sp, lineHeight = 22.sp)
                }
                when (item.source) {
                    DiscoverySource.KakaoTalk, DiscoverySource.Sms -> {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            LineIcon(item.source.icon, discoverySourceTint(item.source), Modifier.size(14.dp))
                            Text(item.source.label, style = DiscoveryTextStyle, color = Muted, fontSize = 14.sp, lineHeight = 20.sp)
                        }
                    }
                    else -> DiscoveryBadge(item.source.label)
                }
                TaskTypeBadge(item.type == DiscoveryType.Task)
            }
        }
    }
}

@Composable
private fun FilterEmptyState(filter: DiscoveryFilter) {
    val title = when (filter) {
        DiscoveryFilter.All -> "발견한 정보가 없어요"
        DiscoveryFilter.Registered -> "등록 완료된 정보가 없어요"
        DiscoveryFilter.New -> "새로운 발견 정보가 없어요"
    }
    val description = when (filter) {
        DiscoveryFilter.Registered -> "발견 정보에서 등록한 일정과 할 일을 확인할 수 있어요."
        else -> "메시지에서 발견한 일정과 할 일이 여기에 표시돼요."
    }
    DiscoveryEmptyState(title, description) { LineIcon("spark", Accent, Modifier.size(24.dp)) }
}

@Composable
internal fun DiscoveryEmptyState(title: String, description: String? = null, icon: @Composable () -> Unit) {
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
    ) {
        Box(Modifier.size(56.dp).background(Lavender, CircleShape), contentAlignment = Alignment.Center) {
            icon()
        }
        Text(title, style = DiscoveryTextStyle, color = Ink, fontSize = 19.sp, lineHeight = 26.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
        if (description != null) Text(description, style = DiscoveryTextStyle, color = Muted, fontSize = 15.sp, lineHeight = 22.sp, textAlign = TextAlign.Center)
    }
}

@Composable
internal fun TrashFilterChip(active: Boolean, onClick: () -> Unit) {
    val bringIntoView = remember { BringIntoViewRequester() }
    LaunchedEffect(active) {
        if (active) {
            withFrameNanos { }
            bringIntoView.bringIntoView()
        }
    }
    Surface(
        onClick = onClick,
        modifier = Modifier.size(48.dp).bringIntoViewRequester(bringIntoView).semantics {
            selected = active
            contentDescription = "휴지통"
        },
        color = if (active) Accent else MaterialTheme.colorScheme.surface,
        shape = CircleShape,
        border = if (active) null else BorderStroke(1.dp, Outline),
    ) {
        Box(contentAlignment = Alignment.Center) {
            TrashIcon(if (active) Color.White else Muted, Modifier.size(20.dp))
        }
    }
}

@Composable
private fun TrashContent(
    entries: List<TrashEntry>,
    source: DiscoverySource?,
    modifier: Modifier,
    onRestore: (TrashKey) -> Unit,
    onPermanentlyDelete: (TrashKey) -> Unit,
    onEmptyTrash: () -> Unit,
) {
    var confirmKind by rememberSaveable { mutableStateOf<TrashKind?>(null) }
    var confirmId by rememberSaveable { mutableStateOf<String?>(null) }
    var confirmEmpty by rememberSaveable { mutableStateOf(false) }
    val currentYear = rememberDeviceDate().year
    val target = entries.firstOrNull { it.key.kind == confirmKind && it.key.id == confirmId }
    val deletingAll = confirmEmpty && entries.isNotEmpty()
    if (target != null || deletingAll) {
        val confirmLabel = if (deletingAll) "비우기" else "영구 삭제"
        val message = when {
            !deletingAll -> "영구 삭제한 정보는 복구할 수 없어요."
            source != null -> "${source.label} 출처의 휴지통 항목을 모두 영구 삭제할까요? 삭제한 정보는 복구할 수 없어요."
            else -> "휴지통의 모든 항목을 영구 삭제할까요? 삭제한 정보는 복구할 수 없어요."
        }
        val dismiss = {
            confirmKind = null
            confirmId = null
            confirmEmpty = false
        }
        TrashConfirmationDialog(
            title = if (deletingAll) "휴지통 비우기" else "영구 삭제",
            message = message,
            confirmLabel = confirmLabel,
            onDismiss = dismiss,
            onConfirm = {
                dismiss()
                if (deletingAll) onEmptyTrash() else target?.let { onPermanentlyDelete(it.key) }
            },
        )
    }
    Column(modifier.fillMaxWidth().padding(start = 24.dp, top = 12.dp, end = 24.dp)) {
        Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("삭제된 정보 ${entries.size}개", Modifier.weight(1f), style = DiscoveryTextStyle, color = Ink,
                fontSize = 18.sp, lineHeight = 24.sp, fontWeight = FontWeight.SemiBold)
            if (entries.isNotEmpty()) {
                TextButton(onClick = { confirmEmpty = true }) {
                    Text("비우기", color = TrashTint, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
        if (entries.isEmpty()) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    DiscoveryEmptyState("휴지통이 비어 있어요", "삭제한 정보, 일정, 할 일은 여기에 표시돼요.") {
                        TrashIcon(Accent, Modifier.size(24.dp))
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(top = 6.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(entries, key = { "${it.key.kind.name}:${it.key.id}" }) { item ->
                    TrashCard(
                        item,
                        currentYear,
                        onRestore = { onRestore(item.key) },
                        onDelete = {
                            confirmKind = item.key.kind
                            confirmId = item.key.id
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun discoverySourceTint(source: DiscoverySource?): Color = when (source) {
    DiscoverySource.Sms -> synapseColor(Color(0xFF2F8F6B), Color(0xFF76CDA6))
    DiscoverySource.KakaoTalk -> synapseColor(Color(0xFF9A7B0A), Color(0xFFE6C76D))
    DiscoverySource.TestMessage, DiscoverySource.Example, DiscoverySource.DebugFixture -> Accent
    null -> Muted
}

@Composable
internal fun TrashCard(item: TrashEntry, currentYear: Int, onRestore: () -> Unit, onDelete: () -> Unit) {
    val cardOutline = synapseColor(Color(0xFFDFE2F3), Color(0xFF373C55))
    val sourceLabel = if (item.source == DiscoverySource.TestMessage) "테스트 데이터" else item.sourceLabel
    val sourceTint = discoverySourceTint(item.source)
    val sourceBackground = when (item.source) {
        DiscoverySource.Sms -> synapseColor(Color(0xFFE6F4EE), Color(0xFF203B34))
        DiscoverySource.KakaoTalk -> synapseColor(Color(0xFFFBF2D8), Color(0xFF453A25))
        DiscoverySource.TestMessage, DiscoverySource.Example, DiscoverySource.DebugFixture -> Lavender
        null -> synapseColor(Color(0xFFF0F1F6), Color(0xFF303446))
    }
    val restoreTint = synapseColor(Color(0xFF5B6BD6), Color(0xFFB9C2FF))
    val deleteTint = TrashTint
    val deletedTint = synapseColor(Color(0xFF73788D), Color(0xFF9CA5BD))

    Surface(color = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(16.dp), border = BorderStroke(1.dp, cardOutline)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.weight(1f)) {
                    Text(
                        sourceLabel,
                        Modifier.background(sourceBackground, CircleShape).padding(horizontal = 8.dp, vertical = 4.dp),
                        style = DiscoveryTextStyle, color = sourceTint, fontSize = 12.sp, lineHeight = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        val icon = when (item.key.kind) {
                            TrashKind.Schedule -> "calendar-check"
                            TrashKind.Task -> "checklist"
                            TrashKind.Discovery -> "spark"
                        }
                        LineIcon(icon, Muted, Modifier.size(16.dp))
                        Text(item.key.kind.label, Modifier.weight(1f, fill = false), style = DiscoveryTextStyle,
                            color = Muted, fontSize = 13.sp, lineHeight = 17.sp, fontWeight = FontWeight.Medium)
                    }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(item.details.title, Modifier.weight(1f), style = DiscoveryTextStyle, color = Ink, fontSize = 18.sp,
                    lineHeight = 24.sp, fontWeight = FontWeight.SemiBold)
                item.categoryId?.let { CategoryLabel(it) }
            }
            val date = item.details.date?.format(EventDate) ?: "날짜 확인 필요"
            val time = item.details.time?.format(DiscoveryTimeLabel)
                ?: if (item.key.kind == TrashKind.Task) "시간 미정" else "시간 확인 필요"
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                LineIcon("calendar", Muted, Modifier.size(14.dp))
                Text("$date · $time" + if (item.completed) " · 완료" else "", Modifier.weight(1f), style = DiscoveryTextStyle, color = Muted,
                    fontSize = 14.sp, lineHeight = 20.sp)
            }
            val deletedDate = item.deletedAt?.atZone(ZoneId.systemDefault())?.let { deleted ->
                formatTrashDeletionDate(deleted, currentYear)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                TrashClockIcon(deletedTint, Modifier.size(14.dp))
                Text(deletedDate?.let { "$it 삭제" } ?: "삭제 날짜를 알 수 없어요", Modifier.weight(1f),
                    style = DiscoveryTextStyle, color = deletedTint, fontSize = 12.sp, lineHeight = 17.sp)
            }
            HorizontalDivider(color = cardOutline)
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                RecordActionButton(
                    "복원", onRestore, Modifier.weight(1f).fillMaxHeight(),
                    container = synapseColor(Color(0xFFEBEDFC), Color(0xFF2D355D)), foreground = restoreTint,
                ) { TrashRestoreIcon(restoreTint, Modifier.size(16.dp)) }
                RecordActionButton(
                    "영구 삭제", onDelete, Modifier.weight(1f).fillMaxHeight(),
                    container = TrashTintBackground, foreground = deleteTint,
                ) { TrashIcon(deleteTint, Modifier.size(16.dp)) }
            }
        }
    }
}

@Composable
private fun TrashClockIcon(tint: Color, modifier: Modifier) {
    Canvas(modifier) {
        val stroke = 1.3.dp.toPx()
        drawCircle(tint, radius = size.minDimension * .4f, style = androidx.compose.ui.graphics.drawscope.Stroke(stroke))
        drawLine(tint, center, Offset(center.x, size.height * .27f), stroke, StrokeCap.Round)
        drawLine(tint, center, Offset(size.width * .67f, size.height * .58f), stroke, StrokeCap.Round)
    }
}
