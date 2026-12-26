/*
 * Copyright (c) 2026 UltraPing contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package io.github.efimov_r.ultraping.ui.settings

import android.app.Application
import android.net.Uri
import androidx.annotation.StringRes
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import io.github.efimov_r.ultraping.R
import io.github.efimov_r.ultraping.checks.CheckNotifier
import io.github.efimov_r.ultraping.checks.CheckWorker
import io.github.efimov_r.ultraping.data.Backup
import io.github.efimov_r.ultraping.data.BackupException
import io.github.efimov_r.ultraping.data.UltraStore
import io.github.efimov_r.ultraping.util.ULog
import io.github.efimov_r.ultraping.widget.WidgetUtil
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException

// Резервная копия в файл и обратно. Файл выбирает пользователь в системном окне, разрешения не нужны
class BackupViewModel(application: Application) : AndroidViewModel(application) {

    private val _state = MutableStateFlow<BackupUiState?>(null) // null — окно закрыто
    val state: StateFlow<BackupUiState?> = _state.asStateFlow()

    private var fileJob: Job? = null // облако может отвечать долго: закрытие окна отменяет ожидание

    fun open() {
        _state.value = BackupUiState.Menu()
    }

    fun close() {
        fileJob?.cancel()
        _state.value = null
    }

    fun save(uri: Uri) = withFile(R.string.backup_error_save) { app ->
        val json = UltraStore.backup(app).toJson()
        withContext(Dispatchers.IO) {
            val stream = app.contentResolver.openOutputStream(uri, "wt") ?: throw IOException("Файл не открылся") // t — старое содержимое стирается
            stream.use { it.write(json.toByteArray()) }
        }
        ULog.i("Резервная копия сохранена")
        BackupUiState.Message(R.string.backup_saved)
    }

    // Прочитать и проверить; настройки меняет только restore — после подтверждения
    fun load(uri: Uri) = withFile(R.string.backup_error_read) { app ->
        val bytes = withContext(Dispatchers.IO) {
            val stream = app.contentResolver.openInputStream(uri) ?: throw IOException("Файл не открылся")
            stream.use { it.readNBytes(MAX_FILE_BYTES + 1) }
        }
        if (bytes.size > MAX_FILE_BYTES) throw BackupException(R.string.backup_error_format)
        BackupUiState.Confirm(Backup.parse(bytes.decodeToString()))
    }

    fun restore(backup: Backup) {
        val app = getApplication<Application>()
        _state.value = null
        viewModelScope.launch {
            _state.value = try {
                UltraStore.restore(app, backup)
                CheckWorker.reschedule(app, backup.checks)
                CheckNotifier.cancelInternetDown(app)
                CheckNotifier.cancelServersDown(app)
                WidgetUtil.updateAllCatching(app)
                ULog.i("Настройки загружены из копии, серверов: ${backup.servers.size}")
                BackupUiState.Message(R.string.backup_restored)
            } catch (ex: CancellationException) {
                throw ex
            } catch (ex: Exception) {
                ULog.e("Настройки из копии не загружены", ex)
                BackupUiState.Message(R.string.backup_error_restore)
            }
        }
    }

    private fun withFile(@StringRes errorText: Int, action: suspend (Application) -> BackupUiState) {
        val app = getApplication<Application>()
        fileJob?.cancel()
        _state.value = BackupUiState.Menu(isBusy = true)
        fileJob = viewModelScope.launch {
            _state.value = try {
                action(app)
            } catch (ex: CancellationException) {
                throw ex
            } catch (ex: BackupException) {
                ULog.w("Копия не подходит", ex)
                BackupUiState.Message(ex.textId, ex.arg)
            } catch (ex: Exception) {
                ULog.e("Файл копии не прочитан или не записан", ex)
                BackupUiState.Message(errorText)
            }
        }
    }

    private companion object {
        const val MAX_FILE_BYTES = 1024 * 1024 // настоящая копия — единицы килобайт
    }
}

sealed interface BackupUiState {
    data class Menu(val isBusy: Boolean = false) : BackupUiState
    data class Confirm(val backup: Backup) : BackupUiState
    data class Message(@param:StringRes val textId: Int, val arg: String? = null) : BackupUiState
}
