# Odu

Odu (Kannada for "read") is an Android PDF reader. It rebuilds a Kindle-style reading order on the device, and it can switch back to the original pages when a table or chart has to stay put.

Open a PDF by pasting a link, choosing a file, or using Android's Open with and Share actions. Recent documents keep the place you stopped. Font size, and light, dark, and sepia themes, are remembered. Text is extracted on the phone with [PdfiumAndroidKt](https://github.com/johngray1965/PdfiumAndroidKt) (Apache-2.0). Pages are drawn with Android's `PdfRenderer`. There is no server in between.

The reading-order logic lives in the `reflow` module. It has no Android dependencies. It groups words into lines and paragraphs, detects a two-column layout, marks headings from font size, drops repeated headers, footers, and page numbers, and joins a hyphenated line break.

## Build

Use JDK 17 or newer and Android SDK platform 37.1.

```bash
./gradlew :reflow:test :app:assembleDebug
```

The debug APK is written to `app/build/outputs/apk/debug/app-debug.apk`.

Reading-order tests alone:

```bash
./gradlew :reflow:test
```

## CI

GitHub Actions runs the unit tests and builds the debug APK on every push and pull request. The APK is uploaded as the `odu-debug` artifact on that workflow run.
