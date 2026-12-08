package com.example.synapse.feature.settings

import androidx.compose.ui.res.stringResource
import com.example.synapse.R
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.synapse.feature.discovery.DiscoveryPage

@Composable
internal fun PrivacyPolicyScreen(onBack: () -> Unit) {
    DiscoveryPage("개인정보 처리 방침", onBack) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = SettingsLavender,
            border = BorderStroke(1.dp, SettingsOutline),
        ) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("개발 버전 · 정식 운영 정책 확정 전", style = SettingsTextStyle,
                    color = SettingsAccent, fontSize = 14.sp, lineHeight = 19.sp,
                    fontWeight = FontWeight.Bold)
                Text(stringResource(R.string.privacy_policy_description, stringResource(R.string.app_name)), style = SettingsTextStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp, lineHeight = 17.sp)
            }
        }
        PrivacySection("1. 메시지 수집", "사용자가 허용한 SMS 알림에서 일정 추출에 필요한 정보를 처리합니다.")
        PrivacySection("2. AI 분석 및 일정 등록", "현재 기기 내에서 메시지를 분석하며, 사용자 확인 후 일정과 할 일을 등록합니다.")
        PrivacySection("3. 개인정보 보관", "발견 정보, 일정, 할 일은 기기의 계정별 저장소에 보관됩니다. 할 일에는 제목, 마감일, 선택한 시간과 알림, 메모, 완료 상태가 포함됩니다. 백업 정책은 확정 전입니다.")
        PrivacySection("4. 외부 서비스 이용", "외부 AI 서비스 및 카카오톡 연동은 준비 중이며, 데이터 처리 정책은 미정입니다.")
        PrivacySection("5. 데이터 삭제", "삭제한 할 일은 휴지통에 보관되며 복원하거나 영구 삭제할 수 있습니다. 연결된 일정과 발견 정보는 각각 관리됩니다.")
        PrivacySection("6. 이용자 권리", "시스템 설정에서 메시지 접근 권한을 변경하거나 철회할 수 있습니다.")
    }
}

@Composable
private fun PrivacySection(title: String, body: String) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(1.dp)) {
        Text(title, style = SettingsTextStyle, color = MaterialTheme.colorScheme.onSurface,
            fontSize = 14.sp, lineHeight = 18.sp, fontWeight = FontWeight.Bold)
        Text(body, style = SettingsTextStyle, color = SettingsMuted, fontSize = 13.sp, lineHeight = 17.sp)
    }
}
