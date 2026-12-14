package com.example.synapse.feature.category

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import com.example.synapse.feature.schedule.DialogAction
import com.example.synapse.feature.schedule.ScheduleActionButton
import com.example.synapse.feature.schedule.ScheduleDialogFrame
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.selected
import androidx.compose.material3.*
import androidx.compose.runtime.*
import kotlinx.coroutines.launch
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.synapse.feature.discovery.*
import com.example.synapse.feature.settings.*
import com.example.synapse.feature.today.LineIcon
import com.example.synapse.ui.navigation.ScreenHeader

internal val LocalCategories = compositionLocalOf { defaultCategories }

@Composable
private fun category(id: String): Category {
    val items = LocalCategories.current
    return items.find { it.id == id } ?: items.find { it.id == Other } ?: defaultCategories.last()
}

@Composable
internal fun CategoryLabel(id: String, detail: Boolean = false) {
    val item = category(id)
    val tint = MaterialTheme.colorScheme.onSurfaceVariant
    Row(Modifier.widthIn(max = if (detail) 220.dp else 88.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        LineIcon(item.icon, MaterialTheme.colorScheme.primary, Modifier.size(13.dp))
        Text(item.name, color = tint, fontSize = if (detail) 13.sp else 11.sp,
            maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
internal fun rememberCategoryFilter(): MutableState<String?> {
    val selected = rememberSaveable { mutableStateOf<String?>(null) }
    val items = LocalCategories.current
    LaunchedEffect(items, selected.value) {
        if (items.none { it.id == selected.value }) selected.value = null
    }
    return selected
}

@Composable
internal fun CategoryFilters(selected: String?, onSelect: (String?) -> Unit, manage: (() -> Unit)? = null) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Row(Modifier.weight(1f).horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            DiscoveryFilterChip("전체", selected == null, true, small = true) { onSelect(null) }
            LocalCategories.current.forEach { item ->
                key(item.id) {
                    DiscoveryFilterChip(item.name, selected == item.id, true,
                        modifier = Modifier.widthIn(max = 150.dp), small = true) { onSelect(item.id) }
                }
            }
        }
        if (manage != null) IconButton(manage, Modifier.semantics { contentDescription = "카테고리 관리" }) {
            LineIcon("settings", MaterialTheme.colorScheme.primary, Modifier.size(20.dp))
        }
    }
}

@Composable
private fun CategoryRow(item: Category, isSelected: Boolean? = null, onClick: () -> Unit) {
    val tint = MaterialTheme.colorScheme.primary
    val row = if (isSelected == null) Modifier else Modifier.clip(RoundedCornerShape(12.dp))
        .background(if (isSelected) CategorySelectionBackground else androidx.compose.ui.graphics.Color.Transparent)
        .semantics { selected = isSelected }
    Row(row.fillMaxWidth().clickable(onClick = onClick).padding(14.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
        LineIcon(item.icon, tint, Modifier.size(18.dp))
        Text(item.name, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis,
            color = if (isSelected == true) tint else LocalContentColor.current)
        when (isSelected) {
            true -> LineIcon("check", tint, Modifier.size(16.dp))
            null -> LineIcon("chevron", tint, Modifier.size(16.dp))
            false -> Unit
        }
    }
}

@Composable
internal fun CategoryField(id: String, select: (String) -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    val item = category(id)
    CategoryPickerField(item.name, item.icon) { open = true }
    if (open) SettingsModal("카테고리 선택", { open = false }, "닫기", {}) {
        Column(Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState())) {
            LocalCategories.current.forEach { option ->
                CategoryRow(option, item.id == option.id) { select(option.id); open = false }
            }
        }
    }
}

@Composable
internal fun CategoryManagement(onBack: () -> Unit, save: suspend (String?, String, String) -> Boolean, delete: suspend (String) -> Boolean) {
    var editing by rememberSaveable { mutableStateOf<String?>(null) }
    val items = LocalCategories.current
    Scaffold(topBar = { ScreenHeader("카테고리 관리", onBack) }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)) {
            SettingsPanel {
                Column(Modifier.padding(horizontal = 16.dp)) {
                    items.forEachIndexed { index, item ->
                        ManagementRow(item) { editing = item.id }
                        if (index != items.lastIndex) {
                            HorizontalDivider(Modifier.padding(start = 50.dp), color = SettingsOutline)
                        }
                    }
                }
            }
            ScheduleActionButton("카테고리 추가", { editing = "" }, leadingIcon = "plus")
        }
    }
    val key = editing ?: return
    val current = items.find { it.id == key }
    if (key.isNotEmpty() && current == null) return
    CategoryEditor(current, save, delete, close = { editing = null })
}

@Composable
private fun ManagementRow(item: Category, onEdit: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onEdit)
        .heightIn(min = 60.dp).padding(vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(36.dp).background(SettingsLavender, RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center) {
            LineIcon(item.icon, MaterialTheme.colorScheme.primary, Modifier.size(20.dp))
        }
        Text(item.name, Modifier.weight(1f), style = SettingsTextStyle, color = MaterialTheme.colorScheme.onSurface,
            fontSize = 15.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        LineIcon("chevron", Chevron, Modifier.size(12.dp))
    }
}

@Composable
private fun CategoryEditor(
    current: Category?,
    save: suspend (String?, String, String) -> Boolean,
    delete: suspend (String) -> Boolean,
    close: () -> Unit,
) {
    val id = current?.id
    var name by rememberSaveable(id) { mutableStateOf(current?.name.orEmpty()) }
    var icon by rememberSaveable(id) { mutableStateOf(current?.icon ?: "home") }
    var edited by rememberSaveable(id) { mutableStateOf(false) }
    var failed by rememberSaveable(id) { mutableStateOf(false) }
    var confirm by rememberSaveable(id) { mutableStateOf(false) }
    val error = categoryNameError(LocalCategories.current, id, name)
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    fun submit(action: suspend () -> Boolean) {
        if (busy) return
        busy = true
        scope.launch {
            if (action()) close() else {
                failed = true
                confirm = false
            }
            busy = false
        }
    }
    val canDelete = id != null && id != Other
    if (confirm && canDelete) {
        TrashConfirmationDialog("카테고리 삭제", "휴지통을 포함해 연결된 일정과 할 일이 기타로 이동해요.",
            "삭제", { confirm = false }, { submit { delete(id) } })
        return
    }
    ScheduleDialogFrame(close) {
        Column(Modifier.fillMaxWidth().imePadding().verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Text(if (current == null) "카테고리 추가" else "카테고리 수정",
                Modifier.fillMaxWidth(), fontSize = 20.sp, fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface, textAlign = TextAlign.Center)
            EditField(
                label = "카테고리 이름",
                value = name,
                onChange = { name = it; edited = true; failed = false },
                placeholder = "이름을 입력해 주세요",
                readOnly = id == Other,
                validationMessage = if (failed) "저장하지 못했어요. 다시 시도해 주세요." else error.takeIf { edited },
            )
            CategoryIconGrid(icon) { icon = it }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ScheduleActionButton("저장", enabled = error == null, dialog = true, onClick = {
                    submit { save(id, name, icon) }
                })
                if (canDelete) RecordDeleteButton("카테고리 삭제") { confirm = true }
                DialogAction("취소", close)
            }
        }
    }
}

@Composable
private fun CategoryIconGrid(selectedIcon: String, select: (String) -> Unit) {
    val colors = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        FieldLabel("아이콘 선택")
        Column(Modifier.fillMaxWidth().selectableGroup()
            .background(colors.background, RoundedCornerShape(16.dp)).padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            categoryIcons.chunked(4).forEach { group ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    group.forEach { choice ->
                        val active = choice == selectedIcon
                        val shape = RoundedCornerShape(12.dp)
                        Box(Modifier.weight(1f).height(48.dp).clip(shape)
                            .background(if (active) SettingsLavender else colors.surface)
                            .border(if (active) 1.5.dp else 1.dp, if (active) colors.primary else SettingsOutline, shape)
                            .selectable(active, role = Role.RadioButton) { select(choice) }
                            .semantics { contentDescription = choice },
                            contentAlignment = Alignment.Center) {
                            LineIcon(choice, colors.primary, Modifier.size(20.dp))
                        }
                    }
                    repeat(4 - group.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}
