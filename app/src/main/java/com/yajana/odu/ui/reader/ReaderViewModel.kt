package com.yajana.odu.ui.reader

import android.app.Application
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.CreationExtras
import com.yajana.odu.data.Library
import com.yajana.odu.data.LineSpacing
import com.yajana.odu.data.PageMargin
import com.yajana.odu.data.ReaderTheme
import com.yajana.odu.data.ViewMode
import com.yajana.odu.pdf.PageImages
import com.yajana.odu.pdf.PdfTexts
import com.yajana.odu.pdf.ReflowCache
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import odu.reflow.ReadingBlock
import odu.reflow.ReadingOrder

data class ReaderUiState(
    val title: String = "",
    val mode: ViewMode = ViewMode.Reflow,
    val blocks: List<ReadingBlock>? = null,
    val pageCount: Int = 0,
    val pageIndex: Int = 0,
    val blockIndex: Int = 0,
    val extracting: Boolean = true,
    val extractPage: Int = 0,
    val extractTotal: Int = 0,
    val error: String? = null,
    val fontScale: Float = 1f,
    val theme: ReaderTheme = ReaderTheme.System,
    val margin: PageMargin = PageMargin.Medium,
    val lineSpacing: LineSpacing = LineSpacing.Medium,
)

class ReaderViewModel(
    app: Application,
    private val documentId: String,
) : AndroidViewModel(app) {
    private val library = Library(app)
    private val cache = ReflowCache(library)
    private var persistJob: Job? = null
    private var initialPage = 0
    private var initialBlock = 0

    private val _state = MutableStateFlow(ReaderUiState())
    val state = _state.asStateFlow()

    var pages: PageImages? = null
        private set

    var pictures by mutableStateOf<Map<String, Bitmap>>(emptyMap())
        private set

    var pageJump by mutableStateOf<PageJump?>(null)
        private set

    private var jumpSerial = 0L

    init {
        viewModelScope.launch {
            library.settings.collect { settings ->
                _state.update {
                    it.copy(
                        fontScale = settings.fontScale,
                        theme = settings.theme,
                        margin = settings.margin,
                        lineSpacing = settings.lineSpacing,
                    )
                }
            }
        }
        viewModelScope.launch { open() }
    }

    fun setMode(mode: ViewMode) {
        _state.update { current ->
            val blockIndex = current.blocks?.let { blocks ->
                if (mode == ViewMode.Reflow) blockIndexForPage(blocks, current.pageIndex) else current.blockIndex
            } ?: current.blockIndex
            current.copy(mode = mode, blockIndex = blockIndex)
        }
        rememberPlace()
    }

    fun onReflowVisible(index: Int) {
        val blocks = _state.value.blocks ?: return
        val page = blocks.getOrNull(index)?.pageIndex ?: return
        if (index == _state.value.blockIndex && page == _state.value.pageIndex) return
        _state.update { it.copy(blockIndex = index, pageIndex = page) }
        rememberPlace()
    }

    fun onPageVisible(index: Int) {
        if (index == _state.value.pageIndex) return
        val blocks = _state.value.blocks
        val blockIndex = blocks?.let { blockIndexForPage(it, index) } ?: _state.value.blockIndex
        _state.update { it.copy(pageIndex = index, blockIndex = blockIndex) }
        rememberPlace()
    }

    fun setTheme(theme: ReaderTheme) {
        viewModelScope.launch { library.setTheme(theme) }
    }

    fun focusPage(page: Int) {
        pageJump = PageJump(page, ++jumpSerial)
        onPageVisible(page)
    }

    fun consumePageJump(id: Long) {
        if (pageJump?.id == id) pageJump = null
    }

    fun setFontScale(scale: Float) {
        viewModelScope.launch { library.setFontScale(scale) }
    }

    fun setMargin(margin: PageMargin) {
        viewModelScope.launch { library.setMargin(margin) }
    }

    fun setLineSpacing(spacing: LineSpacing) {
        viewModelScope.launch { library.setLineSpacing(spacing) }
    }

    override fun onCleared() {
        val snapshot = _state.value
        val images = pages
        pages = null
        persistJob?.cancel()
        cleanup.launch {
            runCatching {
                library.updatePlace(documentId, snapshot.pageIndex, snapshot.blockIndex, snapshot.mode)
            }
            images?.close()
        }
    }

    private suspend fun open() {
        val record = library.find(documentId)
        val file = library.pdfFile(documentId)
        if (record == null || !file.exists()) {
            _state.update { it.copy(extracting = false, error = "This PDF is no longer on the device.") }
            return
        }
        initialPage = record.pageIndex
        initialBlock = record.blockIndex
        val images = try {
            withContext(Dispatchers.IO) { PageImages(file) }
        } catch (_: Exception) {
            _state.update { it.copy(extracting = false, error = "This PDF could not be opened.", title = record.title) }
            return
        }
        pages = images
        val pageCount = images.pageCount
        val pageIndex = record.pageIndex.coerceIn(0, (pageCount - 1).coerceAtLeast(0))
        _state.update {
            it.copy(
                title = record.title,
                mode = record.viewMode,
                pageCount = pageCount,
                pageIndex = pageIndex,
                blockIndex = record.blockIndex,
                error = null,
            )
        }
        library.updatePlace(documentId, pageIndex, record.blockIndex, record.viewMode, pageCount)
        val cached = withContext(Dispatchers.IO) { cache.read(documentId, file) }
        if (cached != null) {
            pictures = loadPictures()
            publish(cached)
            return
        }
        val blocks = try {
            withContext(Dispatchers.IO) {
                val extracted = PdfTexts.extract(getApplication(), file) { page, total ->
                    _state.update { it.copy(extractPage = page + 1, extractTotal = total) }
                }
                ReadingOrder.build(extracted.pages).also {
                    storePictures(extracted.images)
                }
            }
        } catch (_: Exception) {
            _state.update { it.copy(extracting = false, blocks = emptyList(), error = null) }
            return
        }
        withContext(Dispatchers.IO) { runCatching { cache.write(documentId, file, blocks) } }
        publish(blocks)
    }

    private fun publish(blocks: List<ReadingBlock>) {
        _state.update { current ->
            val blockIndex = if (blocks.isEmpty() || current.pageIndex == initialPage) {
                initialBlock.coerceIn(0, blocks.lastIndex.coerceAtLeast(0))
            } else {
                blockIndexForPage(blocks, current.pageIndex)
            }
            current.copy(blocks = blocks, blockIndex = blockIndex, extracting = false)
        }
    }

    private fun blockIndexForPage(blocks: List<ReadingBlock>, pageIndex: Int): Int {
        if (blocks.isEmpty()) return 0
        val atOrAfter = blocks.indexOfFirst { it.pageIndex >= pageIndex }
        return if (atOrAfter >= 0) atOrAfter else blocks.lastIndex
    }

    private fun storePictures(images: List<Pair<String, Bitmap>>) {
        images.forEach { (key, bitmap) ->
            library.imageFile(documentId, key).outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 90, it) }
        }
        pictures = images.toMap()
    }

    private fun loadPictures(): Map<String, Bitmap> {
        return library.imageFiles(documentId).mapNotNull { file ->
            BitmapFactory.decodeFile(file.absolutePath)?.let { file.nameWithoutExtension to it }
        }.toMap()
    }

    private fun rememberPlace() {
        val snapshot = _state.value
        val place = Place(snapshot.pageIndex, snapshot.blockIndex, snapshot.mode)
        persistJob?.cancel()
        persistJob = viewModelScope.launch {
            delay(350)
            library.updatePlace(documentId, place.page, place.block, place.mode)
        }
    }

    private data class Place(val page: Int, val block: Int, val mode: ViewMode)

    companion object {
        private val cleanup = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        fun factory(documentId: String): ViewModelProvider.Factory {
            return object : ViewModelProvider.Factory {
                override fun <T : ViewModel> create(modelClass: Class<T>, extras: CreationExtras): T {
                    val app = checkNotNull(extras[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY])
                    @Suppress("UNCHECKED_CAST")
                    return ReaderViewModel(app, documentId) as T
                }
            }
        }
    }
}

data class PageJump(val page: Int, val id: Long)
