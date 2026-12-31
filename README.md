<div align="center">

# ⦿ TFT SCRYER

### ✦ Your deck and item recipes beside TFT Mobile ✦

*Pick your deck before the game. It stays beside the board while you play.*

<br>

[![Set 19](https://img.shields.io/badge/Set_19-Prismatic_Tour-4E9E5A?style=flat-square)](#-what-it-does)
[![Android](https://img.shields.io/badge/Android-7%2B-1A1A1A?style=flat-square&logo=android&logoColor=A4C639)](#-install)
[![Offline](https://img.shields.io/badge/100%25-offline-2E7D32?style=flat-square)](#-is-it-safe)

`❦ · ⋆ · ❦ · ⋆ · ❦ · ⋆ · ❦`

</div>

## ✦ What it does

**한국어**

- **옆 목록:** 게임 전에 고른 챔피언이 역할, 목표 별, 아이템과 함께 보드 옆에 떠 있습니다. 맨 윗줄을 끌면 옮길 수 있습니다.
- **챔피언 카드:** 목록에서 이름을 누르면 아이템과 조합 재료, 적어 둔 메모가 나옵니다.
- **아이템 조합표:** 가진 재료를 누르면 만들 수 있는 아이템만 남습니다. 세트 19 기준 55가지입니다.
- **특성, 초반 운영, 배치:** 한국어로 정리한 참고 자료입니다.
- **크기 조절:** 글씨와 목록, 창 크기를 바꿀 수 있습니다. 태블릿에서는 자동으로 더 크게 나옵니다.

**English**

- **Side list:** the champions you picked before the game, with role, target star and items, beside the board.
- **Champion card:** tap a name for its items, their components and your own note.
- **Item recipes:** tap the components you have to see only what they make.
- **Traits, early game, positioning:** plain reference pages.

This version doesn't read the game's screen, track opponents or tap for you. [Riot's developer policy](https://developer.riotgames.com/docs/tft) doesn't allow that. The original app's code for it is still in the source, with no way to switch it on in the app.

## ✦ Screenshots

<p align="center"><img src="docs/screenshots/list.png" alt="The side list with a sample deck"><br><sub><b>옆 목록</b></sub></p>
<p align="center"><img src="docs/screenshots/card.png" alt="A champion's card with items and recipes"><br><sub><b>챔피언 카드</b></sub></p>
<p align="center"><img src="docs/screenshots/items.png" alt="Item recipes filtered by the components you have"><br><sub><b>아이템 조합표</b></sub></p>
<p align="center"><img src="docs/screenshots/launch.png" width="280" alt="First screen"> <img src="docs/screenshots/app-deck.png" width="280" alt="Picking the deck"></p>

## ✦ Install

혼자 쓰는 앱이라 공개 배포는 하지 않습니다. 저장소가 비공개일 때만 설치 파일이 만들어집니다.

1. 폰 브라우저에서 GitHub에 로그인하고 이 저장소의 **Actions → Build APK**에서 가장 최근의 초록색 실행을 엽니다. 새로 만들려면 **Run workflow**를 누릅니다.
2. 맨 아래 **Artifacts**에서 `tft-scryer-v….apk`를 받아 엽니다. 물어보면 **출처를 알 수 없는 앱 설치**를 허용합니다.
3. Play 프로텍트 경고가 뜨면 **세부정보 더보기 → 무시하고 설치**를 누릅니다.
4. 갤럭시에서 설치 자체가 막히면 **설정 → 보안 및 개인정보 보호 → 보안 위험 자동 차단**을 잠시 끄고 설치한 뒤, **반드시 다시 켭니다.**
5. 앱을 열어 **다른 앱 위에 표시**를 켜고 덱을 고른 다음 오버레이를 시작합니다.

파일 이름이 `tft-scryer-test`나 `tft-scryer-debug`인 시험판은 서명이 매번 다릅니다. 시험판을 깔았다면 지우고 설치합니다. `tft-scryer-v…` 파일끼리는 지우지 않고 덮어 설치하면 되고, 설정과 기록도 남습니다.

> Android only — not for PC or iPhone.

## ✦ Is it safe?

No accounts, no ads, no tracking. Your deck and settings stay on your phone, and the app's only network call tries to fetch the current set's champion data from GitHub; without it the data inside the app is used.

<br>

<div align="center">

`❦ · ⋆ · ❦ · ⋆ · ❦ · ⋆ · ❦`

Korean fork of **[RvxDevLV/tft-overlay](https://github.com/RvxDevLV/tft-overlay)** by [@ravriks](https://instagram.com/ravriks) (MIT License — see `LICENSE`). Upstream credit is kept.

Made by **[@ravriks](https://instagram.com/ravriks)**

</div>
