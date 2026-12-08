# synapse-android

## 서버(synapse-backend) 연동

앱은 AI 발견 후보와 사용자의 처리 결과를 synapse-backend의 `/api/v1/ai/runs`, `/api/v1/ai/feedback`으로 보냅니다.
메시지 원문은 보내지 않고, 추출된 제목·날짜·시각·장소와 처리 결과(등록, 수정 후 등록, 휴지통, 등록 후 삭제)만 보냅니다.
보낼 기록은 기기 안 대기열에 먼저 저장되고, 서버에 연결되지 않으면 다음 기록이나 앱 실행 때 다시 보냅니다.

`local.properties`(Git에 올리지 않는 파일)에 아래 두 줄을 넣고 다시 빌드합니다. 비워 두면 서버로 아무것도 보내지 않습니다.

```properties
# 에뮬레이터 → 내 PC에서 실행한 백엔드
synapse.apiUrl=http://10.0.2.2:4000
# 또는 AWS EC2 (Nginx 80번)
# synapse.apiUrl=http://<EC2 퍼블릭 IP>
synapse.appKey=<서버 .env의 APP_API_KEY와 같은 값>
```

- 디버그 빌드만 `http://` 통신을 허용합니다(`app/src/debug/res/xml/network_security_config.xml`). 릴리스 APK는 HTTPS 주소가 필요합니다.
- 전송 결과는 Logcat에서 `SynapseSync` 태그로 확인합니다(예: `POST /api/v1/ai/runs → 201`).
- 예시·테스트 데이터(Example, DebugFixture) 후보는 보내지 않습니다. 직접 입력한 테스트 메시지는 `KAKAOTALK`/`TXT_IMPORT`, SMS는 `SMS`/`SMS_NOTIFICATION`으로 기록됩니다.
