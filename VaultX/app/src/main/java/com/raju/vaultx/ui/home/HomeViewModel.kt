package com.raju.vaultx.ui.home

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.raju.vaultx.VaultXApp
import com.raju.vaultx.data.fs.CategoryStats
import com.raju.vaultx.data.fs.InstalledAppInfo
import com.raju.vaultx.data.fs.StorageVolumeInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

data class HomeUiState(
    val volumes: List<StorageVolumeInfo> = emptyList(),
    val stats: Map<String, CategoryStats> = emptyMap(),
    val apps: List<InstalledAppInfo> = emptyList(),
    val includeSystemApps: Boolean = false,
    val loadingApps: Boolean = false
)

class HomeViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as VaultXApp
    private val fsRepo = app.fsRepo

    private val _state = MutableStateFlow(HomeUiState())
    val state: StateFlow<HomeUiState> = _state

    init {
        refreshDashboard()
    }

    fun refreshDashboard() {
        viewModelScope.launch {
            val vols = withContext(Dispatchers.IO) { fsRepo.getStorageVolumes() }
            _state.update { it.copy(volumes = vols) }

            val keys = listOf("downloads", "images", "audio", "videos", "documents", "apps", "new_files")
            for (k in keys) {
                launch {
                    val stat = fsRepo.computeCategoryStats(k)
                    _state.update { cur -> cur.copy(stats = cur.stats + (k to stat)) }
                }
            }
        }
    }

    fun loadApps(includeSystem: Boolean = _state.value.includeSystemApps) {
        viewModelScope.launch {
            _state.update { it.copy(loadingApps = true, includeSystemApps = includeSystem) }
            val list = fsRepo.loadInstalledApps(includeSystem)
            _state.update { it.copy(apps = list, loadingApps = false) }
        }
    }

    fun extractApk(info: InstalledAppInfo, onResult: (Result<File>) -> Unit) {
        viewModelScope.launch {
            onResult(fsRepo.extractApk(info))
        }
    }
}
