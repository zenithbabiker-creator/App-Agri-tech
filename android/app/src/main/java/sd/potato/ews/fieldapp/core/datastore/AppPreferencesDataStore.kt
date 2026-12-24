package sd.potato.ews.fieldapp.core.datastore

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import sd.potato.ews.fieldapp.core.id.UuidGenerator
import sd.potato.ews.fieldapp.domain.model.UserRole

private val Context.fieldAppDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "al_mandoob_preferences"
)

data class OperatorPreferences(
    val installationId: String = "",
    val representativeName: String = "",
    val defaultState: String = "",
    val role: UserRole = UserRole.FIELD_REPRESENTATIVE,
    val apiBaseUrl: String = "",
    val autoSyncEnabled: Boolean = true,
    val lastSyncAtEpochMs: Long? = null,
    val lastServerPullAtEpochMs: Long? = null
)

/**
 * Persists local installation metadata, operator profile, and optional sync endpoint
 * offline using DataStore.
 *
 * Installation ID is generated once per app installation and NEVER used as a Farm ID.
 */
class AppPreferencesDataStore(private val context: Context) {

    private object Keys {
        val INSTALLATION_ID = stringPreferencesKey("installation_id")
        val REPRESENTATIVE_NAME = stringPreferencesKey("representative_name")
        val DEFAULT_STATE = stringPreferencesKey("default_state")
        val USER_ROLE = stringPreferencesKey("user_role")
        val API_BASE_URL = stringPreferencesKey("api_base_url")
        val AUTO_SYNC_ENABLED = booleanPreferencesKey("auto_sync_enabled")
        val LAST_SYNC_AT_EPOCH_MS = longPreferencesKey("last_sync_at_epoch_ms")
        val LAST_SERVER_PULL_AT_EPOCH_MS = longPreferencesKey("last_server_pull_at_epoch_ms")
    }

    val preferencesFlow: Flow<OperatorPreferences> = context.fieldAppDataStore.data.map { prefs ->
        val roleName = prefs[Keys.USER_ROLE] ?: UserRole.FIELD_REPRESENTATIVE.name
        val parsedRole = runCatching { UserRole.valueOf(roleName) }
            .getOrDefault(UserRole.FIELD_REPRESENTATIVE)
        OperatorPreferences(
            installationId = prefs[Keys.INSTALLATION_ID].orEmpty(),
            representativeName = prefs[Keys.REPRESENTATIVE_NAME].orEmpty(),
            defaultState = prefs[Keys.DEFAULT_STATE].orEmpty(),
            role = parsedRole,
            apiBaseUrl = prefs[Keys.API_BASE_URL].orEmpty(),
            autoSyncEnabled = prefs[Keys.AUTO_SYNC_ENABLED] ?: true,
            lastSyncAtEpochMs = prefs[Keys.LAST_SYNC_AT_EPOCH_MS],
            lastServerPullAtEpochMs = prefs[Keys.LAST_SERVER_PULL_AT_EPOCH_MS]
        )
    }

    /**
     * Ensures an independent Installation ID exists on this device without hardware identifiers.
     */
    suspend fun ensureInstallationId(): String {
        val current = context.fieldAppDataStore.data.first()[Keys.INSTALLATION_ID]
        if (!current.isNullOrBlank()) {
            return current
        }
        val generated = UuidGenerator.generateUuidV4()
        context.fieldAppDataStore.edit { prefs ->
            if (prefs[Keys.INSTALLATION_ID].isNullOrBlank()) {
                prefs[Keys.INSTALLATION_ID] = generated
            }
            if (prefs[Keys.USER_ROLE].isNullOrBlank()) {
                prefs[Keys.USER_ROLE] = UserRole.FIELD_REPRESENTATIVE.name
            }
        }
        return context.fieldAppDataStore.data.first()[Keys.INSTALLATION_ID] ?: generated
    }

    suspend fun saveOperatorProfile(
        representativeName: String,
        defaultState: String
    ) {
        ensureInstallationId()
        context.fieldAppDataStore.edit { prefs ->
            prefs[Keys.REPRESENTATIVE_NAME] = representativeName.trim()
            prefs[Keys.DEFAULT_STATE] = defaultState.trim()
            prefs[Keys.USER_ROLE] = UserRole.FIELD_REPRESENTATIVE.name
        }
    }

    suspend fun saveSyncSettings(
        apiBaseUrl: String,
        autoSyncEnabled: Boolean
    ) {
        context.fieldAppDataStore.edit { prefs ->
            prefs[Keys.API_BASE_URL] = apiBaseUrl.trim().trimEnd('/')
            prefs[Keys.AUTO_SYNC_ENABLED] = autoSyncEnabled
        }
    }

    suspend fun recordSyncTimestamp(
        syncCompletedAtEpochMs: Long,
        serverPullAtEpochMs: Long? = null
    ) {
        context.fieldAppDataStore.edit { prefs ->
            prefs[Keys.LAST_SYNC_AT_EPOCH_MS] = syncCompletedAtEpochMs
            if (serverPullAtEpochMs != null) {
                prefs[Keys.LAST_SERVER_PULL_AT_EPOCH_MS] = serverPullAtEpochMs
            }
        }
    }
}
