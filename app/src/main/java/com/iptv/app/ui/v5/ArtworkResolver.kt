package com.iptv.app.ui.v5

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.platform.LocalContext
import com.iptv.app.data.api.XtreamRepository
import com.iptv.app.ui.common.LiteMode
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Imagem para o que veio do provedor sem imagem (modelo de telas Novo):
 *  1. procura na internet pelo nome — séries e episódios no TVMaze, filmes no
 *     catálogo público do iTunes (nenhum dos dois pede chave; só o título vai
 *     na consulta, nada do usuário);
 *  2. não achou: tira um quadro dos primeiros minutos do próprio vídeo
 *     (episódio ~3 min, filme ~5 min) e guarda em JPEG no cache do app.
 * O resultado (ou "não achou") fica guardado: não repete a busca a cada tela.
 * No modo leve não tira quadro do vídeo (pesado para aparelho fraco).
 */
@Singleton
class ArtworkResolver @Inject constructor(
    @ApplicationContext private val context: Context,
    http: OkHttpClient,
    private val repo: XtreamRepository
) {
    private val http = http.newBuilder().callTimeout(8, TimeUnit.SECONDS).build()
    private val prefs = context.getSharedPreferences("tartatv_artwork", Context.MODE_PRIVATE)
    private val dir by lazy { File(context.cacheDir, "artwork").apply { mkdirs() } }
    private val net = Semaphore(3)
    private val frames = Semaphore(1)

    suspend fun series(title: String, year: String?): String? = cached("s:${norm(title)}") {
        tvmazeShow(title)?.optJSONObject("image")?.let { it.optString("original").ifBlank { it.optString("medium") } }?.ifBlank { null }
            ?: wikipedia(title, movie = false, year = year)
    }

    suspend fun episode(seriesTitle: String, season: Int, number: Int, episodeId: String, ext: String?): String? =
        cached("e:$episodeId") {
            val show = tvmazeShow(seriesTitle)
            val fromNet = show?.optInt("id")?.takeIf { it > 0 }?.let { id ->
                getJson("https://api.tvmaze.com/shows/$id/episodebynumber?season=$season&number=$number")
                    ?.let { JSONObject(it) }?.optJSONObject("image")
                    ?.let { it.optString("original").ifBlank { it.optString("medium") } }?.ifBlank { null }
            }
            fromNet ?: frame("e_$episodeId", 180_000L) { repo.episodeStreamUrl(episodeId, ext) }
        }

    /**
     * Nomes reais dos episódios (TVMaze, normalmente em inglês), chave "temporada:número".
     * Só usa a série do TVMaze se o nome bater com o do provedor. Guardado em cache;
     * "não achou" espera [RETRY_MS] antes de tentar de novo.
     */
    suspend fun episodeNames(seriesTitle: String): Map<String, String> {
        val key = "n:${norm(seriesTitle)}"
        prefs.getString(key, null)?.let { v ->
            if (v.isNotEmpty()) return parseNames(v)
            if (System.currentTimeMillis() - prefs.getLong("$key#t", 0) < RETRY_MS) return emptyMap()
        }
        val json = runCatching {
            val show = tvmazeShow(seriesTitle)?.takeIf { sameTitle(it.optString("name"), seriesTitle) }
            val id = show?.optInt("id")?.takeIf { it > 0 } ?: return@runCatching null
            val arr = JSONArray(getJson("https://api.tvmaze.com/shows/$id/episodes") ?: return@runCatching null)
            val out = JSONObject()
            for (i in 0 until arr.length()) {
                val e = arr.getJSONObject(i)
                val name = e.optString("name").trim()
                if (name.isNotEmpty() && !isGenericEpisodeTitle(name, seriesTitle)) out.put("${e.optInt("season")}:${e.optInt("number")}", name)
            }
            out.takeIf { it.length() > 0 }?.toString()
        }.getOrNull()
        prefs.edit().putString(key, json.orEmpty()).putLong("$key#t", System.currentTimeMillis()).apply()
        return json?.let(::parseNames).orEmpty()
    }

    private fun parseNames(v: String): Map<String, String> = runCatching {
        val o = JSONObject(v); o.keys().asSequence().associateWith { o.getString(it) }
    }.getOrDefault(emptyMap())

    suspend fun movie(title: String, year: String?, streamId: Int, ext: String?): String? = cached("m:$streamId") {
        val fromNet = runCatching {
            val url = "https://itunes.apple.com/search".toHttpUrl().newBuilder()
                .addQueryParameter("term", norm(title)).addQueryParameter("media", "movie")
                .addQueryParameter("country", java.util.Locale.getDefault().country.ifBlank { "US" })
                .addQueryParameter("limit", "5").build().toString()
            val results = getJson(url)?.let { JSONObject(it).optJSONArray("results") } ?: JSONArray()
            (0 until results.length()).map { results.getJSONObject(it) }
                .firstOrNull { r ->
                    sameTitle(r.optString("trackName"), title) &&
                        (year == null || r.optString("releaseDate").startsWith(year))
                }
                ?.optString("artworkUrl100")?.ifBlank { null }
                ?.replace("100x100bb", "600x600bb")
        }.getOrNull() ?: wikipedia(title, movie = true, year = year)
        fromNet ?: frame("m_$streamId", 300_000L) { repo.movieStreamUrl(streamId, ext) }
    }

    private suspend fun cached(key: String, block: suspend () -> String?): String? {
        prefs.getString(key, null)?.let { v ->
            if (v.isNotEmpty()) {
                if (!v.startsWith("file:") || File(v.removePrefix("file://")).exists()) return v
            } else if (System.currentTimeMillis() - prefs.getLong("$key#t", 0) < RETRY_MS) return null
        }
        // Baixa para o cache do app: o servidor de imagens da Wikipédia exige
        // identificação do app e a imagem fica disponível sem rede depois.
        val found = runCatching { block() }.getOrNull()?.let { url ->
            if (url.startsWith("file:")) url else download(key, url)
        }
        prefs.edit().putString(key, found.orEmpty()).putLong("$key#t", System.currentTimeMillis()).apply()
        return found
    }

    /**
     * Imagem do artigo da Wikipédia: tenta o idioma do aparelho, depois pt e en
     * (títulos do provedor costumam estar em português). Só aceita artigo cuja
     * descrição diga que é filme/série (e do mesmo ano, quando se sabe) — melhor
     * sem imagem do que com a imagem errada.
     */
    private suspend fun wikipedia(title: String, movie: Boolean, year: String?): String? {
        val device = java.util.Locale.getDefault().language
        for (lang in listOf(device, "pt", "en").filter { it in WIKI_LANGS }.distinct()) {
            val word = if (movie) movieWord(lang) else seriesWord(lang)
            val url = "https://$lang.wikipedia.org/w/api.php".toHttpUrl().newBuilder()
                .addQueryParameter("action", "query").addQueryParameter("generator", "search")
                .addQueryParameter("gsrsearch", "${norm(title)} $word").addQueryParameter("gsrlimit", "1")
                .addQueryParameter("prop", "pageimages|description").addQueryParameter("piprop", "thumbnail")
                .addQueryParameter("pithumbsize", "600").addQueryParameter("format", "json")
                .build().toString()
            val pages = getJson(url)?.let { runCatching { JSONObject(it).optJSONObject("query")?.optJSONObject("pages") }.getOrNull() } ?: continue
            val page = pages.keys().asSequence().firstOrNull()?.let { pages.optJSONObject(it) } ?: continue
            val desc = page.optString("description").lowercase()
            val kindOk = (if (movie) MOVIE_WORDS else SERIES_WORDS).any { it in desc }
            val years = Regex("\\b(19|20)\\d{2}\\b").findAll(desc).map { it.value.toInt() }.toList()
            val yearOk = year?.toIntOrNull()?.let { y -> years.isEmpty() || years.any { kotlin.math.abs(it - y) <= 1 } } ?: true
            val img = page.optJSONObject("thumbnail")?.optString("source")?.ifBlank { null }
            if (kindOk && yearOk && img != null) return img
        }
        return null
    }

    private fun movieWord(lang: String) = when (lang) {
        "pt" -> "filme"; "es" -> "película"; "de" -> "Film"; else -> "film"
    }

    private fun seriesWord(lang: String) = when (lang) {
        "pt", "fr" -> "série"; "es", "it" -> "serie"; "de" -> "Serie"; else -> "series"
    }

    private suspend fun download(key: String, url: String): String? = net.withPermit {
        withContext(Dispatchers.IO) {
            runCatching {
                val file = File(dir, key.replace(Regex("[^A-Za-z0-9_-]"), "_") + ".img")
                http.newCall(Request.Builder().url(url).header("User-Agent", "TartaTV/5 (Android)").build()).execute().use { r ->
                    if (!r.isSuccessful) return@runCatching null
                    val body = r.body ?: return@runCatching null
                    file.outputStream().use { out -> body.byteStream().copyTo(out) }
                }
                "file://${file.absolutePath}"
            }.getOrNull()
        }
    }

    /**
     * Alguns provedores dão um endereço diferente por episódio que serve sempre a
     * mesma figura de "sem foto". Baixa até 3 deles: se dois tiverem o mesmo
     * conteúdo, a série inteira está sem imagem de episódio. Fica guardado.
     */
    suspend fun sharedPlaceholder(key: String, urls: List<String>): Boolean {
        val pk = "p:$key"
        if (prefs.contains(pk)) return prefs.getBoolean(pk, false)
        val sample = urls.distinct().take(3)
        if (sample.size < 2) return false
        val hashes = sample.mapNotNull { hashOf(it) }
        if (hashes.size < 2) return false // rede falhou: tenta de novo outra vez
        val shared = hashes.size != hashes.toSet().size
        prefs.edit().putBoolean(pk, shared).apply()
        return shared
    }

    private suspend fun hashOf(url: String): String? = net.withPermit {
        withContext(Dispatchers.IO) {
            runCatching {
                http.newCall(Request.Builder().url(url).header("User-Agent", "TartaTV/5 (Android)").build()).execute().use { r ->
                    if (!r.isSuccessful) return@runCatching null
                    val bytes = r.body?.byteStream()?.use { it.readNBytesCompat(2 shl 20) } ?: return@runCatching null
                    java.security.MessageDigest.getInstance("SHA-1").digest(bytes).joinToString("") { "%02x".format(it) }
                }
            }.getOrNull()
        }
    }

    private fun java.io.InputStream.readNBytesCompat(max: Int): ByteArray {
        val out = java.io.ByteArrayOutputStream()
        val buf = ByteArray(16 * 1024)
        while (out.size() < max) {
            val n = read(buf); if (n < 0) break
            out.write(buf, 0, n)
        }
        return out.toByteArray()
    }

    private suspend fun tvmazeShow(title: String): JSONObject? {
        val url = "https://api.tvmaze.com/singlesearch/shows".toHttpUrl().newBuilder()
            .addQueryParameter("q", norm(title)).build().toString()
        return getJson(url)?.let { runCatching { JSONObject(it) }.getOrNull() }
    }

    private suspend fun getJson(url: String): String? = net.withPermit {
        withContext(Dispatchers.IO) {
            runCatching {
                http.newCall(Request.Builder().url(url).header("User-Agent", "TartaTV/5 (Android)").build()).execute().use { r ->
                    if (r.isSuccessful) r.body?.string() else null
                }
            }.getOrNull()
        }
    }

    /** Quadro do vídeo em [atMs], reduzido para 480 px de largura. */
    private suspend fun frame(name: String, atMs: Long, url: suspend () -> String): String? {
        if (LiteMode.active()) return null
        val file = File(dir, "$name.jpg")
        if (file.exists()) return "file://${file.absolutePath}"
        val src = runCatching { url() }.getOrNull() ?: return null
        return frames.withPermit {
            withContext(Dispatchers.IO) {
                withTimeoutOrNull(25_000) {
                    val mmr = MediaMetadataRetriever()
                    try {
                        mmr.setDataSource(src, HashMap())
                        val bmp = mmr.getFrameAtTime(atMs * 1000, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                            ?: mmr.getFrameAtTime(-1)
                            ?: return@withTimeoutOrNull null
                        val w = 480
                        val scaled = if (bmp.width > w) Bitmap.createScaledBitmap(bmp, w, bmp.height * w / bmp.width, true) else bmp
                        file.outputStream().use { scaled.compress(Bitmap.CompressFormat.JPEG, 82, it) }
                        "file://${file.absolutePath}"
                    } catch (_: Throwable) {
                        null
                    } finally {
                        runCatching { mmr.release() }
                    }
                }
            }
        }
    }

    companion object {
        /** "Não achou" vale por 7 dias antes de tentar de novo. */
        private const val RETRY_MS = 7L * 24 * 3600 * 1000
        private val WIKI_LANGS = setOf("pt", "en", "es", "fr", "it", "de")
        private val MOVIE_WORDS = listOf("film", "movie", "película", "pelicula")
        private val SERIES_WORDS = listOf("série", "series", "serie", "television", "televisão", "televisión", "télévis", "telenovela", "sitcom", "anime")

        /** Mesmo título, sem acentos, caixa e pontuação (um pode conter o outro). */
        fun sameTitle(a: String, b: String): Boolean {
            fun k(x: String) = java.text.Normalizer.normalize(norm(x), java.text.Normalizer.Form.NFD)
                .replace(Regex("\\p{M}+"), "").lowercase().replace(Regex("[^a-z0-9]+"), " ").trim()
            val x = k(a); val y = k(b)
            return x.isNotEmpty() && y.isNotEmpty() && (x == y || x.startsWith(y) || y.startsWith(x))
        }

        /**
         * Título que não diz nada além do número: "S01E03", "1x03", "Episódio 3",
         * "Ep. 3", vazio, ou isso com o nome da série na frente.
         */
        fun isGenericEpisodeTitle(title: String, seriesTitle: String): Boolean {
            var t = norm(title).trim()
            val series = norm(seriesTitle).trim()
            if (series.isNotEmpty() && t.startsWith(series, ignoreCase = true)) t = t.substring(series.length)
            t = t.trim(' ', '-', '–', '—', ':', '|', '.', '_').trim()
            return t.isEmpty() || GENERIC_EP.matches(t)
        }
        private val GENERIC_EP = Regex(
            "(?i)(s\\d{1,3}\\s*[-.]?\\s*e\\d{1,4}|\\d{1,3}x\\d{1,4}|t\\d{1,3}\\s*[-.]?\\s*e(p)?\\d{1,4}|" +
                "(epis[oó]dio|episode|ep\\.?|cap[ií]tulo|cap\\.?|chapter)\\s*\\d{1,4}|\\d{1,4})"
        )

        /** Tira marcações do provedor ("[L]", "4K", "(2019)", "BR:") antes de buscar pelo nome. */
        fun norm(title: String): String = title
            .replace(Regex("\\[[^\\]]*\\]|\\([^)]*\\)"), " ")
            .replace(Regex("^[A-Z]{2,3}\\s*[:|-]\\s*"), "")
            .replace(Regex("\\b(4K|UHD|FHD|HD|SD|H265|HEVC|LEG|DUB|DUBLADO|LEGENDADO)\\b", RegexOption.IGNORE_CASE), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }
}

@EntryPoint
@InstallIn(SingletonComponent::class)
interface ArtworkEntryPoint {
    fun artwork(): ArtworkResolver
}

/**
 * [url] quando há imagem; senão a que o [ArtworkResolver] achar (internet ou
 * quadro do vídeo). Enquanto procura, devolve null (o cartão mostra o fundo).
 */
@Composable
fun rememberArtwork(url: String?, key: Any, resolve: suspend ArtworkResolver.() -> String?): String? {
    if (!url.isNullOrBlank()) return url
    val ctx = LocalContext.current.applicationContext
    val found by produceState<String?>(null, key) {
        value = runCatching {
            EntryPointAccessors.fromApplication(ctx, ArtworkEntryPoint::class.java).artwork().resolve()
        }.getOrNull()
    }
    return found
}

/** true quando os pôsteres dos episódios de [key] são todos a figura "sem foto" do provedor. */
@Composable
fun rememberSharedPlaceholder(key: Any, urls: List<String>): Boolean {
    val ctx = LocalContext.current.applicationContext
    val shared by produceState(false, key, urls.size) {
        if (urls.size >= 2) value = runCatching {
            EntryPointAccessors.fromApplication(ctx, ArtworkEntryPoint::class.java).artwork().sharedPlaceholder(key.toString(), urls)
        }.getOrDefault(false)
    }
    return shared
}

/** Nomes reais dos episódios de [seriesTitle], só buscados quando [needed]. */
@Composable
fun rememberEpisodeNames(key: Any, seriesTitle: String, needed: Boolean): Map<String, String> {
    val ctx = LocalContext.current.applicationContext
    val names by produceState(emptyMap<String, String>(), key, needed) {
        if (needed) value = runCatching {
            EntryPointAccessors.fromApplication(ctx, ArtworkEntryPoint::class.java).artwork().episodeNames(seriesTitle)
        }.getOrDefault(emptyMap())
    }
    return names
}
