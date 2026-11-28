# Reflow fixtures

These files are opened by the instrumented tests. The app does not ship them.

## Generated here

`tools/generate_samples.py` writes the PDFs in this folder except the two corpora below. They are test data written for Odu and covered by the Apache-2.0 license of this repository.

| File | What it checks |
| --- | --- |
| `no-spaces.pdf` | Single-column prose whose words are positioned apart, with no space glyphs |
| `single-column.pdf` | Ordinary one-column sentences |
| `two-column.pdf` | Left column before the right column |
| `rich.pdf` | A repeated header, an image, a URI link, an internal link, and a small grid |
| `tagged.pdf` | A tagged page whose heading is below the paragraph on the page |
| `broker-chromium.pdf` | A company note printed by headless Chromium from `tools/broker-note.html` |
| `broker-writer.pdf` | The same note exported by LibreOffice Writer from `tools/broker-note-writer.html` |
| `spacing-chromium.pdf` | Tracked heading and kerned body, printed by headless Chromium from `tools/spacing-note.html` |
| `spacing-writer.pdf` | The same note exported by LibreOffice Writer |
| `nospace-chromium.pdf` | Words placed with margins and no space characters, printed by headless Chromium from `tools/nospace-note.html` |

## veraPDF corpus

[CC BY 4.0](https://creativecommons.org/licenses/by/4.0/). Source: [veraPDF/veraPDF-corpus](https://github.com/veraPDF/veraPDF-corpus).

| File | Original path |
| --- | --- |
| `verapdf/headings.pdf` | `PDF_UA-1/7.4 Headings/7.4.4 Unnumbered headings/7.4.4-t01-pass-a.pdf` |
| `verapdf/table.pdf` | `PDF_UA-1/7.5 Tables/7.5-t01-pass-a.pdf` |
| `verapdf/links.pdf` | `PDF_UA-1/7.18 Annotations/7.18.5 Links/7.18.5-t01-pass-a.pdf` |

## PDF.js test files

[Apache-2.0](https://github.com/mozilla/pdf.js/blob/master/LICENSE). Source: [mozilla/pdf.js `test/pdfs`](https://github.com/mozilla/pdf.js/tree/master/test/pdfs).

| File | Why it is here |
| --- | --- |
| `pdfjs/rotated.pdf` | Rotated text |
| `pdfjs/issue6106.pdf` | A small text fixture from the PDF.js suite |

Checked-in `golden/*.txt` files are the reflow text those PDFs produced through PDFium on the emulator. The instrumented tests compare against them.
