# FHTube TV

FHTube na Android TV i Google TV. Zmieniona wersja [MeeTube TV](https://github.com/yashoncode/meetube-tv) 2.1.6 (GPL-3.0, `LICENSE`).

- `src/youtube`: interfejs (TypeScript), budowany do `apps/meetube`
- `android/app`: aplikacja na telewizor, `android/meetune`: FHTune TV (muzyka), dogrywane z menu pod logo
- slajdy Replay są wspólne z telefonem (`../replay`), a FHTune używa silnika telefonu

```bash
# w katalogu głównym repo (JDK 21), tylko dla FHTune:
./gradlew -I tv/tools/engine.init.gradle publishEngine
cd tv && npm ci && npm run build
cd android && ./gradlew :app:assembleRelease :meetune:assembleRelease
```
