# ChessVision

Android chessboard analysis project. This is a reconstruction of the previously discussed project requirements, not a claim that every feature is already complete.

## Restored product requirements

- Detect chessboards from Chess.com and Lichess screens and imported screenshots.
- Recognize pieces and squares across common board themes and piece sets.
- Determine board orientation. The original convention: rank 1 at the bottom means White perspective; rank 8 at the bottom means Black perspective.
- Infer side to move automatically where possible by reconstructing a preceding legal position; provide a correction when confidence is low.
- Integrate Stockfish UCI and return legal best moves, a best-move arrow, principal variation and evaluation bar.
- Display "تم الفحص" over the board after successful recognition.
- Target a complete detect-and-analyse cycle under 3 seconds on the target Android device; measure rather than assume.
- Use a dark newspaper/editorial interface.
- Support Android overlay/background operation only where permissions and target-app policies allow it.
- Benchmark at least 1,000 varied puzzle positions, stratified by difficulty and board theme. Report recognition accuracy, top-1/top-3 move match, invalid-position rate and latency separately.
- Keep analysis separate from live competitive play and respect platform rules.

## Current implementation status

| Capability | Status |
|---|---|
| Android/Kotlin project structure | Added |
| Dark editorial interface | Basic version added |
| FEN parsing and board rendering | Added |
| Manual board orientation switch | Added |
| Screenshot file picker | Added; image recognition is not implemented |
| Automatic board/piece recognition | Not implemented |
| Automatic side-to-move inference | Not implemented |
| Stockfish UCI adapter | Added; compatible Android engine binary is not bundled |
| Move arrows, evaluation bar and principal variation | Not implemented |
| Background/overlay capture | Not implemented |
| 1,000-position benchmark | Not run |
| Under-3-second end-to-end target | Not measured |
| APK artifact | Awaiting a successful GitHub Actions build |

## Build

GitHub Actions is configured to build a debug APK and upload an artifact named ChessVision-debug-apk when a workflow run succeeds.

## Accuracy note

Importing a screenshot is not the same as recognizing its board. The app does not claim to read Chess.com/Lichess pieces until a validated vision pipeline is integrated. It also does not display engine analysis unless a compatible Stockfish executable is bundled and successfully launched.
