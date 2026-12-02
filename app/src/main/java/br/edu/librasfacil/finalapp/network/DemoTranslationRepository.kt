package br.edu.librasfacil.finalapp.network

import br.edu.librasfacil.finalapp.domain.Translation
import br.edu.librasfacil.finalapp.domain.TranslationFailure
import br.edu.librasfacil.finalapp.domain.TranslationRepository
import kotlinx.coroutines.delay
import java.util.Locale

/** Explicit demonstration fixtures. Never selected by the API/debug or release builds. */
class DemoTranslationRepository : TranslationRepository {
    override suspend fun translate(text: String): Translation {
        delay(350)
        val key = text.trim().lowercase(Locale.ROOT).replace(Regex("[.,!?]"), "")
            .replace(Regex("\\s+"), " ")
        val gloss = when (key) {
            "eu fui ao banco sacar dinheiro" -> "EU IR BANCO&DINHEIRO [PONTO]"
            "bom dia, como vai", "bom dia como vai" -> "BOM DIA COMO VOCÊ"
            "obrigado pela ajuda" -> "OBRIGADO AJUDAR"
            "onde fica o banheiro" -> "BANHEIRO ONDE"
            else -> throw TranslationFailure("Este modo contém apenas exemplos fixos. Use uma frase rápida ou ‘Eu fui ao banco sacar dinheiro.’ Para outros textos, utilize a versão conectada ao servidor.")
        }
        return Translation.Success(gloss)
    }
}
