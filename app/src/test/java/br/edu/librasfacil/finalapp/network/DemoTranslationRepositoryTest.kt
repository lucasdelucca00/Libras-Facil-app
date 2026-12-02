package br.edu.librasfacil.finalapp.network

import br.edu.librasfacil.finalapp.domain.Translation
import br.edu.librasfacil.finalapp.domain.TranslationFailure
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test

class DemoTranslationRepositoryTest {
    @Test fun `supplied bank example preserves the server gloss format`() = runTest {
        assertEquals(Translation.Success("EU IR BANCO&DINHEIRO [PONTO]"),
            DemoTranslationRepository().translate("Eu fui ao banco sacar dinheiro."))
    }
    @Test fun `unknown input is rejected instead of inventing a translation`() = runTest {
        try {
            DemoTranslationRepository().translate("Um texto não cadastrado")
            fail("An unknown phrase must not receive a fixture for another sentence")
        } catch (expected: TranslationFailure) {
            assertTrue(expected.message.orEmpty().contains("exemplos fixos"))
        }
    }
}
