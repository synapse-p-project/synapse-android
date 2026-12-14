package com.example.synapse.feature.discovery

import android.content.SharedPreferences
import com.example.synapse.feature.category.*
import java.lang.reflect.InvocationHandler
import java.lang.reflect.Proxy
import org.junit.Assert.*
import org.junit.Test

class StabilityTest {
    @Test fun accountAndSessionMustStillMatch() {
        val a = SmsSession("a", 100, 101)
        assertTrue(a.accepts(a, 105, 110, 111))
        assertFalse(a.accepts(null, 105, 110, 111))
        assertFalse(a.accepts(a.copy(account = "b"), 105, 110, 111))
        assertFalse(a.accepts(a.copy(login = 102), 105, 110, 111))
        assertFalse(a.accepts(a.copy(consent = 103), 105, 110, 111))
    }

    @Test fun oldUnknownAndFutureMessagesAreRejected() {
        val s = SmsSession("b", 200, 190)
        for (time in listOf(0L, 180L, 200L, 220L)) assertFalse(s.accepts(s, time, 210, 211))
    }

    @Test fun corruptOrderPreservesCustomAndRestoresFallback() {
        val values = mutableMapOf<String, Any>("categories/order" to "x,x,,[broken", "categories/x/name" to "운동",
            "categories/y/name" to "독서", "categories/x/icon" to "missing")
        val prefs = fakePreferences(values)
        val items = DiscoveryStore(prefs).categories.list()
        assertEquals(listOf("x", "y", Other), items.map { it.id })
        assertTrue(items.all { it.icon in categoryIcons })
        assertEquals(items, DiscoveryStore(prefs).categories.list())
        assertEquals(Other, prefs.categoryId("invalid"))
    }

    @Test fun healthyCategoriesRemainStableAndWrongTypeRecovers() {
        val values = mutableMapOf<String, Any>("categories/order" to 42)
        val prefs = fakePreferences(values)
        assertEquals(defaultCategories, DiscoveryStore(prefs).categories.list())
        val snapshot = values.toMap()
        assertEquals(defaultCategories, DiscoveryStore(prefs).categories.list())
        assertEquals(snapshot, values)
    }

    @Test fun failedWriteRollsBackCategoryAndTask() {
        var fail = false
        val p = fakePreferences(mutableMapOf()) { fail }
        val store = DiscoveryStore(p)
        fail = true
        assertFalse(store.categories.save(null, "운동", "heart"))
        assertEquals(defaultCategories, store.categories.list())
        assertNull(store.tasks.add(com.example.synapse.feature.task.TaskInput("운동", java.time.LocalDate.now())))
        assertTrue(store.tasks.entries().isEmpty())
    }

    @Test fun interruptedSmsCleanupRetriesWithoutRecreatingDeletedItem() {
        val a = fakePreferences(mutableMapOf())
        var fail = false
        val b = fakePreferences(mutableMapOf()) { fail }
        val store = DiscoveryStore(a, b)
        assertTrue(store.addSmsNotification("팀", "내일 도서관에서 팀 회의", java.time.LocalDateTime.now()))
        val item = store.smsMessages().single()
        assertTrue(store.deleteDiscovery(item.id))
        fail = true
        assertFalse(store.emptyTrash(DiscoverySource.Sms))
        fail = false
        val again = DiscoveryStore(a, b)
        assertTrue(item.id in again.hiddenDiscoveryIds())
        assertTrue(again.smsMessages().isEmpty())
    }

    @Test fun originalTimestampSeparatesRepeatDeliveriesButNotReposts() {
        val prefs = fakePreferences(mutableMapOf())
        val store = DiscoveryStore(prefs)
        val now = java.time.LocalDateTime.now()
        val body = "내일 도서관에서 팀 회의"
        assertTrue(store.addSmsNotification("팀", body, now, 100L))
        assertFalse(store.addSmsNotification("팀", body, now.plusMinutes(1), 100L))
        assertTrue(store.addSmsNotification("팀", body, now.plusDays(1), 200L))
        val first = store.smsMessages().first()
        assertEquals(DiscoveryType.Schedule, first.type)
        assertTrue(store.deleteDiscovery(first.id))
        assertTrue(store.emptyTrash(DiscoverySource.Sms))
        assertEquals(1, DiscoveryStore(prefs).smsMessages().size)
        assertFalse(store.addSmsNotification("팀", body, now, 100L))
        assertFalse(store.addSmsNotification("팀", body, now, 200L))
    }

    @Test fun deadlineSmsSurvivesRestartAndRetainsTaskLinkAcrossTrash() {
        val prefs = fakePreferences(mutableMapOf())
        val now = java.time.LocalDateTime.now()
        val body = "내일 오후 3시까지 보고서를 제출해 주세요."
        assertTrue(DiscoveryStore(prefs).addSmsNotification("팀", body, now, 300L))
        val store = DiscoveryStore(prefs)
        val item = store.smsMessages().single()
        assertEquals(DiscoveryType.Task, item.type)
        assertEquals(analyzeTestMessage(body, now.toLocalDate()).draft, item.details)
        val input = com.example.synapse.feature.task.TaskInput(item.details.title, item.details.date)
        val task = checkNotNull(store.addTaskFromDiscovery(item.id, input))
        assertNotNull(store.tasks.delete(task.id))
        assertNull(store.addTaskFromDiscovery(item.id, input))
        assertEquals(item.id, store.tasks.restore(task.id)?.discoveryId)
    }

    @Test fun notificationRecordFollowsSuccessfulApiCallOnly() {
        var calls = 0
        var records = 0
        fun attempt(allowed: Boolean, fail: Boolean = false) =
            com.example.synapse.feature.schedule.publishReminder(allowed, records > 0,
                post = { calls++; if (fail) throw SecurityException() },
                record = { records++; true })
        assertFalse(attempt(false))
        assertFalse(attempt(true, true))
        assertEquals(0, records)
        assertTrue(attempt(true))
        assertFalse(attempt(true))
        assertEquals(2, calls)
        assertEquals(1, records)
    }

    @Test fun debugTestEntryAvailableAndStaleFormRejected() {
        assertTrue(com.example.synapse.feature.auth.TestMessagesEnabled)
        val store = DiscoveryStore(fakePreferences(mutableMapOf()))
        val event = DiscoveredEvent("회의", java.time.LocalDate.now(), java.time.LocalTime.NOON, "", "")
        assertNull(store.register("missing", event, source = DiscoverySource.Sms))
        assertTrue(store.addSmsNotification("팀", "내일 도서관에서 팀 회의", java.time.LocalDateTime.now()))
        val item = store.smsMessages().single()
        assertTrue(store.deleteDiscovery(item.id))
        assertNull(store.register(item.id, event, source = item.source))
        assertTrue(store.registeredEvents().isEmpty())
    }

    private fun fakePreferences(values: MutableMap<String, Any>, fail: () -> Boolean = { false }): SharedPreferences {
        val listeners = mutableSetOf<SharedPreferences.OnSharedPreferenceChangeListener>()
        return preferencesStub(SharedPreferences::class.java) { proxy, method, args ->
            when (method.name) {
                "registerOnSharedPreferenceChangeListener" -> {
                    listeners.add(args[0] as SharedPreferences.OnSharedPreferenceChangeListener)
                    null
                }
                "unregisterOnSharedPreferenceChangeListener" -> {
                    listeners.remove(args[0])
                    null
                }
                "getStringSet", "getBoolean", "getString" -> values[args[0]] ?: args[1]
                "getAll" -> values.toMap()
                "edit" -> {
                    val pending = values.toMutableMap()
                    preferencesStub(SharedPreferences.Editor::class.java) { editor, operation, arguments ->
                        when (operation.name) {
                            "putStringSet", "putString", "putBoolean" -> editor.also {
                                pending[arguments[0] as String] = arguments[1]
                            }
                            "clear" -> editor.also { pending.clear() }
                            "remove" -> editor.also { pending.remove(arguments[0]) }
                            "apply", "commit" -> {
                                val changed = (values.keys + pending.keys).filter { values[it] != pending[it] }
                                values.clear()
                                values.putAll(pending)
                                for (key in changed) listeners.toList().forEach {
                                    it.onSharedPreferenceChanged(proxy as SharedPreferences, key)
                                }
                                if (operation.name == "commit") !fail() else null
                            }
                            else -> error("Unexpected preference edit: ${operation.name}")
                        }
                    }
                }
                else -> error("Unexpected preference access: ${method.name}")
            }
        }
    }

    private fun <T : Any> preferencesStub(type: Class<T>, handler: InvocationHandler): T =
        checkNotNull(type.cast(Proxy.newProxyInstance(type.classLoader, arrayOf(type), handler)))
}
