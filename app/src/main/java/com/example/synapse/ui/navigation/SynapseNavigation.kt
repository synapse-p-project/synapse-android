package com.example.synapse.ui.navigation

import com.example.synapse.feature.category.*
import com.example.synapse.feature.task.*
import com.example.synapse.ui.NoticeVisuals
import com.example.synapse.ui.NoticeSnackbarHost
import com.example.synapse.ui.NoticeTone
import com.example.synapse.ui.theme.synapseColor
import android.content.pm.ApplicationInfo
import android.net.Uri
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import com.example.synapse.ui.theme.SuitFontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavType
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import com.example.synapse.feature.auth.AuthUser
import com.example.synapse.feature.auth.TestMessagesEnabled
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.synapse.feature.discovery.DiscoveryDetailScreen
import com.example.synapse.feature.discovery.DiscoveryType
import com.example.synapse.feature.discovery.AiDiscoveryListScreen
import com.example.synapse.feature.discovery.DiscoveryFilter
import com.example.synapse.feature.discovery.DiscoverySource
import com.example.synapse.feature.discovery.todayDiscoveries
import androidx.compose.runtime.CompositionLocalProvider
import com.example.synapse.feature.discovery.DiscoveryRegistrationScreen
import com.example.synapse.feature.discovery.DiscoveryStore
import com.example.synapse.feature.discovery.ManualScheduleRegistrationScreen
import com.example.synapse.feature.discovery.ScheduleDetailScreen
import com.example.synapse.feature.discovery.ScheduleEditScreen
import com.example.synapse.feature.discovery.SmsNotificationSettingsScreen
import com.example.synapse.feature.discovery.MessageConnectionScreen
import com.example.synapse.feature.discovery.KakaoConnectionScreen
import com.example.synapse.feature.discovery.TrashKind
import com.example.synapse.feature.discovery.TestMessageInputScreen
import com.example.synapse.feature.discovery.TestMessageReviewScreen
import com.example.synapse.feature.discovery.canonicalDiscoveryId
import com.example.synapse.feature.discovery.discoveryListEntries
import com.example.synapse.feature.discovery.trashForSource
import com.example.synapse.feature.schedule.RegistrationTypeDialog
import com.example.synapse.feature.schedule.ScheduleScreen
import com.example.synapse.feature.schedule.ReminderOption
import com.example.synapse.feature.schedule.ReminderReservation
import com.example.synapse.feature.schedule.ScheduleReminders
import com.example.synapse.feature.settings.SettingsScreen
import com.example.synapse.feature.settings.AppNotificationSettingsScreen
import com.example.synapse.feature.settings.AiDiscoveryNotificationSettingsScreen
import com.example.synapse.feature.settings.PrivacyPolicyScreen
import com.example.synapse.feature.settings.ThemePreference
import com.example.synapse.feature.support.CustomerInquiryScreen
import com.example.synapse.feature.support.CustomerInquiryViewModel
import com.example.synapse.feature.support.DebugMockScenario
import com.example.synapse.feature.support.customerInquiryRepository
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.example.synapse.feature.settings.NotificationDestination
import com.example.synapse.feature.settings.NotificationTarget
import com.example.synapse.feature.today.LineIcon
import com.example.synapse.feature.today.TodayScreen
import java.time.LocalDate
import java.time.LocalDateTime
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.example.synapse.feature.auth.withActiveAccount

internal enum class MainTab(val route: String, val label: String, val icon: String) {
    Today("today", "오늘", "home"),
    Schedule("schedule", "일정", "calendar"),
    Tasks("tasks", "할 일", "checklist"),
    Settings("settings", "설정", "settings"),
}

private const val DiscoveryDetail = "discovery/detail"
private const val DiscoveryId = "itemId"
private const val DiscoveryList = "discovery/list"
private const val DiscoveryFilterKey = "filter"
private const val DiscoverySourceKey = "source"
private const val DiscoveryListRoute =
    "$DiscoveryList?$DiscoveryFilterKey={$DiscoveryFilterKey}&$DiscoverySourceKey={$DiscoverySourceKey}"
private const val DiscoveryRegistration = "discovery/registration"
private const val DiscoveryEdit = "discovery/edit"
private const val TestMessageInput = "discovery/test-message"
private const val TestMessageReview = "discovery/test-message/review"
private const val SmsNotificationSettings = "settings/sms-notifications"
private const val MessageConnections = "settings/message-connections"
private const val KakaoConnectionSettings = "settings/kakao-connection"
private const val AppNotificationSettings = "settings/app-notifications"
private const val AiDiscoveryNotificationSettings = "settings/ai-discovery-notifications"
private const val PrivacyPolicy = "settings/privacy-policy"
private const val CustomerInquiry = "settings/customer-inquiry"
private const val OriginalMessageKey = "original_message"
private const val AnalysisDayKey = "analysis_day"
private const val ScheduleDetail = "schedule/detail"
private const val ScheduleEdit = "schedule/edit"
private const val ScheduleCreate = "schedule/create"
private const val ScheduleDate = "epochDay"
private const val TaskCreate = "task/create"
private const val TaskDetailRoute = "task/detail"
private const val TaskEdit = "task/edit"
private const val TaskTrashRoute = "task/trash"
private const val DiscoveryTaskCreate = "task/discovery"

@Composable
internal fun SynapseNavigation(
    theme: ThemePreference,
    notificationTarget: NotificationTarget?,
    onNotificationHandled: () -> Unit,
    onThemeChange: (ThemePreference) -> Unit,
    account: AuthUser,
    profileRoute: String,
    accountDestinations: NavGraphBuilder.(NavHostController) -> Unit,
) {
    val controller = rememberNavController()
    val scheduleSnackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val currentTheme by rememberUpdatedState(theme)
    val updateTheme by rememberUpdatedState(onThemeChange)
    val currentAccount by rememberUpdatedState(account)
    val context = LocalContext.current.applicationContext
    val discoveryStore = remember(context, account.id) { DiscoveryStore(context, account.id) }
    val reminders = remember(context, account.id) { ScheduleReminders(context, account.id) }
    val isDebuggable = TestMessagesEnabled && context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0
    var testMessages by remember(discoveryStore) { mutableStateOf(discoveryStore.testMessages()) }
    var smsMessages by remember(discoveryStore) { mutableStateOf(discoveryStore.smsMessages()) }
    DisposableEffect(discoveryStore) {
        val stopObserving = discoveryStore.observeSmsMessages { smsMessages = it }
        onDispose(stopObserving)
    }
    var hiddenDiscoveryIds by remember(discoveryStore) { mutableStateOf(discoveryStore.hiddenDiscoveryIds()) }
    var trashEntries by remember(discoveryStore) { mutableStateOf(discoveryStore.trashEntries()) }
    var scheduleSnapshot by remember(discoveryStore) { mutableStateOf(discoveryStore.scheduleSnapshot()) }
    DisposableEffect(discoveryStore) {
        val stopObserving = discoveryStore.observeSchedules { scheduleSnapshot = it }
        onDispose(stopObserving)
    }
    val taskStore = discoveryStore.tasks
    val taskReminders = remember(context, account.id) { TaskReminders(context, account.id) }
    var tasks by remember(taskStore) { mutableStateOf(taskStore.entries()) }
    DisposableEffect(taskStore) { onDispose(taskStore.observe { tasks = it }) }
    fun showNotice(message: String, tone: NoticeTone = NoticeTone.Success) {
        scheduleSnackbar.currentSnackbarData?.dismiss()
        scope.launch { scheduleSnackbar.showSnackbar(NoticeVisuals(message, tone, SnackbarDuration.Short)) }
    }
    fun writeFailure() {
        android.widget.Toast.makeText(context, "변경을 저장하지 못했어요. 다시 확인해 주세요.", android.widget.Toast.LENGTH_LONG).show()
    }

    suspend fun <T> persistChange(action: () -> T): T? = withContext(Dispatchers.IO) {
        withActiveAccount(context, account.id, action)
    }

    fun cancelNotice(tag: String) {
        try {
            context.getSystemService(android.app.NotificationManager::class.java).cancel(tag, 0)
        } catch (_: RuntimeException) {
            android.util.Log.w("Reminders", "Unable to cancel notice")
        }
    }

    val pendingWrites = remember(account.id) { mutableSetOf<String>() }
    fun <T : Any> submit(key: String, write: () -> T?, success: (T) -> Unit) {
        if (!pendingWrites.add(key)) return
        val entry = controller.currentBackStackEntry
        scope.launch {
            try {
                val result = persistChange(write)
                if (result == null || result == false) writeFailure()
                else if (controller.currentBackStackEntry == entry) success(result)
                else {
                    hiddenDiscoveryIds = discoveryStore.hiddenDiscoveryIds()
                    trashEntries = discoveryStore.trashEntries()
                    persistChange { reminders.restore() }
                }
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                writeFailure()
            } finally {
                pendingWrites.remove(key)
            }
        }
    }

    fun reserveTask(task: TaskEntry, showPast: Boolean = false) {
        when (taskReminders.replace(task)) {
            ReminderReservation.Past -> if (showPast) showNotice("알림 시각이 지났어요.", NoticeTone.Warning)
            ReminderReservation.Inexact -> showNotice("알림이 지연될 수 있어요.", NoticeTone.Warning)
            ReminderReservation.Failed -> showNotice("할 일 알림을 예약하지 못했어요.", NoticeTone.Error)
            else -> Unit
        }
    }
    val toggleTask: (String) -> Unit = { id ->
        submit("task/$id", { taskStore.toggle(id) }) { task ->
            reserveTask(task)
            showNotice(if (task.completed) "완료했어요." else "완료를 취소했어요.")
        }
    }
    val openTask: (String) -> Unit = { id ->
        controller.navigate("$TaskDetailRoute/${Uri.encode(id)}") { launchSingleTop = true }
    }

    var discoveryEdits by remember(discoveryStore) { mutableStateOf(discoveryStore.discoveryEdits()) }
    var discoveryDraftRevision by remember(discoveryStore) { mutableStateOf(0) }
    val discoveryEntries by remember(discoveryStore, isDebuggable) {
        derivedStateOf {
            discoveryDraftRevision
            val savedFixtures = discoveryStore.savedDiscoveryFixtures(
                isDebuggable, scheduleSnapshot.registeredIds, discoveryStore.editedDiscoveryIds(),
            )
            discoveryListEntries(
                (savedFixtures + testMessages + smsMessages).map(discoveryStore::withDraftEdits),
                hiddenDiscoveryIds, scheduleSnapshot.registeredIds, discoveryEdits, scheduleSnapshot.trashedIds, tasks,
            )
        }
    }
    fun refreshTrash() {
        hiddenDiscoveryIds = discoveryStore.hiddenDiscoveryIds()
        trashEntries = discoveryStore.trashEntries()
        discoveryEdits = discoveryStore.discoveryEdits()
        discoveryDraftRevision++
        testMessages = discoveryStore.testMessages()
        smsMessages = discoveryStore.smsMessages()
    }
    fun refreshScheduleReminder(id: String) {
        val schedule = discoveryStore.schedules().firstOrNull { it.id == id } ?: return
        val notice = when (reminders.replace(schedule)) {
            ReminderReservation.Past -> NoticeVisuals("일정은 저장했어요. 알림 시각이 지나 예약하지 않았어요.", NoticeTone.Warning, SnackbarDuration.Long)
            ReminderReservation.Failed -> NoticeVisuals("일정은 저장했지만 알림을 예약하지 못했어요.", NoticeTone.Error, SnackbarDuration.Long)
            ReminderReservation.Inexact -> NoticeVisuals("알림이 지연될 수 있어요.", NoticeTone.Warning, SnackbarDuration.Long)
            else -> null
        }
        scheduleSnackbar.currentSnackbarData?.dismiss()
        if (notice != null) scope.launch { scheduleSnackbar.showSnackbar(notice) }
    }
    var addDay by rememberSaveable { mutableStateOf<Long?>(null) }
    var registeredCardFocus by rememberSaveable(account.id) { mutableStateOf<String?>(null) }
    var lastRegisteredId by rememberSaveable(account.id) { mutableStateOf<String?>(null) }
    var scheduleFocus by rememberSaveable { mutableStateOf<Long?>(null) }
    val entry by controller.currentBackStackEntryAsState()
    val openDiscovery: (String) -> Unit = { id ->
        controller.navigate("$DiscoveryDetail/${Uri.encode(id)}") { launchSingleTop = true }
    }
    val openSchedule: (String) -> Unit = { id ->
        controller.navigate("$ScheduleDetail/${Uri.encode(id)}") { launchSingleTop = true }
    }
    val editSchedule: (String) -> Unit = { id ->
        controller.navigate("$ScheduleEdit/${Uri.encode(id)}") { launchSingleTop = true }
    }
    val selectTab: (MainTab) -> Unit = { tab ->
        // Keep distinct visits in the same stack so both back actions restore the previous entry.
        if (tab.route != controller.currentDestination?.route) {
            controller.navigate(tab.route) { launchSingleTop = true }
        }
    }
    LaunchedEffect(notificationTarget, entry != null) {
        val target = notificationTarget ?: return@LaunchedEffect
        val id = canonicalDiscoveryId(target.id)
        val currentEntry = controller.currentBackStackEntry ?: return@LaunchedEffect
        val fromHome = currentEntry.destination.route == MainTab.Today.route
        val detailRoute = when (target.destination) {
            NotificationDestination.Discovery -> {
                val exists = discoveryEntries.any { it.item.id == id }
                if (fromHome || !exists) controller.navigate(DiscoveryList) { launchSingleTop = true }
                DiscoveryDetail.takeIf { exists }
            }
            NotificationDestination.Task -> {
                val task = tasks.firstOrNull { it.id == id && !it.deleted && !it.completed }
                if (fromHome && task != null) selectTab(MainTab.Tasks)
                TaskDetailRoute.takeIf { task != null }
            }
            NotificationDestination.Schedule -> {
                val schedule = scheduleSnapshot.entries.firstOrNull { it.id == id }
                if (fromHome || schedule == null) selectTab(MainTab.Schedule)
                ScheduleDetail.takeIf { schedule != null }
            }
        }
        if (detailRoute != null && (currentEntry.destination.route != "$detailRoute/{$DiscoveryId}" ||
                currentEntry.arguments?.getString(DiscoveryId) != id)
        ) {
            controller.navigate("$detailRoute/${Uri.encode(id)}")
        }
        onNotificationHandled()
    }
    val openSmsSettings: () -> Unit = {
        controller.navigate(SmsNotificationSettings) { launchSingleTop = true }
    }
    val openMessageConnections: () -> Unit = {
        controller.navigate(MessageConnections) { launchSingleTop = true }
    }
    val bottomBar: @Composable () -> Unit = {
        val selectedTab = MainTab.entries.firstOrNull { it.route == entry?.destination?.route }
            ?: MainTab.Today
        BottomBar(selectedTab, selectTab)
    }

    addDay?.let { epochDay ->
        RegistrationTypeDialog(
            onDismiss = { addDay = null },
            onSchedule = {
                addDay = null
                controller.navigate("$ScheduleCreate/$epochDay") { launchSingleTop = true }
            },
            onTask = {
                addDay = null
                controller.navigate("$TaskCreate/$epochDay") { launchSingleTop = true }
            },
        )
    }
    var categories by remember(discoveryStore) { mutableStateOf(discoveryStore.categories.list()) }
    val manageCategories = { controller.navigate("categories") { launchSingleTop = true } }
    CompositionLocalProvider(LocalCategories provides categories) {
    NavHost(
        navController = controller,
        startDestination = MainTab.Today.route,
        enterTransition = { EnterTransition.None },
        exitTransition = { ExitTransition.None },
        popEnterTransition = { EnterTransition.None },
        popExitTransition = { ExitTransition.None },
    ) {
        accountDestinations(controller)
        composable("categories") {
            CategoryManagement({ controller.popBackStack() }, { id, name, icon ->
                (persistChange { discoveryStore.categories.save(id, name, icon) } == true).also { saved ->
                    if (saved) categories = discoveryStore.categories.list()
                }
            }, { id ->
                (persistChange { discoveryStore.deleteCategory(id) } == true).also { deleted ->
                    if (deleted) categories = discoveryStore.categories.list()
                }
            })
        }
        composable(MainTab.Today.route) { today ->
            TodayScreen(
                bottomBar = { Column { NoticeSnackbarHost(scheduleSnackbar); bottomBar() } },
                tasks = tasks,
                onOpenTask = openTask,
                discoveries = todayDiscoveries(discoveryEntries, lastRegisteredId),
                focusDiscoveryId = registeredCardFocus,
                onCardFocused = { registeredCardFocus = null },
                onOpenDiscovery = { controller.navigate(DiscoveryList) { launchSingleTop = true } },
                onDetail = openDiscovery,
                onRegister = { item ->
                    if (controller.currentBackStackEntry == today) {
                        val route = if (item.type == DiscoveryType.Task) DiscoveryTaskCreate else DiscoveryRegistration
                        controller.navigate("$route/${Uri.encode(item.id)}") { launchSingleTop = true }
                    }
                },
                entries = scheduleSnapshot.entries,
                onOpenSchedule = openSchedule,
                onOpenScheduleTab = { selectTab(MainTab.Schedule) },
                onOpenDiscoveryCategory = { source ->
                    val route = source?.let { "$DiscoveryList?$DiscoverySourceKey=${it.name}" } ?: DiscoveryList
                    controller.navigate(route) { launchSingleTop = true }
                },
            )
        }
        composable(MainTab.Schedule.route) { scheduleTabEntry ->
            ScheduleScreen(
                onCategories = manageCategories,
                snackbarHostState = scheduleSnackbar,
                tasks = tasks,
                onOpenTask = openTask,
                bottomBar = bottomBar,
                entries = scheduleSnapshot.entries,
                focusEpochDay = scheduleFocus.takeIf { entry == scheduleTabEntry },
                onFocusHandled = { if (controller.currentBackStackEntry == scheduleTabEntry) scheduleFocus = null },
                onBack = { controller.backFrom(scheduleTabEntry) },
                onOpenSchedule = openSchedule,
                onAddSchedule = { date ->
                    if (controller.currentBackStackEntry == scheduleTabEntry) {
                        addDay = date.toEpochDay()
                    }
                },
            )
        }
        composable(MainTab.Tasks.route) { taskTab ->
            TaskListScreen(tasks, scheduleSnackbar, bottomBar,
                onCategories = manageCategories,
                onBack = { controller.backFrom(taskTab) },
                onAdd = { controller.navigate("$TaskCreate/${LocalDate.now().toEpochDay()}") { launchSingleTop = true } },
                onTrash = { controller.navigate(TaskTrashRoute) { launchSingleTop = true } },
                onOpen = openTask, onToggle = toggleTask)
        }
        composable("$TaskCreate/{$ScheduleDate}", arguments = listOf(navArgument(ScheduleDate) { type = NavType.LongType })) { form ->
            val date = form.arguments?.getLong(ScheduleDate)?.let(LocalDate::ofEpochDay) ?: return@composable
            TaskForm(TaskInput("", date), editing = false, onBack = { controller.popBackStack() }) { input ->
                val saved = if (controller.currentBackStackEntry == form) persistChange { taskStore.add(input) } else null
                saved?.let {
                    if (controller.currentBackStackEntry != form) return@TaskForm true
                    if (controller.previousBackStackEntry?.destination?.route == MainTab.Schedule.route) {
                        scheduleFocus = it.date.toEpochDay()
                    }
                    reserveTask(it, showPast = true)
                    controller.popBackStack()
                }
                saved != null
            }
        }
        composable("$TaskDetailRoute/{$DiscoveryId}") { detail ->
            val task = tasks.firstOrNull { it.id == detail.arguments?.getString(DiscoveryId) && !it.deleted }
                ?: return@composable SkipUnavailableDestination(controller, detail)
            TaskDetail(task, scheduleSnackbar, { controller.popBackStack() }, { toggleTask(task.id) },
                onEdit = { controller.navigate("$TaskEdit/${Uri.encode(task.id)}") { launchSingleTop = true } },
                onDelete = {
                    submit("task/${task.id}", {
                        taskStore.delete(task.id)?.also { taskReminders.cancel(task.id) }
                    }) {
                        controller.popBackStack()
                    }
                })
        }
        composable("$TaskEdit/{$DiscoveryId}") { form ->
            val task = tasks.firstOrNull { it.id == form.arguments?.getString(DiscoveryId) && !it.deleted }
                ?: return@composable SkipUnavailableDestination(controller, form)
            TaskForm(task.input, editing = true, onBack = { controller.popBackStack() }) { input ->
                val saved = if (controller.currentBackStackEntry == form) persistChange { taskStore.update(task.id, input) } else null
                saved?.let { reserveTask(it, showPast = true); if (controller.currentBackStackEntry == form) controller.popBackStack() }
                saved != null
            }
        }
        composable(TaskTrashRoute) { trash ->
            TaskTrash(tasks, scheduleSnackbar, { controller.backFrom(trash) },
                onRestore = { id -> submit("task/$id", { taskStore.restore(id) }) { reserveTask(it); showNotice("복원했어요.") } },
                onDelete = { id -> submit("task/$id", { taskStore.permanentlyDelete(id) }) { taskReminders.cancel(id) } },
                onEmpty = { submit("empty", { taskStore.emptyTrash { true }.ifEmpty { null } }) { it.forEach(taskReminders::cancel) } })
        }
        composable(MainTab.Settings.route) { settingsEntry ->
            SettingsScreen(
                onCategories = manageCategories,
                onBack = { controller.backFrom(settingsEntry) },
                bottomBar = bottomBar,
                account = currentAccount,
                onAccount = { controller.navigate(profileRoute) { launchSingleTop = true } },
                onNotifications = { controller.navigate(AppNotificationSettings) { launchSingleTop = true } },
                onMessageConnection = openMessageConnections,
                onDiscoveryNotifications = { controller.navigate(AiDiscoveryNotificationSettings) { launchSingleTop = true } },
                onCustomerInquiry = { controller.navigate(CustomerInquiry) { launchSingleTop = true } },
                onPrivacyPolicy = { controller.navigate(PrivacyPolicy) { launchSingleTop = true } },
                theme = currentTheme,
                onThemeChange = updateTheme,
            )
        }
        composable(AppNotificationSettings) {
            AppNotificationSettingsScreen(account.id, onBack = { controller.popBackStack() })
        }
        composable(SmsNotificationSettings) {
            SmsNotificationSettingsScreen(account.id, onBack = { controller.popBackStack() })
        }
        composable(MessageConnections) {
            MessageConnectionScreen(
                onBack = { controller.popBackStack() },
                onSmsSettings = openSmsSettings,
                onKakaoSettings = { controller.navigate(KakaoConnectionSettings) { launchSingleTop = true } },
                onPrivacyPolicy = { controller.navigate(PrivacyPolicy) { launchSingleTop = true } },
            )
        }
        composable(KakaoConnectionSettings) {
            KakaoConnectionScreen(onBack = { controller.popBackStack() })
        }
        composable(AiDiscoveryNotificationSettings) {
            AiDiscoveryNotificationSettingsScreen(account.id, onBack = { controller.popBackStack() })
        }
        composable(PrivacyPolicy) {
            PrivacyPolicyScreen(onBack = { controller.popBackStack() })
        }
        composable(CustomerInquiry) { inquiryEntry ->
            val inquiryViewModel = remember(inquiryEntry, context) {
                ViewModelProvider(inquiryEntry, object : ViewModelProvider.Factory {
                    @Suppress("UNCHECKED_CAST")
                    override fun <T : ViewModel> create(modelClass: Class<T>): T =
                        CustomerInquiryViewModel(
                            repositoryForScenario = { scenario -> customerInquiryRepository(isDebuggable, scenario) },
                            isDebugBuild = isDebuggable,
                        ) as T
                })[CustomerInquiryViewModel::class.java]
            }
            CustomerInquiryScreen(
                viewModel = inquiryViewModel,
                isDebugBuild = isDebuggable,
                onBack = { controller.popBackStack() },
                onReturnToSettings = {
                    inquiryViewModel.clearAfterLeaving()
                    if (controller.currentBackStackEntry == inquiryEntry) controller.popBackStack()
                },
            )
        }
        composable(
            DiscoveryListRoute,
            arguments = listOf(
                navArgument(DiscoveryFilterKey) { defaultValue = DiscoveryFilter.All.name },
                navArgument(DiscoverySourceKey) {
                    type = NavType.StringType
                    nullable = true
                    defaultValue = null
                },
            ),
        ) { listEntry ->
            val filterName = listEntry.arguments?.getString(DiscoveryFilterKey)
            val sourceName = listEntry.arguments?.getString(DiscoverySourceKey)
            val source = DiscoverySource.entries.firstOrNull { it.name == sourceName }
            AiDiscoveryListScreen(
                onBack = { controller.backFrom(listEntry) },
                entries = discoveryEntries,
                initialFilter = DiscoveryFilter.entries.firstOrNull { it.name == filterName } ?: DiscoveryFilter.All,
                source = source,
                bottomBar = bottomBar,
                onOpen = openDiscovery,
                onAnalyzeMessage = if (isDebuggable) ({ controller.navigate(TestMessageInput) { launchSingleTop = true } }) else null,
                trashEntries = trashForSource(remember(trashEntries, tasks, categories) { discoveryStore.trashEntries() }, source),
                onRestore = { key ->
                    if (controller.currentBackStackEntry != listEntry || persistChange { discoveryStore.restoreTrashEntry(key) } != true) {
                        false
                    } else {
                        refreshTrash()
                        if (key.kind == TrashKind.Schedule) refreshScheduleReminder(key.id)
                        if (key.kind == TrashKind.Task) taskStore.entries().firstOrNull { it.id == key.id }?.let { reserveTask(it) }
                        true
                    }
                },
                onPermanentlyDelete = { key ->
                    submit("trash/$key", { discoveryStore.permanentlyDelete(key) }) {
                        if (key.kind == TrashKind.Task) taskReminders.cancel(key.id)
                        refreshTrash()
                    }
                },
                onEmptyTrash = {
                    if (controller.currentBackStackEntry == listEntry) {
                        val taskIds = trashForSource(discoveryStore.trashEntries(), source)
                            .filter { it.key.kind == TrashKind.Task }.map { it.key.id }
                        if (pendingWrites.add("empty")) scope.launch {
                            try {
                                if (persistChange { discoveryStore.emptyTrash(source) } != true) writeFailure()
                            } finally {
                                pendingWrites.remove("empty")
                            }
                            taskIds.forEach(taskReminders::cancel)
                            refreshTrash()
                        }
                    }
                },
            )
        }
        if (isDebuggable) {
            composable(TestMessageInput) { inputEntry ->
                TestMessageInputScreen(onBack = { controller.popBackStack() }) { message ->
                    if (message.isNotBlank() && controller.currentBackStackEntry == inputEntry) {
                        inputEntry.savedStateHandle[OriginalMessageKey] = message
                        inputEntry.savedStateHandle[AnalysisDayKey] = LocalDate.now().toEpochDay()
                        controller.navigate(TestMessageReview) { launchSingleTop = true }
                    }
                }
            }
            composable(TestMessageReview) { reviewEntry ->
                val draft = controller.previousBackStackEntry?.savedStateHandle
                val message = draft?.get<String>(OriginalMessageKey)
                    ?: return@composable SkipUnavailableDestination(controller, reviewEntry)
                val referenceDate = draft.get<Long>(AnalysisDayKey)?.let(LocalDate::ofEpochDay)
                    ?: return@composable SkipUnavailableDestination(controller, reviewEntry)
                TestMessageReviewScreen(message, referenceDate, onBack = { controller.popBackStack() }) { draft, reviewed, type, memo ->
                    val added = controller.currentBackStackEntry == reviewEntry &&
                        persistChange { discoveryStore.addTestDraft(message, reviewed, draft, LocalDateTime.now(), type, memo) } == true
                    if (added) {
                        testMessages = discoveryStore.testMessages()
                        controller.popBackStack(DiscoveryListRoute, inclusive = false)
                    }
                    added
                }
            }
        }
        composable("$DiscoveryDetail/{$DiscoveryId}") { detailEntry ->
            val id = detailEntry.arguments?.getString(DiscoveryId)?.let(::canonicalDiscoveryId)
            val item = discoveryEntries.firstOrNull { it.item.id == id }?.item
                ?: return@composable SkipUnavailableDestination(controller, detailEntry)
            val linkedTask = tasks.firstOrNull { it.discoveryId == id }
            DiscoveryDetailScreen(
                item = item,
                onBack = { controller.popBackStack() },
                isRegistered = item.id in scheduleSnapshot.registeredIds || linkedTask?.deleted == false,
                scheduleInTrash = item.id in scheduleSnapshot.trashedIds || linkedTask?.deleted == true,
                onScheduleAction = {
                    if (linkedTask != null && !linkedTask.deleted) openTask(linkedTask.id)
                    else if (item.id in scheduleSnapshot.registeredIds) openSchedule(item.id)
                    else {
                        val route = if (item.type == DiscoveryType.Task) DiscoveryTaskCreate else DiscoveryRegistration
                        controller.navigate("$route/${Uri.encode(item.id)}") { launchSingleTop = true }
                    }
                },
                onEdit = {
                    if (linkedTask != null && !linkedTask.deleted) {
                        controller.navigate("$TaskEdit/${Uri.encode(linkedTask.id)}") { launchSingleTop = true }
                    } else if (item.id in scheduleSnapshot.registeredIds) editSchedule(item.id)
                    else controller.navigate("$DiscoveryEdit/${Uri.encode(item.id)}") { launchSingleTop = true }
                },
                onDelete = {
                    submit("delete/${item.id}", {
                        discoveryStore.deleteDiscovery(item.id).also { deleted ->
                            if (deleted) cancelNotice("${account.id}/${item.id}")
                        }
                    }) {
                        refreshTrash()
                        controller.popBackStack()
                    }
                },
            )
        }
        composable("$DiscoveryEdit/{$DiscoveryId}") { editEntry ->
            val id = editEntry.arguments?.getString(DiscoveryId)?.let(::canonicalDiscoveryId)
            val item = discoveryEntries.firstOrNull { it.item.id == id }?.item
                ?: return@composable SkipUnavailableDestination(controller, editEntry)
            TestMessageReviewScreen(item.message, item.discoveredAt.toLocalDate(), { controller.popBackStack() }, item) { draft, _, type, memo ->
                val saved = controller.currentBackStackEntry == editEntry &&
                    persistChange { discoveryStore.updateDiscoveryDraft(item.id, draft, memo, type) } == true
                if (saved) {
                    refreshTrash()
                    if (controller.currentBackStackEntry == editEntry) controller.popBackStack()
                }
                saved
            }
        }
        composable("$DiscoveryTaskCreate/{$DiscoveryId}") { form ->
            val id = form.arguments?.getString(DiscoveryId)
            val item = discoveryEntries.firstOrNull { it.item.id == id && it.item.type == DiscoveryType.Task }?.item
                ?: return@composable SkipUnavailableDestination(controller, form)
            val draft = item.details
            TaskForm(TaskInput(draft.title, draft.date, draft.time, memo = item.memo), editing = false,
                onBack = { controller.popBackStack() }) { input ->
                val saved = if (controller.currentBackStackEntry == form) persistChange { discoveryStore.addTaskFromDiscovery(item.id, input) } else null
                saved?.let {
                    reserveTask(it, showPast = true)
                    if (controller.previousBackStackEntry?.destination?.route == MainTab.Today.route) {
                        tasks = taskStore.entries()
                        lastRegisteredId = item.id
                        registeredCardFocus = item.id
                        controller.popBackStack()
                    } else {
                        controller.popBackStack("$DiscoveryDetail/{$DiscoveryId}", inclusive = true)
                        selectTab(MainTab.Tasks)
                    }
                }
                saved != null
            }
        }
        composable("$DiscoveryRegistration/{$DiscoveryId}") { registrationEntry ->
            val id = registrationEntry.arguments?.getString(DiscoveryId)?.let(::canonicalDiscoveryId)
            val item = discoveryEntries.firstOrNull { it.item.id == id }?.item
                ?: return@composable SkipUnavailableDestination(controller, registrationEntry)
            if (item.type != DiscoveryType.Schedule) return@composable SkipUnavailableDestination(controller, registrationEntry)
            DiscoveryRegistrationScreen(
                item = item,
                registered = item.id in scheduleSnapshot.registeredIds,
                onBack = { controller.popBackStack() },
                onSave = { event, reminder ->
                    submit("register/$id", { discoveryStore.register(item.id, event, reminder, item.source) }) { savedEvent ->
                        refreshScheduleReminder(item.id)
                        if (controller.previousBackStackEntry?.destination?.route == MainTab.Today.route) {
                            scheduleSnapshot = discoveryStore.scheduleSnapshot()
                            lastRegisteredId = item.id
                            registeredCardFocus = item.id
                            controller.popBackStack()
                        } else {
                            scheduleFocus = savedEvent.date.toEpochDay()
                            controller.popBackStack("$DiscoveryDetail/{$DiscoveryId}", inclusive = true)
                            selectTab(MainTab.Schedule)
                        }
                    }
                },
            )
        }
        composable(
            "$ScheduleCreate/{$ScheduleDate}",
            arguments = listOf(navArgument(ScheduleDate) { type = NavType.LongType }),
        ) { createEntry ->
            val epochDay = createEntry.arguments?.getLong(ScheduleDate) ?: return@composable
            ManualScheduleRegistrationScreen(
                date = LocalDate.ofEpochDay(epochDay),
                onBack = { controller.popBackStack() },
                onSave = { event, reminder ->
                    submit("newSchedule", { discoveryStore.addManualSchedule(event, reminder) }) { saved ->
                        refreshScheduleReminder(saved.id)
                        scheduleFocus = saved.event.date.toEpochDay()
                        controller.navigate("$ScheduleDetail/${Uri.encode(saved.id)}") {
                            popUpTo(createEntry.destination.id) { inclusive = true }
                            launchSingleTop = true
                        }
                    }
                },
            )
        }
        composable("$ScheduleDetail/{$DiscoveryId}") { scheduleEntry ->
            val id = scheduleEntry.arguments?.getString(DiscoveryId)?.let(::canonicalDiscoveryId)
            val schedule = scheduleSnapshot.entries.firstOrNull { it.id == id }
                ?: return@composable SkipUnavailableDestination(controller, scheduleEntry)
            ScheduleDetailScreen(
                snackbarHostState = scheduleSnackbar,
                event = schedule.event,
                source = schedule.displaySource,
                reminder = schedule.reminder?.option ?: ReminderOption.None,
                onBack = { controller.popBackStack() },
                onEdit = { editSchedule(schedule.id) },
                onDelete = {
                    submit("delete/${schedule.id}", {
                        discoveryStore.deleteSchedule(schedule.id).also { deleted ->
                            if (deleted) {
                                reminders.cancel(schedule.id)
                                cancelNotice("${account.id}/registered/${schedule.id}")
                            }
                        }
                    }) {
                        refreshTrash()
                        controller.popBackStack()
                    }
                },
            )
        }
        composable("$ScheduleEdit/{$DiscoveryId}") { editEntry ->
            val id = editEntry.arguments?.getString(DiscoveryId)?.let(::canonicalDiscoveryId)
            val schedule = scheduleSnapshot.entries.firstOrNull { it.id == id }
                ?: return@composable SkipUnavailableDestination(controller, editEntry)
            ScheduleEditScreen(
                event = schedule.event,
                reminder = schedule.reminder?.option ?: ReminderOption.None,
                onBack = { controller.popBackStack() },
                onSave = { event, reminder ->
                    submit("edit/${schedule.id}", { discoveryStore.updateSchedule(schedule.id, event, reminder) }) {
                        refreshScheduleReminder(schedule.id)
                        if (event.date != schedule.event.date) scheduleFocus = event.date.toEpochDay()
                        controller.popBackStack()
                    }
                },
            )
        }
    }
    }
}

private fun NavHostController.backFrom(entry: NavBackStackEntry) {
    if (currentBackStackEntry != entry) return
    if (previousBackStackEntry != null) {
        popBackStack()
    } else if (entry.destination.route != MainTab.Today.route) {
        navigate(MainTab.Today.route) {
            popUpTo(entry.destination.id) { inclusive = true }
            launchSingleTop = true
        }
    }
}

@Composable
private fun SkipUnavailableDestination(controller: NavHostController, entry: NavBackStackEntry) {
    LaunchedEffect(controller, entry) { controller.backFrom(entry) }
}

@Composable
internal fun BottomBar(selectedTab: MainTab, onSelect: (MainTab) -> Unit) {
    Surface(color = MaterialTheme.colorScheme.surface) {
        Column(Modifier.navigationBarsPadding()) {
            HorizontalDivider(color = synapseColor(Color(0xFFE6E9F6), Color(0xFF373C55)), thickness = 1.dp)
            Row(Modifier.fillMaxWidth().height(64.dp)) {
                MainTab.entries.forEach { tab ->
                    val isSelected = tab == selectedTab
                    val tint = if (isSelected) Color(0xFF5B6BD6) else synapseColor(Color(0xFF656B80), Color(0xFFB6BDD3))
                    TextButton(
                        onClick = { onSelect(tab) },
                        modifier = Modifier.weight(1f).fillMaxHeight()
                            .semantics { selected = isSelected },
                        contentPadding = PaddingValues(bottom = 4.dp),
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Box(
                                Modifier.size(64.dp, 32.dp).background(
                                    if (isSelected) synapseColor(Color(0xFFEEF0FF), Color(0xFF282D4B)) else Color.Transparent,
                                    RoundedCornerShape(24.dp),
                                ),
                                contentAlignment = Alignment.Center,
                            ) {
                                LineIcon(tab.icon, tint, Modifier.size(22.dp))
                            }
                            Text(
                                text = tab.label,
                                color = tint,
                                fontSize = 11.sp,
                                lineHeight = 14.sp,
                                style = TextStyle(
                                    fontFamily = SuitFontFamily,
                                    letterSpacing = 0.sp,
                                    platformStyle = PlatformTextStyle(includeFontPadding = false),
                                ),
                            )
                        }
                    }
                }
            }
        }
    }
}
