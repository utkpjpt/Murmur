# NoteFlow

A zero-login, local-first Android note-taking, ink canvas, and study workspace built with **Kotlin**, **Jetpack Compose**, and **Material 3**.

## Key Improvements
- **Zero Auth / Paywall Friction:** Launches straight into the workspace—no sign-in walls, no account splits, no internet-verification lockouts, and no watermarks.
- **Adaptive Studio:** Dual-pane tablet workspace (Canvas + Notes/Sources/Study side-by-side) and unified phone studio tabs.
- **Smart Ink Canvas:** Pen, Calligraphy, Highlighter, Eraser, Shape tool, Text blocks, 6 paper templates, Stylus-only ink toggle, Hold-to-Snap shapes, and Scribble-to-Erase.
- **PDF Import & Watermark-Free Export:** Open/import PDFs via Android `PdfRenderer` and export clean PDFs (`PdfDocument`) or Markdown (`.md`).
- **Offline Study Engine:** Generates summaries, flashcards, quizzes, and contextual Q&A locally without network or credit limits.

## Build & Test
```bash
./gradlew testDebugUnitTest assembleDebug
```
