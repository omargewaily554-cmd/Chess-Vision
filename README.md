# Chess Vision — restored Android project (v0.6.0)

Native Kotlin + Jetpack Compose Android application, restored from the most capable recoverable project snapshot.

## Restored features
- Native Android app with a newspaper/editorial paper-and-ink interface.
- FEN input and chessboard preview.
- FEN structural validation before engine input.
- Stockfish UCI integration with a bounded 1.8-second search target.
- Best-move display and arrow rendered on the board.
- Centipawn evaluation formatted as pawn units and mate scores shown as distance.
- User-started foreground analysis service with a persistent notification and stop action.
- Analysis can continue while the user switches apps; the last result is stored locally.
- GitHub Actions downloads the official Stockfish Android ARM64 build and packages a debug APK.

## Not yet implemented
- Automatic screenshot capture and chessboard detection.
- Piece recognition and screenshot-to-FEN conversion.
- Automatic board orientation detection from screen coordinates.
- Automatic side-to-move inference from recent moves.
- Floating overlay over Chess.com/Lichess.
- PGN import and move-history reconstruction.
- The 1,000-puzzle recognition/accuracy benchmark.
- Verified end-to-end latency below 3 seconds on the target phone.

These features are not simulated. They require a validated recognition model and a labeled test corpus.

## Build
GitHub Actions builds a debug APK and uploads an artifact named ChessVision-debug-apk. The build fetches the official Stockfish Android ARM64 release and includes its NNUE files and license notice.

## Intended use
The app is for training positions and post-game review, not live hints during competitive games.
