# FHTube PC

FHTube na Windows 10 i 11. Zmieniona wersja [MeeTube Desktop](https://github.com/yashoncode/meetube-desktop) 0.1.7 autorstwa Yashwanth (GPL-3.0, `LICENSE`). Składniki innych autorów: `THIRD_PARTY.md`.

Natywna aplikacja w Rust (egui i libmpv). Logowanie otwiera stronę Google w osobnym oknie i wymaga [WebView2](https://developer.microsoft.com/microsoft-edge/webview2/), który Windows 11 ma od razu.

```bash
cargo test --locked
packaging/windows.ps1 -Installer   # w PowerShell, wynik w target\dist
```
