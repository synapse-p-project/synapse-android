package com.example.synapse.feature.settings

import com.example.synapse.ui.navigation.ScreenHeader
import com.example.synapse.ui.theme.synapseColor
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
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
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import com.example.synapse.R
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.synapse.feature.today.LineIcon
import com.example.synapse.feature.auth.AuthUser

private val Ink: Color
    @Composable get() = MaterialTheme.colorScheme.onSurface
internal val Chevron: Color
    @Composable get() = synapseColor(Color(0xFF9AA0B4), Color(0xFFA9B1CE))

private data class SettingsItem(val label: String, val icon: SettingsIcon, val value: String? = null)

// Existing paths use coordinates from total.svg. Account icons use a local viewport at the same scale.
internal enum class SettingsIcon(val centerX: Float, val centerY: Float, vararg val paths: String) {
    Bell(1661.06f,
        "M1027.08 1666.01C1027.08 1666.36 1027.22 1666.69 1027.47 1666.94C1027.72 1667.19 1028.05 1667.33 1028.4 1667.33C1028.75 1667.33 1029.09 1667.19 1029.34 1666.94C1029.58 1666.69 1029.72 1666.36 1029.72 1666.01M1024.44 1658.74C1024.44 1657.69 1024.86 1656.68 1025.6 1655.94C1026.34 1655.2 1027.35 1654.78 1028.4 1654.78C1029.45 1654.78 1030.46 1655.2 1031.2 1655.94C1031.95 1656.68 1032.36 1657.69 1032.36 1658.74C1032.36 1662.7 1033.68 1663.36 1033.68 1663.36H1023.12C1023.12 1663.36 1024.44 1662.7 1024.44 1658.74Z",
    ),
    Link(1701.045f,
        "M1027.08 1702.36C1027.33 1702.61 1027.62 1702.81 1027.94 1702.95C1028.27 1703.08 1028.61 1703.15 1028.96 1703.15C1029.31 1703.15 1029.66 1703.08 1029.98 1702.95C1030.31 1702.81 1030.6 1702.61 1030.85 1702.36L1032.83 1700.38C1033.33 1699.88 1033.61 1699.21 1033.61 1698.5C1033.61 1697.8 1033.33 1697.12 1032.83 1696.62C1032.33 1696.12 1031.65 1695.84 1030.94 1695.84C1030.24 1695.84 1029.56 1696.12 1029.06 1696.62L1028.4 1697.28M1029.72 1699.72C1029.48 1699.47 1029.18 1699.28 1028.86 1699.14C1028.54 1699.01 1028.19 1698.94 1027.84 1698.94C1027.49 1698.94 1027.14 1699.01 1026.82 1699.14C1026.5 1699.28 1026.21 1699.47 1025.96 1699.72L1023.98 1701.7C1023.48 1702.2 1023.2 1702.88 1023.2 1703.59C1023.2 1704.29 1023.48 1704.97 1023.98 1705.47C1024.48 1705.97 1025.16 1706.25 1025.86 1706.25C1026.57 1706.25 1027.24 1705.97 1027.74 1705.47L1028.4 1704.81",
    ),
    Spark(1741.04f,
        "M1027.74 1735.42L1029 1738.79L1032.36 1740.04L1029 1741.3L1027.74 1744.67L1026.49 1741.3L1023.12 1740.04L1026.49 1738.79L1027.74 1735.42Z",
        "M1033.02 1743.34V1745M1033.02 1745V1746.65M1033.02 1745H1031.37M1033.02 1745H1034.68",
    ),
    Moon(1781.48f,
        "M1033.68 1783.33C1033.35 1784.13 1032.82 1784.83 1032.14 1785.37C1031.47 1785.91 1030.68 1786.28 1029.83 1786.45C1028.98 1786.61 1028.11 1786.56 1027.28 1786.31C1026.45 1786.06 1025.7 1785.6 1025.09 1784.99C1024.48 1784.38 1024.03 1783.63 1023.78 1782.81C1023.52 1781.98 1023.48 1781.11 1023.64 1780.26C1023.81 1779.41 1024.17 1778.61 1024.72 1777.94C1025.26 1777.27 1025.96 1776.74 1026.75 1776.4C1025.83 1777.32 1025.32 1778.57 1025.32 1779.87C1025.32 1781.17 1025.83 1782.42 1026.75 1783.33C1027.67 1784.25 1028.92 1784.77 1030.22 1784.77C1031.52 1784.77 1032.77 1784.25 1033.68 1783.33Z",
    ),
    Help(1853.68f,
        "M1034.34 1853.68C1034.34 1856.97 1031.68 1859.63 1028.4 1859.63C1025.12 1859.63 1022.46 1856.97 1022.46 1853.68C1022.46 1850.4 1025.12 1847.74 1028.4 1847.74C1031.68 1847.74 1034.34 1850.4 1034.34 1853.68Z",
        "M1026.75 1852.03C1026.75 1851.74 1026.83 1851.44 1026.99 1851.19C1027.14 1850.93 1027.36 1850.72 1027.62 1850.58C1027.88 1850.44 1028.18 1850.38 1028.48 1850.39C1028.77 1850.4 1029.06 1850.5 1029.31 1850.66C1029.56 1850.82 1029.76 1851.05 1029.89 1851.32C1030.02 1851.58 1030.07 1851.88 1030.05 1852.18C1030.02 1852.47 1029.92 1852.76 1029.74 1853C1029.57 1853.24 1029.34 1853.43 1029.06 1853.55C1028.67 1853.75 1028.4 1854.08 1028.4 1854.54M1028.4 1856.98V1856.99",
    ),
    Shield(1894.005f,
        "M1028.4 1888.06L1033.68 1890.04V1894C1033.68 1896.97 1031.44 1899.29 1028.4 1899.95C1025.37 1899.29 1023.12 1896.97 1023.12 1894V1890.04L1028.4 1888.06Z",
    ),
    Info(1934.325f,
        "M1034.34 1934.32C1034.34 1937.61 1031.68 1940.27 1028.4 1940.27C1025.12 1940.27 1022.46 1937.61 1022.46 1934.32C1022.46 1931.04 1025.12 1928.38 1028.4 1928.38C1031.68 1928.38 1034.34 1931.04 1034.34 1934.32Z",
        "M1028.4 1933.66V1936.96M1028.4 1931.68V1931.69",
    ),
    User(
        "M7.92 7.3A2.35 2.35 0 1 0 7.92 2.6A2.35 2.35 0 1 0 7.92 7.3Z",
        "M2.7 13.2V12.75A3.3 3.3 0 0 1 6 9.45H9.84A3.3 3.3 0 0 1 13.14 12.75V13.2",
    ),
    Mail(
        "M3.3 3.8H12.54A1.5 1.5 0 0 1 14.04 5.3V10.54A1.5 1.5 0 0 1 12.54 12.04H3.3A1.5 1.5 0 0 1 1.8 10.54V5.3A1.5 1.5 0 0 1 3.3 3.8Z",
        "M2.1 4.8L7.92 8.75L13.74 4.8",
    ),
    Lock(
        "M4.4 6.6V5.4A3.52 3.52 0 0 1 11.44 5.4V6.6",
        "M3.95 6.6H11.89A1.4 1.4 0 0 1 13.29 8V12.5A1.4 1.4 0 0 1 11.89 13.9H3.95A1.4 1.4 0 0 1 2.55 12.5V8A1.4 1.4 0 0 1 3.95 6.6ZM7.92 9.45V11.15",
    ),
    Logout(
        "M7 2.2H3.7A1.5 1.5 0 0 0 2.2 3.7V12.14A1.5 1.5 0 0 0 3.7 13.64H7",
        "M6 7.92H13.7M10.9 5.12L13.7 7.92L10.9 10.72",
    ),
    UserRemove(
        "M5.8 7.3A2.35 2.35 0 1 0 5.8 2.6A2.35 2.35 0 1 0 5.8 7.3Z",
        "M1.65 13.2V12.75A3.3 3.3 0 0 1 4.95 9.45H6.65A3.3 3.3 0 0 1 9.95 12.75V13.2",
        "M10.55 6.1L14.05 9.6M14.05 6.1L10.55 9.6",
    ),
    ;

    constructor(centerY: Float, vararg paths: String) : this(1028.4f, centerY, *paths)
    constructor(vararg paths: String) : this(7.92f, 7.92f, *paths)
}

private val ServiceSettings = listOf(
    SettingsItem("알림 설정", SettingsIcon.Bell),
    SettingsItem("메시지 연결", SettingsIcon.Link),
    SettingsItem("AI 발견 알림", SettingsIcon.Spark),
    SettingsItem("카테고리 관리", SettingsIcon.User),
    SettingsItem("테마", SettingsIcon.Moon),
)

private val AppInformation = listOf(
    SettingsItem("고객 문의", SettingsIcon.Help),
    SettingsItem("개인정보 처리 방침", SettingsIcon.Shield),
    SettingsItem("앱 버전", SettingsIcon.Info),
)

@Composable
internal fun SettingsScreen(
    bottomBar: @Composable () -> Unit,
    onBack: () -> Unit,
    account: AuthUser,
    onAccount: () -> Unit,
    onCategories: () -> Unit,
    onNotifications: () -> Unit,
    onMessageConnection: () -> Unit,
    onDiscoveryNotifications: () -> Unit,
    onCustomerInquiry: () -> Unit,
    onPrivacyPolicy: () -> Unit,
    theme: ThemePreference,
    onThemeChange: (ThemePreference) -> Unit,
) {
    val context = LocalContext.current
    @Suppress("DEPRECATION")
    val version = remember(context) {
        context.packageManager.getPackageInfo(context.packageName, 0).versionName
    }
    var showTheme by rememberSaveable { mutableStateOf(false) }
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = { ScreenHeader("설정", onBack) },
        bottomBar = bottomBar,
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp).padding(top = 20.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            SettingsAccountCard(account.displayName, account.accountLabel, account.displayName.take(1), onAccount)
            SettingsGroup("서비스 설정", ServiceSettings) { icon ->
                when (icon) {
                    SettingsIcon.User -> onCategories
                    SettingsIcon.Bell -> onNotifications
                    SettingsIcon.Link -> onMessageConnection
                    SettingsIcon.Spark -> onDiscoveryNotifications
                    SettingsIcon.Moon -> ({ showTheme = true })
                    else -> null
                }
            }
            SettingsGroup("이용 안내", AppInformation.map {
                if (it.icon == SettingsIcon.Info) it.copy(value = version ?: "—") else it
            }) { icon ->
                when (icon) {
                    SettingsIcon.Help -> onCustomerInquiry
                    SettingsIcon.Shield -> onPrivacyPolicy
                    else -> null
                }
            }
        }
    }
    if (!showTheme) return
    val dismiss = { showTheme = false }
    SettingsModal(
        title = "테마",
        onDismiss = dismiss,
        actionLabel = "닫기",
        icon = {
            Box(Modifier.size(36.dp).background(SettingsLavender, CircleShape), contentAlignment = Alignment.Center) {
                SettingsLineIcon(SettingsIcon.Moon)
            }
        },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SettingsDescription("앱에 적용할 화면 스타일을 선택하세요.")
            Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(ThemePreference.Light, ThemePreference.Dark, ThemePreference.System).forEach { choice ->
                    val selected = theme == choice
                    val select = {
                        onThemeChange(choice)
                        dismiss()
                    }
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (selected) SettingsLavender else MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, if (selected) SettingsAccent else SettingsOutline),
                    ) {
                        Row(
                            Modifier.fillMaxWidth().heightIn(min = 52.dp)
                                .selectable(selected, role = Role.RadioButton, onClick = select)
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            RadioButton(selected = selected, onClick = null,
                                colors = RadioButtonDefaults.colors(selectedColor = SettingsAccent))
                            Text(choice.label, Modifier.weight(1f), style = SettingsTextStyle,
                                color = if (selected) SettingsAccent else Ink, fontSize = 14.sp,
                                lineHeight = 20.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun SettingsAccountCard(name: String, detail: String, initial: String, onClick: () -> Unit) {
    SettingsPanel {
        Row(
            Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick).padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            AccountAvatar(52.dp, initial)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(name, style = SettingsTextStyle, color = Ink, fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.Bold)
                Text(detail, style = SettingsTextStyle, color = SettingsMuted, fontSize = 12.sp, lineHeight = 18.sp)
            }
            LineIcon("chevron", Chevron, Modifier.size(12.dp))
        }
    }
}

@Composable
internal fun AccountAvatar(size: androidx.compose.ui.unit.Dp, initial: String = "지") {
    Box(Modifier.size(size).background(SettingsLavender, CircleShape), contentAlignment = Alignment.Center) {
        Text(initial, style = SettingsTextStyle, color = SettingsAccent, fontSize = 20.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun SettingsGroup(title: String, items: List<SettingsItem>, actionFor: (SettingsIcon) -> (() -> Unit)?) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, style = SettingsTextStyle, color = SettingsMuted, fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Medium)
        SettingsPanel {
            Column(Modifier.padding(horizontal = 16.dp)) {
                items.forEachIndexed { index, item ->
                    val action = actionFor(item.icon)
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 56.dp)
                            .then(if (action == null) Modifier else Modifier.clickable(role = Role.Button, onClick = action))
                            .padding(vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(Modifier.size(24.dp), contentAlignment = Alignment.Center) {
                            if (item.icon == SettingsIcon.Info) {
                                Image(painterResource(R.drawable.official_logo), contentDescription = null)
                            } else SettingsLineIcon(item.icon)
                        }
                        Column(Modifier.weight(1f)) {
                            Text(item.label, style = SettingsTextStyle, color = Ink,
                                fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold)
                            if (item.icon == SettingsIcon.Info) {
                                Text(stringResource(R.string.app_name), style = SettingsTextStyle, color = SettingsMuted,
                                    fontSize = 12.sp, lineHeight = 16.sp)
                            }
                        }
                        if (item.value == null) {
                            LineIcon("chevron", Chevron, Modifier.size(12.dp))
                        } else {
                            Text(item.value, style = SettingsTextStyle, color = SettingsMuted, fontSize = 12.sp, lineHeight = 16.sp)
                        }
                    }
                    if (index < items.lastIndex) HorizontalDivider(Modifier.padding(start = 38.dp), color = SettingsOutline)
                }
            }
        }
    }
}

@Composable
internal fun SettingsLineIcon(icon: SettingsIcon, accent: Color = SettingsAccent) {
    val paths = remember(icon) { icon.paths.map { PathParser().parsePathString(it).toPath() } }
    Canvas(Modifier.size(24.dp)) {
        val iconScale = size.minDimension / 15.84f
        withTransform({
            translate(center.x, center.y)
            scale(iconScale, iconScale, pivot = Offset.Zero)
            translate(-icon.centerX, -icon.centerY)
        }) {
            paths.forEach { path ->
                drawPath(path, accent, style = Stroke(1.25446f, cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
        }
    }
}
