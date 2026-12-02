package br.edu.librasfacil.finalapp.network

import br.edu.librasfacil.finalapp.domain.Translation
import br.edu.librasfacil.finalapp.domain.TranslationFailure
import java.util.Locale

data class TranslationRequest(val texto: String)

// Supports both the UTFPR public API (/traduzir) and the Tailscale API (/v1/traduzir).
data class TranslationResponse(
    val status: String? = null,
    val glosa_candidata: String? = null,
    val motivo_abstencao: String? = null,
    val abstencao: Boolean? = null,
    val glossa: String? = null,
) {
    fun toDomain(): Translation {
        val state = status?.lowercase(Locale.ROOT)?.trim()
        val reason = motivo_abstencao?.trim()?.takeIf { it.isNotEmpty() }
        if (abstencao == true || state in setOf("abstencao", "abstenção", "abstention") || reason != null) {
            return Translation.Abstention(reason ?: "O modelo não encontrou uma tradução confiável para este trecho.")
        }
        val gloss = glosa_candidata?.trim().takeUnless { it.isNullOrEmpty() } ?: glossa?.trim().orEmpty()
        if (gloss.isBlank() || gloss.length > 20_000) throw TranslationFailure("O servidor retornou uma glosa vazia ou inválida.")
        if (state == "revisao_humana") return Translation.Review(gloss, "A tradução precisa de revisão humana e não será reproduzida automaticamente.")
        if (state != "ok") throw TranslationFailure("Resposta incompatível do servidor: era esperado status ‘ok’ e glosa_candidata.")
        if (listOf("GLOSA_INDEFINIDA", "[REVISAO_HUMANA]", "[ABSTENCAO]").any { gloss.contains(it, ignoreCase = true) }) {
            return Translation.Review(gloss, "O resultado contém marcadores internos do modelo e precisa de revisão.")
        }
        // Preserve compounds (&, _) and punctuation markers exactly as generated.
        return Translation.Success(gloss)
    }
}
