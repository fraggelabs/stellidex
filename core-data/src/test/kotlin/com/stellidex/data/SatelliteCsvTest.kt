package com.stellidex.data

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant

class SatelliteCsvTest {

    // En riktig rad från CelesTrak (ISS, 12 november 2026).
    private val csv = """
        OBJECT_NAME,OBJECT_ID,EPOCH,MEAN_MOTION,ECCENTRICITY,INCLINATION,RA_OF_ASC_NODE,ARG_OF_PERICENTER,MEAN_ANOMALY,EPHEMERIS_TYPE,CLASSIFICATION_TYPE,NORAD_CAT_ID,ELEMENT_SET_NO,REV_AT_EPOCH,BSTAR,MEAN_MOTION_DOT,MEAN_MOTION_DDOT
        ISS (ZARYA),1998-067A,2026-11-12T10:22:57.431424,15.49332729,.0007327,51.6324,286.4897,17.4271,342.6968,0,U,25544,999,59473,.15481E-3,.8191E-4,0
    """.trimIndent()

    @Test
    fun `CelesTraks CSV last ratt`() {
        val iss = SatelliteRepository.parseCsv(csv).single()
        assertEquals("ISS (ZARYA)", iss.name)
        assertEquals(25544, iss.noradId)
        assertEquals(Instant.parse("2026-11-12T10:22:57.431Z").toEpochMilli(), iss.epochMillis)
        assertEquals(15.49332729, iss.meanMotionRevPerDay, 1e-9)
        assertEquals(0.0007327, iss.eccentricity, 1e-12)
        assertEquals(51.6324, iss.inclinationDeg, 1e-9)
        assertEquals(0.15481e-3, iss.bstar, 1e-12)
    }

    @Test
    fun `trasiga rader hoppas over`() {
        val broken = csv + "\nBAD,ROW,not-a-date,1,2,3,4,5,6,0,U,x,1,1,1,1,0"
        assertEquals(1, SatelliteRepository.parseCsv(broken).size)
    }
}
