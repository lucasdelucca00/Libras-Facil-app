package br.edu.librasfacil.finalapp.network

import br.edu.librasfacil.finalapp.domain.Translation
import br.edu.librasfacil.finalapp.domain.TranslationFailure
import com.google.gson.JsonParser
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.SocketPolicy
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import java.util.concurrent.TimeUnit

class FastApiRepositoryTest {
    private lateinit var server: MockWebServer
    @Before fun setup() { server = MockWebServer(); server.start() }
    @After fun tearDown() { server.shutdown() }
    private fun repository() = FastApiRepository(server.url("/").toString(), "traduzir", textField = "texto_portugues")

    @Test fun `POST uses real endpoint and JSON and preserves gloss`() = runBlocking {
        server.enqueue(MockResponse().setBody("""{"status":"ok","glosa_candidata":"EU AO BANCO SACAR DINHEIRO [PASSADO]","motivo_abstencao":"","abstencao":false}"""))
        val result = repository().translate("Eu fui ao banco sacar dinheiro.")
        assertEquals(Translation.Success("EU AO BANCO SACAR DINHEIRO [PASSADO]"), result)
        val sent = server.takeRequest(2, TimeUnit.SECONDS)!!
        assertEquals("POST", sent.method)
        assertEquals("/traduzir", sent.path)
        assertEquals("Eu fui ao banco sacar dinheiro.", JsonParser.parseString(sent.body.readUtf8()).asJsonObject["texto_portugues"].asString)
        assertEquals(1, server.requestCount)
    }
    @Test fun `handles server abstention`() = runBlocking {
        server.enqueue(MockResponse().setBody("""{"status":"abstencao","glosa_candidata":null,"motivo_abstencao":"Falta contexto"}"""))
        assertEquals(Translation.Abstention("Falta contexto"), repository().translate("Banco"))
    }
    @Test fun `HTTP validation error is not treated as success`() {
        server.enqueue(MockResponse().setResponseCode(422).setBody("""{"detail":[]} """))
        val error = assertThrows(TranslationFailure::class.java) { runBlocking { repository().translate("Oi") } }
        assertTrue(error.message!!.contains("recusou"))
        assertEquals(1, server.requestCount)
    }
    @Test fun `malformed response produces understandable error`() {
        server.enqueue(MockResponse().setBody("<html>upstream unavailable</html>"))
        assertThrows(TranslationFailure::class.java) { runBlocking { repository().translate("Oi") } }
    }
    @Test fun `timeout completes with error without retrying the POST`() {
        server.enqueue(MockResponse().setSocketPolicy(SocketPolicy.NO_RESPONSE))
        val client = FastApiRepository.defaultClient().newBuilder().readTimeout(150, TimeUnit.MILLISECONDS).callTimeout(500, TimeUnit.MILLISECONDS).build()
        val repo = FastApiRepository(server.url("/").toString(), "v1/traduzir", client)
        val error = assertThrows(TranslationFailure::class.java) { runBlocking { repo.translate("Oi") } }
        assertTrue(error.message!!.contains("demorou"))
        assertEquals(1, server.requestCount)
    }
}
