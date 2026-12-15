package com.sweep.cleaner.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.sweep.cleaner.data.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

data class CleanerUiState(
    val isScanning: Boolean = false,
    val overview: StorageOverview = StorageOverview(),
    val files: List<ClutterFile> = emptyList(),
    val selectedIds: Set<String> = emptySet(),
    val trashedFiles: List<TrashItem> = emptyList(),
    val rules: CleanupRules = CleanupRules(),
    val notice: String? = null,
    val activeFilter: ClutterCategory? = null
)

class CleanerViewModel(application: Application) : AndroidViewModel(application) {
    private val scanner = FileScanner(application)
    private val _uiState = MutableStateFlow(CleanerUiState())
    val uiState: StateFlow<CleanerUiState> = _uiState

    fun scanNow() = runJob { null }

    private fun runJob(action: suspend () -> String?) {
        if (_uiState.value.isScanning) return
        _uiState.update { it.copy(isScanning = true, selectedIds = emptySet(), notice = null) }
        viewModelScope.launch {
            val result = runCatching { action() }.getOrElse {
                "Action failed. Check access and whether the original path is occupied."
            }
            val trash = runCatching { scanner.listTrash() }
            val files = runCatching { scanner.scanClutter(_uiState.value.rules) }
            val overview = runCatching { scanner.getStorageOverview() }.getOrDefault(StorageOverview())
            val warning = if (files.isFailure || trash.isFailure) "Scan incomplete. Check storage access." else null
            _uiState.update { it.copy(isScanning = false, overview = overview,
                files = files.getOrDefault(emptyList()), trashedFiles = trash.getOrDefault(emptyList()),
                notice = listOfNotNull(result, warning).joinToString(" ").ifBlank { null }) }
        }
    }

    fun dismiss() { _uiState.update { it.copy(notice = null) } }

    fun setFilter(category: ClutterCategory?) {
        _uiState.update { it.copy(activeFilter = category, selectedIds = emptySet()) }
    }

    fun selectGroup(files: List<ClutterFile>, select: Boolean) {
        _uiState.update { state ->
            val ids = files.mapTo(mutableSetOf()) { it.id }
            state.copy(selectedIds = if (select) state.selectedIds + ids else state.selectedIds - ids)
        }
    }

    fun toggleSelection(id: String) {
        _uiState.update { state ->
            val next = state.selectedIds.toMutableSet()
            if (!next.add(id)) next.remove(id)
            state.copy(selectedIds = next)
        }
    }

    fun updateRules(transform: (CleanupRules) -> CleanupRules) {
        _uiState.update { it.copy(rules = transform(it.rules)) }
        scanNow()
    }

    fun trashSelected(targets: List<ClutterFile>) {
        val state = _uiState.value
        if (targets.isEmpty() || targets != state.files.filter { it.id in state.selectedIds }) return
        runJob {
            val moved = scanner.moveToTrash(targets)
            "Moved $moved of ${targets.size} to Trash. Restore from the Trash tab."
        }
    }

    fun emptyTrash(confirmed: List<TrashItem>) {
        if (confirmed.isEmpty() || confirmed != _uiState.value.trashedFiles) return
        runJob {
            val deleted = scanner.deleteConfirmed(confirmed)
            if (deleted == confirmed.size) "Trash emptied."
            else "Deleted $deleted of ${confirmed.size}. Changed or unavailable files were skipped."
        }
    }

    fun resolve(item: TrashItem, restore: Boolean) {
        if (item !in _uiState.value.trashedFiles) return
        runJob {
            scanner.resolve(item, restore)
            if (restore) "Restored ${item.file.name}" else "Permanently deleted ${item.file.name}"
        }
    }
}
