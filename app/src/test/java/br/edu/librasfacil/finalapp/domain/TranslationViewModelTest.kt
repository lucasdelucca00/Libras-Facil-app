package br.edu.librasfacil.finalapp.domain

import androidx.lifecycle.SavedStateHandle
import br.edu.librasfacil.finalapp.ui.TranslationViewModel
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.Assert.*
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class TranslationViewModelTest {
    @Test fun `new selection cancels old request and only new result is published`() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val first = CompletableDeferred<Translation>()
            val second = CompletableDeferred<Translation>()
            val cancelled = mutableListOf<String>()
            val repo = object : TranslationRepository {
                override suspend fun translate(text: String): Translation {
                    try { return if (text == "Primeiro") first.await() else second.await() }
                    finally { cancelled.add(text) }
                }
            }
            val model = TranslationViewModel(SavedStateHandle(), repo)
            model.submit("Primeiro"); runCurrent()
            model.submit("Segundo"); runCurrent()
            assertTrue(cancelled.contains("Primeiro"))
            second.complete(Translation.Success("SEGUNDO")); runCurrent()
            first.complete(Translation.Success("PRIMEIRO")); runCurrent()
            assertEquals("Segundo", model.state.value.input)
            assertEquals(Translation.Success("SEGUNDO"), model.state.value.result)
            assertFalse(model.state.value.loading)
        } finally { Dispatchers.resetMain() }
    }
    @Test fun `invalid selection remains visible and is never sent`() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            var calls = 0
            val repo = object : TranslationRepository { override suspend fun translate(text: String): Translation { calls++; return Translation.Success("OI") } }
            val model = TranslationViewModel(SavedStateHandle(), repo)
            val text = "a".repeat(501)
            model.submit(text); runCurrent()
            assertEquals(0, calls)
            assertEquals(text, model.state.value.input)
            assertNotNull(model.state.value.error)
        } finally { Dispatchers.resetMain() }
    }
}
