<div align="center">

# ⦿ TFT SCRYER

### ✦ Your deck and item recipes beside TFT Mobile ✦

*Pick your deck before the game. It stays beside the board while you play.*

<br>

[![Download APK](https://img.shields.io/badge/⬇_DOWNLOAD_APK-C1121F?style=for-the-badge&logoColor=white)](https://github.com/ChosunEngineering/tft-overlay/releases/latest/download/tft-scryer.apk)

[![Latest release](https://img.shields.io/github/v/release/ChosunEngineering/tft-overlay?style=flat-square&label=version&color=8B1A1A)](https://github.com/ChosunEngineering/tft-overlay/releases)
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

**한국어**

1. 휴대폰에서 **[APK 내려받기](https://github.com/ChosunEngineering/tft-overlay/releases/latest/download/tft-scryer.apk)** 를 누릅니다. 페이지가 없다고 나오면 아직 첫 정식 버전이 올라오기 전입니다.
2. 예전 시험판이나 원본 TFT Scryer가 깔려 있으면 지웁니다. 이 앱은 ID가 달라 따로 설치되므로, 둘 다 두면 오버레이가 두 개 뜹니다.
3. 받은 파일을 열고, 물어보면 **출처를 알 수 없는 앱 설치**를 허용합니다.
4. Play 프로텍트 경고가 뜨면 **세부정보 더보기 → 무시하고 설치**를 누릅니다.
5. 갤럭시에서 설치 자체가 막히면 **설정 → 보안 및 개인정보 보호 → 보안 위험 자동 차단**을 잠시 끄고 설치한 뒤, **반드시 다시 켭니다.**
6. TFT Scryer를 열고 **다른 앱 위에 표시**를 켠 다음 **내 덱**에서 챔피언을 고르고 **오버레이 시작**을 누릅니다. 접근성 권한은 필요 없습니다.

다음 버전부터는 지우지 않고 그대로 덮어 설치하면 됩니다. 설정과 기록도 남습니다.

**English**

1. **[Download the APK](https://github.com/ChosunEngineering/tft-overlay/releases/latest/download/tft-scryer.apk)** on your Android phone. A "not found" page means the first signed release isn't out yet.
2. Remove any earlier test build or the original TFT Scryer. This fork has its own app ID (`com.chosunengineering.tftoverlay`), so both would run side by side.
3. Open the file and allow **install from unknown sources** if asked.
4. If Play Protect warns about it, tap **Install anyway** (normal for apps outside the Play Store). On Samsung phones, **Auto Blocker** may have to be off during the install; turn it back on afterwards.
5. Open TFT Scryer → **Start Overlay** → launch TFT. Your list appears beside the board; hold its top strip to move it.

Every release is signed with the same key, so updates install over the top. The `tft-scryer-debug-apk` files under Actions are test builds: each one has a different signature and has to be uninstalled before the next.

> Android only — not for PC or iPhone.

## ✦ Is it safe?

Yes. The full source code is right here. No accounts, no ads, no tracking — everything stays on your phone, and the only network call is checking GitHub for updates. Antivirus warnings on self-signed APKs are a common false positive ([VirusTotal scan](https://www.virustotal.com/gui/file/effaa42fd316d6aa3a2948ee1b0370b176b2a6196d6da846e717dde3ae5f55f0/summary)).

<br>

<div align="center">

`❦ · ⋆ · ❦ · ⋆ · ❦ · ⋆ · ❦`

Version history on the **[Releases](https://github.com/ChosunEngineering/tft-overlay/releases)** page

Korean fork of **[RvxDevLV/tft-overlay](https://github.com/RvxDevLV/tft-overlay)** by [@ravriks](https://instagram.com/ravriks) (MIT License — see `LICENSE`). Upstream credit is kept; all update checks and links point to this fork only.

Made by **[@ravriks](https://instagram.com/ravriks)**

</div>
