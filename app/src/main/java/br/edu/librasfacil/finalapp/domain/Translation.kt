package br.edu.librasfacil.finalapp.domain

sealed interface Translation {
    data class Success(val gloss: String) : Translation
    data class Abstention(val reason: String) : Translation
    data class Review(val gloss: String, val reason: String) : Translation
}

interface TranslationRepository {
    suspend fun translate(text: String): Translation
}

class TranslationFailure(message: String) : Exception(message)

/** Limits the complete selection; never truncates or translates fragments silently. */
object TextPolicy {
    fun validate(text: String, limit: Int): String {
        val value = text.trim()
        if (value.isBlank()) throw TranslationFailure("Digite ou selecione um texto para traduzir.")
        if (value.codePointCount(0, value.length) > limit) {
            throw TranslationFailure("O trecho excede $limit caracteres. Selecione um trecho menor; nenhum texto foi enviado.")
        }
        return value
    }
}
