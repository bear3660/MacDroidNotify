# MacDroid Notify (Custom Fork)

로컬 Wi-Fi 환경에서 Android 알림을 macOS 알림 센터로 전달하는 개인용 경량 브리지입니다.  
원본 프로젝트 [`sruinz/macdroidnotify`](https://github.com/sruinz/macdroidnotify) (`v0.2.3`, MIT License)를 기반으로 아래 사항을 커스텀한 포크 버전입니다.

## 원본 대비 변경 사항

- **클립보드 동기화 기능 완전 제거**
  - macOS 메뉴 막대의 클립보드 전송 항목, Android 클립보드 전송 화면 및 빠른 설정 타일, 관련 통신 프로토콜을 모두 제거했습니다.
- **알림 받을 앱 선택(허용 목록) 기능 추가**
  - Android 앱 메인 화면의 `알림 받을 앱 선택` 메뉴에서 원하는 앱만 체크해 Mac으로 전송할 수 있습니다.
  - 앱 이름·패키지명 검색, 전체 선택/해제, 선택된 앱 상단 정렬을 지원합니다.
- **macOS 알림 앱별 묶어 보기 지원**
  - Android 앱의 패키지명별로 `threadIdentifier`를 분리해 macOS 알림 센터에서 앱별로 묶여 표시됩니다. *(macOS `시스템 설정 → 알림 → MacDroid Notify → 알림 그룹화`를 `자동`으로 설정)*
- **양방향 알림 삭제 동기화 (Android ↔ Mac)**
  - 스마트폰에서 알림을 확인·삭제하면 Mac 알림 센터에서도 자동 제거됩니다.
  - Mac 알림 센터에서 알림을 닫거나(`X`) '모두 지우기'로 지우면 스마트폰의 해당 알림도 함께 사라집니다.

## 다운로드 및 설치 (Releases 이용)

직접 빌드하지 않고 [Releases](../../releases) 페이지에서 미리 빌드된 파일을 내려받아 바로 설치할 수 있습니다.

1. **macOS (`MacDroidNotify-mac-0.2.3.zip`)**
   - 압축을 풀어 `MacDroid Notify.app`을 `/Applications`(응용 프로그램) 폴더로 옮긴 뒤 실행합니다.
   - 공증되지 않은 개인 빌드이므로 처음 실행 시 보안 경고가 뜨면 **시스템 설정 → 개인정보 보호 및 보안**에서 `확인 없이 열기`를 허용하세요.
2. **Android (`MacDroidNotify-android-0.2.3.apk`)**
   - APK 파일을 스마트폰으로 옮겨 설치합니다. (`출처를 알 수 없는 앱 설치` 허용 필요)
   - 기존 공식 버전이 설치되어 있다면 서명 키가 다르므로 먼저 삭제한 뒤 설치하세요.

## 사용 방법

> Mac과 Android 기기가 **같은 Wi-Fi(동일 로컬 네트워크)**에 연결되어 있어야 합니다.

1. Mac 메뉴 막대에서 `페어링 QR 보기`를 엽니다.
2. Android 앱에서 `QR로 페어링`을 눌러 Mac의 QR을 스캔합니다.
3. Android 앱에서 `알림 접근 설정 열기`를 눌러 `MacDroid Notify` 권한을 허용합니다.
4. Android 앱에서 `알림 받을 앱 선택`을 열어 `선택한 앱의 알림만 Mac으로 보내기`를 켜고 원하는 앱을 체크합니다.
5. `서비스 시작`을 누르고 상태가 `연결됨`으로 바뀌면 `핑 테스트`와 `테스트 알림 보내기`로 동작을 확인합니다.
6. 백그라운드 끊김을 줄이려면 Android **설정 → 애플리케이션 → MacDroid Notify → 배터리**를 **제한 없음**으로 설정하세요.

## 주요 기능

- 같은 Wi-Fi 안에서 TLS(자체 서명 인증서 + QR SHA-256 fingerprint pinning)와 HMAC 토큰 인증을 사용하는 로컬 TCP NDJSON 통신
- Bonjour/mDNS 자동 탐색으로 Mac IP나 포트가 바뀌어도 자동 재연결
- Mac 로그인 시 자동 실행 및 Android 재부팅 후 자동 시작 지원
- 클라우드 서버, ADB, 화면 공유, 클립보드 감시 없음

## 소스에서 직접 빌드 (macOS 기준)

필요한 도구:
- Swift 빌드 도구 (Xcode 또는 Command Line Tools)
- JDK 17 (`brew install openjdk@17`)
- `curl`, `unzip`

1. 최초 1회 Android CLI SDK 준비:
   ```sh
   JAVA_HOME=/opt/homebrew/opt/openjdk@17 scripts/setup-android-sdk.sh
   ```
2. Mac 앱 및 Android APK 빌드:
   ```sh
   swift build
   JAVA_HOME=/opt/homebrew/opt/openjdk@17 scripts/package-test-builds.sh
   ```
3. GitHub Releases 업로드용 바이너리(`apk`, `zip`, `SHA256SUMS.txt`) 패키징:
   ```sh
   scripts/prepare-release-binaries.sh --skip-build
   ```
   결과물은 `artifacts/release-binaries/` 폴더에 생성됩니다.

## 라이선스

MIT 라이선스를 따릅니다. 원저작자 저작권 표기가 포함된 `LICENSE` 파일을 참고하세요.
