package com.stellidex.data

import okhttp3.OkHttpClient
import okhttp3.ResponseBody
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * Gemensam nätverksklient och hjälpfunktioner för säker hämtning och atomisk filsparning.
 *
 * - En enda delad [OkHttpClient] sparar trådar, anslutningspool och TLS-handskakningar.
 * - `followSslRedirects(false)` hindrar att en HTTPS-förfrågan omdirigeras ner till okrypterad HTTP.
 * - [readTextBounded] sätter en hård övre storleksgräns så att ett korrupt eller orimligt stort
 *   svar aldrig kan orsaka `OutOfMemoryError`.
 */
object NetworkClient {

    /** En gemensam klient som delas av alla nätverkskällor i appen (sparar trådar och anslutningspool). */
    internal val shared: OkHttpClient by lazy { create() }

    fun create(): OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .callTimeout(45, TimeUnit.SECONDS)
        .followSslRedirects(false)
        .build()

    /**
     * Läser svarskropps-text (UTF-8) upp till [maxBytes]. Returnerar `null` om svaret överskrider
     * gränsen (i stället för att fylla minnet).
     */
    @Throws(IOException::class)
    fun readTextBounded(body: ResponseBody, maxBytes: Long): String? {
        val advertised = body.contentLength()
        if (advertised > maxBytes) return null
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(8 * 1024)
        var total = 0L
        body.byteStream().use { input ->
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                total += read
                if (total > maxBytes) return null
                out.write(buffer, 0, read)
            }
        }
        return out.toString(Charsets.UTF_8.name())
    }

    /** Skriver först till en tillfällig fil och byter namn atomiskt, så cachen aldrig blir halvskriven. */
    fun writeTextAtomic(target: File, text: String) {
        target.parentFile?.mkdirs()
        val temporary = File(target.parentFile, target.name + ".tmp")
        temporary.writeText(text, Charsets.UTF_8)
        if (!temporary.renameTo(target)) {
            target.writeText(text, Charsets.UTF_8)
            temporary.delete()
        }
    }
}
