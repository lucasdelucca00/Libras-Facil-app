package br.edu.librasfacil.finalapp.domain

import br.edu.librasfacil.finalapp.network.TranslationResponse
import org.junit.Assert.*
import org.junit.Test

class TranslationPolicyTest {
    @Test fun `preserves actual response and notation`() {
        val gloss = "EU IR BANCO&DINHEIRO [PONTO]"
        assertEquals(Translation.Success(gloss), TranslationResponse("ok", gloss).toDomain())
    }
    @Test fun `abstention must never become playable even with a gloss`() {
        assertTrue(TranslationResponse("abstencao", "ALGO", "Contexto insuficiente").toDomain() is Translation.Abstention)
        assertTrue(TranslationResponse("ok", "ALGO", "Contexto insuficiente").toDomain() is Translation.Abstention)
    }
    @Test fun `review remains a review`() {
        assertTrue(TranslationResponse("revisao_humana", "OI").toDomain() is Translation.Review)
        assertTrue(TranslationResponse("ok", "[REVISAO_HUMANA]").toDomain() is Translation.Review)
    }
    @Test fun `rejects absent and unknown status or empty gloss`() {
        for (dto in listOf(TranslationResponse(null, "OI"), TranslationResponse("error", "OI"), TranslationResponse("ok", " "))) {
            assertThrows(TranslationFailure::class.java) { dto.toDomain() }
        }
    }
    @Test fun `selection is never truncated and unicode count matches characters`() {
        assertEquals("😀😀", TextPolicy.validate("😀😀", 2))
        assertEquals("Olá, mundo.", TextPolicy.validate("  Olá, mundo.  ", 20))
        assertThrows(TranslationFailure::class.java) { TextPolicy.validate("abc", 2) }
        assertThrows(TranslationFailure::class.java) { TextPolicy.validate("  ", 500) }
    }
}
