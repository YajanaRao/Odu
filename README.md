# Odu

Odu (Kannada for "read") is an Android PDF reader, licensed under Apache-2.0. It rebuilds a Kindle-style reading order on the device, and it can switch back to the original pages when a table or chart has to stay put.

Open a PDF by pasting a link, choosing a file, or using Android's Open with and Share actions. Recent documents keep the place you stopped. Font size, and light, dark, and sepia themes, are remembered. Text is extracted on the phone with [PdfiumAndroidKt](https://github.com/johngray1965/PdfiumAndroidKt) (Apache-2.0). Pages are drawn with Android's `PdfRenderer`. There is no server in between.

The reading-order logic lives in the `reflow` module. It has no Android dependencies. When a PDF has a usable structure tree, that order is used. Otherwise glyphs are grouped into lines by baseline, spaces are inferred from the gaps, lines unwrap into paragraphs, a real column gutter is read left then right, and a repeated header, footer, or page number is removed when the same margin band appears on more than one page. Paragraphs that continue across a page break are joined after those margins are cleared. A grid that would be unsafe to reflow is kept as a crop of the original page. Figures and links stay in the reading order.

## Credits and inspiration

The reflow heuristics — unwrapping a line that fills the measure, deciding a line-end hyphen from the words already in the document, and recognising a repeated running head — are an independent design. [Calibre](https://github.com/kovidgoyal/calibre), by Kovid Goyal, was the reference for which problems are worth solving. No Calibre code is included. Calibre itself is GPL-3.0.

Text, the structure tree, and embedded images are read with [PDFium](https://pdfium.googlesource.com/pdfium/) (BSD-3-Clause) through [PdfiumAndroidKt](https://github.com/johngray1965/PdfiumAndroidKt) (Apache-2.0). PdfiumAndroidKt does not wrap the structure-tree calls, so Odu loads those exported PDFium symbols itself. Pages are drawn with Android's `PdfRenderer`.

The on-device checks also open a few files from the [veraPDF corpus](https://github.com/veraPDF/veraPDF-corpus) (CC BY 4.0) and from the [PDF.js test suite](https://github.com/mozilla/pdf.js/tree/master/test/pdfs) (Apache-2.0). Sources and the original paths are listed in `app/src/androidTest/assets/samples/README.md`.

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

JVM preview of a PDF, without an emulator:

```bash
./gradlew :reflow:preview -Ppdf=/path/or/https://example.com/file.pdf -Ppages=1-4 -Pout=build/reflow-preview
```

`-Ppages` accepts a range or a list such as `1,3`. The task writes `index.html`, original page PNGs, and `blocks.txt`. `:reflow:test` also reflows the checked-in sample PDFs, including pages 1–4 of a Carysil earnings-call transcript, and compares the block dump with the goldens under `reflow/src/test/resources/golden`.

## CI

GitHub Actions runs the unit tests and builds the debug APK on every push and pull request. The APK is the `odu-debug` artifact. A second job boots an emulator, runs the extraction checks on the sample PDFs, and uploads `odu-reflow-screenshots`, `odu-icon-preview`, and `odu-ux-screenshots`.

## Releases

Pushing a tag named `v1.2.3` builds a signed release APK and publishes it on that GitHub Release as `odu-1.2.3.apk`. `versionName` is the tag without the leading `v`. `versionCode` is `major * 10000 + minor * 100 + patch`, so the minor and patch numbers stay under 100. Debug builds and CI keep version `1.0.0` (versionCode 1). The installed app checks [the latest release](https://api.github.com/repos/YajanaRao/Odu/releases/latest) at most once a day, and from **Check for updates** in the library menu.

The release is signed with one keystore, kept as GitHub Actions secrets. Generate it once. Keep a copy of the keystore file and both passwords somewhere you can still open in a few years. If that keystore is lost, a phone that already has a signed Odu install cannot take an update.

```bash
keytool -genkeypair -v \
  -keystore odu-release.keystore \
  -alias odu \
  -keyalg RSA \
  -keysize 2048 \
  -validity 10000

base64 -w 0 odu-release.keystore
```

On macOS, `base64 -i odu-release.keystore | tr -d '\n'` prints the same single line. Current `keytool` writes a PKCS12 keystore, and the key password is the same as the keystore password. Put that password in both `ODU_KEYSTORE_PASSWORD` and `ODU_KEY_PASSWORD`.

Add these repository secrets:

| Secret | Value |
| --- | --- |
| `ODU_KEYSTORE_BASE64` | the base64 output |
| `ODU_KEYSTORE_PASSWORD` | the keystore password |
| `ODU_KEY_ALIAS` | `odu`, unless you picked another alias |
| `ODU_KEY_PASSWORD` | the key password |

A local release build reads `ODU_KEYSTORE_PASSWORD`, `ODU_KEY_ALIAS`, and `ODU_KEY_PASSWORD` from the environment or from Gradle properties, and the keystore from `ODU_KEYSTORE_FILE` or `ODU_KEYSTORE_BASE64`. Set `ODU_RELEASE_TAG` (for example `v1.2.3`) to stamp that version. Without those values, `./gradlew :app:assembleRelease` still builds an unsigned APK.

The debug APK from CI is signed with a different key. Uninstall that build once before installing the first signed release.
