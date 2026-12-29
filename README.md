<p align="center">
  <img src="assets/app-icon-dark.svg" alt="Yomira app icon" width="96" />
</p>

<h1 align="center">Yomira</h1>

<p align="center">
  A lightweight, modern comic and novel reader for Android with a beautiful Material 3 Expressive design. Supports Mihon and LNReader extensions.
</p>

<p align="center">
  <a href="https://github.com/heyshaquib/Yomira/releases/latest"><img src="assets/badge-download-apk.svg" alt="Download APK" height="80" /></a>
</p>

<p align="center">
  <a href="https://yomira-reader.vercel.app"><strong>Website</strong></a>
  |
  <a href="https://github.com/heyshaquib/Yomira/issues"><strong>Issues</strong></a>
</p>

<p align="center">
  <a href="https://github.com/heyshaquib/Yomira/releases/latest"><img alt="Latest release" src="https://img.shields.io/github/v/release/heyshaquib/Yomira?style=for-the-badge&logo=github&label=latest"></a>
  <a href="https://github.com/heyshaquib/Yomira/releases"><img alt="Total downloads" src="https://img.shields.io/github/downloads/heyshaquib/Yomira/total?style=for-the-badge&logo=github&label=downloads"></a>
  <a href="LICENSE"><img alt="GPLv3 license" src="https://img.shields.io/github/license/heyshaquib/Yomira?style=for-the-badge"></a>
</p>

<p align="center">
  <a href="https://developer.android.com/"><img alt="Android 8.0+" src="https://img.shields.io/badge/Android-8.0%2B-3DDC84?style=for-the-badge&logo=android&logoColor=white"></a>
  <a href="https://kotlinlang.org/"><img alt="Kotlin" src="https://img.shields.io/github/languages/top/heyshaquib/Yomira?style=for-the-badge&logo=kotlin&logoColor=white"></a>
  <a href="https://developer.android.com/compose"><img alt="Jetpack Compose" src="https://img.shields.io/badge/Jetpack%20Compose-4285F4?style=for-the-badge&logo=jetpackcompose&logoColor=white"></a>
  <a href="https://m3.material.io/"><img alt="Material 3 Expressive" src="https://img.shields.io/badge/Material%203-Expressive-6750A4?style=for-the-badge&logo=materialdesign&logoColor=white"></a>
</p>

## About

Yomira is a free and open-source comic and novel reader for Android, built to feel quick, clean, and comfortable to use with a lot of features.

⭐Please give the repo a star if you like the project. It helps more people find it.🌟

## Screenshots

<p align="center">
  <img src="assets/main_favorites-preview.jpg" alt="Yomira favorites screen" width="31%" />
  <img src="assets/feed-preview.jpg" alt="Yomira feed screen" width="31%" />
  <img src="assets/explore-preview.jpg" alt="Yomira explore screen" width="31%" />
  <img src="assets/settings-preview.jpg" alt="Yomira settings screen" width="31%" />
  <img src="assets/manga_details_page-preview.jpg" alt="Yomira details screen" width="31%" />
  <img src="assets/chapters_list-preview.jpg" alt="Yomira chapter list" width="31%" />
  <img src="assets/paged_reading_ui-preview.jpg" alt="Yomira manga reading screen" width="31%" />
  <img src="assets/reading_ui-preview.jpg" alt="Yomira manhwa reading screen" width="31%" />
  <img src="assets/novel_reading_ui-preview.jpg" alt="Yomira novel reading screen" width="31%" />
</p>

<p align="center">
  <sub>Favorites | Feed | Explore | Settings | Details | Chapters | Manga Reader | Webtoon Reader | Novel Reader</sub>
</p>

## Highlights
- Full novel reading support alongside manga, including offline EPUB file importing and PDF-to-EPUB conversion.
- Multi-source extension engine supporting Mihon and Tsundoku APK extensions and LNReader JS plugins.
- Lightweight Android-first experience with a modern, polished Material 3 Expressive interface.
- Rich library management with favorites, feed, history, bookmarks, tracking, stats, global search, and settings tools.
- Google Drive sync, local backup/restore, and in-app updates to keep your setup moving with you.
- Supports Kotatsu and Mihon backup restoration alongside Google Drive sync.
- Free and open-source under the GPLv3 license.

<details>
<summary><strong>Features</strong></summary>

- Comfortable manga, webtoon, and novel reading experience with configurable reader behavior, haptics, zoom gestures, rich-text EPUB rendering, and TTS playback with sleep timer.
- Offline EPUB novel importing plus PDF import (as CBZ chapters or converted text EPUBs).
- Extensive extension ecosystem supporting Mihon and Tsundoku APK extensions and LNReader JS plugins.
- Bulk library tracking setup, per-tracker rate limiting, reverse tracking progress sync, and tracker title language settings across MAL, AniList, Kitsu, Shikimori, MangaBaka, and Comick.
- Favorites (with pinned titles, category counts, and drag-to-move), feed, history, bookmarks, stats, and global search with live per-source progress.
- Google Drive sync for library, history, bookmarks, tracking, stats, settings, and covers.
- Local backup and restore system for moving or protecting your setup (Kotatsu, Mihon, and Yomira backups).
- Material 3 Expressive Compose screens for Feed, Favorites, Explore, History, Search, Details, and Settings.
- Onboarding/welcome flow with circular-reveal theme switching, sync, and restore setup.
- Android widgets for continue reading, favorites, and reading stats.
- App lock with biometric, device credential, or PIN support.
- Downloads for offline reading when a source supports it.
- In-app updates, with APKs also published through GitHub Releases.

</details>

<details>
<summary><strong>Recent improvements</strong></summary>

- Redesigned Feed, Favorites, Explore, History, Global Search, and Settings top bars in Jetpack Compose.
- Full novel support with rich-text EPUB rendering, PDF-to-EPUB conversion, zoom gestures, and TTS mini-player controls.
- Bulk library tracker linking with smarter title matching and per-tracker rate limiting.
- LNReader JS plugin and Tsundoku APK extension support with manga/novel filtering.
- Circular-reveal 4-way theme switcher (System, Light, Dark, Black OLED) and SFW filtering for mixed/NSFW extensions.
- Startup optimizations, Room schema v41 database indexing, and background battery/network improvements.

</details>

## Contribute

You can send a Pull Request for your patches, fixes, or new features here.

1. Fork the repository.
2. Create a focused branch for your change.
3. Build locally with `./gradlew :app:assembleDebug` (or open in Android Studio).
4. Open a Pull Request with a short explanation of what changed.

Before you start, please take a moment to read our [Contribution Guidelines](CONTRIBUTING.md). Small fixes are welcome, and clear screenshots or short screen recordings are extra helpful for UI changes.

## Credits

Yomira exists because of the work already done by the open-source Android manga reader community.

Special thanks to [DropSauce](https://github.com/HuzaifaKhalid1311/DropSauce) for design and architectural inspiration, the original [Kotatsu](https://github.com/KotatsuApp/Kotatsu) developers, [LNReader](https://github.com/LNReader/lnreader) developers, and the [Mihon](https://github.com/mihonapp/mihon) developers/community for the ideas, code, source ecosystem, and long-running maintenance work that helped shape projects like this, and lastly, Our Lord And Saviour LLM Agents for making this all possible.

## Certificate fingerprints

<div align="left">

SHA1:

```plaintext
C6:63:7E:46:4F:93:88:72:4A:10:6A:81:A9:87:97:D5:B5:E5:2F:5F
```

SHA256:

```plaintext
EE:A1:5A:77:72:1A:9C:F2:0F:EE:80:EB:98:06:E0:04:47:98:A0:01:16:B6:AE:AB:B0:4E:0D:93:34:8D:64:1E
```

</div>

## License

[![GNU GPLv3 Image](https://www.gnu.org/graphics/gplv3-127x51.png)](http://www.gnu.org/licenses/gpl-3.0.en.html)

<div align="left">

All programs from Yomira™ project are free, open-source programs under the GPL license. You may copy, distribute, and modify the software as long as you keep track of changes/dates in the source files. Any modifications to the software, including code licensed under the GPL (via a compiler), must also be provided under the GPL license.

Some of the code comes from other projects and stays under their own licenses. The full texts are in [`app/src/main/assets/licenses`](app/src/main/assets/licenses) and in the app under settings > about > licenses.

**[Mihon](https://github.com/mihonapp/mihon)**, [Apache License 2.0](app/src/main/assets/licenses/apache-2.0.txt)

Copyright © 2015 Javier Tomás<br>
Copyright © 2024 Mihon Open Source Project

This covers [`eu/kanade/tachiyomi`](app/src/main/kotlin/eu/kanade/tachiyomi), [`tachiyomi`](app/src/main/kotlin/tachiyomi), the [Shizuku installer](app/src/main/kotlin/org/koitharu/kotatsu/extensions/install/shizuku) (which also has MIT code, Copyright © 2024 Zachary Wander) and parts of [`MihonExtensionLoader.kt`](app/src/main/kotlin/org/koitharu/kotatsu/mihon/MihonExtensionLoader.kt). Files changed for DropSauce / Yomira say so at the top.

**Others:** [LNReader](app/src/main/assets/licenses/lnreader.txt) (MIT), [novel plugin libraries](app/src/main/assets/licenses/lnreader-libs.txt) (MIT, BSD, ISC), [libjxl](app/src/main/assets/licenses/libjxl.txt) (BSD, MIT), [Google Sans Flex](app/src/main/assets/licenses/google-sans-flex.txt) (OFL 1.1), [Material Symbols](app/src/main/assets/licenses/google.txt) (Apache 2.0).

</div>

## Disclaimer

<div align="left">

The developer(s) of this application do not have any affiliation with the content providers available. If there is any content, it is provided by external libraries added or imported by users; the application itself does not include any built-in content.

</div>
