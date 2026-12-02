package br.edu.librasfacil.finalapp.ui

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import br.edu.librasfacil.finalapp.BuildConfig
import br.edu.librasfacil.finalapp.domain.TextPolicy
import br.edu.librasfacil.finalapp.domain.Translation
import br.edu.librasfacil.finalapp.domain.TranslationRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class TranslationUiState(
    val input: String = "",
    val loading: Boolean = false,
    val result: Translation? = null,
    val error: String? = null,
    val requestId: Long = 0,
)

class TranslationViewModel(private val saved: SavedStateHandle, private val repository: TranslationRepository) : ViewModel() {
    private val mutable = MutableStateFlow(TranslationUiState(input = saved["input"] ?: ""))
    val state = mutable.asStateFlow()
    private var job: Job? = null
    private var sequence = 0L

    fun edit(text: String) {
        if (text == mutable.value.input) return
        job?.cancel()
        sequence++
        saved["input"] = text
        mutable.value = TranslationUiState(input = text, requestId = sequence)
    }

    fun submit(selected: String? = null) {
        job?.cancel()
        val id = ++sequence
        val original = selected ?: mutable.value.input
        saved["input"] = original
        mutable.value = TranslationUiState(input = original, requestId = id)
        val text = try { TextPolicy.validate(original, BuildConfig.MAX_TEXT_CHARS) }
        catch (e: Exception) { mutable.update { it.copy(error = e.message) }; return }
        mutable.update { it.copy(loading = true) }
        job = viewModelScope.launch {
            try {
                val result = repository.translate(text)
                if (id == sequence) mutable.update { it.copy(loading = false, result = result) }
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) {
                if (id == sequence) mutable.update { it.copy(loading = false, error = e.message ?: "Não foi possível traduzir agora.") }
            }
        }
    }
}
