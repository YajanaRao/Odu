# Odu

Odu (Kannada for "read") is an Android PDF reader, licensed under Apache-2.0. It rebuilds a Kindle-style reading order on the device, and it can switch back to the original pages when a table or chart has to stay put.

Open a PDF by pasting a link, choosing a file, or using Android's Open with and Share actions. Recent documents keep the place you stopped. Font size, and light, dark, and sepia themes, are remembered. Text is extracted on the phone with [PdfiumAndroidKt](https://github.com/johngray1965/PdfiumAndroidKt) (Apache-2.0). Pages are drawn with Android's `PdfRenderer`. There is no server in between.

The reading-order logic lives in the `reflow` module. It has no Android dependencies. When a PDF has a usable structure tree, that order is used. Otherwise glyphs are grouped into lines by baseline, spaces are inferred from the gaps, lines unwrap into paragraphs, a real column gutter is read left then right, and a repeated header or footer is removed only when the same text appears on more than one page. A grid that would be unsafe to reflow is kept as a crop of the original page. Figures and links stay in the reading order.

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

## CI

GitHub Actions runs the unit tests and builds the debug APK on every push and pull request. The APK is the `odu-debug` artifact. A second job boots an emulator, runs the extraction checks on the sample PDFs, and uploads `odu-reflow-screenshots`, `odu-icon-preview`, and `odu-ux-screenshots`.
