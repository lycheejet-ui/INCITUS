package com.incitus.data.datastore

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.retryWhen
import java.io.IOException

/**
 * 设置项(§9.4)。
 */
data class SettingsData(
    /** 0 = 陶土橙(默认) / 1 = 雾霾蓝 / 2 = 鼠尾草绿 / 3 = 灰紫 / 4 = 燕麦 */
    val colorTheme: Int = 0,
    val useDynamicColor: Boolean = false,
    /** 0 = 关 / 1 = 弱 / 2 = 强 */
    val vibrationLevel: Int = 2,
    val audioEnabled: Boolean = true,
    val hasShownOnboarding: Boolean = false,
    /** -1 = 内置默认计划 */
    val preferredPlanId: Long = -1L,
    /** v3.0:0 = 跟随系统 / 1 = 强制亮 / 2 = 强制暗 */
    val useDarkTheme: Int = 0
) {
    /** 结合系统深色状态解析最终是否深色。 */
    fun resolveDark(systemDark: Boolean): Boolean = when (useDarkTheme) {
        1 -> false
        2 -> true
        else -> systemDark
    }
}

private val Context.incitusDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "incitus_settings"
)

class SettingsRepository internal constructor(
    private val dataStore: DataStore<Preferences>
) {

    private companion object {
        /** 首次重试 250ms,随后指数退避,单次最长 5s。 */
        const val BASE_RETRY_DELAY_MS = 250L
        const val MAX_RETRY_DELAY_MS = 5_000L
    }

    constructor(context: Context) : this(context.incitusDataStore)

    private object Keys {
        val COLOR_THEME = intPreferencesKey("colorTheme")
        val USE_DYNAMIC_COLOR = booleanPreferencesKey("useDynamicColor")
        val VIBRATION_LEVEL = intPreferencesKey("vibrationLevel")
        val AUDIO_ENABLED = booleanPreferencesKey("audioEnabled")
        val HAS_SHOWN_ONBOARDING = booleanPreferencesKey("hasShownOnboarding")
        val PREFERRED_PLAN_ID = longPreferencesKey("preferredPlanId")
        val USE_DARK_THEME = intPreferencesKey("useDarkTheme")
    }

    @Volatile
    private var lastKnown: SettingsData = SettingsData()

    /**
     * 设置流。
     *
     * 早期实现用 `.catch { emit(lastKnown) }` 兜底 IO 异常,但 `catch` 会在发射兜底值后
     * **终止整条流**——此后 `edit()` 的写入不再被观察,设置项会永久冻结到进程重启。
     * 现在改为 `retryWhen` 指数退避重试:异常期间 UI 继续显示 [lastKnown],恢复后自动接上。
     */
    val settings: Flow<SettingsData> = dataStore.data
        .map { prefs ->
            SettingsData(
                colorTheme = prefs[Keys.COLOR_THEME] ?: 0,
                useDynamicColor = prefs[Keys.USE_DYNAMIC_COLOR] ?: false,
                vibrationLevel = prefs[Keys.VIBRATION_LEVEL] ?: 2,
                audioEnabled = prefs[Keys.AUDIO_ENABLED] ?: true,
                hasShownOnboarding = prefs[Keys.HAS_SHOWN_ONBOARDING] ?: false,
                preferredPlanId = prefs[Keys.PREFERRED_PLAN_ID] ?: -1L,
                useDarkTheme = prefs[Keys.USE_DARK_THEME] ?: 0
            ).also { lastKnown = it }
        }
        .retryWhen { cause, attempt ->
            if (cause !is IOException) return@retryWhen false
            val shift = attempt.coerceAtMost(4L).toInt()
            delay(minOf(MAX_RETRY_DELAY_MS, BASE_RETRY_DELAY_MS shl shift))
            true
        }
        .catch { e ->
            // 仅非 IO 异常(或重试被终止)会走到这里,此时向上抛出,避免静默失败
            if (e is IOException) emit(lastKnown) else throw e
        }

    suspend fun setColorTheme(value: Int) = edit { it[Keys.COLOR_THEME] = value }

    suspend fun setUseDynamicColor(value: Boolean) = edit { it[Keys.USE_DYNAMIC_COLOR] = value }

    suspend fun setVibrationLevel(value: Int) = edit { it[Keys.VIBRATION_LEVEL] = value }

    suspend fun setAudioEnabled(value: Boolean) = edit { it[Keys.AUDIO_ENABLED] = value }

    suspend fun setHasShownOnboarding(value: Boolean) = edit { it[Keys.HAS_SHOWN_ONBOARDING] = value }

    suspend fun setPreferredPlanId(value: Long) = edit { it[Keys.PREFERRED_PLAN_ID] = value }

    suspend fun setUseDarkTheme(value: Int) = edit { it[Keys.USE_DARK_THEME] = value }

    private suspend fun edit(block: (androidx.datastore.preferences.core.MutablePreferences) -> Unit) {
        dataStore.edit { block(it) }
    }
}
