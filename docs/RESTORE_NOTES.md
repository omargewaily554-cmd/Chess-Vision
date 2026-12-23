# Restoration inventory

| Recovered snapshot | Restored contribution |
|---|---|
| Android Starter v0.1/v0.2 | Initial native Kotlin Android structure |
| CloudBuild v0.3 | GitHub Actions APK build and official Stockfish packaging |
| Background v0.4 | Foreground analysis service, notification controls and saved result |
| Arrow v0.5 | FEN-rendered board, best-move arrow and evaluation UI |
| Restored v0.6 | Consolidated v0.5 base, FEN validation and formatted engine scores |

## Current gaps
Automatic board recognition, piece recognition, screen capture, automatic orientation/turn inference, and floating overlay were not present in the recoverable source archives. They remain separate implementation tasks and must be tested against real Chess.com/Lichess screenshots. The 1,000-position benchmark and sub-3-second end-to-end target have not been measured.
