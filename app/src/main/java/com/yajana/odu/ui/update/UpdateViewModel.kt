package com.yajana.odu.ui.update

import android.app.Application
import android.content.ActivityNotFoundException
import android.content.Intent
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.yajana.odu.BuildConfig
import com.yajana.odu.R
import com.yajana.odu.update.CheckResult
import com.yajana.odu.update.GithubReleases
import com.yajana.odu.update.UpdateChecker
import com.yajana.odu.update.UpdateDownloadException
import com.yajana.odu.update.UpdateInstaller
import com.yajana.odu.update.UpdateSchedule
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

data class UpdateOffer(
    val versionName: String,
    val notes: String,
    val apkUrl: String,
    val apkName: String,
)

data class UpdateUiState(
    val checking: Boolean = false,
    val downloading: Boolean = false,
    val progress: Float? = null,
    val offer: UpdateOffer? = null,
    val message: String? = null,
)

class UpdateViewModel(private val app: Application) : AndroidViewModel(app) {
    private val installer = UpdateInstaller(app)
    private val checker = UpdateChecker(
        installedVersion = BuildConfig.VERSION_NAME,
        releases = GithubReleases(userAgent = "Odu/${BuildConfig.VERSION_NAME}"),
        schedule = UpdateSchedule(app),
    )
    private val gate = Mutex()
    private var launchStarted = false
    private var manualRequest = 0
    private var waitingForPermission = false
    private var installJob: Job? = null

    private val _state = MutableStateFlow(UpdateUiState())
    val state = _state.asStateFlow()

    private val _openSettings = MutableSharedFlow<Intent>(extraBufferCapacity = 1)
    val openSettings = _openSettings.asSharedFlow()

    fun checkOnLaunch() {
        if (launchStarted) return
        launchStarted = true
        viewModelScope.launch {
            gate.withLock {
                val result = runCheck(manual = false)
                val current = _state.value
                if (result is CheckResult.Update && current.offer == null && current.message == null && !current.checking) {
                    _state.update { it.copy(offer = result.toOffer()) }
                }
            }
        }
    }

    fun checkNow() {
        if (_state.value.downloading) return
        val request = ++manualRequest
        viewModelScope.launch {
            gate.withLock {
                if (request != manualRequest) return@withLock
                _state.update { it.copy(checking = true, message = null) }
                val result = runCheck(manual = true)
                if (request != manualRequest) return@withLock
                when (result) {
                    is CheckResult.Update -> _state.update {
                        it.copy(checking = false, offer = result.toOffer(), message = null)
                    }
                    CheckResult.UpToDate -> _state.update {
                        it.copy(
                            checking = false,
                            offer = null,
                            message = app.getString(R.string.update_up_to_date, BuildConfig.VERSION_NAME),
                        )
                    }
                    CheckResult.Skipped -> _state.update { it.copy(checking = false) }
                    is CheckResult.Unavailable -> _state.update {
                        it.copy(checking = false, message = unavailableMessage(result.reason))
                    }
                }
            }
        }
    }

    fun dismissChecking() {
        manualRequest++
        _state.update { it.copy(checking = false) }
    }

    fun dismissMessage() {
        _state.update { it.copy(message = null) }
    }

    fun dismissOffer() {
        installJob?.cancel()
        installJob = null
        waitingForPermission = false
        _state.update { it.copy(offer = null, downloading = false, progress = null, message = null) }
    }

    fun installOffer() {
        val offer = _state.value.offer ?: return
        if (_state.value.downloading) return
        if (!installer.allowed()) {
            if (waitingForPermission) return
            waitingForPermission = true
            viewModelScope.launch { _openSettings.emit(installer.settingsIntent()) }
            return
        }
        downloadAndInstall(offer)
    }

    fun onInstallPermissionReturned() {
        waitingForPermission = false
        val offer = _state.value.offer ?: return
        if (!installer.allowed()) {
            _state.update { it.copy(message = app.getString(R.string.update_permission)) }
            return
        }
        downloadAndInstall(offer)
    }

    private fun downloadAndInstall(offer: UpdateOffer) {
        installJob?.cancel()
        installJob = viewModelScope.launch {
            _state.update { it.copy(downloading = true, progress = null, message = null) }
            try {
                val apk = installer.download(offer.apkUrl, offer.apkName) { fraction ->
                    _state.update { it.copy(progress = fraction?.coerceIn(0f, 1f)) }
                }
                _state.update { it.copy(downloading = false, progress = null) }
                installer.install(apk)
            } catch (cancelled: CancellationException) {
                _state.update { it.copy(downloading = false, progress = null) }
                throw cancelled
            } catch (_: ActivityNotFoundException) {
                _state.update {
                    it.copy(downloading = false, progress = null, message = app.getString(R.string.update_installer))
                }
            } catch (error: UpdateDownloadException) {
                _state.update {
                    it.copy(downloading = false, progress = null, message = downloadMessage(error.reason))
                }
            } catch (_: Exception) {
                _state.update {
                    it.copy(downloading = false, progress = null, message = app.getString(R.string.update_download_failed))
                }
            }
        }
    }

    private suspend fun runCheck(manual: Boolean): CheckResult {
        return try {
            checker.check(manual)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            CheckResult.Unavailable(CheckResult.Reason.Network)
        } catch (_: LinkageError) {
            CheckResult.Unavailable(CheckResult.Reason.Network)
        }
    }

    private fun unavailableMessage(reason: CheckResult.Reason): String {
        val res = when (reason) {
            CheckResult.Reason.Network -> R.string.update_network
            CheckResult.Reason.RateLimited -> R.string.update_rate_limited
            CheckResult.Reason.NoRelease -> R.string.update_no_release
            CheckResult.Reason.NoApk -> R.string.update_no_apk
            CheckResult.Reason.Unreadable -> R.string.update_unreadable
        }
        return app.getString(res)
    }

    private fun downloadMessage(reason: UpdateDownloadException.Reason): String {
        val res = when (reason) {
            UpdateDownloadException.Reason.Network -> R.string.update_download_failed
            UpdateDownloadException.Reason.NotApk -> R.string.update_not_apk
            UpdateDownloadException.Reason.TooLarge -> R.string.update_too_large
        }
        return app.getString(res)
    }

    private fun CheckResult.Update.toOffer(): UpdateOffer {
        return UpdateOffer(versionName = versionName, notes = notes, apkUrl = apkUrl, apkName = apkName)
    }
}
