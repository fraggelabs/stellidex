package com.stellidex.data

import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.nio.file.Files

class NetworkClientTest {

    @Test
    fun `readTextBounded laser svar inom gransen`() {
        val body = "hej stjärnhimmel".toResponseBody("text/plain".toMediaType())
        assertEquals("hej stjärnhimmel", NetworkClient.readTextBounded(body, 64))
    }

    @Test
    fun `readTextBounded avbryter nar svaret overstiger gransen`() {
        val body = "a".repeat(200).toResponseBody("text/plain".toMediaType())
        assertNull(NetworkClient.readTextBounded(body, 100))
    }

    @Test
    fun `writeTextAtomic skriver och ersatter fil utan kvarlamnad tmp`() {
        val dir = Files.createTempDirectory("stellidex-test").toFile()
        try {
            val file = dir.resolve("cache.json")
            NetworkClient.writeTextAtomic(file, "forsta")
            assertEquals("forsta", file.readText())
            NetworkClient.writeTextAtomic(file, "andra")
            assertEquals("andra", file.readText())
            assertEquals(listOf("cache.json"), dir.list()?.toList())
        } finally {
            dir.deleteRecursively()
        }
    }
}
