package com.stellidex.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class CloudRepositoryTest {

    @Test
    fun `tolkar MET Norway GeoJSON och omvandlar procent till oktas`() {
        val json = """
            {
              "type": "Feature",
              "properties": {
                "timeseries": [
                  {
                    "time": "2026-11-28T20:00:00Z",
                    "data": {
                      "instant": {
                        "details": {
                          "cloud_area_fraction": 0.0,
                          "cloud_area_fraction_low": 0.0,
                          "cloud_area_fraction_medium": 0.0,
                          "cloud_area_fraction_high": 0.0
                        }
                      }
                    }
                  },
                  {
                    "time": "2026-11-28T21:00:00Z",
                    "data": {
                      "instant": {
                        "details": {
                          "cloud_area_fraction": 50.0,
                          "cloud_area_fraction_low": 12.5,
                          "cloud_area_fraction_medium": 25.0,
                          "cloud_area_fraction_high": 100.0
                        }
                      }
                    }
                  },
                  {
                    "time": "2026-11-28T22:00:00Z",
                    "data": {
                      "instant": {
                        "details": {
                          "cloud_area_fraction": 95.0
                        }
                      }
                    }
                  }
                ]
              }
            }
        """.trimIndent()

        val hours = CloudRepository.parse(json)
        assertEquals(3, hours.size)
        // Värdet kl. 20:00 gäller 20:00–21:00 (timeMillis = slutet av timmen).
        assertEquals(Instant.parse("2026-11-28T21:00:00Z").toEpochMilli(), hours[0].timeMillis)
        assertEquals(0, hours[0].total)

        assertEquals(Instant.parse("2026-11-28T22:00:00Z").toEpochMilli(), hours[1].timeMillis)
        assertEquals(4, hours[1].total)
        assertEquals(1, hours[1].low)
        assertEquals(2, hours[1].medium)
        assertEquals(8, hours[1].high)

        // Saknade delvärden blir 0 och 95 % avrundas till 8 oktas.
        assertEquals(8, hours[2].total)
        assertEquals(0, hours[2].low)
    }

    @Test
    fun `stannar nar MET Norway byter fran timvisa till sextimmarssteg`() {
        val json = """
            {
              "properties": {
                "timeseries": [
                  { "time": "2026-11-28T20:00:00Z", "data": { "instant": { "details": { "cloud_area_fraction": 10.0 } } } },
                  { "time": "2026-11-28T21:00:00Z", "data": { "instant": { "details": { "cloud_area_fraction": 20.0 } } } },
                  { "time": "2026-11-29T03:00:00Z", "data": { "instant": { "details": { "cloud_area_fraction": 100.0 } } } }
                ]
              }
            }
        """.trimIndent()

        val hours = CloudRepository.parse(json)
        assertEquals(2, hours.size)
    }

    @Test
    fun `parseExpires respekterar giltig header och faller tillbaka pa standard`() {
        val now = Instant.parse("2026-11-28T20:00:00Z").toEpochMilli()
        val future = CloudRepository.parseExpires("Sat, 28 Nov 2026 22:00:00 GMT", now)
        assertEquals(Instant.parse("2026-11-28T22:00:00Z").toEpochMilli(), future)

        // En redan utgången Expires hålls minst 30 minuter framåt så att vi inte spamar API:et.
        val past = CloudRepository.parseExpires("Sat, 28 Nov 2026 19:00:00 GMT", now)
        assertEquals(now + 30 * 60_000L, past)

        // Saknad header ger 1 timmes cache.
        val missing = CloudRepository.parseExpires(null, now)
        assertEquals(now + 60 * 60_000L, missing)
    }

    @Test
    fun `trasig json ger tom lista`() {
        assertTrue(CloudRepository.parse("inte json").isEmpty())
    }
}
