package br.edu.librasfacil.finalapp.network

import br.edu.librasfacil.finalapp.BuildConfig
import br.edu.librasfacil.finalapp.domain.Translation
import br.edu.librasfacil.finalapp.domain.TranslationFailure
import br.edu.librasfacil.finalapp.domain.TranslationRepository
import com.google.gson.Gson
import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.Call
import okhttp3.Callback
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import java.io.IOException
import java.io.InterruptedIOException
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLException
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

class FastApiRepository(
    baseUrl: String = BuildConfig.API_BASE_URL,
    private val path: String = BuildConfig.API_PATH,
    client: OkHttpClient = defaultClient(),
    private val textField: String = BuildConfig.API_TEXT_FIELD,
) : TranslationRepository {
    private val endpoint = baseUrl.toHttpUrl().newBuilder().addPathSegments(path.trim('/')).build()
    private val http = client.newBuilder().dns(TailscaleDns(endpoint.host, BuildConfig.API_FALLBACK_IP, client.dns)).build()
    private val gson = Gson()

    override suspend fun translate(text: String): Translation = suspendCancellableCoroutine { continuation ->
        val body = gson.toJson(mapOf(textField to text)).toRequestBody("application/json; charset=utf-8".toMediaType())
        val request = Request.Builder().url(endpoint).header("Accept", "application/json").post(body).build()
        val call = http.newCall(request)
        // A new selection or a destroyed ViewModel cancels the HTTP call as well.
        continuation.invokeOnCancellation { call.cancel() }
        call.enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                if (continuation.isActive) continuation.resumeWithException(TranslationFailure(connectionMessage(e)))
            }
            override fun onResponse(call: Call, response: Response) {
                try {
                    val result = response.use { reply ->
                        if (!reply.isSuccessful) throw TranslationFailure(when (reply.code) {
                            401, 403 -> "Acesso negado pelo servidor. Verifique a autorização na rede Tailscale."
                            404 -> "Endpoint não encontrado. Confira a configuração /${path.trim('/')}."
                            413, 422 -> "O servidor recusou o texto. Verifique o tamanho e o formato da requisição."
                            429 -> "O servidor está ocupado. Aguarde um pouco e tente novamente."
                            else -> "O servidor respondeu com erro HTTP ${reply.code}. Tente novamente."
                        })
                        val responseBody = reply.body ?: throw TranslationFailure("O servidor retornou uma resposta vazia.")
                        // Bound malformed responses without retaining an unbounded body in memory.
                        val source = responseBody.source()
                        source.request(262_145)
                        if (source.buffer.size > 262_144) throw TranslationFailure("A resposta do servidor excede o tamanho esperado.")
                        val dto = gson.fromJson(source.readUtf8(), TranslationResponse::class.java)
                            ?: throw TranslationFailure("O servidor retornou JSON vazio.")
                        dto.toDomain()
                    }
                    if (continuation.isActive) continuation.resume(result)
                } catch (e: Exception) {
                    val failure = when (e) {
                        is TranslationFailure -> e
                        is IOException -> TranslationFailure(connectionMessage(e))
                        else -> TranslationFailure("O servidor retornou um JSON incompatível com a tradução.")
                    }
                    if (continuation.isActive) continuation.resumeWithException(failure)
                }
            }
        })
    }

    companion object {
        fun defaultClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(30, TimeUnit.SECONDS).readTimeout(120, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS).callTimeout(150, TimeUnit.SECONDS)
            .retryOnConnectionFailure(false) // Do not duplicate an expensive LLM POST automatically.
            .build()

        private fun connectionMessage(e: IOException): String = when (e) {
            is UnknownHostException -> "Servidor não encontrado. Conecte o Tailscale à rede da equipe e confira a internet."
            is InterruptedIOException -> "O servidor demorou para responder. Verifique o Tailscale ou tente novamente."
            is SSLException -> "Não foi possível validar a conexão HTTPS do servidor. Confira o endereço e o certificado."
            else -> "Não foi possível conectar ao servidor. Verifique o Tailscale, a internet e se a API está online."
        }
    }
}
