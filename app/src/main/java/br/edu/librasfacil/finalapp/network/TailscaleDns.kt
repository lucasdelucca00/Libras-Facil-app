package br.edu.librasfacil.finalapp.network

import okhttp3.Dns
import java.net.InetAddress
import java.net.UnknownHostException

/** Optional literal-IP fallback only for the configured API hostname.
 * The HTTPS URL, SNI and certificate verification remain unchanged. This does not grant VPN access.
 */
class TailscaleDns(private val apiHost: String, private val fallbackIp: String, private val delegate: Dns = Dns.SYSTEM) : Dns {
    override fun lookup(hostname: String): List<InetAddress> = try { delegate.lookup(hostname) }
    catch (error: UnknownHostException) {
        val octets = fallbackIp.split('.')
        val valid = octets.size == 4 && octets.all { part -> part.isNotEmpty() && part.all(Char::isDigit) && part.toIntOrNull() in 0..255 }
        if (hostname != apiHost || !valid) throw error
        listOf(InetAddress.getByAddress(hostname, octets.map { it.toInt().toByte() }.toByteArray()))
    }
}
