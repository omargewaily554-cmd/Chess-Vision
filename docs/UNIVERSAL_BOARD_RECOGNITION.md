# Universal Chessboard Recognition

## Goal

Recognize chess positions from Android-accessible images without assuming one site, app, theme, or camera viewpoint.

## Input classes

1. **2D digital boards**: screenshots from Chess.com, Lichess, other Android chess apps, browsers, and video frames.
2. **Printed/diagram boards**: book diagrams, scans, monochrome diagrams, social posts, and images embedded in documents.
3. **Physical boards**: camera photos of real boards, including perspective, lighting changes, partial occlusion, and 3D pieces.

These are separate visual domains. One classifier must not be treated as proof that all three are supported.

## Planned pipeline

### A. Digital and printed 2D path

- Locate candidate board regions in the full screenshot, not just a center crop.
- Generate more than one grid alignment candidate and score them.
- Rectify and extract 64 square tiles.
- Run two local 13-class ONNX tile classifiers: one optimized for digital themes and one for printed diagrams.
- Combine probabilities, preserve per-square confidence, and detect conflicting candidate reads.
- Produce piece placement only when the confidence checks pass; otherwise show an editable review state.
- Infer orientation only when the position contains enough pawn-direction evidence. Never invent a turn or game history from a still image.

Reference implementation selected for technical evaluation: scoriiu/fenshot (MIT), including its board localization, tile extraction, confidence arbitration, and two 1.3 MB ONNX classifiers. Its documented scope is axis-aligned 2D screenshots and diagrams, not angled 3D board photos.

### B. Physical-board path

- Detect the four board corners and piece instances in the original camera image.
- Rectify the board with a perspective transform.
- Map detected pieces to squares after rectification.
- Keep this path separate from the 2D tile classifier because tall 3D pieces and perspective can obscure square backgrounds.

Reference implementation to evaluate: Gabrocecco/photoChess. Model format, Android integration, license, and device performance must be verified before reuse.

## Runtime requirements

- On-device inference; no image upload required.
- ONNX Runtime Mobile or another supported Android runtime.
- CPU fallback first; hardware acceleration only after device-specific validation.
- Large model files are acceptable when they measurably improve recognition, but APK size, RAM use, cold-start time, and scan latency must all be measured.
- Decode large images with sampled decoding to avoid loading full-resolution screenshots unnecessarily.

## Validation gates

Build a labeled test set with source and ground-truth position for each image. Keep separate metrics for:
- board detection recall and false positives;
- exact 64-square placement accuracy;
- per-square accuracy;
- orientation accuracy;
- confidence calibration and abstention rate;
- end-to-end latency on a real Android device;
- peak memory and model load time.

Test at minimum:
- Chess.com and Lichess, multiple board themes and piece sets;
- unrelated Android chess apps and browser screenshots;
- printed and monochrome diagrams;
- physical boards at several angles and lighting conditions.

No accuracy or speed claim is valid until measured on this test set and on the target Android device.

## Current state

The current app only has a heuristic 8x8 checker-pattern locator. It does not yet classify pieces, emit FEN from an image, or support perspective correction. The latest APK build succeeds, but that is a build check, not a recognition benchmark.

## Licensing

- fenshot and its model package are MIT-licensed according to the upstream repository.
- Any physical-board model or code must have its license checked independently before it is bundled.
- Preserve upstream attribution and license notices for reused code and model assets.
