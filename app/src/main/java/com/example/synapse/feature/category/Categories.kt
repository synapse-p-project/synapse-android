package com.example.synapse.feature.category

import com.example.synapse.feature.auth.persist
import android.content.SharedPreferences
import java.util.UUID

internal const val Other = "other"
internal data class Category(val id: String, val name: String, val icon: String)
internal val defaultCategories = listOf(
    Category("personal", "개인", "person"),
    Category("school", "학교", "school"),
    Category("work", "업무", "briefcase"),
    Category("appointment", "약속", "people"),
    Category(Other, "기타", "more-horizontal"),
)
private val previousIcons = mapOf(
    "personal" to "home", "school" to "checklist", "work" to "calendar-check",
    "appointment" to "calendar", Other to "pin",
)
internal val categoryIcons = defaultCategories.map { it.icon } + previousIcons.values +
    listOf("chat", "bell", "spark", "heart", "shopping-bag", "airplane")

// Resolve old defaults for display without rewriting the account on startup.
private fun displayIcon(id: String, stored: String?): String {
    val default = defaultCategories.find { it.id == id }?.icon
    if (stored == previousIcons[id]) return default ?: "pin"
    return stored?.removePrefix("selected:")?.takeIf { it in categoryIcons } ?: default ?: "pin"
}

private const val Order = "categories/order"

private fun SharedPreferences.text(key: String): String? =
    try { getString(key, null) } catch (_: ClassCastException) { null }

internal fun SharedPreferences.categoryId(id: String?): String =
    id?.takeIf { it != Other && text(Order)?.split(',')?.contains(it) == true } ?: Other

internal fun categoryNameError(items: List<Category>, id: String?, raw: String): String? {
    val name = raw.trim()
    return when {
        name.isEmpty() -> "카테고리 이름을 입력해 주세요."
        name == "전체" || name == "미분류" -> "사용할 수 없는 이름이에요."
        id == Other && name != "기타" -> "기타 이름은 변경할 수 없어요."
        items.any { it.id != id && it.name.equals(name, ignoreCase = true) } -> "이미 사용 중인 이름이에요."
        else -> null
    }
}

internal class CategoryStore(private val prefs: SharedPreferences) {
    private val validId = Regex("[a-zA-Z0-9_-]+")
    private fun recover(scan: Boolean = false): List<Category> {
        val order = prefs.text(Order)?.split(',').orEmpty().map { it.trim() }
        val defaults = defaultCategories.associateBy { it.id }
        val ids = order.filter { it.matches(validId) }.toMutableSet()
        // Reattach custom records whose order entry was lost. Deleted categories have no name key.
        val names = if (scan) runCatching { prefs.all.keys }.getOrDefault(emptySet()) else emptySet()
        val orphanIds = names.filter { it.startsWith("categories/") && it.endsWith("/name") }
            .map { it.removePrefix("categories/").removeSuffix("/name") }
            .filter { it.matches(validId) }.sorted()
        if (ids.none { it in defaults || it in orphanIds }) ids.addAll(defaults.keys)
        ids.addAll(orphanIds)
        ids.add(Other)
        return ids.mapNotNull { id ->
            val original = defaults[id]
            val name = if (id == Other) "기타" else prefs.text("categories/$id/name")
                ?.trim()?.takeIf { it.isNotEmpty() && it !in setOf("전체", "미분류", "기타") }
                ?: original?.name ?: return@mapNotNull null
            Category(id, name, displayIcon(id, prefs.text("categories/$id/icon")))
        }
    }

    fun list(): List<Category> = synchronized(prefs) { recover() }

    fun save(id: String?, raw: String, icon: String): Boolean = synchronized(prefs) {
        val name = raw.trim()
        val current = list()
        if (categoryNameError(current, id, name) != null || icon !in categoryIcons ||
            (id != null && current.none { it.id == id })) return false
        val item = Category(id ?: UUID.randomUUID().toString(), name, icon)
        val updated = if (id == null) current + item else current.map { if (it.id == id) item else it }
        write(prefs.edit(), updated).persist(prefs)
    }

    internal fun initialize(editor: SharedPreferences.Editor): Set<String>? {
        val items = recover(scan = true)
        if (prefs.text(Order) == items.joinToString(",") { it.id } && items.all {
                prefs.text("categories/${it.id}/name") == it.name &&
                    prefs.text("categories/${it.id}/icon")?.removePrefix("selected:") in categoryIcons
            }) return null
        write(editor, items)
        return items.map { it.id }.toSet()
    }

    internal fun remove(id: String, editor: SharedPreferences.Editor): Boolean {
        val current = list()
        if (id == Other || current.none { it.id == id }) return false
        editor.remove("categories/$id/name").remove("categories/$id/icon")
        write(editor, current.filterNot { it.id == id })
        return true
    }

    private fun write(editor: SharedPreferences.Editor, items: List<Category>): SharedPreferences.Editor {
        editor.putString(Order, items.joinToString(",") { it.id })
        for (item in items) {
            editor.putString("categories/${item.id}/name", item.name)
            val key = "categories/${item.id}/icon"
            val stored = prefs.text(key)
            if (stored?.removePrefix("selected:") in categoryIcons && displayIcon(item.id, stored) == item.icon) continue
            // A deliberate re-selection of the old icon must survive the next read.
            val icon = if (item.icon == previousIcons[item.id]) "selected:" + item.icon else item.icon
            editor.putString(key, icon)
        }
        return editor
    }
}
