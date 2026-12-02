package com.yajana.odu.update

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateCheckerTest {
    @Test
    fun aNewInstallChecksOnTheFirstLaunch() = runBlocking {
        val releases = FakeReleases(ReleaseFetch.NotFound)
        val checker = checker(releases, FakeSchedule(last = 0), now = 10)
        assertEquals(CheckResult.Unavailable(CheckResult.Reason.NoRelease), checker.check(manual = false))
        assertEquals(1, releases.calls)
    }

    @Test
    fun launchCheckWaitsADayAndDoesNotFetch() = runBlocking {
        val releases = FakeReleases(ReleaseFetch.NotFound)
        val schedule = FakeSchedule(last = 1_000)
        val checker = checker(releases, schedule, now = 1_000 + UPDATE_CHECK_INTERVAL_MS - 1)
        assertEquals(CheckResult.Skipped, checker.check(manual = false))
        assertEquals(0, releases.calls)
        assertEquals(0, schedule.marks)
    }

    @Test
    fun launchCheckFetchesAgainAfterADay() = runBlocking {
        val releases = FakeReleases(release("v1.2.0"))
        val schedule = FakeSchedule(last = 1_000)
        val checker = checker(releases, schedule, now = 1_000 + UPDATE_CHECK_INTERVAL_MS)
        val result = checker.check(manual = false) as CheckResult.Update
        assertEquals("1.2.0", result.versionName)
        assertEquals(1, releases.calls)
        assertEquals(1, schedule.marks)
    }

    @Test
    fun manualCheckRunsInsideTheQuietPeriod() = runBlocking {
        val releases = FakeReleases(release("v1.0.0"))
        val schedule = FakeSchedule(last = 5_000)
        val checker = checker(releases, schedule, now = 5_100)
        assertEquals(CheckResult.UpToDate, checker.check(manual = true))
        assertEquals(1, releases.calls)
        assertEquals(1, schedule.marks)
    }

    @Test
    fun networkAndRateLimitsAreRetriedNextLaunch() = runBlocking {
        val network = checker(FakeReleases(ReleaseFetch.Failed), FakeSchedule(), now = 10)
        assertEquals(CheckResult.Unavailable(CheckResult.Reason.Network), network.check(manual = false))
        val limited = FakeSchedule()
        val rateLimited = checker(FakeReleases(ReleaseFetch.RateLimited), limited, now = 10)
        assertEquals(CheckResult.Unavailable(CheckResult.Reason.RateLimited), rateLimited.check(manual = true))
        assertEquals(0, limited.marks)
    }

    @Test
    fun missingReleaseIsQuietUntilTheNextDay() = runBlocking {
        val schedule = FakeSchedule()
        val checker = checker(FakeReleases(ReleaseFetch.NotFound), schedule, now = 20)
        assertEquals(CheckResult.Unavailable(CheckResult.Reason.NoRelease), checker.check(manual = false))
        assertEquals(1, schedule.marks)
        assertTrue(schedule.last == 20L)
    }

    @Test
    fun anUnreadableTagDoesNotLookLikeAnUpdate() = runBlocking {
        val schedule = FakeSchedule()
        val fetched = ReleaseFetch.Release(
            tagName = "nightly",
            notes = "",
            apkName = "odu.apk",
            apkUrl = "https://github.com/YajanaRao/Odu/releases/download/nightly/odu.apk",
        )
        val checker = checker(FakeReleases(fetched), schedule, now = 40)
        assertEquals(CheckResult.Unavailable(CheckResult.Reason.Unreadable), checker.check(manual = true))
        assertEquals(1, schedule.marks)
    }

    @Test
    fun releaseWithoutAnApkIsASettledAnswer() = runBlocking {
        val schedule = FakeSchedule()
        val checker = checker(FakeReleases(ReleaseFetch.NoApk), schedule, now = 30)
        assertEquals(CheckResult.Unavailable(CheckResult.Reason.NoApk), checker.check(manual = true))
        assertEquals(1, schedule.marks)
    }

    private fun checker(releases: FakeReleases, schedule: FakeSchedule, now: Long): UpdateChecker {
        return UpdateChecker(
            installedVersion = "1.0.0",
            releases = releases,
            schedule = schedule,
            now = { now },
        )
    }

    private fun release(tag: String): ReleaseFetch.Release {
        return ReleaseFetch.Release(
            tagName = tag,
            notes = "Notes",
            apkName = "odu.apk",
            apkUrl = "https://github.com/YajanaRao/Odu/releases/download/$tag/odu.apk",
        )
    }

    private class FakeReleases(private val fetch: ReleaseFetch) : LatestReleaseSource {
        var calls = 0
        override suspend fun latest(): ReleaseFetch {
            calls++
            return fetch
        }
    }

    private class FakeSchedule(var last: Long = 0L) : CheckSchedule {
        var marks = 0
        override suspend fun lastCheckedAt(): Long = last
        override suspend fun markChecked(now: Long) {
            marks++
            last = now
        }
    }
}
