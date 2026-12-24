<div align="center">

<img src="mobile/src/stmobile/res/mipmap-xxxhdpi/app_icon.png" width="96" alt="FHTube">

# FHTube

**YouTube na Androida: bez reklam, w tle i w ciemnym szkle.**

[![Pobierz](https://img.shields.io/badge/Pobierz-najnowsza_wersja-FF2B40?style=for-the-badge)](https://github.com/Alixsmx/FHtube/releases/latest)
[![Discord](https://img.shields.io/badge/Discord-dołącz-5865F2?style=for-the-badge&logo=discord&logoColor=white)](https://discord.gg/vkRAj2PfSE)

<img src="grafika/replay.webp" alt="Replay 2026: slajdy z podsumowaniem roku">

</div>

## Replay

Od 20 listopada do końca stycznia na górnym pasku świeci przycisk **Replay**. To 24 animowane slajdy z Twojego roku na YouTube: minuty, kanał roku, rekordowy dzień, seria, zapomniany pierwszy film. Część z nich to małe gry, a dalej przewijasz dopiero po wykonaniu zadania.

Potrzebne jest zalogowanie do YouTube i włączona historia oglądania. Historia zostaje na telefonie. Czas oglądania jest szacowany z długości filmów i tego, ile z nich zostało obejrzane, bo YouTube nie podaje dokładnego.

## Co jeszcze potrafi

- odtwarzanie bez reklam, w tle i w małym oknie
- pomijanie wstawek sponsorów i licznik łapek w dół
- pobieranie filmów i muzyki
- Shortsy, subskrypcje, playlisty i komentarze z Twojego konta
- przesyłanie na telewizor

## Instalacja

1. Pobierz APK z [najnowszego wydania](https://github.com/Alixsmx/FHtube/releases/latest) (Android 7 lub nowszy).
2. Otwórz plik i zezwól na instalację z tego źródła.
3. Kolejne wersje aplikacja pokaże sama, z przyciskiem „Pobierz”.

Coś nie działa? [Zgłoś błąd](https://github.com/Alixsmx/FHtube/issues/new) albo otwórz ticket na [Discordzie](https://discord.gg/vkRAj2PfSE).

## Budowanie

JDK 21 i Android SDK, potem `./gradlew :mobile:assembleStmobileRelease`. Nowa wersja: zmień `versionCode` i `versionName` w `mobile/build.gradle`, dopisz ją na górze `CHANGELOG.md` i wypchnij na `main`, a wydanie zrobi się samo.

## Licencja

[GPL-3.0](LICENSE). Pochodzenie kodu i zmiany: [NOTICE-FHTUBE.md](NOTICE-FHTUBE.md).
FHTube nie jest powiązane z Google ani YouTube.
