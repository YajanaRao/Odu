package com.yajana.odu.update

class UpdateChecker(
    private val installedVersion: String,
    private val releases: LatestReleaseSource,
    private val schedule: CheckSchedule,
    private val now: () -> Long = { System.currentTimeMillis() },
) {
    suspend fun check(manual: Boolean): CheckResult {
        val checkedAt = now()
        if (!manual && !updateCheckDue(schedule.lastCheckedAt(), checkedAt)) {
            return CheckResult.Skipped
        }
        val result = when (val fetched = releases.latest()) {
            is ReleaseFetch.Release -> decide(fetched)
            ReleaseFetch.NotFound -> CheckResult.Unavailable(CheckResult.Reason.NoRelease)
            ReleaseFetch.NoApk -> CheckResult.Unavailable(CheckResult.Reason.NoApk)
            ReleaseFetch.RateLimited -> CheckResult.Unavailable(CheckResult.Reason.RateLimited)
            ReleaseFetch.Unreadable -> CheckResult.Unavailable(CheckResult.Reason.Unreadable)
            ReleaseFetch.Failed -> CheckResult.Unavailable(CheckResult.Reason.Network)
        }
        if (result.settled) schedule.markChecked(checkedAt)
        return result
    }

    private fun decide(release: ReleaseFetch.Release): CheckResult {
        if (!isNewerRelease(release.tagName, installedVersion)) {
            if (SemanticVersion.parse(release.tagName) == null || SemanticVersion.parse(installedVersion) == null) {
                return CheckResult.Unavailable(CheckResult.Reason.Unreadable)
            }
            return CheckResult.UpToDate
        }
        val version = SemanticVersion.parse(release.tagName) ?: return CheckResult.Unavailable(CheckResult.Reason.Unreadable)
        return CheckResult.Update(
            versionName = version.toString(),
            notes = release.notes,
            apkUrl = release.apkUrl,
            apkName = release.apkName,
        )
    }
}

sealed interface CheckResult {
    data class Update(
        val versionName: String,
        val notes: String,
        val apkUrl: String,
        val apkName: String,
    ) : CheckResult

    data object UpToDate : CheckResult
    data object Skipped : CheckResult
    data class Unavailable(val reason: Reason) : CheckResult

    enum class Reason {
        Network,
        RateLimited,
        NoRelease,
        NoApk,
        Unreadable,
    }
}

private val CheckResult.settled: Boolean
    get() = when (this) {
        is CheckResult.Update, CheckResult.UpToDate -> true
        is CheckResult.Unavailable -> reason == CheckResult.Reason.NoRelease ||
            reason == CheckResult.Reason.NoApk ||
            reason == CheckResult.Reason.Unreadable
        CheckResult.Skipped -> false
    }
