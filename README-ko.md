# RAF Capsule OS

<p align="center">
  <strong>🌐 언어:</strong>
  <a href="README.md">English</a> •
  <a href="README-in.md">Bahasa Indonesia</a> •
  <a href="README-ja.md">日本語</a> •
  <a href="README-ko.md"><strong>한국어</strong></a> •
  <a href="README-zh.md">简体中文</a> •
  <a href="README-es.md">Español</a>
</p>

<p align="center">
  <strong>Android 13–17용 다이내믹 카메라 컷아웃 캡슐 &amp; 인터랙티브 오버레이</strong><br/>
  Kotlin 2.x • Jetpack Compose • Material 3 Expressive • Navigation 3 • AGSL 셰이더 • Shizuku • Clean Architecture
</p>

<p align="center">
  <img src="https://img.shields.io/badge/Version-v1.10.0-1976D2" alt="Version v1.10.0" />
  <img src="https://img.shields.io/badge/Min%20SDK-33%20(Android%2013)-3DDC84?logo=android&logoColor=white" alt="Min SDK 33" />
  <img src="https://img.shields.io/badge/Target%20SDK-37%20(Android%2017)-0078D7?logo=android&logoColor=white" alt="Target SDK 37" />
  <img src="https://img.shields.io/badge/Languages-14개%20언어-9C27B0" alt="14 Languages" />
</p>

**RAF Capsule OS**는 스마트폰 전면 카메라 컷아웃을 **세로 및 가로 모드 모두**에서 부드럽게 동작하는 1:1 하드웨어 정렬 인터랙티브 캡슐로 변환합니다. VSYNC 스프링 물리 엔진, AGSL 뉴런 글로우 셰이더, 초미세 연속 햅틱 피드백, 순수 Kotlin 상태 코디네이터를 기반으로 구축되었습니다.

---

## 비주얼 쇼케이스

<table>
  <tr>
    <td align="center" width="50%">
      <img src="docs/media/media-player.gif" alt="미디어 플레이어" width="100%" /><br/>
      <strong>미디어 플레이어 &amp; 실시간 시계</strong>
    </td>
    <td align="center" width="50%">
      <img src="docs/media/separated-bubble.gif" alt="분리된 상태 버블" width="100%" /><br/>
      <strong>분리된 상태 버블 &amp; 리퀴드 모프</strong>
    </td>
  </tr>
  <tr>
    <td align="center" colspan="2">
      <img src="docs/media/volume-mixer.gif" alt="볼륨 믹서" width="50%" /><br/>
      <strong>새로워진 M3 Expressive 볼륨 믹서</strong>
    </td>
  </tr>
</table>

### 가로 모드 기능

| 기능 | 가로 모드 동작 |
|---|---|
| **측면 베젤 수직 필** | 회전된 카메라 위치에 맞춰 수직 콤팩트 필로 표시 |
| **수직 상태 버블** | 수직 도트 인디케이터 및 세로 스와이프 전환 지원 |
| **풀하이트 확장 카드** | 대칭 여백, 가로 블러 그라데이션 및 손전등 정사각형 예외 적용 |
| **자연스러운 가로 제스처** | 가로 스와이프로 열기/닫기, 세로 스와이프로 카드 및 미디어 전환 |
| **카메라 양옆 라이브 바** | 앱 아이콘/이름 및 초 단위 시계 + 캘린더 바로가기 날짜 표시 |

---

## 주요 기능

- **3단계 다이내믹 캡슐 (세로 & 가로)**: 카메라 배터리 링, 콤팩트 필(세로=가로형 / 가로=세로형), 모서리 둥글기(`0–56 dp` 또는 자동 감지)를 지원하는 블러 확장 카드.
- **완벽한 가로 모드**: 회전된 카메라 측면에 맞춰 수직 필, 수직 상태 버블 및 수직 도트 인디케이터, 전체 높이 카드, 가로 스와이프 열기/닫기 및 세로 스와이프 전환 지원.
- **카메라 양옆 라이브 바**: 확장 카드 상단 빈 공간에 앱 아이콘+이름, 초 단위 시계, 캘린더 앱을 바로 여는 날짜 표시 배치.
- **분리된 상태 버블**: 손전등, 핫스팟, 실시간 활동, 비행기 모드, 방해 금지, 배터리 절약, VPN, 무음/진동, 데이터 절약 등 최대 9개 지표 표시.
- **부드러운 AGSL 셰이더 & 비트 동기화 (v1.8.0)**: Android `Visualizer` (`audioSessionId = 0`), 3밴드 FFT, 프레임 0부터 흐르는 도트 뉴런 및 컬러 리본, 확장 미디어 플레이어의 비트 연동 실크 웨이브 및 방사형 충격파, IGN 디더링 적용.
- **간소화된 설정**: 글로우 프리셋, 비트 감도, 탭-싱크 보정기, Bluetooth 기기별 프로필 및 드라이빙 모드를 제거했습니다 (기존 v1.6/v1.7 JSON 백업 호환 유지).
- **미디어 & Now Brief 개선**: 더 커진 **`38 dp` 탐색 바**, 실시간 카운트다운 **수면 타이머**(`꺼짐 → 15분 → 30분 → 60분 → 꺼짐`), Now Brief 볼륨 슬라이더 위 **앱 바로가기** 버튼 및 **전체 볼륨 믹서** 열기 버튼, 앱별 알림 규칙, Android SAF **JSON 백업 및 복원**.
- **멀티 자산 실시간 시세 티커 (기본 꺼짐, 최대 10종목)**: 카테고리 탭(`전체`, `금속`, `암호화폐`, `미국 주식`, `지수 및 환율`), **금(`GC=F`)·은(`SI=F`)** 기본 포함, 실시간 유효성 검증, 균형 잡힌 가로 알약, State 3 **끝에서 끝까지 스크롤 가능한 칩**, 배터리 최적화(`ConnectivityManager` 오프라인 감지, WS ping `45초`, Yahoo `30초`, `500ms` 플러시, QS/잠금/전체 화면 즉시 해제, 미표시 `30초` 자동 해제).
- **공유 요소 전환·순정 M3 햅틱·`?` 도움말**: Pro 기능 화면 `sharedBounds` 전환, 순정 Material 3 Expressive 디자인과 누름/뗌 햅틱(`VirtualKey`/`GestureEnd`, 스위치 `ToggleOn`/`ToggleOff`), 모든 메뉴의 TopAppBar **`?` 도움말 가이드**.
- **스와이프 앱 바로가기 카드**: 카메라 알약을 밀거나 Now Brief 버튼을 탭하여 최대 **2줄·10개 앱**을 표시합니다.
- **앱 내 자동 업데이트 (GitHub Releases)**: 오버레이 서비스 내에서 다운로드되어 앱을 닫아도 **Live Activity 진행률 바**로 계속됩니다. HTTPS 허용 목록, 다운그레이드 방지, **SHA-256 체크섬**, **APK 서명 인증서 피닝** 및 제한된 `FileProvider`로 안전하게 설치합니다.
- **미디어 플레이어, LRC 가사 & 볼륨 믹서**: 다중 미디어 세션, 실시간 가사, 오디오 출력 전환, 탭 음소거 및 퍼센트 표시가 적용된 M3 Expressive 볼륨 믹서.
- **전용 권한 허브 + Shizuku + Xiaomi HyperOS 호환성**: PC 없이 **Shizuku**로 원탭 `WRITE_SECURE_SETTINGS` 부여, ADB 명령어 복사, Xiaomi/Redmi/POCO 전용 백그라운드 보호.

- **v1.10.0 업데이트 — 업데이트 버블·테마 앱 아이콘·슬라이더 동기화·바로가기/사용자 지정 보기 개선**: 새 버전 알림을 분리형 상태 버블로 표시(**업데이트 다운로드** / **나중에** 카드 제공, 기본 켜짐). 앨범 아트를 제외한 캡슐 내 모든 앱 아이콘을 Material You 색상으로 입히는 **테마 앱 아이콘**(기본 꺼짐) 추가. 볼륨·밝기·손전등·미디어 시크바·Now Brief 슬라이더의 되돌아감/튐 현상 해결. 카테고리 사라짐/드래그 그림자/아이콘 배경 제거/상단 정렬/칩 1:1 드래그 추적, 사용자 지정 보기 입력란 지우기(`X`) 버튼 및 타이핑 순서 꼬임 수정, 달력 날짜의 앱 언어 적용, 가로 모드 Pro 화면 상단 여백 보강.
- **v1.9.0 업데이트 — 단일 햅틱·다중 카테고리 바로가기·24시간 알림 기록·사용자 지정 보기·HyperOS/중국 OEM 호환**: 버튼/스위치 이중 진동 해결 및 재생 쿠키 회전 잘림 수정; 최대 **8개 카테고리×10개 앱** 드래그 앤 드롭 정렬 및 YouTube 스타일 리퀴드 칩 탭(`HorizontalPager`); 검색 가능한 기기 내 **24시간 알림 기록**; 아이콘·문구·배너·최대 3개 작업 버튼의 **사용자 지정 보기**; 중국 ROM 직접 `WindowManager.addView` 호스트 및 실시간 호환성 점검; 대기 중 WebSocket을 끊는 **시세 티커 가로 표시 주기**(`항상`/`10초`/`15초`/`30초`/`1분`); 로딩 표시, 프리뷰/시뮬레이션 높이 확대, Pro 기능 가로 2열 레이아웃, 상단 스크롤 그림자 통일, 홈 설정 카드 화살표 전용 이동 적용.

**최신 스택 (v1.9.0)**: Gradle `9.9.4` • AGP `9.5.3` • Kotlin `2.4.21` • KSP `2.3.16` • Compose BOM `2026.12.00` • Material 3 `1.5.0` • Hilt `2.61` • Navigation 3 `1.2.2` • OkHttp `5.5.1` • `kotlinx-serialization-json:1.13.0`

---

## 설치 및 권한

1. [GitHub Releases](https://github.com/RidhwanAF/RAF-Capsule/releases/latest)에서 최신 `app-release.apk`를 다운로드해 설치합니다 (`adb install -r app-release.apk` 권장).
2. 앱 내 **권한 및 설정** 화면에서 **접근성**과 **알림 접근**을 허용합니다.
3. 추가 선택 권한: **`REQUEST_INSTALL_PACKAGES`** (앱 내 업데이트 시 시스템 설치 관리자 실행용, 제한된 `FileProvider` 사용).
4. `WRITE_SECURE_SETTINGS`(중복 시스템 헤드업 알림 숨김) 및 `RECORD_AUDIO`(비트 반응형 비주얼라이저) 부여:
   - **Shizuku (PC 불필요)**: 무선 디버깅으로 [Shizuku](https://shizuku.rikka.app/) 실행 후 **Shizuku로 허용** 탭.
   - **ADB**:
     ```bash
     adb shell pm grant com.raf.capsuleos android.permission.WRITE_SECURE_SETTINGS
     adb shell pm grant com.raf.capsuleos android.permission.RECORD_AUDIO
     adb shell appops set com.raf.capsuleos RECORD_AUDIO allow
     adb shell appops set com.raf.capsuleos SYSTEM_ALERT_WINDOW allow
     ```

---

### 앱 삭제 전 Android 기본 설정 복구 (ADB)

RAF Capsule OS는 활성화 시 캡슐에 알림을 깔끔하게 표시하기 위해 시스템 기본 플로팅 헤드업 알림 팝업(`heads_up_notifications_enabled = 0`)을 숨길 수 있습니다. 앱을 삭제하기 전(또는 삭제 후에도 시스템 알림 팝업이 다시 나타나지 않는 경우) 아래 ADB 명령어를 실행해 Android 기본값을 복구하세요:

```bash
# 시스템 기본 헤드업 알림 팝업 다시 활성화
adb shell settings put global heads_up_notifications_enabled 1

# (선택 사항) 상태 표시줄 아이콘 숨김 설정을 변경했던 경우 초기화
adb shell settings delete secure icon_blacklist
```

*(팁: 앱을 삭제하기 전에 앱 내 **시스템 헤드업 알림 숨기기**를 끄거나 접근성 서비스를 일시 중지/해제하면 자동으로 복구됩니다.)*
