#!/usr/bin/env python3
"""Write the small PDFs used by the on-device reflow checks."""

import pathlib

ROOT = pathlib.Path(__file__).resolve().parents[1] / "app/src/androidTest/assets/samples"
ROOT.mkdir(parents=True, exist_ok=True)


def pdf(objects):
    body = bytearray(b"%PDF-1.4\n")
    offsets = [0]
    for number, content in enumerate(objects, start=1):
        offsets.append(len(body))
        body.extend(f"{number} 0 obj\n".encode())
        body.extend(content)
        if not content.endswith(b"\n"):
            body.extend(b"\n")
        body.extend(b"endobj\n")
    xref = len(body)
    body.extend(f"xref\n0 {len(objects) + 1}\n".encode())
    body.extend(b"0000000000 65535 f \n")
    for offset in offsets[1:]:
        body.extend(f"{offset:010d} 00000 n \n".encode())
    body.extend(
        f"trailer<</Size {len(objects) + 1}/Root 1 0 R>>\nstartxref\n{xref}\n%%EOF\n".encode()
    )
    return bytes(body)


def stream(data):
    return b"<< /Length %d >>\nstream\n" % len(data) + data + b"\nendstream"


def text_ops(lines, size=12, x=72, y=720, gap=4):
    """Place words with an explicit gap and no space glyphs."""
    chunks = [f"BT /F1 {size} Tf {x} {y} Td".encode()]
    first = True
    for line in lines:
        if not first:
            chunks.append(f"0 -{size + 6} Td".encode())
            chunks.append(f"{x - (x)} 0 Td".encode())  # stay; next word uses absolute via Tm below
        first = False
    return b"\n".join(chunks)


def positioned_words(lines, size=12, x0=72, y=700, leading=18):
    parts = ["BT", f"/F1 {size} Tf"]
    for row, words in enumerate(lines):
        x = x0
        baseline = y - row * leading
        for index, word in enumerate(words):
            if index:
                x += 8
            parts.append(f"1 0 0 1 {x} {baseline} Tm ({escape(word)}) Tj")
            x += max(len(word) * size * 0.5, size)
    parts.append("ET")
    return "\n".join(parts).encode()


def escape(text):
    return text.replace("\\", "\\\\").replace("(", "\\(").replace(")", "\\)")


def simple_page(content, extra=""):
    objects = [
        b"<< /Type /Catalog /Pages 2 0 R >>",
        b"<< /Type /Pages /Kids [3 0 R] /Count 1 >>",
        b"<< /Type /Page /Parent 2 0 R /MediaBox [0 0 612 792] /Contents 4 0 R /Resources << /Font << /F1 5 0 R >> >> >>",
        stream(content),
        b"<< /Type /Font /Subtype /Type1 /BaseFont /Times-Roman >>",
    ]
    return pdf(objects)


def write(name, data):
    path = ROOT / name
    path.write_bytes(data)
    print(name, len(data))


def no_spaces():
    content = positioned_words(
        [
            ["Who", "is", "writing,", "and", "what", "the", "thread", "is", "for."],
            ["His", "name", "on", "the", "forum", "is", "phreakv6."],
        ]
    )
    write("no-spaces.pdf", simple_page(content))


def single_column():
    content = b"""BT /F1 12 Tf 72 720 Td (The quick brown fox jumps over the lazy dog.) Tj
0 -18 Td (A second sentence stays in the same paragraph when the line is full.) Tj ET"""
    write("single-column.pdf", simple_page(content))


def two_column():
    content = b"""BT /F1 11 Tf
1 0 0 1 48 700 Tm (Left column begins here.) Tj
1 0 0 1 48 682 Tm (Left column continues.) Tj
1 0 0 1 330 700 Tm (Right column begins here.) Tj
1 0 0 1 330 682 Tm (Right column continues.) Tj
ET"""
    write("two-column.pdf", simple_page(content))


def rich():
    content = b"""BT /F1 11 Tf
1 0 0 1 72 760 Tm (Sample Header) Tj
1 0 0 1 72 700 Tm (Read the note.) Tj
1 0 0 1 72 640 Tm (See the next page.) Tj
1 0 0 1 72 520 Tm (A) Tj
1 0 0 1 140 520 Tm (B) Tj
1 0 0 1 210 520 Tm (C) Tj
1 0 0 1 72 500 Tm (D) Tj
1 0 0 1 140 500 Tm (E) Tj
1 0 0 1 210 500 Tm (F) Tj
1 0 0 1 72 480 Tm (G) Tj
1 0 0 1 140 480 Tm (H) Tj
1 0 0 1 210 480 Tm (I) Tj
ET
q 80 0 0 40 72 560 cm /Im0 Do Q"""
    page2 = b"""BT /F1 11 Tf 1 0 0 1 72 760 Tm (Sample Header) Tj
1 0 0 1 72 700 Tm (Second page body.) Tj ET"""
    image = bytes([255, 0, 0])
    objects = [
        b"<< /Type /Catalog /Pages 2 0 R >>",
        b"<< /Type /Pages /Kids [3 0 R 6 0 R] /Count 2 >>",
        (
            b"<< /Type /Page /Parent 2 0 R /MediaBox [0 0 612 792] /Contents 4 0 R "
            b"/Resources << /Font << /F1 5 0 R >> /XObject << /Im0 8 0 R >> >> "
            b"/Annots [9 0 R 10 0 R] >>"
        ),
        stream(content),
        b"<< /Type /Font /Subtype /Type1 /BaseFont /Times-Roman >>",
        b"<< /Type /Page /Parent 2 0 R /MediaBox [0 0 612 792] /Contents 7 0 R /Resources << /Font << /F1 5 0 R >> >> >>",
        stream(page2),
        stream(image).replace(
            b"<< /Length %d >>" % len(image),
            b"<< /Type /XObject /Subtype /Image /Width 1 /Height 1 "
            b"/ColorSpace /DeviceRGB /BitsPerComponent 8 /Length %d >>" % len(image),
            1,
        ),
        b"<< /Type /Annot /Subtype /Link /Rect [72 690 180 712] /A << /S /URI /URI (https://example.com/note) >> >>",
        b"<< /Type /Annot /Subtype /Link /Rect [72 628 200 652] /Dest [6 0 R /Fit] >>",
    ]
    write("rich.pdf", pdf(objects))


def tagged():
    content = b"""BT
/P <</MCID 0>> BDC /F1 12 Tf 1 0 0 1 72 720 Tm (Tagged body comes first on the page.) Tj EMC
/H1 <</MCID 1>> BDC /F1 18 Tf 1 0 0 1 72 640 Tm (Tagged title) Tj EMC
ET"""
    objects = [
        b"<< /Type /Catalog /Pages 2 0 R /StructTreeRoot 6 0 R /MarkInfo << /Marked true >> >>",
        b"<< /Type /Pages /Kids [3 0 R] /Count 1 >>",
        b"<< /Type /Page /Parent 2 0 R /MediaBox [0 0 612 792] /Contents 4 0 R /Resources << /Font << /F1 5 0 R >> >> /StructParents 0 >>",
        stream(content),
        b"<< /Type /Font /Subtype /Type1 /BaseFont /Times-Roman >>",
        b"<< /Type /StructTreeRoot /K 7 0 R /ParentTree 10 0 R >>",
        b"<< /Type /StructElem /S /Document /P 6 0 R /K [8 0 R 9 0 R] >>",
        b"<< /Type /StructElem /S /H1 /P 7 0 R /Pg 3 0 R /K 1 >>",
        b"<< /Type /StructElem /S /P /P 7 0 R /Pg 3 0 R /K 0 >>",
        b"<< /Nums [0 [9 0 R 8 0 R]] >>",
    ]
    # Parent tree index is MCID order: mcid 0 -> P (obj 9), mcid 1 -> H1 (obj 8)
    write("tagged.pdf", pdf(objects))


if __name__ == "__main__":
    no_spaces()
    single_column()
    two_column()
    rich()
    tagged()
