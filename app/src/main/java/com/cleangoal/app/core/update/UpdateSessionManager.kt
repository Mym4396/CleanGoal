package com.cleangoal.app.core.update

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface UpdateDialogState {
    data object UpToDate : UpdateDialogState

    data class NewVersion(val release: ReleaseInfo) : UpdateDialogState

    data object CheckFailure : UpdateDialogState
}

data class UpdateSessionUiState(
    val isChecking: Boolean = false,
    val dialog: UpdateDialogState? = null,
)

/**
 * Holds version-check state independently of any Activity or Composable lifetime so rotating
 * the screen or leaving the About page never drops the result.
 */
class UpdateSessionManager(
    private val updateChecker: UpdateChecker,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate),
) {

    private val _uiState = MutableStateFlow(UpdateSessionUiState())
    val uiState: StateFlow<UpdateSessionUiState> = _uiState.asStateFlow()

    private var checkJob: Job? = null

    fun startCheck(currentVersion: String) {
        if (_uiState.value.isChecking) return
        checkJob?.cancel()
        checkJob = scope.launch {
            _uiState.update { it.copy(isChecking = true) }
            val outcome = try {
                updateChecker.check(currentVersion).fold(
                    onSuccess = { result ->
                        when (result) {
                            is UpdateCheckResult.UpToDate -> UpdateDialogState.UpToDate
                            is UpdateCheckResult.UpdateAvailable -> UpdateDialogState.NewVersion(result.release)
                        }
                    },
                    onFailure = { UpdateDialogState.CheckFailure },
                )
            } catch (ce: CancellationException) {
                _uiState.update { it.copy(isChecking = false) }
                throw ce
            } catch (_: Throwable) {
                UpdateDialogState.CheckFailure
            }
            _uiState.update { it.copy(isChecking = false, dialog = outcome) }
        }
    }

    fun dismissDialog() {
        checkJob?.cancel()
        checkJob = null
        _uiState.update { it.copy(dialog = null, isChecking = false) }
    }

    fun close() {
        checkJob?.cancel()
        scope.cancel()
    }
}
