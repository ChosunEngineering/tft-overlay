# TFT 실시간 코칭 오버레이 · 개발계획서 v3.0 (포크 실전판)

- **작성일:** 2026-12-31
- **문서 상태:** 실행 설계 확정안 (코드 미작성 · Claude 전달용)
- **기반 저장소:** [`RvxDevLV/tft-overlay`](https://github.com/RvxDevLV/tft-overlay) (`MIT` License, Java, `compileSdk 34 / targetSdk 34`, JUnit+Robolectric 테스트 17개 완비, 2026-12-31 22:06 KST 최신 푸시 확인)
- **전략 전환 이유:** 백지 신규 개발 대신 이미 구현된 안드로이드 화면 스캔·풀/리롤 확률·오버레이·CDragon 파이프라인을 포크해, **한국어 지원 + 논리오류 제거 + Zero-Hallucination 안전장치**에 집중한다.

---

## 1. 제품 목표 및 정직한 범위 경계 (v2.0 모순 제거)

### 1.1 한 줄 정의
> **“만능 TFT 코치”가 아니라, 한국어 안드로이드(폰·갤탭)에서 가장 빠르고 오판 없는 `증강 3선택지 + 상점/골드/레벨 + 좌측 특성 경합` 보조 오버레이.**

### 1.2 경쟁 포지션 (2026-12-31 실측 기준)
- `롤체버블` (`freeworld-tft`, 공개 1주 3,400다운로드): 한국어·무료·태블릿 UX 선점, **화면 인식 없음**.
- `TFT Scryer` (`RvxDevLV/tft-overlay`, MIT): 화면 스캔·풀/확률 구현 완료, **영어 전용**.
- `TFT Codex` (`v0.47.1`): 증강 3선택지 온디바이스 OCR 구현 완료, **영어 전용**.
- **우리의 자리:** 한국어 `TFT Scryer` 포크 + **과장 없는 조건부/불확실성 코칭(Fail-Closed)**.

### 1.3 명시적 제외 항목 (v2.0 논리오류 3건 수정)
1. **3D 보드·벤치 기물 및 ‘장착 완료 아이템’ 정밀 인식 제외:**
   - 모바일에서 장착된 템과 2성 여부는 3D 유닛 위에 작게 표시돼 2D 고정 UI로 정확히 읽을 수 없다.
   - 따라서 앱이 **“핵심템 0개 부족”**이나 **“정확한 전환 비용(골드)”**을 단정하지 않는다. (미장착 아이템·특성·상점·증강 관측분만 사용)
2. **상대 ‘기물 단위 정확한 겹침 수’ 단정 금지:**
   - 상대 보드의 좌측 2D 시너지 패널로는 *특성(예: 요들 4)*은 보여도, 특정 4코 기물의 보유 장수는 알 수 없다.
   - UI 표기를 `2명 겹침`이 아닌 **`특성 경합 (관측 n/7명)`**으로 제한한다.
3. **최종 보드 API의 생존자 편향 고지:**
   - `Riot Match-V1`은 최종 완성 보드만 제공한다. 따라서 UI에서 “승률 높음”이라 과장하지 않고 **“현재 특성·미장착 조건 기준 상위권 최종 덱 근접도”**로 표현한다.

---

## 2. 기반 저장소 (`RvxDevLV/tft-overlay`) 코드 실측 결과

### 2.1 그대로 활용 가능한 핵심 모듈
- **화면 캡처·스캔:** `ScanService.java`, `ScanPermActivity.java`, `ScreenScanner.java`, `FastScan.java`, `GoldWatch.java`
- **OCR·퍼지 매칭:** `HudParse.java`, `NameMatch.java`, `ChampionTemplates.java`
- **확률·풀·코칭:** `Pool.java`, `RollMath.java`, `HuntLogic.java`, `CompAdvisor.java`, `PositionAdvisor.java`, `ThreatData.java`, `TraitData.java`, `AugmentData.java`, `ItemData.java`, `ChampItemData.java`
- **원격 데이터·자동 업데이트:** `RemoteData.java`, `Updater.java`, `scripts/gen_setdata.py`, `data/setdata.json`
- **오버레이·UI:** `OverlayService.java`, `Ui.java`, `BuildsTab.java`, `ItemsTab.java`, `MainActivity.java`
- **테스트 & CI:** `.github/workflows/build.yml` + `app/src/test/...` (JUnit 4.13.2 + Robolectric 4.11.1, **17개 테스트 파일**)

### 2.2 실측으로 발견한 핵심 확인 사항
1. **`TFTAccessibilityService.java`의 실제 용도:**
   - 자동 클릭/매크로가 **아니다.** Android 11+(API 30+)의 `takeScreenshot()`만 호출해 **매번 `MediaProjection` 승인 팝업을 띄우지 않고 조용히 캡처**하는 용도다.
   - *정책 주의:* 개인/사이드로드 APK에서는 매우 실용적이나, **Play 스토어 공개 배포 시에는 접근성 권한 심사가 까다로우므로 `ScanPermActivity` (`MediaProjection`) 폴백 경로를 반드시 유지**한다.
2. **현재 `app/build.gradle` 의존성:**
   - `com.google.mlkit:text-recognition:16.0.1` (라틴/영어 전용)만 포함 → **한국어 모델 추가 필수.**
   - `compileSdk 34 / targetSdk 34` (Android 14) → Android 15/16(`targetSdk 35`) 대응 여부는 Phase 3에서 점검.
3. **현재 `scripts/gen_setdata.py` 한글 손실 버그:**
   - `def norm(name): return re.sub(r"[^a-z0-9]", "", (name or "").lower())` → **한글(`가-힣`)이 전부 삭제됨.**

---

## 3. 포크 후 핵심 수정 명세 (Claude 작업 범위)

### 3.1 [P0] 한국어 데이터 파이프라인 확장
- **대상 파일:** `scripts/gen_setdata.py`, `scripts/test_gen_setdata.py`, `data/setdata.json`
- **작업 내용:**
  1. `https://raw.communitydragon.org/latest/cdragon/tft/ko_kr.json` (`HTTP 200`, 2026-12-30 갱신 확인) 연동 추가.
  2. `apiName`을 기본 키로 **영문명 ↔ 한국어명 양방향 별칭(alias) 맵** 유지.
  3. `norm()` 정규식 수정: `re.sub(r"[^a-z0-9가-힣]", "", ...)` (한글 유지).
  4. `setdata.json` 헤더에 **킬스위치 서명 필드**(`schemaVersion`, `setNumber`, `patchVersion`, `cdragonHash`, `generatedAt`, `expiresAt`) 추가 및 `--validate` 규칙에 반영.
- **검증:** `python3 scripts/gen_setdata.py --validate` 및 `test_gen_setdata.py` 통과.

### 3.2 [P0] 한국어 온디바이스 OCR 활성화
- **대상 파일:** `app/build.gradle`, `ScreenScanner.java`, `FastScan.java`
- **작업 내용:**
  1. `implementation 'com.google.mlkit:text-recognition-korean:16.0.1'` 추가 (영어 병행 인식 옵션 유지).
  2. *주의:* APK 용량 증가분 확인 및 `proguard-rules.pro` 릴리즈 난독화 누락 점검.
  3. 캡처 중 오버레이 **깜빡임 방지:** `1fps`마다 오버레이를 숨기지 말고, 기본 배치 좌표를 **상점·라운드·좌측 시너지 ROI와 겹치지 않는 구석**에 고정(겹치는 영역 스캔 시에만 최소 숨김).

### 3.3 [P0] 한국어 파싱 & Zero-Hallucination 불변식 게이트
- **대상 파일:** `HudParse.java`, `NameMatch.java`, `HudParseTest.java`, `NameMatchTest.java`
- **작업 내용:**
  1. 한국어 HUD 토큰(스테이지·라운드·골드·레벨·체력·증강명·상점 카드) 파싱 및 흔한 한글 OCR 오인식 보정.
  2. **Typed Observation 도입:** 모든 파싱 결과에 `OBSERVED | INFERRED | UNKNOWN` + `confidence` 부여. **`UNKNOWN`을 `0`으로 치환 금지.**
  3. **게임 규칙 불변식 검증기 추가:**
     - `1 <= level <= 10` (감소 불가)
     - `0 <= hp <= 100` (비회복 급증 차단)
     - `0 <= gold <= 300`
     - `stageRound` 단조 증가
     - 위반 프레임은 직전 정상 상태 유지 + `STALE` 표기.
  4. **연속 프레임 합의(Debounce):** 단일 프레임으로 핵심 판단 변경 금지(연속 2프레임 이상 일치 또는 버스트 상위 선명 프레임 합의).

### 3.4 [P1] 정직한 코칭 & 패치 만료 Safe Mode
- **대상 파일:** `CompAdvisor.java`, `RemoteData.java`, `CompAdvisorTest.java`, `RemoteDataTest.java`
- **작업 내용:**
  1. **침묵 규칙(Abstention):** 핵심 입력 신뢰도 `< 0.90`이면 추천을 숨기고 `인식 대기 중`만 출력.
  2. **표본 하한 & 표현 정제:** 표본 미달 덱 추천 제외 또는 `표본 부족` 강제 배지. 장착 템 미관측 시 *"핵심템 0개"* 경고 차단.
  3. **특성 경합 분리:** 상대 좌측 2D 시너지 스캔 결과는 **`특성 경합 (관측 n/7명)`**으로만 표시, 안 본 상대는 `?` 유지.
  4. **패치 만료 킬스위치:** `RemoteData` 로드 시 `expiresAt` 초과 또는 `setNumber` 불일치 시 구 시즌 추천 중단(**Safe Mode**).

### 3.5 [P1] 태블릿(갤탭) / 스마트폰 레이아웃 대응
- **대상 파일:** `ScreenScanner.java`, `OverlayService.java`, `Ui.java`
- **작업 내용:**
  1. 절대 좌표(`px`) 금지 → `tablet_landscape` (16:10~4:3) / `phone_wide` (19.5:9~21:9, 컷아웃 인셋 반영) 2개 상대 비율 프로파일 분리.
  2. 태블릿은 `3줄 미니 패널`, 폰은 `접히는 1줄 알약 배지`(증강 선택창·경고 시 확장).
  3. 스카우팅 완료 피드백: 화면 구석 `스캔 n/7` 작은 표시 유지.

---

## 4. 단계별 실행 로드맵 (포크 기준 · 약 2~3주)

| 단계 | 기간 | 핵심 작업 | 통과 기준 (Exit Criteria) |
| --- | --- | --- | --- |
| **Phase 0** 실기 검증 | 1일 | 원본 APK(`TFT Scryer`)를 갤탭·폰에 설치해 캡처·오버레이·회전·발열 실측 | 검은 화면 없음, 강제 종료 없음, 삼성 One UI 절전 영향 파악 |
| **Phase 1** 한국어 데이터·OCR | 3~4일 | `gen_setdata.py` 한글화 + `text-recognition-korean` + `HudParse`/`NameMatch` 한글 대응 | 기존 17개 테스트 + 신규 한국어 테스트 통과, CI `build.yml` 초록불 |
| **Phase 2** Zero-Hallucination 가드 | 4~5일 | `UNKNOWN` 분리, Invariant Guard, Debounce, Safe Mode 킬스위치, 정직한 문구 정제 | 실제 캡처 골든 프레임(우선 50~100장)에서 **치명적 오판 < 1%** |
| **Phase 3** 폰/태블릿 UX & 튜닝 | 3~5일 | 2프로파일 ROI 튜닝, 깜빡임 제거, `스캔 n/7` UI, 실전 10~20판 로그 점검 | 실전 플레이 방해 없음, 배터리/발열 무난 |

---

## 5. 미확인 항목 (착수 직후 실기/코드로 확인)
- [ ] `RvxDevLV/tft-overlay` 원본 APK의 갤탭·안드로이드 폰 실기 정상 캡처(`FLAG_SECURE` 미적용) 여부
- [ ] `ML Kit Korean OCR`이 TFT 모바일 전용 한국어 서체(증강명·라운드 숫자)를 인식하는 실제 정확도
- [ ] `text-recognition-korean:16.0.1` 번들 추가 후 APK 용량 증가폭 및 저사양 기기 메모리 점유
- [ ] `scripts/gen_setdata.py`가 현재 Set(19+)의 `ko_kr.json` 구조(`setData`)를 손실 없이 파싱하는지 여부
- [ ] Play 스토어 공개 시 `TFTAccessibilityService` 제외 + `MediaProjection` 단독 운영 시 UX 수용성

---

## 6. 라이선스 및 정책 체크
- 기반 저장소(`RvxDevLV/tft-overlay`)는 **`MIT` 라이선스** → 저작권 고지(`LICENSE`) 유지 필수.
- **`license: NONE` 저장소(`freeworld-tft`, `tft-exodia-showcase`, `tft-analyzer`) 코드 복사 금지.**
- **금지 유지:** 자동 터치/리롤/배치, 메모리 읽기, 패킷 스니핑 추가 금지.

---

## 7. Claude Code 전달용 시작 프롬프트 (복붙용)

```text
RvxDevLV/tft-overlay (MIT) 포크 프로젝트의 개발을 시작한다.
먼저 저장소의 docs/TFT_Overlay_개발계획서_v3.0_포크실전판.md 를 끝까지 읽고,
현재 코드베이스를 기준으로 아래 원칙을 지켜 Phase 1부터 단계별로 진행해 줘.

1. 절대 자동 터치/리롤/배치·메모리 읽기·패킷 스니핑 코드를 추가하지 마라.
2. TFTAccessibilityService.java의 takeScreenshot()은 유지하되, MediaProjection(ScanPermActivity) 폴백도 절대 깨뜨리지 마라.
3. 3D 보드·장착 템·기물 단위 정확한 겹침 수는 관측 불가로 두고, UI와 로직에서 절대 단정하지 마라(특성 경합 n/7 + UNKNOWN 유지).
4. 첫 작업은 Phase 1 분석 및 구현 계획 보고:
   - scripts/gen_setdata.py의 norm() 및 CommunityDragon ko_kr.json 연동 지점
   - app/build.gradle의 text-recognition-korean:16.0.1 추가 영향
   - HudParse.java / NameMatch.java의 한국어 파싱 및 기존 17개 테스트 통과 확인
5. 추정과 실측을 구분하고, 변경 후 반드시 ./gradlew test 및 gen_setdata.py --validate 결과를 보고해 줘.
```
