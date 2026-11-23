# Synapse Android 프로젝트 구현 상태 분석

## 요약

발견 후보를 받은 뒤 **사용자 확인·수정 → 일정 등록 → 앱 캘린더 표시**로 이어지는 흐름은 구현되어 있다. **11월 28일 1차 MVP의 핵심 미완성 지점은 카카오톡 분석 결과를 Android 앱이 받아 신규 발견으로 저장하는 연결**이다. 현재 목록에는 예시 발견, 직접 입력한 테스트 메시지의 분석 결과, SMS 알림 후보가 들어온다. 카카오톡 출처는 예시 데이터에서 확인된다.

이 문서는 Android 사용자 앱 범위의 소스와 저장소에 남아 있는 검증 결과를 바탕으로 작성했다. AI 분석 모듈, OCR, 카카오톡 대화 수집, AI 모델 학습은 별도 담당 범위다. 이번 분석에서 앱 코드와 데이터를 수정하거나 빌드·기기 테스트를 다시 실행하지 않았다.

| 상태 | 판정 기준 |
|---|---|
| 완료 | 해당 동작이 앱 코드에 연결되어 있음. 기기 검증 여부는 별도로 표시함. |
| 부분 구현 | 화면 또는 처리가 존재하며, 실제 데이터 연동이나 일부 동작이 남아 있음. |
| 미구현 | 확인한 저장소에서 해당 앱 기능으로 연결된 코드가 확인되지 않음. |

## 1. 화면과 기능별 구현 상태

| 영역 | 상태 | 코드에서 확인한 내용 |
|---|---|---|
| 앱 진입점과 Navigation Compose | **완료** | 단일 `app` 모듈이다. `MainActivity`가 Compose 테마와 `SynapseNavigation`을 띄운다. Navigation Compose `2.9.8`로 오늘·일정·설정과 발견 목록·상세·등록, 일정 상세·수정, SMS 권한 안내, 테스트 메시지 화면을 연결한다. 하단 탭 선택 표시, 중복 이동 방지, 탭 상태 저장·복원 처리가 있다. [MainActivity.kt](app/src/main/java/com/example/synapse/MainActivity.kt) · [SynapseNavigation.kt](app/src/main/java/com/example/synapse/ui/navigation/SynapseNavigation.kt) · [버전 카탈로그](gradle/libs.versions.toml) |
| 오늘 화면 | **부분 구현** | AI 발견 카드에서 목록과 보관함을 열 수 있다. ‘오늘의 흐름’의 일정 카드는 일정 상세를 연다. 일정·SMS·카카오톡 카테고리와 ‘전체 일정 보기’는 준비 중 안내를 표시한다. 상단 날짜와 타임라인 기준 날짜는 예시일인 2026년 11월 11일에 고정되어 있다. [TodayScreen.kt](app/src/main/java/com/example/synapse/feature/today/TodayScreen.kt) · [ScheduleData.kt](app/src/main/java/com/example/synapse/feature/schedule/ScheduleData.kt) |
| AI 발견 목록·상세·보관 | **완료** | 전체·새로운 발견·등록 완료·보관함을 한 화면에서 전환한다. 목록은 발견 시각 최신순으로 정렬하며, 빈 안내는 해당 필터의 표시 목록이 비었을 때 나타난다. 항목을 열면 출처·원문·추출 결과를 볼 수 있다. 미확정 날짜·시간은 확인이 필요하다고 표시한다. 보관한 항목은 활성 목록에서 빠지고 보관함에서 다시 열 수 있다. [AiDiscoveryListScreen.kt](app/src/main/java/com/example/synapse/feature/discovery/AiDiscoveryListScreen.kt) · [DiscoveryScreens.kt](app/src/main/java/com/example/synapse/feature/discovery/DiscoveryScreens.kt) |
| 발견 결과 확인·수정·일정 등록 | **부분 구현** | 테스트 메시지는 발견으로 저장하기 전에 확인 화면에서 수정할 수 있다. 저장한 발견은 일정 등록 양식에서 제목·날짜·시간·장소·메모를 수정해 등록 일정에 반영할 수 있다. 등록에 필요한 값이 없으면 저장을 막는다. **이미 저장된 발견 후보 자체를 다시 편집해 저장하는 동작**은 확인되지 않았다. 동일 발견 ID로 일정이 중복 등록되는 동작은 저장소에서 막는다. [TestMessageScreens.kt](app/src/main/java/com/example/synapse/feature/discovery/TestMessageScreens.kt) · [DiscoveryScreens.kt](app/src/main/java/com/example/synapse/feature/discovery/DiscoveryScreens.kt) · [DiscoveryStore.kt](app/src/main/java/com/example/synapse/feature/discovery/DiscoveryStore.kt) |
| 발견 원본 영구 삭제 | **미구현** | 발견 상세에서 보관과 일정 등록을 할 수 있다. 일정 삭제 시 연결된 일정이 제거되고 발견 원본은 보관함에 남으며, 원본에서 재등록할 수 있다. 발견 원본을 영구 삭제하는 화면과 저장소 동작은 확인되지 않았다. [SynapseNavigation.kt](app/src/main/java/com/example/synapse/ui/navigation/SynapseNavigation.kt) · [DiscoveryStore.kt](app/src/main/java/com/example/synapse/feature/discovery/DiscoveryStore.kt) |
| 캘린더·일정 목록·상세·수정·삭제 | **완료** | 앱 내부 캘린더와 목록, 날짜별 표시, 일정 상세, 편집 양식과 삭제 확인 팝업이 연결되어 있다. 등록 직후 저장한 날짜로 이동한다. 앱 시작 시 캘린더 기본 선택 날짜와 목록의 ‘오늘’ 표시는 예시 날짜를 사용한다. ‘캘린더 등록’은 Synapse 내부 일정에 저장한다. [ScheduleScreen.kt](app/src/main/java/com/example/synapse/feature/schedule/ScheduleScreen.kt) · [ScheduleDialogs.kt](app/src/main/java/com/example/synapse/feature/schedule/ScheduleDialogs.kt) · [DiscoveryScreens.kt](app/src/main/java/com/example/synapse/feature/discovery/DiscoveryScreens.kt) · [SynapseNavigation.kt](app/src/main/java/com/example/synapse/ui/navigation/SynapseNavigation.kt) |
| 내부 저장·재실행 복원 | **완료** | `SharedPreferences`에 직접 입력한 테스트 메시지, SMS 후보, 보관 ID, 등록 일정, 수정·삭제 이력을 저장한다. 앱 시작 시 이 기록을 읽어 목록과 캘린더를 구성하며, 이전의 단일 회의 등록 형식도 읽는다. 표시 상태는 발견 ID와 보관·등록 기록을 조합해 계산한다. 보관이 표시상 우선하며, 연결된 일정은 별도로 유지된다. [DiscoveryStore.kt](app/src/main/java/com/example/synapse/feature/discovery/DiscoveryStore.kt) · [SynapseNavigation.kt](app/src/main/java/com/example/synapse/ui/navigation/SynapseNavigation.kt) |
| 설정·권한 관리 | **부분 구현** | ‘메시지 연결’에서 SMS 수집 범위 안내와 Android 알림 접근 설정을 열 수 있다. 앱에 복귀하면 허용 여부를 다시 읽는다. 알림 설정, AI 발견 알림, 테마, 고객 문의 등 나머지 설정 항목에는 별도 동작이 연결되어 있지 않다. [SettingsScreen.kt](app/src/main/java/com/example/synapse/feature/settings/SettingsScreen.kt) · [SmsNotificationSettingsScreen.kt](app/src/main/java/com/example/synapse/feature/discovery/SmsNotificationSettingsScreen.kt) |
| SMS 알림 연동 | **완료** | `NotificationListenerService`가 사용자 허용 상태와 기본 문자 앱 패키지를 확인하고 새 알림을 처리한다. SMS 수신·읽기 권한 선언은 없다. 본문이 비어 있거나 필요한 정보를 얻을 수 없는 알림은 건너뛴다. 발견 후보가 저장되면 목록이 갱신되며, 반복 알림은 중복 저장되지 않는다. SMS 원문은 별도 로컬 저장 파일에 두고 백업에서 제외한다. 기본 문자 앱 패키지로 판별하므로 같은 앱에서 게시하는 SMS와 RCS는 별도로 구분하지 않는다. [AndroidManifest.xml](app/src/main/AndroidManifest.xml) · [SmsNotificationListener.kt](app/src/main/java/com/example/synapse/feature/discovery/SmsNotificationListener.kt) · [DiscoveryStore.kt](app/src/main/java/com/example/synapse/feature/discovery/DiscoveryStore.kt) · [백업 규칙](app/src/main/res/xml/backup_rules.xml) · [데이터 추출 규칙](app/src/main/res/xml/data_extraction_rules.xml) |
| 실제 카카오톡 결과의 앱 유입 | **미구현** | 카카오톡 출처를 표시할 수 있지만, 현재 확인한 카카오톡 데이터는 예시다. 외부에서 분석한 카카오톡 결과를 받아 로컬 저장소와 발견 목록에 반영하는 연결은 확인되지 않았다. 카카오톡 수집 및 분석 자체는 AI 담당 범위다. [DiscoveryStore.kt](app/src/main/java/com/example/synapse/feature/discovery/DiscoveryStore.kt) · [SynapseNavigation.kt](app/src/main/java/com/example/synapse/ui/navigation/SynapseNavigation.kt) |

### ViewModel 및 MVVM

**부분 구현.** 화면별 Compose UI와 `DiscoveryStore`는 분리되어 있다. 앱이 정의한 `ViewModel`과 기능별 `UiState`는 확인되지 않았다. `SynapseNavigation`이 `remember`, `mutableStateOf`, `derivedStateOf`로 상태를 보유하고 저장소 호출, 등록·보관·삭제 후 갱신도 담당한다. 테스트 입력 화면 간에 사용하는 `savedStateHandle`은 Navigation 백스택 항목의 상태다. [SynapseNavigation.kt](app/src/main/java/com/example/synapse/ui/navigation/SynapseNavigation.kt)

## 2. AI 담당자와의 연동 준비 상태

| 항목 | 상태 | 코드에서 확인한 내용 |
|---|---|---|
| 결과를 담을 앱 내부 모델 | **부분 구현** | `DiscoveryItem`은 발견 ID, 출처, 발견 시각, 원본 메시지, 추출 결과 등을 담는다. `DiscoveredEvent`는 등록 일정의 제목·날짜·시간·장소·메모를 담는다. 미확정 날짜와 시간은 `ExtractedSchedule`과 현재 SMS용 `smsDraft`에서 표현할 수 있다. 외부 AI 모듈의 공통 결과 형식은 확인되지 않았다. [DiscoveryStore.kt](app/src/main/java/com/example/synapse/feature/discovery/DiscoveryStore.kt) |
| 외부 모듈 연결 경계 | **미구현** | 외부 AI 결과를 받는 인터페이스, 별도 AI 모듈 의존성, 결과 수신 방식은 확인되지 않았다. Kotlin 모듈, 서비스 또는 다른 경로 중 무엇을 사용할지는 AI 담당자와 합의가 필요하다. [settings.gradle.kts](settings.gradle.kts) · [app/build.gradle.kts](app/build.gradle.kts) · [SynapseNavigation.kt](app/src/main/java/com/example/synapse/ui/navigation/SynapseNavigation.kt) |
| 결과를 신규 발견으로 저장 | **부분 구현** | 직접 입력과 SMS에는 각각의 저장 진입점이 있으며, 저장한 후보는 공통 목록과 상세에서 표시된다. 외부에서 이미 분석한 카카오톡 결과를 그대로 받아 저장하는 진입점은 없다. 실제 카카오톡 결과를 테스트나 SMS 출처로 분류하지 않도록 매핑하는 작업이 필요하다. [DiscoveryStore.kt](app/src/main/java/com/example/synapse/feature/discovery/DiscoveryStore.kt) · [SynapseNavigation.kt](app/src/main/java/com/example/synapse/ui/navigation/SynapseNavigation.kt) |
| 분석 코드와 UI 분리 | **부분 구현** | 로컬 추출기는 별도 Kotlin 파일에 있고 목록·상세는 결과 모델을 받아 렌더링한다. 테스트 메시지 확인 화면과 SMS 저장 경로는 이 로컬 추출기를 직접 호출한다. 외부 모듈 연결에 필요한 수신 경계는 아직 없다. [MessageScheduleExtractor.kt](app/src/main/java/com/example/synapse/feature/discovery/MessageScheduleExtractor.kt) · [TestMessageScreens.kt](app/src/main/java/com/example/synapse/feature/discovery/TestMessageScreens.kt) · [DiscoveryStore.kt](app/src/main/java/com/example/synapse/feature/discovery/DiscoveryStore.kt) |
| AI 모듈 없이 화면 검증 | **완료** | 고정 예시 발견, 디버그용 ‘테스트 발견 다시 표시’, 직접 입력 → 확인 → 발견 추가 → 캘린더 등록을 사용할 수 있다. Compose 테스트는 결과 수정과 원문 보존을 거쳐 등록하는 흐름 및 날짜·시간 누락 시 추가를 막는 흐름을 검증한다. 외부 결과 전달 계약의 검증은 별도로 필요하다. [DiscoveryStore.kt](app/src/main/java/com/example/synapse/feature/discovery/DiscoveryStore.kt) · [TestMessageFlowTest.kt](app/src/androidTest/java/com/example/synapse/TestMessageFlowTest.kt) |

## 3. 11월 28일 MVP 개발 우선순위

아래는 코드에서 확인한 공백을 바탕으로 한 **Android 앱 담당 작업 제안**이다. AI 담당자의 모듈 제공 일정, 배포 형태, 결과 형식은 이 저장소에서 확인할 수 없다.

1. **P0 · AI 담당자와 결과 전달 계약 확정**  
   Android 앱이 결과를 받는 방식과 후보 ID, 원본 메시지 식별자, 출처, 발견 시각, 원문 제공 범위, 제목·날짜·시간·장소의 형식을 합의한다. 날짜·시간의 시간대와 미확정 값 표현도 정한다. 한 메시지나 대화에서 여러 후보가 나올 수 있으므로 메시지 식별자와 후보 식별자의 관계가 필요하다. 정상 후보, 미확정 후보, 중복 후보가 포함된 결과 예시를 먼저 받는다.

2. **P0 · 외부 결과를 신규 발견으로 저장하는 진입점 구현**  
   합의한 결과를 앱 내부 모델에 매핑해 실제 출처를 표시하고, 안정적인 후보 ID로 중복을 방지한다. 동일 후보가 다시 전달되더라도 사용자가 확인한 값, 보관 상태, 기존 일정 연결을 보존한다. AI 모듈 제공 전에는 합의한 결과 예시를 파일이나 테스트 객체로 넣어 Android 수신 → 로컬 저장 → 화면 갱신을 먼저 검증할 수 있다.

3. **P0 · 실제 연동 결과로 확인·수정 → 등록 → 캘린더 검증**  
   MVP에서 수정한 값으로 일정에 등록하면 기존 등록 양식을 활용할 수 있다. 등록 전에 발견 후보의 편집 상태 자체도 저장해야 한다면 후보 편집·저장을 P0에 포함한다. 정상 후보, 날짜나 시간이 빠진 후보, 동일 후보 재전달, 재실행 후 후보와 등록 일정 복원을 종단 간 검증한다.

4. **P1 · 오늘 화면 실제 날짜와 MVP 진입점 정리**  
   기기 날짜에 맞춰 오늘 제목·타임라인·캘린더 초기 선택 날짜를 맞추고, ‘전체 일정 보기’를 기존 일정 탭과 연결한다. 카카오톡 카테고리가 시연의 필수 진입점으로 확정되면 해당 연결의 우선순위를 P0으로 올린다. 현재 AI 발견 카드와 하단 일정 탭으로 핵심 흐름에 진입할 수 있다.

5. **P2 · 후보 삭제 정책과 상태 관리 구조 정리**  
   발견 원본 영구 삭제, 보관 해제 범위, 연결되지 않은 설정 메뉴, 기능별 ViewModel 도입을 후속으로 검토한다. 개인정보 삭제가 배포 필수 요구사항으로 확정되면 원본 삭제를 앞당긴다. 이번 MVP에서는 외부 결과를 받는 경계를 먼저 만들고, 전체 MVVM 전환은 후속 작업으로 분리할 수 있다.

## 4. 확인한 검증 근거와 남은 검증

- 저장소에 남아 있는 Gradle 테스트 결과는 **단위 테스트 14개 통과**다. 발견 정렬·상태·중복, 등록과 보관, 일정 수정·삭제, SMS 후보와 테스트 메시지 저장을 포함한다. [발견 저장소 테스트](app/build/test-results/testDebugUnitTest/TEST-com.example.synapse.feature.discovery.DiscoveryStoreTest.xml) · [추출 테스트](app/build/test-results/testDebugUnitTest/TEST-com.example.synapse.feature.discovery.MessageScheduleExtractorTest.xml) · [기본 테스트](app/build/test-results/testDebugUnitTest/TEST-com.example.synapse.ExampleUnitTest.xml)
- 이전 작업에서 Pixel 7 API 35 에뮬레이터의 SMS 알림 접근 허용·해제, 후보 발견과 등록, 중복 방지를 확인했다. 테스트 메시지 등록과 날짜·시간 누락 확인의 Compose UI 테스트 2개도 이전에 통과했다. 이번 분석에서는 해당 결과를 재실행하지 않았다. [Compose 테스트 소스](app/src/androidTest/java/com/example/synapse/TestMessageFlowTest.kt)
- **실제 카카오톡 수집·분석 결과의 Android 수신, 사용자 확인 후 캘린더까지의 종단 간 동작, 실물 기기 SMS 수신**은 현재 확인된 근거와 구분한다.
