package com.yajana.odu.ui.home

import android.app.Application
import android.content.Intent
import android.net.Uri
import android.os.Build
import java.io.File
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.yajana.odu.data.DocumentRecord
import com.yajana.odu.data.Library
import com.yajana.odu.data.ReaderTheme
import com.yajana.odu.data.ViewMode
import com.yajana.odu.pdf.ImportException
import com.yajana.odu.pdf.Importer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

data class HomeStatus(
    val busy: String? = null,
    val progress: Float? = null,
    val error: String? = null,
)

class AppViewModel(app: Application) : AndroidViewModel(app) {
    private val library = Library(app)
    private val importer = Importer(app, library)
    private val gate = Mutex()
    private var handledIntent: String? = null
    private val removal = DeferredRemoval<DocumentRecord> { it.id }

    private val storedDocuments = library.documents
    private val pendingRemoval = MutableStateFlow<DocumentRecord?>(null)

    val documents = combine(storedDocuments, pendingRemoval) { records, pending ->
        if (pending == null) records else records.filterNot { it.id == pending.id }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val theme = library.settings.map { it.theme }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ReaderTheme.System)

    val removalPrompt = pendingRemoval.asStateFlow()

    private val _status = MutableStateFlow(HomeStatus())
    val status = _status.asStateFlow()

    private val _opened = MutableSharedFlow<String>(extraBufferCapacity = 1)
    val opened = _opened.asSharedFlow()

    fun openUrl(raw: String) {
        launchImport("Downloading PDF…") { importer.importUrl(raw) { fraction -> report(fraction) } }
    }

    fun openUri(uri: Uri) {
        launchImport("Opening PDF…") { importer.importUri(uri) }
    }

    fun acceptIntent(intent: Intent, force: Boolean) {
        val key = intentKey(intent) ?: return
        if (!force && key == handledIntent) return
        handledIntent = key
        launchImport("Opening PDF…") {
            importer.importIntent(intent) { fraction -> report(fraction) }
                ?: throw ImportException("That share did not include a PDF.")
        }
    }

    fun dismissError() {
        _status.update { it.copy(error = null) }
    }

    fun remove(record: DocumentRecord) {
        viewModelScope.launch {
            val replaced = removal.request(record)
            pendingRemoval.value = record
            if (replaced != null) library.remove(replaced.id)
        }
    }

    fun undoRemove() {
        removal.undo()
        pendingRemoval.value = null
    }

    fun commitRemoval(id: String) {
        viewModelScope.launch {
            val pending = removal.takeIf(id) ?: return@launch
            pendingRemoval.value = removal.pending
            library.remove(pending.id)
        }
    }

    suspend fun persistViewMode(record: DocumentRecord, viewMode: ViewMode) {
        val place = openPlace(record, viewMode)
        library.updatePlace(place.id, place.pageIndex, place.blockIndex, place.viewMode, place.pageCount)
    }

    fun documentFile(id: String): File = library.pdfFile(id)

    fun setTheme(theme: ReaderTheme) {
        viewModelScope.launch { library.setTheme(theme) }
    }

    override fun onCleared() {
        val pending = removal.take()
        pendingRemoval.value = null
        if (pending != null) {
            cleanup.launch { library.remove(pending.id) }
        }
        super.onCleared()
    }

    private fun report(fraction: Float?) {
        _status.update { it.copy(progress = fraction) }
    }

    private fun launchImport(label: String, block: suspend () -> String) {
        viewModelScope.launch {
            gate.withLock {
                _status.value = HomeStatus(busy = label)
                try {
                    val id = block()
                    _status.value = HomeStatus()
                    _opened.emit(id)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (error: ImportException) {
                    _status.value = HomeStatus(error = error.message)
                } catch (_: Exception) {
                    _status.value = HomeStatus(error = "Could not open that PDF.")
                }
            }
        }
    }

    private fun intentKey(intent: Intent): String? {
        val action = intent.action ?: return null
        if (action != Intent.ACTION_VIEW && action != Intent.ACTION_SEND) return null
        val target = when (action) {
            Intent.ACTION_VIEW -> intent.dataString
            else -> streamUri(intent)?.toString()
        } ?: return null
        return "$action:$target"
    }

    private fun streamUri(intent: Intent): Uri? {
        return if (Build.VERSION.SDK_INT >= 33) {
            intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(Intent.EXTRA_STREAM)
        }
    }

    private companion object {
        private val cleanup = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    }
}
