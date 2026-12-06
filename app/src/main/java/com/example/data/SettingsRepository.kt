package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.kline.KlineSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "basuni_scen_prefs")

data class ScanHistoryRecord(
    val id: Long,
    val timestamp: String,
    val modelName: String,
    val chassisCode: String,
    val actionType: String, // "READ" or "RENEW"
    val idTagNineDigits: String, // 9 digits or "KOSONG"
    val rawHex: String,
) {
    fun serialize(): String = listOf(
        id.toString(),
        timestamp.replace("|", "/"),
        modelName.replace("|", "/"),
        chassisCode.replace("|", "/"),
        actionType.replace("|", "/"),
        idTagNineDigits.replace("|", "/"),
        rawHex.replace("|", "/"),
    ).joinToString("|")

    companion object {
        fun deserialize(line: String): ScanHistoryRecord? {
            val parts = line.split("|")
            if (parts.size < 7) return null
            return ScanHistoryRecord(
                id = parts[0].toLongOrNull() ?: return null,
                timestamp = parts[1],
                modelName = parts[2],
                chassisCode = parts[3],
                actionType = parts[4],
                idTagNineDigits = parts[5],
                rawHex = parts[6],
            )
        }
    }
}

class SettingsRepository(private val context: Context) {

    private object Keys {
        val BAUD_RATE = intPreferencesKey("baud_rate")
        val WAKEUP_LOW_MS = intPreferencesKey("wakeup_low_ms")
        val WAKEUP_HIGH_MS = intPreferencesKey("wakeup_high_ms")
        val INTER_FRAME_MS = intPreferencesKey("inter_frame_ms")
        val RESPONSE_TIMEOUT_MS = intPreferencesKey("response_timeout_ms")
        val ECHO_CANCEL = booleanPreferencesKey("echo_cancel")
        val DTR_RTS_POWER = booleanPreferencesKey("dtr_rts_power")
        val AUTO_VERIFY_RENEW = booleanPreferencesKey("auto_verify_renew")
        val SELECTED_MODEL_ID = stringPreferencesKey("selected_model_id")
        val CUSTOM_READ_HEX = stringPreferencesKey("custom_read_hex")
        val CUSTOM_RENEW_HEX = stringPreferencesKey("custom_renew_hex")
        val DARK_THEME = booleanPreferencesKey("dark_theme")
        val HISTORY_BLOB = stringPreferencesKey("history_blob")
    }

    val settingsFlow: Flow<KlineSettings> = context.dataStore.data.map { prefs ->
        KlineSettings(
            baudRate = prefs[Keys.BAUD_RATE] ?: 10400,
            wakeupLowMs = prefs[Keys.WAKEUP_LOW_MS] ?: 70,
            wakeupHighMs = prefs[Keys.WAKEUP_HIGH_MS] ?: 120,
            interFrameDelayMs = prefs[Keys.INTER_FRAME_MS] ?: 25,
            responseTimeoutMs = prefs[Keys.RESPONSE_TIMEOUT_MS] ?: 320,
            echoCancelEnabled = prefs[Keys.ECHO_CANCEL] ?: true,
            dtrRtsPowerEnabled = prefs[Keys.DTR_RTS_POWER] ?: true,
            autoVerifyAfterRenew = prefs[Keys.AUTO_VERIFY_RENEW] ?: true,
            selectedModelId = prefs[Keys.SELECTED_MODEL_ID] ?: "auto_all",
            customReadHex = prefs[Keys.CUSTOM_READ_HEX] ?: "",
            customRenewHex = prefs[Keys.CUSTOM_RENEW_HEX] ?: "",
        )
    }

    val darkThemeFlow: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[Keys.DARK_THEME] ?: true
    }

    val historyFlow: Flow<List<ScanHistoryRecord>> = context.dataStore.data.map { prefs ->
        val blob = prefs[Keys.HISTORY_BLOB].orEmpty()
        if (blob.isBlank()) {
            emptyList()
        } else {
            blob.lines().mapNotNull { ScanHistoryRecord.deserialize(it) }
        }
    }

    suspend fun updateSettings(transform: (KlineSettings) -> KlineSettings) {
        context.dataStore.edit { prefs ->
            val current = KlineSettings(
                baudRate = prefs[Keys.BAUD_RATE] ?: 10400,
                wakeupLowMs = prefs[Keys.WAKEUP_LOW_MS] ?: 70,
                wakeupHighMs = prefs[Keys.WAKEUP_HIGH_MS] ?: 120,
                interFrameDelayMs = prefs[Keys.INTER_FRAME_MS] ?: 25,
                responseTimeoutMs = prefs[Keys.RESPONSE_TIMEOUT_MS] ?: 320,
                echoCancelEnabled = prefs[Keys.ECHO_CANCEL] ?: true,
                dtrRtsPowerEnabled = prefs[Keys.DTR_RTS_POWER] ?: true,
                autoVerifyAfterRenew = prefs[Keys.AUTO_VERIFY_RENEW] ?: true,
                selectedModelId = prefs[Keys.SELECTED_MODEL_ID] ?: "auto_all",
                customReadHex = prefs[Keys.CUSTOM_READ_HEX] ?: "",
                customRenewHex = prefs[Keys.CUSTOM_RENEW_HEX] ?: "",
            )
            val next = transform(current)
            prefs[Keys.BAUD_RATE] = next.baudRate
            prefs[Keys.WAKEUP_LOW_MS] = next.wakeupLowMs
            prefs[Keys.WAKEUP_HIGH_MS] = next.wakeupHighMs
            prefs[Keys.INTER_FRAME_MS] = next.interFrameDelayMs
            prefs[Keys.RESPONSE_TIMEOUT_MS] = next.responseTimeoutMs
            prefs[Keys.ECHO_CANCEL] = next.echoCancelEnabled
            prefs[Keys.DTR_RTS_POWER] = next.dtrRtsPowerEnabled
            prefs[Keys.AUTO_VERIFY_RENEW] = next.autoVerifyAfterRenew
            prefs[Keys.SELECTED_MODEL_ID] = next.selectedModelId
            prefs[Keys.CUSTOM_READ_HEX] = next.customReadHex
            prefs[Keys.CUSTOM_RENEW_HEX] = next.customRenewHex
        }
    }

    suspend fun setDarkTheme(enabled: Boolean) {
        context.dataStore.edit { it[Keys.DARK_THEME] = enabled }
    }

    suspend fun appendHistory(record: ScanHistoryRecord) {
        context.dataStore.edit { prefs ->
            val existing = prefs[Keys.HISTORY_BLOB].orEmpty()
                .lines()
                .mapNotNull { ScanHistoryRecord.deserialize(it) }
            val updated = (listOf(record) + existing).take(40)
            prefs[Keys.HISTORY_BLOB] = updated.joinToString("\n") { it.serialize() }
        }
    }

    suspend fun clearHistory() {
        context.dataStore.edit { it.remove(Keys.HISTORY_BLOB) }
    }
}
