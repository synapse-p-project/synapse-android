package com.example.synapse.ui.navigation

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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavType
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import com.example.synapse.feature.auth.AuthUser
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.synapse.feature.discovery.DiscoveryDetailScreen
import com.example.synapse.feature.discovery.DiscoveryEditScreen
import com.example.synapse.feature.discovery.AiDiscoveryListScreen
import com.example.synapse.feature.discovery.DiscoveryFilter
import com.example.synapse.feature.discovery.discoveriesForFilter
import com.example.synapse.feature.discovery.DiscoveryRegistrationScreen
import com.example.synapse.feature.discovery.DiscoveryStore
import com.example.synapse.feature.discovery.ManualScheduleRegistrationScreen
import com.example.synapse.feature.discovery.ScheduleDetailScreen
import com.example.synapse.feature.discovery.ScheduleEditScreen
import com.example.synapse.feature.discovery.SmsNotificationSettingsScreen
import com.example.synapse.feature.discovery.MessageConnectionScreen
import com.example.synapse.feature.discovery.KakaoConnectionScreen
import com.example.synapse.feature.discovery.TestMessageInputScreen
import com.example.synapse.feature.discovery.TestMessageReviewScreen
import com.example.synapse.feature.discovery.canonicalDiscoveryId
import com.example.synapse.feature.discovery.discoveryItems
import com.example.synapse.feature.discovery.discoveryListEntries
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

internal enum class MainTab(val route: String, val label: String, val icon: String) {
    Today("today", "오늘", "home"),
    Schedule("schedule", "일정", "calendar"),
    Settings("settings", "설정", "settings"),
}

private const val DiscoveryDetail = "discovery/detail"
private const val DiscoveryId = "itemId"
private const val DiscoveryList = "discovery/list"
private const val DiscoveryFilterKey = "filter"
private const val DiscoveryListRoute = "$DiscoveryList?$DiscoveryFilterKey={$DiscoveryFilterKey}"
private const val DiscoveryArchive = "discovery/archive"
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
    val discoverySnackbar = remember { SnackbarHostState() }
    val scheduleSnackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val currentTheme by rememberUpdatedState(theme)
    val updateTheme by rememberUpdatedState(onThemeChange)
    val currentAccount by rememberUpdatedState(account)
    val context = LocalContext.current.applicationContext
    val discoveryStore = remember(context) { DiscoveryStore(context, account.id) }
    val reminders = remember(context) { ScheduleReminders(context, account.id) }
    val isDebuggable = context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0
    val items = remember(isDebuggable) { discoveryItems(isDebuggable) }
    var testMessages by remember(discoveryStore) { mutableStateOf(discoveryStore.testMessages()) }
    var smsMessages by remember(discoveryStore) { mutableStateOf(discoveryStore.smsMessages()) }
    DisposableEffect(discoveryStore) {
        val stopObserving = discoveryStore.observeSmsMessages { smsMessages = it }
        onDispose(stopObserving)
    }
    var archivedIds by remember(discoveryStore) { mutableStateOf(discoveryStore.archivedIds()) }
    var registrations by remember(discoveryStore) { mutableStateOf(discoveryStore.registeredEvents()) }
    var discoveryEdits by remember(discoveryStore) { mutableStateOf(discoveryStore.discoveryEdits()) }
    val discoveryEntries by remember(items) {
        derivedStateOf {
            discoveryListEntries(items + testMessages + smsMessages, archivedIds, registrations.keys, discoveryEdits)
        }
    }
    var schedules by remember(discoveryStore) { mutableStateOf(discoveryStore.schedules()) }
    fun refreshScheduleReminder(id: String) {
        schedules = discoveryStore.schedules()
        val schedule = schedules.firstOrNull { it.id == id } ?: return
        val message = when (reminders.replace(schedule)) {
            ReminderReservation.Past -> "일정은 저장했어요. 알림 시각이 지나 예약하지 않았어요."
            ReminderReservation.Failed -> "일정은 저장했지만 알림을 예약하지 못했어요."
            ReminderReservation.Inexact -> "알림이 지연될 수 있어요."
            else -> null
        }
        scheduleSnackbar.currentSnackbarData?.dismiss()
        if (message != null) scope.launch { scheduleSnackbar.showSnackbar(message, duration = SnackbarDuration.Long) }
    }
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
        if (tab.route != controller.currentDestination?.route) {
            if (tab == MainTab.Today) {
                controller.popBackStack(MainTab.Today.route, inclusive = false, saveState = true)
            } else {
                controller.navigate(tab.route) {
                    popUpTo(MainTab.Today.route) { saveState = true }
                    launchSingleTop = true
                    restoreState = true
                }
            }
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
            NotificationDestination.Schedule -> {
                val schedule = schedules.firstOrNull { it.id == id }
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

    NavHost(
        navController = controller,
        startDestination = MainTab.Today.route,
        enterTransition = { EnterTransition.None },
        exitTransition = { ExitTransition.None },
        popEnterTransition = { EnterTransition.None },
        popExitTransition = { ExitTransition.None },
    ) {
        accountDestinations(controller)
        composable(MainTab.Today.route) {
            TodayScreen(
                bottomBar = bottomBar,
                discoveryCount = discoveriesForFilter(discoveryEntries, DiscoveryFilter.New).size,
                onOpenDiscovery = {
                    controller.navigate("$DiscoveryList?$DiscoveryFilterKey=${DiscoveryFilter.New.name}") {
                        launchSingleTop = true
                    }
                },
                onOpenArchive = { controller.navigate(DiscoveryArchive) { launchSingleTop = true } },
                entries = schedules,
                onOpenSchedule = openSchedule,
                onOpenScheduleTab = { selectTab(MainTab.Schedule) },
                onOpenSmsSettings = openSmsSettings,
            )
        }
        composable(MainTab.Schedule.route) {
            ScheduleScreen(
                snackbarHostState = scheduleSnackbar,
                bottomBar = bottomBar,
                entries = schedules,
                focusEpochDay = scheduleFocus,
                onFocusHandled = { scheduleFocus = null },
                onOpenSchedule = openSchedule,
                onAddSchedule = { date ->
                    controller.navigate("$ScheduleCreate/${date.toEpochDay()}") { launchSingleTop = true }
                },
            )
        }
        composable(MainTab.Settings.route) {
            SettingsScreen(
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
            SmsNotificationSettingsScreen(onBack = { controller.popBackStack() })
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
                    controller.popBackStack(MainTab.Settings.route, inclusive = false)
                },
            )
        }
        // Keep the existing archive route as an entry point to the unified list.
        listOf(DiscoveryListRoute to DiscoveryFilter.All, DiscoveryArchive to DiscoveryFilter.Archived).forEach { (route, defaultFilter) ->
            val arguments = if (route == DiscoveryListRoute) {
                listOf(navArgument(DiscoveryFilterKey) { defaultValue = DiscoveryFilter.All.name })
            } else emptyList()
            composable(route, arguments = arguments) { listEntry ->
                val filterName = listEntry.arguments?.getString(DiscoveryFilterKey)
                AiDiscoveryListScreen(
                    entries = discoveryEntries,
                    initialFilter = DiscoveryFilter.entries.firstOrNull { it.name == filterName } ?: defaultFilter,
                    bottomBar = bottomBar,
                    snackbarHostState = discoverySnackbar,
                    onOpen = openDiscovery,
                    onAnalyzeMessage = { controller.navigate(TestMessageInput) { launchSingleTop = true } },
                    onRestoreTest = if (isDebuggable) ({
                        archivedIds = discoveryStore.restoreTestDiscovery()
                        controller.popBackStack(MainTab.Today.route, inclusive = false)
                    }) else null,
                )
            }
        }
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
            val draft = controller.previousBackStackEntry?.savedStateHandle ?: return@composable
            val message = draft.get<String>(OriginalMessageKey) ?: return@composable
            val referenceDate = draft.get<Long>(AnalysisDayKey)?.let(LocalDate::ofEpochDay) ?: return@composable
            TestMessageReviewScreen(message, referenceDate, onBack = { controller.popBackStack() }) { event, reviewed ->
                val added = controller.currentBackStackEntry == reviewEntry &&
                    discoveryStore.addTestMessage(message, reviewed, event, LocalDateTime.now())
                if (added) {
                    testMessages = discoveryStore.testMessages()
                    controller.navigate(DiscoveryList) {
                        popUpTo(MainTab.Today.route)
                        launchSingleTop = true
                    }
                }
                added
            }
        }
        composable("$DiscoveryDetail/{$DiscoveryId}") { detailEntry ->
            val id = detailEntry.arguments?.getString(DiscoveryId)?.let(::canonicalDiscoveryId)
            val item = discoveryEntries.firstOrNull { it.item.id == id }?.item ?: return@composable
            DiscoveryDetailScreen(
                item = item,
                onBack = { controller.popBackStack() },
                isRegistered = item.id in registrations,
                onScheduleAction = {
                    if (item.id in registrations) openSchedule(item.id)
                    else controller.navigate("$DiscoveryRegistration/${Uri.encode(item.id)}") { launchSingleTop = true }
                },
                onEdit = {
                    if (item.id in registrations) editSchedule(item.id)
                    else controller.navigate("$DiscoveryEdit/${Uri.encode(item.id)}") { launchSingleTop = true }
                },
                onArchive = if (item.id in archivedIds) null else ({
                    if (controller.currentBackStackEntry == detailEntry) {
                        archivedIds = discoveryStore.archive(item.id)
                        controller.popBackStack(MainTab.Today.route, inclusive = false)
                    }
                }),
                onRestore = if (item.id !in archivedIds) null else ({
                    if (controller.currentBackStackEntry == detailEntry && item.id in archivedIds) {
                        archivedIds = discoveryStore.restore(item.id)
                        val filter = if (item.id in registrations) DiscoveryFilter.Registered else DiscoveryFilter.New
                        controller.navigate("$DiscoveryList?$DiscoveryFilterKey=${filter.name}") {
                            popUpTo(MainTab.Today.route)
                            launchSingleTop = true
                        }
                        scope.launch { discoverySnackbar.showSnackbar("보관을 해제했어요.") }
                    }
                }),
            )
        }
        composable("$DiscoveryEdit/{$DiscoveryId}") { editEntry ->
            val id = editEntry.arguments?.getString(DiscoveryId)?.let(::canonicalDiscoveryId)
            val item = discoveryEntries.firstOrNull { it.item.id == id }?.item ?: return@composable
            DiscoveryEditScreen(
                item = item,
                onBack = { controller.popBackStack() },
                onSave = { event ->
                    if (controller.currentBackStackEntry == editEntry && discoveryStore.updateDiscovery(item.id, event)) {
                        discoveryEdits = discoveryStore.discoveryEdits()
                        controller.popBackStack()
                    }
                },
            )
        }
        composable("$DiscoveryRegistration/{$DiscoveryId}") { registrationEntry ->
            val id = registrationEntry.arguments?.getString(DiscoveryId)?.let(::canonicalDiscoveryId)
            val item = discoveryEntries.firstOrNull { it.item.id == id }?.item ?: return@composable
            DiscoveryRegistrationScreen(
                item = item,
                registered = item.id in registrations,
                onBack = { controller.popBackStack() },
                onSave = { event, reminder ->
                    if (controller.currentBackStackEntry == registrationEntry) {
                        val savedEvent = discoveryStore.register(item.id, event, reminder)
                        registrations = discoveryStore.registeredEvents()
                        refreshScheduleReminder(item.id)
                        scheduleFocus = savedEvent.date.toEpochDay()
                        controller.navigate(MainTab.Schedule.route) {
                            popUpTo(MainTab.Today.route)
                            launchSingleTop = true
                            restoreState = true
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
                    if (controller.currentBackStackEntry == createEntry) {
                        val saved = discoveryStore.addManualSchedule(event, reminder)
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
            val schedule = schedules.firstOrNull { it.id == id } ?: return@composable
            ScheduleDetailScreen(
                snackbarHostState = scheduleSnackbar,
                event = schedule.event,
                source = schedule.displaySource,
                reminder = schedule.reminder?.option ?: ReminderOption.None,
                onBack = { controller.popBackStack() },
                onEdit = { editSchedule(schedule.id) },
                onDelete = {
                    if (controller.currentBackStackEntry == scheduleEntry && discoveryStore.deleteSchedule(schedule.id)) {
                        reminders.cancel(schedule.id)
                        registrations = discoveryStore.registeredEvents()
                        schedules = discoveryStore.schedules()
                        archivedIds = discoveryStore.archivedIds()
                        controller.popBackStack()
                    }
                },
            )
        }
        composable("$ScheduleEdit/{$DiscoveryId}") { editEntry ->
            val id = editEntry.arguments?.getString(DiscoveryId)?.let(::canonicalDiscoveryId)
            val schedule = schedules.firstOrNull { it.id == id } ?: return@composable
            ScheduleEditScreen(
                event = schedule.event,
                reminder = schedule.reminder?.option ?: ReminderOption.None,
                onBack = { controller.popBackStack() },
                onSave = { event, reminder ->
                    if (controller.currentBackStackEntry == editEntry && discoveryStore.updateSchedule(schedule.id, event, reminder)) {
                        registrations = discoveryStore.registeredEvents()
                        refreshScheduleReminder(schedule.id)
                        if (event.date != schedule.event.date) scheduleFocus = event.date.toEpochDay()
                        controller.popBackStack()
                    }
                },
            )
        }
    }
}

@Composable
internal fun BottomBar(selectedTab: MainTab, onSelect: (MainTab) -> Unit) {
    Surface(color = MaterialTheme.colorScheme.surface) {
        Column(Modifier.navigationBarsPadding()) {
            HorizontalDivider(color = synapseColor(Color(0xFFE6E9F6), Color(0xFF373C55)), thickness = 1.dp)
            Row(Modifier.fillMaxWidth().height(54.dp)) {
                MainTab.entries.forEach { tab ->
                    val isSelected = tab == selectedTab
                    val tint = if (isSelected) Color(0xFF5B6BD6) else synapseColor(Color(0xFF656B80), Color(0xFFB6BDD3))
                    TextButton(
                        onClick = { onSelect(tab) },
                        modifier = Modifier.weight(1f).fillMaxHeight()
                            .semantics { selected = isSelected },
                        contentPadding = PaddingValues(0.dp),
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
                                    fontFamily = FontFamily.SansSerif,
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
