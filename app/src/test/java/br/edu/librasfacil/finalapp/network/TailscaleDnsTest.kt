package br.edu.librasfacil.finalapp.network

import okhttp3.Dns
import java.net.InetAddress
import java.net.UnknownHostException
import org.junit.Assert.*
import org.junit.Test

class TailscaleDnsTest {
    private val unavailable = object : Dns {
        override fun lookup(hostname: String): List<InetAddress> = throw UnknownHostException(hostname)
    }
    @Test fun `fallback is restricted to the configured hostname`() {
        val dns = TailscaleDns("api.example", "100.68.43.32", unavailable)
        assertEquals("100.68.43.32", dns.lookup("api.example").single().hostAddress)
        assertEquals("api.example", dns.lookup("api.example").single().hostName)
        assertThrows(UnknownHostException::class.java) { dns.lookup("other.example") }
    }
    @Test fun `uses system DNS when available and rejects invalid fallback`() {
        val system = object : Dns {
            override fun lookup(hostname: String) = listOf(InetAddress.getByAddress(byteArrayOf(127, 0, 0, 1)))
        }
        assertEquals("127.0.0.1", TailscaleDns("api.example", "100.68.43.32", system).lookup("api.example").single().hostAddress)
        assertThrows(UnknownHostException::class.java) { TailscaleDns("api.example", "999.1.1.1", unavailable).lookup("api.example") }
    }
}
