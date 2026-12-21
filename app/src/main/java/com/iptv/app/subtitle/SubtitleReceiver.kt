package com.iptv.app.subtitle

import android.content.Context
import android.net.ConnectivityManager
import java.io.BufferedInputStream
import java.io.InputStream
import java.net.Inet4Address
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.URLDecoder
import java.security.SecureRandom
import java.util.concurrent.atomic.AtomicInteger

/**
 * Recebe a legenda enviada pelo celular (#45). A TV mostra um QR code com
 * `http://<ip-da-TV>:<porta>/<código>`; o celular, na mesma rede, abre a
 * página, escolhe o .srt/.vtt e o arquivo vem direto para a TV — sem passar
 * pela internet nem pelo portal.
 *
 * Só fica no ar enquanto a tela de legenda externa está aberta. O código no
 * caminho é aleatório (96 bits): quem não leu o QR não acerta o endereço.
 * Corpo limitado a [SubtitleFile.MAX_BYTES] e poucas conexões ao mesmo tempo.
 */
class SubtitleReceiver(
    private val page: Page,
    private val onFile: (name: String, bytes: ByteArray) -> Boolean
) {
    /** Textos da página do celular, no idioma do app. */
    data class Page(
        val title: String,
        val hint: String,
        val button: String,
        val sending: String,
        val done: String,
        val failed: String
    )

    private var server: ServerSocket? = null
    private val active = AtomicInteger(0)
    private val token: String = ByteArray(12).also { SecureRandom().nextBytes(it) }
        .joinToString("") { "%02x".format(it) }

    /** Endereço para o QR code, ou null sem rede local (Wi-Fi/cabo). */
    fun start(context: Context): String? {
        val ip = localIpv4(context) ?: return null
        val socket = runCatching {
            ServerSocket().apply {
                reuseAddress = true
                bind(InetSocketAddress(ip, 0), 8)
            }
        }.getOrNull() ?: return null
        server = socket
        Thread({ acceptLoop(socket) }, "SubtitleReceiver").apply { isDaemon = true }.start()
        return "http://${ip.hostAddress}:${socket.localPort}/$token"
    }

    fun stop() {
        runCatching { server?.close() }
        server = null
    }

    private fun acceptLoop(socket: ServerSocket) {
        while (!socket.isClosed) {
            val client = runCatching { socket.accept() }.getOrNull() ?: break
            if (active.incrementAndGet() > MAX_CLIENTS) {
                active.decrementAndGet()
                runCatching { client.close() }
                continue
            }
            Thread({
                try {
                    client.use { handle(it) }
                } catch (_: Exception) {
                } finally {
                    active.decrementAndGet()
                }
            }, "SubtitleReceiver-client").apply { isDaemon = true }.start()
        }
    }

    private fun handle(client: Socket) {
        client.soTimeout = 20_000
        val input = BufferedInputStream(client.getInputStream())
        val requestLine = readLine(input) ?: return
        val headers = HashMap<String, String>()
        var headerBytes = 0
        while (true) {
            val line = readLine(input) ?: return
            if (line.isEmpty()) break
            headerBytes += line.length
            if (headerBytes > 16_384) return respond(client, 431, "text/plain", "")
            val colon = line.indexOf(':')
            if (colon > 0) headers[line.substring(0, colon).trim().lowercase()] = line.substring(colon + 1).trim()
        }
        val parts = requestLine.split(' ')
        val method = parts.getOrNull(0).orEmpty()
        val path = parts.getOrNull(1).orEmpty().substringBefore('?')
        if (path != "/$token") return respond(client, 404, "text/plain", "")
        when (method) {
            "GET" -> respond(client, 200, "text/html; charset=utf-8", html())
            "POST" -> {
                val length = headers["content-length"]?.toIntOrNull()
                if (length == null || length <= 0) return respond(client, 411, "text/plain", "")
                if (length > SubtitleFile.MAX_BYTES) return respond(client, 413, "text/plain", "")
                val body = ByteArray(length)
                var read = 0
                while (read < length) {
                    val n = input.read(body, read, length - read)
                    if (n < 0) return
                    read += n
                }
                val name = headers["x-name"]
                    ?.let { runCatching { URLDecoder.decode(it, "UTF-8") }.getOrNull() }
                    ?.substringAfterLast('/')?.substringAfterLast('\\')?.take(120)
                    ?.ifBlank { null } ?: "legenda.srt"
                val ok = onFile(name, body)
                respond(client, if (ok) 200 else 422, "text/plain", if (ok) "ok" else "invalid")
            }
            else -> respond(client, 405, "text/plain", "")
        }
    }

    private fun readLine(input: InputStream): String? {
        val sb = StringBuilder()
        while (true) {
            val c = input.read()
            if (c < 0) return if (sb.isEmpty()) null else sb.toString()
            if (c == '\n'.code) return sb.toString().trimEnd('\r')
            sb.append(c.toChar())
            if (sb.length > 8_192) return null
        }
    }

    private fun respond(client: Socket, code: Int, type: String, body: String) {
        val bytes = body.toByteArray(Charsets.UTF_8)
        val head = "HTTP/1.1 $code ${if (code == 200) "OK" else "Error"}\r\n" +
            "Content-Type: $type\r\nContent-Length: ${bytes.size}\r\n" +
            "Cache-Control: no-store\r\nConnection: close\r\n\r\n"
        client.getOutputStream().apply {
            write(head.toByteArray(Charsets.US_ASCII))
            write(bytes)
            flush()
        }
    }

    private fun esc(s: String) = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
        .replace("\"", "&quot;")

    private fun js(s: String) = s.replace("\\", "\\\\").replace("'", "\\'").replace("<", "\\u003c")

    private fun html(): String = """
<!doctype html><html><head><meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1">
<title>${esc(page.title)}</title>
<style>
body{margin:0;font-family:system-ui,sans-serif;background:#130E26;color:#fff;display:flex;min-height:100vh;align-items:center;justify-content:center}
main{max-width:420px;padding:28px;text-align:center}
h1{font-size:22px;margin:0 0 8px}p{color:#A9A3C2;line-height:1.4}
label{display:block;margin:24px 0 12px;padding:18px;border-radius:14px;background:#FFC42E;color:#1D1638;font-weight:700;font-size:18px}
input{display:none}#s{min-height:24px;font-weight:600}
</style></head><body><main>
<h1>${esc(page.title)}</h1><p>${esc(page.hint)}</p>
<label>${esc(page.button)}<input id="f" type="file" accept=".srt,.vtt,text/plain,text/vtt,application/x-subrip"></label>
<div id="s"></div>
<script>
document.getElementById('f').onchange=function(){var f=this.files[0],s=document.getElementById('s');if(!f)return;
s.textContent='${js(page.sending)}';
fetch(location.pathname,{method:'POST',headers:{'X-Name':encodeURIComponent(f.name)},body:f})
.then(function(r){s.textContent=r.ok?'${js(page.done)}':'${js(page.failed)}'})
.catch(function(){s.textContent='${js(page.failed)}'});this.value=''};
</script></main></body></html>
""".trimIndent()

    private companion object {
        const val MAX_CLIENTS = 4

        /** IPv4 da rede local ativa (Wi-Fi ou cabo). */
        fun localIpv4(context: Context): Inet4Address? {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                ?: return null
            val network = cm.activeNetwork ?: return null
            return cm.getLinkProperties(network)?.linkAddresses
                ?.map { it.address }
                ?.filterIsInstance<Inet4Address>()
                ?.firstOrNull { !it.isLoopbackAddress && !it.isLinkLocalAddress }
        }
    }
}
