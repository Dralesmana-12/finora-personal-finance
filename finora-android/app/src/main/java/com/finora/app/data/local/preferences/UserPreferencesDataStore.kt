package com.finora.app.data.local.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.finora.app.BuildConfig
import com.finora.app.domain.model.FinoraUser
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.finoraDataStore: DataStore<Preferences> by preferencesDataStore(name = "finora_prefs")

enum class ThemeMode {
    SYSTEM, LIGHT, DARK
}

@Singleton
class UserPreferencesDataStore @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private object Keys {
        val HIDE_BALANCE = booleanPreferencesKey("hide_balance")
        val GAS_WEB_APP_URL = stringPreferencesKey("gas_web_app_url")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val USER_EMAIL = stringPreferencesKey("user_email")
        val USER_NAME = stringPreferencesKey("user_name")
        val USER_PICTURE = stringPreferencesKey("user_picture")
        val ID_TOKEN = stringPreferencesKey("google_id_token")
        val LAST_SYNC_EPOCH_MS = longPreferencesKey("last_sync_epoch_ms")
    }

    val hideBalanceFlow: Flow<Boolean> = context.finoraDataStore.data.map { prefs ->
        prefs[Keys.HIDE_BALANCE] ?: false
    }

    val gasWebAppUrlFlow: Flow<String> = context.finoraDataStore.data.map { prefs ->
        val saved = prefs[Keys.GAS_WEB_APP_URL].orEmpty().trim()
        saved.ifEmpty { BuildConfig.DEFAULT_GAS_WEB_APP_URL }
    }

    val themeModeFlow: Flow<ThemeMode> = context.finoraDataStore.data.map { prefs ->
        when (prefs[Keys.THEME_MODE]) {
            ThemeMode.LIGHT.name -> ThemeMode.LIGHT
            ThemeMode.DARK.name -> ThemeMode.DARK
            else -> ThemeMode.SYSTEM
        }
    }

    val currentUserFlow: Flow<FinoraUser?> = context.finoraDataStore.data.map { prefs ->
        val email = prefs[Keys.USER_EMAIL].orEmpty()
        if (email.isBlank()) {
            null
        } else {
            FinoraUser(
                email = email,
                name = prefs[Keys.USER_NAME].orEmpty().ifBlank { email },
                pictureUrl = prefs[Keys.USER_PICTURE].orEmpty()
            )
        }
    }

    val lastSyncEpochMsFlow: Flow<Long> = context.finoraDataStore.data.map { prefs ->
        prefs[Keys.LAST_SYNC_EPOCH_MS] ?: 0L
    }

    suspend fun getGasWebAppUrl(): String = gasWebAppUrlFlow.first()

    suspend fun getIdToken(): String = context.finoraDataStore.data.first()[Keys.ID_TOKEN].orEmpty()

    suspend fun setHideBalance(hide: Boolean) {
        context.finoraDataStore.edit { it[Keys.HIDE_BALANCE] = hide }
    }

    suspend fun setGasWebAppUrl(url: String) {
        context.finoraDataStore.edit { it[Keys.GAS_WEB_APP_URL] = url.trim() }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.finoraDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun saveUserSession(user: FinoraUser, idToken: String) {
        context.finoraDataStore.edit { prefs ->
            prefs[Keys.USER_EMAIL] = user.email
            prefs[Keys.USER_NAME] = user.name
            prefs[Keys.USER_PICTURE] = user.pictureUrl
            prefs[Keys.ID_TOKEN] = idToken
        }
    }

    suspend fun clearUserSession() {
        context.finoraDataStore.edit { prefs ->
            prefs.remove(Keys.USER_EMAIL)
            prefs.remove(Keys.USER_NAME)
            prefs.remove(Keys.USER_PICTURE)
            prefs.remove(Keys.ID_TOKEN)
        }
    }

    suspend fun updateLastSync(epochMs: Long) {
        context.finoraDataStore.edit { it[Keys.LAST_SYNC_EPOCH_MS] = epochMs }
    }
}
