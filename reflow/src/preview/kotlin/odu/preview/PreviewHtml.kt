package odu.preview

import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.exists
import odu.reflow.BlockStyle
import odu.reflow.ReadingBlock

internal fun writePreviewHtml(
    output: Path,
    title: String,
    blocks: List<ReadingBlock>,
    pageFiles: List<Pair<Int, String>>,
    regionFiles: Map<Int, String>,
    imageFiles: Map<String, String>,
) {
    copyLiterata(output.resolve("fonts"))
    val pages = pageFiles.joinToString("\n") { (index, file) ->
        """<figure class="sheet" id="page-${index + 1}"><figcaption>Page ${index + 1}</figcaption><img src="$file" alt="Original page ${index + 1}"></figure>"""
    }
    val article = buildString {
        var lastPage = Int.MIN_VALUE
        blocks.forEachIndexed { index, block ->
            if (block.pageIndex != lastPage) {
                lastPage = block.pageIndex
                append("""<p class="page-label">Page ${block.pageIndex + 1}</p>""")
            }
            append(renderBlock(index, block, regionFiles, imageFiles))
        }
    }
    val html = """
        <!DOCTYPE html>
        <html lang="en" data-theme="light" data-view="reader">
        <head>
          <meta charset="utf-8">
          <meta name="viewport" content="width=device-width, initial-scale=1">
          <title>${escape(title)}</title>
          <style>
            @font-face { font-family: Literata; src: url("fonts/literata_regular.ttf") format("truetype"); font-weight: 400; font-style: normal; }
            @font-face { font-family: Literata; src: url("fonts/literata_italic.ttf") format("truetype"); font-weight: 400; font-style: italic; }
            @font-face { font-family: Literata; src: url("fonts/literata_semibold.ttf") format("truetype"); font-weight: 600; font-style: normal; }
            :root { color-scheme: light; }
            html[data-theme="light"] { --paper:#FAF8F4; --text:#1F1C18; --muted:#6F675C; --line:rgba(31,28,24,.11); --bar:#FFFDFA; --accent:#3F5A45; }
            html[data-theme="sepia"] { --paper:#F4ECD8; --text:#3B2F23; --muted:#75624A; --line:rgba(59,47,35,.13); --bar:#FAF3E2; --accent:#6B4F32; }
            html[data-theme="dark"] { --paper:#121416; --text:#DDD8CC; --muted:#A39E92; --line:rgba(221,216,204,.12); --bar:#1B1E21; --accent:#B9CDB2; color-scheme: dark; }
            * { box-sizing: border-box; }
            body { margin: 0; background: var(--paper); color: var(--text); font-family: Literata, "Iowan Old Style", Palatino, "Palatino Linotype", Georgia, serif; }
            header { position: sticky; top: 0; z-index: 2; display: flex; flex-wrap: wrap; gap: 8px; align-items: center; justify-content: space-between; padding: 12px 16px; background: var(--bar); border-bottom: 1px solid var(--line); }
            header h1 { margin: 0; font-size: 15px; font-weight: 600; }
            .controls { display: flex; flex-wrap: wrap; gap: 6px; }
            button { border: 1px solid var(--line); background: transparent; color: var(--text); border-radius: 999px; padding: 6px 10px; font: inherit; font-size: 13px; cursor: pointer; }
            button[aria-pressed="true"] { background: var(--accent); color: var(--paper); border-color: var(--accent); }
            main { display: grid; gap: 24px; justify-content: center; padding: 24px 12px 64px; }
            html[data-view="split"] main { grid-template-columns: minmax(280px, 390px) minmax(280px, 1fr); align-items: start; }
            article { width: min(390px, 100%); margin: 0 auto; padding: 28px 20px 48px; }
            .page-label { margin: 22px 0 10px; color: var(--muted); font-size: 12px; letter-spacing: .04em; text-transform: uppercase; }
            p, h1.block, h2.block { margin: 0; }
            p.body { font-size: 18px; line-height: 1.45; margin-top: 13.5px; }
            h1.block { font-size: 23.8px; line-height: 1.22; font-weight: 600; letter-spacing: -.012em; margin-top: 20.7px; }
            h2.block { font-size: 20.2px; line-height: 1.3; font-weight: 600; margin-top: 20.7px; }
            article > :first-child { margin-top: 0; }
            figure.region, figure.picture { margin: 16px 0; }
            figure.region img, figure.picture img, figure.sheet img { width: 100%; height: auto; display: block; background: white; }
            figure.region img { border: 1px solid var(--line); border-radius: 4px; }
            figcaption, .caption { margin-top: 6px; color: var(--muted); font-size: 13px; }
            .original { display: none; }
            html[data-view="original"] article { display: none; }
            html[data-view="original"] .original, html[data-view="split"] .original { display: grid; gap: 16px; }
            html[data-view="reader"] .original { display: none; }
            .sheet { margin: 0; }
            .sheet figcaption { margin: 0 0 8px; }
          </style>
        </head>
        <body>
          <header>
            <h1>${escape(title)}</h1>
            <div class="controls">
              <button type="button" data-theme-set="light">Light</button>
              <button type="button" data-theme-set="sepia">Sepia</button>
              <button type="button" data-theme-set="dark">Dark</button>
              <button type="button" data-view-set="reader">Reader</button>
              <button type="button" data-view-set="original">Original</button>
              <button type="button" data-view-set="split">Side by side</button>
            </div>
          </header>
          <main>
            <article>
              $article
            </article>
            <section class="original">
              $pages
            </section>
          </main>
          <script>
            const root = document.documentElement;
            const sync = () => {
              document.querySelectorAll("[data-theme-set]").forEach((button) => {
                button.setAttribute("aria-pressed", String(button.dataset.themeSet === root.dataset.theme));
              });
              document.querySelectorAll("[data-view-set]").forEach((button) => {
                button.setAttribute("aria-pressed", String(button.dataset.viewSet === root.dataset.view));
              });
            };
            document.querySelectorAll("[data-theme-set]").forEach((button) => {
              button.addEventListener("click", () => { root.dataset.theme = button.dataset.themeSet; sync(); });
            });
            document.querySelectorAll("[data-view-set]").forEach((button) => {
              button.addEventListener("click", () => { root.dataset.view = button.dataset.viewSet; sync(); });
            });
            sync();
          </script>
        </body>
        </html>
    """.trimIndent().trim() + "\n"
    Files.writeString(output.resolve("index.html"), html)
}

private fun renderBlock(
    index: Int,
    block: ReadingBlock,
    regionFiles: Map<Int, String>,
    imageFiles: Map<String, String>,
): String {
    return when (block.style) {
        BlockStyle.Heading -> {
            val tag = if (block.level <= 1) "h1" else "h2"
            """<$tag class="block">${escape(block.text)}</$tag>"""
        }
        BlockStyle.Body -> """<p class="body">${escape(block.text)}</p>"""
        BlockStyle.Image -> {
            val src = block.imageKey?.let { imageFiles[it] }
            val alt = escape(block.alt ?: "Figure")
            if (src != null) {
                """<figure class="picture"><img src="$src" alt="$alt">${caption(block.alt)}</figure>"""
            } else {
                """<p class="body">$alt</p>"""
            }
        }
        BlockStyle.Region -> {
            val src = regionFiles[index]
            if (src != null) {
                """<figure class="region"><img src="$src" alt="${escape(block.text.ifBlank { "Kept as original page crop" })}"><figcaption>Kept as a crop of the original page</figcaption></figure>"""
            } else {
                """<p class="body">${escape(block.text)}</p>"""
            }
        }
    }
}

private fun caption(alt: String?): String {
    return if (alt.isNullOrBlank()) "" else """<div class="caption">${escape(alt)}</div>"""
}

private fun copyLiterata(target: Path) {
    Files.createDirectories(target)
    val sourceDir = literataDir() ?: return
    listOf("literata_regular.ttf", "literata_italic.ttf", "literata_semibold.ttf").forEach { name ->
        val source = sourceDir.resolve(name)
        if (source.exists()) Files.copy(source, target.resolve(name), java.nio.file.StandardCopyOption.REPLACE_EXISTING)
    }
}

private fun literataDir(): Path? {
    val candidates = listOfNotNull(
        System.getProperty("odu.literata")?.let { Path.of(it) },
        Path.of("app/src/main/res/font"),
        Path.of("../app/src/main/res/font"),
    )
    return candidates.firstOrNull { it.resolve("literata_regular.ttf").exists() }
}

private fun escape(text: String): String {
    return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")
}
