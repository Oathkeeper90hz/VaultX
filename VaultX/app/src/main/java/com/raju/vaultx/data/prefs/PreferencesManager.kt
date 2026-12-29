package com.raju.vaultx.data.prefs

import android.content.Context
import androidx.compose.runtime.Immutable
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "vaultx_prefs")

enum class AppThemeMode(val label: String) {
    LIGHT("Light"),
    DARK("Dark"),
    AMOLED("AMOLED"),
    SYSTEM("System")
}

enum class IconPackStyle(val label: String) {
    CLASSIC_GOLDEN("Classic Golden"),
    MODERN_FLAT("Modern Flat"),
    MINIMAL_OUTLINE("Minimal Outline"),
    VIBRANT_COLOR("Vibrant Color")
}

enum class SortField(val label: String) {
    NAME("Name"),
    SIZE("Size"),
    DATE("Date Modified"),
    TYPE("File Type")
}

enum class ViewLayoutMode(val label: String, val columns: Int) {
    DETAILED_LIST("Detailed List", 1),
    COMPACT_LIST("Compact List", 1),
    GRID_3("Grid (3 cols)", 3),
    GRID_4("Grid (4 cols)", 4),
    GRID_5("Grid (5 cols)", 5)
}

@Immutable
data class UserPreferences(
    val themeMode: AppThemeMode = AppThemeMode.DARK,
    val iconPack: IconPackStyle = IconPackStyle.CLASSIC_GOLDEN,
    val sortField: SortField = SortField.NAME,
    val sortAscending: Boolean = true,
    val foldersFirst: Boolean = true,
    val viewMode: ViewLayoutMode = ViewLayoutMode.DETAILED_LIST,
    val showHiddenFiles: Boolean = false,
    // Fast Sandboxed Hide by default for instant snappy moves; AES-256-GCM toggleable anytime
    val vaultEncryptFiles: Boolean = false,
    val vaultStealthHideShortcut: Boolean = false,
    val vaultHidePatternLine: Boolean = false,
    val sdCardTreeUri: String = ""
)

class PreferencesManager(private val context: Context) {

    private object Keys {
        val THEME = stringPreferencesKey("theme_mode")
        val ICON_PACK = stringPreferencesKey("icon_pack")
        val SORT_FIELD = stringPreferencesKey("sort_field")
        val SORT_ASC = booleanPreferencesKey("sort_asc")
        val FOLDERS_FIRST = booleanPreferencesKey("folders_first")
        val VIEW_MODE = stringPreferencesKey("view_mode")
        val SHOW_HIDDEN = booleanPreferencesKey("show_hidden")
        val VAULT_ENCRYPT = booleanPreferencesKey("vault_encrypt")
        val VAULT_STEALTH = booleanPreferencesKey("vault_stealth")
        val VAULT_HIDE_PATTERN = booleanPreferencesKey("vault_hide_pattern")
        val SD_TREE_URI = stringPreferencesKey("sd_tree_uri")
    }

    val prefsFlow: Flow<UserPreferences> = context.dataStore.data.map { p ->
        UserPreferences(
            themeMode = runCatching { AppThemeMode.valueOf(p[Keys.THEME] ?: "") }.getOrDefault(AppThemeMode.DARK),
            iconPack = runCatching { IconPackStyle.valueOf(p[Keys.ICON_PACK] ?: "") }.getOrDefault(IconPackStyle.CLASSIC_GOLDEN),
            sortField = runCatching { SortField.valueOf(p[Keys.SORT_FIELD] ?: "") }.getOrDefault(SortField.NAME),
            sortAscending = p[Keys.SORT_ASC] ?: true,
            foldersFirst = p[Keys.FOLDERS_FIRST] ?: true,
            viewMode = runCatching { ViewLayoutMode.valueOf(p[Keys.VIEW_MODE] ?: "") }.getOrDefault(ViewLayoutMode.DETAILED_LIST),
            showHiddenFiles = p[Keys.SHOW_HIDDEN] ?: false,
            vaultEncryptFiles = p[Keys.VAULT_ENCRYPT] ?: false,
            vaultStealthHideShortcut = p[Keys.VAULT_STEALTH] ?: false,
            vaultHidePatternLine = p[Keys.VAULT_HIDE_PATTERN] ?: false,
            sdCardTreeUri = p[Keys.SD_TREE_URI] ?: ""
        )
    }

    suspend fun setThemeMode(mode: AppThemeMode) {
        context.dataStore.edit { it[Keys.THEME] = mode.name }
    }

    suspend fun setIconPack(pack: IconPackStyle) {
        context.dataStore.edit { it[Keys.ICON_PACK] = pack.name }
    }

    suspend fun setGlobalSort(field: SortField, ascending: Boolean, foldersFirst: Boolean, viewMode: ViewLayoutMode) {
        context.dataStore.edit {
            it[Keys.SORT_FIELD] = field.name
            it[Keys.SORT_ASC] = ascending
            it[Keys.FOLDERS_FIRST] = foldersFirst
            it[Keys.VIEW_MODE] = viewMode.name
        }
    }

    suspend fun setShowHiddenFiles(show: Boolean) {
        context.dataStore.edit { it[Keys.SHOW_HIDDEN] = show }
    }

    suspend fun setVaultEncryptFiles(encrypt: Boolean) {
        context.dataStore.edit { it[Keys.VAULT_ENCRYPT] = encrypt }
    }

    suspend fun setVaultStealth(stealth: Boolean) {
        context.dataStore.edit { it[Keys.VAULT_STEALTH] = stealth }
    }

    suspend fun setVaultHidePatternLine(hide: Boolean) {
        context.dataStore.edit { it[Keys.VAULT_HIDE_PATTERN] = hide }
    }

    suspend fun setSdCardTreeUri(uri: String) {
        context.dataStore.edit { it[Keys.SD_TREE_URI] = uri }
    }
}
