package com.yajana.odu.update

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

const val UPDATE_CHECK_INTERVAL_MS = 24L * 60L * 60L * 1000L

fun updateCheckDue(
    lastCheckedAt: Long,
    now: Long,
    intervalMs: Long = UPDATE_CHECK_INTERVAL_MS,
): Boolean {
    if (lastCheckedAt <= 0L) return true
    return now - lastCheckedAt >= intervalMs
}

interface CheckSchedule {
    suspend fun lastCheckedAt(): Long
    suspend fun markChecked(now: Long)
}

private val Context.updateStore by preferencesDataStore(name = "odu-updates")

class UpdateSchedule(context: Context) : CheckSchedule {
    private val store = context.applicationContext.updateStore

    override suspend fun lastCheckedAt(): Long {
        return store.data.map { prefs -> prefs[LAST_CHECKED_AT] ?: 0L }.first()
    }

    override suspend fun markChecked(now: Long) {
        store.edit { prefs -> prefs[LAST_CHECKED_AT] = now }
    }

    private companion object {
        val LAST_CHECKED_AT = longPreferencesKey("last_checked_at")
    }
}
