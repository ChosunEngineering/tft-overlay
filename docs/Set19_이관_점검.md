# Set 19 (`Prismatic Tour`) 데이터 이관 점검 보고

- **점검일:** 2027-01-01 (KST)
- **대상 저장소:** `ChosunEngineering/tft-overlay` `main` @ `63b689f` (Phase 2 한글화 반영 상태)
- **결론:** **Set 19 이관은 보류(defer).** `data/setdata.json`·`SetData.java`는 검증된 Set 18 + `koChamps` 상태를 유지한다. Set 19의 로스터·풀 크기·특성·증강 목록은 공식/CommunityDragon에서 확인했지만, 앱의 핵심 모델(언락 가능 챔피언·7코스트·동명이인 아칼리 2종)과 편집 데이터(`ChampItemData` BIS/등급, `AugmentData` S/A/B/C 등급, `ThreatData` 역할)를 **허위 없이 그대로 옮길 수 없다**고 판단했다.

---

## 1. 확인된 Set 19 팩트 (출처 포함)

### 1.1 세트 개요
| 항목 | 값 | 출처 |
| --- | --- | --- |
| 세트명 | **Set 19 — Prismatic Tour** (Battle of the Bands) | Riot 공식 패치 19.1 노트(2026-12-01), LoL Wiki `TFT:Prismatic_Tour` |
| 출시 | **2026-12-02**, 패치 **19.1** | `https://teamfighttactics.leagueoflegends.com/en-us/news/game-updates/teamfight-tactics-patch-19-1/` |
| 현재 라이브 패치 | **19.2** (2026-12-15), 다음 패치 2027-01-06 예정 | `https://teamfighttactics.leagueoflegends.com/en-us/news/game-updates/teamfight-tactics-patch-19-2/` |
| 챔피언 수 | **94명** (20개 이상 음악 장르 테마) | Riot 패치 19.1 노트, CommunityDragon `sets["19"].champions` = 94 |

### 1.2 챔피언 풀 크기 (확인 완료)
- **코스트별 1인당 카드 수: 1코 30 / 2코 25 / 3코 18 / 4코 10 / 5코 9 / 7코 9**
- 근거: Riot 패치 19.1 노트 — *"Unlocked units have the same amount of copies as other units of their tier. Note that units above 5 gold still count as Legendary (gold shop border) units and have the same unit pool sizes (9 for Legendary units)."*
- 교차 확인(전부 동일): TFTraits(`tftraits.com/pool-sizes`), TFTAcademy(`tftacademy.com/tools/tables/champion-pool-size`), Noxu(`noxutft.com/tft-shop-odds`), MetaTFT(`metatft.lol/en/shop-odds/`), TFTips(`tftips.app/en/tables/tier-bag`), metabot(`metabot.gg/en/TFT/rolldown-odds`).
- **비용별 유닛 수:** 1코 15 / 2코 18 / 3코 16 / 4코 22 / 5코 19 / **7코 4** = 94.
  - 7코 4종: **Baron Nashor, Rakan, Smeech, Sona** (전부 언락 전용, 9장씩).
  - CommunityDragon은 7코 4종도 `cost: 5`로 내려주므로 CDragon 원본 집계는 `1코 15 / 2코 18 / 3코 16 / 4코 22 / 5코 23`이 된다.
- **전체 풀 1,615장** = 1~5코 1,579장 + 7코 36장.
- **언락 전 시작 풀 1,199장** (1코 420 / 2코 325 / 3코 252 / 4코 130 / 5코 72). 언락 가능 챔피언 32명(1코 1 / 2코 5 / 3코 2 / 4코 9 / 5코 11 + 7코 4)은 조건을 만족해야 해당 플레이어 상점 풀에 합류한다.

### 1.3 세트 메커니즘 — **Unlockable Champions** (Set 19 핵심)
- Riot 패치 19.1 노트 「Set Mechanic: Unlockable Champions Core Rules」 원문 확인:
  - 조건을 만족해야 상점에 등장. 언락 시 **다음 리롤의 상점 맨 오른쪽 칸**에 등장.
  - **여러 플레이어가 같은 유닛을 언락하면 같은 공유 풀에서 구매.**
  - 언락했지만 보드/벤치에 두지 않으면 등장 빈도가 최대 **정상의 20%**까지 감소(구매하면 정상화).
  - 4·5코 언락 유닛은 3장 모았을 때 소수만 언락한 상태면 등장 확률이 추가로 낮아짐(4명 이상 언락 시 정상).
  - 5개 주요 특성(Heartsteel, K/DA, Pentakill, True Damage, Ionic Spark)은 **Prismatic Trait Quest 증강**으로만 프리즈매틱 브레이크포인트 도달.
- 앱의 현재 `Pool`/`RollMath`/`OverlayService`에는 **언락 상태 추적 개념이 전혀 없다** → Set 19에서 94명 중 32명의 풀 계산이 틀려진다.

### 1.4 특성 (Traits) — CommunityDragon Set 19
- CDragon `sets["19"].traits` = **50개** (한국어명 포함 확인). 챔피언이 실제 사용하는 특성 47개 + `Mystical Instrument`처럼 챔피언 특성이 아닌 항목 포함.
- 각 특성에 `effects`(minUnits/maxUnits/style/variables)와 `desc`가 있으나:
  - `effects`가 중복·비정규 구간을 포함한다(예: Pentakill `3-4, 5-6, 7-7, 7`, True Damage `3-4, 5-5, 5-5, 3-4, 5-5, 5`, Heartsteel `1-2, 3-4, 5-6, 7-7, 7`, K/DA 다수 구간).
  - `desc`는 `@NonArcanistAP*100@` 같은 플레이스홀더와 `<row>` 태그를 포함 → 앱의 짧은 `effect` 문자열로 옮기려면 수동 정규화·검수가 필요하다.
- 세트19 특성 예시(영/한): Arcanist/비전 마법사, Renegade/무법자, Hitmaker/스타 제조기, Bodyguard/경호대, Frontman/프론트맨, Choreographer/안무가, Rock/락, EDM, Encore/앙코르, Juggernaut/전쟁기계, Hyperpop/하이퍼팝, Heartsteel/HEARTSTEEL, Gu Feng/고풍, Illbeats/일류 비트, Ionic Spark, K/DA, Manager/매니저, Slayer/학살자, Beach Pop/비치 팝, Pentakill/펜타킬, Prodigy/신동, Swiftstriker/신속타격대, Trickshot/재주꾼, True Damage, Classical/클래식, Jazz/재즈, Tango/탱고, Synthwave/신스웨이브, Emo/이모코어, Disco/디스코, Melodic Heart/선율의 심장, Beat Master/비트의 대가, R&B, Goth/고스족, Record Mogul/음반계 거물, Country/컨트리, Hype Man/바람잡이, Indie/인디, Rising Star/떠오르는 별, Superstar/슈퍼스타, Composer/작곡가, Producer/프로듀서, Collab/콜라보, Windblessed/바람의 축복, 8-Bit/8비트, Mariachi/마리아치, One Monster Band/원 몬스터 밴드, Freestyle/프리스타일, Boy Band/보이 밴드.

### 1.5 증강 (Augments) — **353개** 확인
- CDragon `setData`의 `TFTSet19.augments` = **353개**, 전부 `items` 메타에 존재(누락 0).
- 각 증강에 영문명·한국어명(`ko_kr.json`)·등급(`tier`: Prismatic/Gold/Silver = **희귀도**)·설명(`desc`, 플레이스홀더 포함)이 있다.
- **그러나 앱의 `AugmentData`가 쓰는 값은 CDragon에 없다:** S/A/B/C 전투력 등급, 덱별 추천(`comps`), `COMP_PRIORITIES`, `EXCLUSIONS`는 편집·메타 티어리스트 기반 데이터다. 353개를 임의 등급으로 채우면 허위 데이터가 된다.
- 19.2 패치 노트에서 증강 변동 확인(True Damage Prismatic Tour, Ionic Spark Prismatic Tour, Cheat Code, Cloning, Makeshift Armor, Kai'Sa/Evelynn 리롤 증강 추가 등).

### 1.6 아칼리 — K/DA vs True Damage **별개 유닛** 확인
- CDragon Set 19 챔피언에 두 항목이 독립 유닛으로 존재(둘 다 `cost: 5`, 표시 이름 동일):

| apiName | 영문/한글 표시명 | traits | role | range |
| --- | --- | --- | --- | --- |
| `DA_AkaliKDA19` | Akali / **아칼리** | `K/DA` | ADReaper | 1 |
| `DA_Akali_TrueDamage19` | Akali / **아칼리** | `True Damage`, `Freestyle` | APFighter | 1 |

- Riot 패치 노트도 별도 유닛으로 취급: 19.1 「5-COST + UNITS」의 **Akali (True Damage)**, 19.2 「CHAMPIONS: TIER 5+」의 **Akali (K/DA)** — 서로 다른 너프/버프 라인.
- 영향: `scripts/gen_setdata.py`의 `select_champs()`는 정규화 이름으로 중복을 합치므로 Set 19를 그대로 돌리면 **아칼리 1명이 사라져 94 → 93명**이 된다. 또한 OCR은 두 유닛 모두 "아칼리"로 읽힐 수 있어 **이름만으로 구분 불가**(특성/증강 문맥 보조 필요).

### 1.7 상점 확률·XP — Set 19 기준
- **상점 확률(MetaTFT, 19.2 기준)**:

| Lv | 1코 | 2코 | 3코 | 4코 | 5코 |
| --- | --- | --- | --- | --- | --- |
| 1–2 | 100 | 0 | 0 | 0 | 0 |
| 3 | 75 | 25 | 0 | 0 | 0 |
| 4 | 55 | 30 | 15 | 0 | 0 |
| 5 | 45 | 33 | 20 | 2 | 0 |
| 6 | 30 | 40 | 25 | 5 | 0 |
| 7 | 16 | 30 | 43 | 10 | 1 |
| 8 | 15 | 20 | 32 | 30 | 3 |
| 9 | 10 | 17 | 25 | 33 | 15 |
| 10 | 5 | 10 | 20 | 40 | 25 |
| (11) | (1) | (2) | (12) | (50) | (35) → 효과로만 도달 |

  → 앱의 현재 `SetData.ODDS`는 Set 19 표와 **1~10레벨까지 동일**하다. (7코는 5코 열에서 굴림)
- **XP:** Riot 19.1 노트 「XP Per Level」 — *"XP cost from level 7 to 8: 56 → 60"*. MetaTFT Set 19 XP 표: 3렙 2 / 4렙 6 / 5렙 10 / 6렙 20 / 7렙 36 / **8렙 60** / **9렙 68** / **10렙 68**.
  → 앱의 `XP_TO_NEXT = {0,2,2,6,10,20,36,48,80,84,0}`와 **불일치**(7→8이 48로 적혀 있고 8→9=80, 9→10=84). Set 19 이관 시 이 표도 갱신 대상.

### 1.8 수집 원본 메타
- CommunityDragon latest (`https://raw.communitydragon.org/latest/cdragon/tft/en_us.json`, `ko_kr.json`) — 2026-12-31 15:55 UTC(= 2027-01-01 00:55 KST) 내려받음.
  - `en_us.json` 12,213,472 bytes, sha256 `753a2c019c6977e1…` / `ko_kr.json` 12,747,573 bytes, sha256 `24d9bccc1720a3b8…`
  - `sets["19"]`: champions 94, traits 50. `sets["18"]`: champions 96, traits 36.

---

## 2. 이관을 보류한 이유 (검증 없이 채울 수 없는 것들)

| # | 막는 항목 | 상태 | 왜 임의로 채울 수 없는가 |
| --- | --- | --- | --- |
| 1 | **언락 가능 챔피언 32종 + 시작 풀 변화** | 앱에 언락 추적 모델 없음 | 풀 추적 앱의 핵심 계산(남은 장수·리롤 확률)이 언락 전후로 달라짐. 32/94 유닛에 대해 오판 발생 = Zero-Hallucination 원칙 위반 |
| 2 | **7코스트 4종** | 앱 `RollMath`/`ODDS`는 비용 1~5만 지원 | 5코 행에 합치면 비용 표기·UI가 틀리고, 별도 행(6)으로 두면 확률·동작 미지원. 7코 전용 처리 설계 필요 |
| 3 | **아칼리 K/DA · True Damage 동명이인** | 이름 키 기반 로스터·OCR | `select_champs()`가 93명으로 합침, `canonicalChamp("아칼리")`가 한쪽만 반환. 고유 키 분리 + 특성 문맥 판별 필요 |
| 4 | **`ChampItemData` (BUILDS·COACH)** | Set 18 전용 BIS/덱/등급 스냅샷 | Set 19 BIS 아이템·캐리 등급·덱명은 편집 메타 데이터. 공식/검증 출처 없음 → 넣으면 허위, 비우면 BUILDS/COACH 탭 무력화 |
| 5 | **`AugmentData` S/A/B/C 등급·덱 우선순위·제외 규칙** | Set 18 편집 데이터 | CDragon은 353개 이름·한국어명·희귀도(Prismatic/Gold/Silver)만 제공. 전투력 등급과 덱 태그는 미확인 |
| 6 | **`ThreatData` (POSITION)** | Set 18 65명 front/back/flank·AoE·AP/AD 태그 | Set 19 94명 역할 분류는 편집 판단. CDragon role/range로 일부 추정은 가능하나 검증 아님 |
| 7 | **`TraitData` 브레이크포인트·효과문** | CDragon에 50개·효과 존재 | `effects` 중복 구간·`desc` 플레이스홀더 정규화와 한국어 효과문 검수 필요 |
| 8 | **기존 테스트 8종이 Set 18 값을 하드코딩** | `SetDataTest`, `StaticDataTest`, `ChampItemDataTest`, `ThreatDataTest`, `RosterConsistencyTest` 등 | 로스터 교체 시 `ChampItemData.names() ⊆ CHAMPS` 등 정합성 테스트가 즉시 실패. 이관과 함께 테스트·UI 가드 전면 수정 필요 |
| 9 | **`XP_TO_NEXT` 불일치** | Set 19는 7→8=60, 8→9=68, 9→10=68 | 위 표 참조. (확인된 값이라 이관 시 반영 자체는 가능) |

**즉시 이관 시 위험:** 로스터만 Set 19로 바꾸고 나머지를 Set 18 값으로 두면 풀/코치/배치/증강 탭이 **틀린 정보를 맞는 것처럼** 보여준다. 반대로 메타 탭(BUILDS·COACH·POSITION·AUGMENTS 등급)을 전부 끄면 앱 기능의 절반이 사라지고, 32종 언락·7코·동명 아칼리 문제는 여전히 남는다. 따라서 이번 커밋에서는 **Set 18 + `koChamps` 상태를 그대로 유지**하고, 아래 설계가 끝난 뒤 Set 19로 전환한다.

---

## 3. 다음 이관 작업 시 순서 (제안)

1. **스키마 합의:** `champs` 상위 행을 7코까지(최대 8행) 쓸지, 7코를 5코 행에 합칠지 결정. 언락 상태(플레이어별) 저장 키와 `Pool.remaining()` 언락 가중치 규칙 정의. 동명이인 챔피언 고유 키 규칙(`AkaliKDA`/`AkaliTrueDamage` 등) 정의 + 한국어 별칭에 구분 문맥 추가.
2. **생성기 확장:** `gen_setdata.py`에 Set 19용 중복 이름 비합침 옵션 + `traits`/`augments`(이름·한국어명·희귀도·effects) 내보내기 추가, `test_gen_setdata.py`에 Set 19 골든 테스트 추가.
3. **정적 데이터 교체:** `TraitData` 50개(브레이크포인트 정규화·한국어명 CDragon 검증), `AugmentData` 353개(등급은 검증된 티어리스트 확보 시에만; 없으면 "등급 미평가"로 정직하게 표시), `XP_TO_NEXT` 60/68/68 반영.
4. **메타 데이터 가드:** Set 19용 `ChampItemData`/`ThreatData`가 준비될 때까지 해당 탭에 `Set 19 빌드/배치 데이터 준비 중` 배너를 띄우고 Set 18 값을 노출하지 않는다(구조를 아는 경우에만).
5. **테스트·릴리스:** Set 18 하드코딩 테스트를 Set 19 팩트로 교체하고, `RosterConsistencyTest`가 새 로스터를 통과하는지 확인한 뒤 `data/setdata.json` → `SetData.java` 순서로 반영.

---

## 4. 출처 목록
- Riot 패치 19.1 (2026-12-01): https://teamfighttactics.leagueoflegends.com/en-us/news/game-updates/teamfight-tactics-patch-19-1/
- Riot 패치 19.2 (2026-12-15): https://teamfighttactics.leagueoflegends.com/en-us/news/game-updates/teamfight-tactics-patch-19-2/
- LoL Wiki `TFT:Prismatic_Tour`: https://wiki.leagueoflegends.com/en-us/TFT:Prismatic_Tour
- CommunityDragon TFT 데이터: https://raw.communitydragon.org/latest/cdragon/tft/en_us.json , https://raw.communitydragon.org/latest/cdragon/tft/ko_kr.json
- MetaTFT 상점 확률·풀: https://metatft.lol/en/shop-odds/
- MetaTFT XP 표: https://metatft.lol/en/xp-table/
- TFTraits 풀 크기: https://tftraits.com/pool-sizes/
- TFTAcademy 풀 크기: https://tftacademy.com/tools/tables/champion-pool-size
- Noxu 상점 확률·풀: https://noxutft.com/tft-shop-odds
- TFTips 풀 크기: https://tftips.app/en/tables/tier-bag
- metabot 풀/코스트: https://metabot.gg/en/TFT/rolldown-odds , https://metabot.gg/en/TFT/champions/cost
