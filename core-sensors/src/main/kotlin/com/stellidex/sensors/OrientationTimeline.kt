package com.stellidex.sensors

/**
 * De senaste riktningarna från sensorn, var och en med sin tidsstämpel, så att riktningen kan
 * räknas ut för vilken tidpunkt som helst – inte bara när sensorn råkar skicka ett värde.
 *
 * Varför: sensorn och skärmen har olika takt (Tab S9+: sensorn 105 gånger per sekund, skärmen 120).
 * Tar man bara "senaste värdet" får ungefär var åttonde bildruta inget nytt värde, himlen står
 * still en bildruta och hoppar sedan ikapp – små ryck när man vrider. Genom att i stället blanda
 * mellan de två värdena närmast bildrutans tid flyter rörelsen jämnt i skärmens takt.
 *
 * Ren Kotlin, trådsäker (sensortråden skriver, ritningen läser).
 */
class OrientationTimeline(private val capacity: Int = 16) {
    private val times = LongArray(capacity)
    private val values = Array(capacity) { FloatArray(4) }
    private var count = 0
    private var newest = -1

    @Synchronized
    fun clear() {
        count = 0
        newest = -1
    }

    /** Ett nytt sensorvärde. Tiderna ska komma i ordning. */
    @Synchronized
    fun add(timeNanos: Long, q: FloatArray) {
        if (count > 0 && timeNanos <= times[newest]) return
        newest = (newest + 1) % capacity
        times[newest] = timeNanos
        q.copyInto(values[newest])
        if (count < capacity) count++
    }

    /**
     * Riktningen vid [timeNanos] (samma klocka som [add]). Mellan två värden blandas de mjukt.
     * Strax efter det senaste räknas riktningen fram i samma fart som mellan de två senaste värdena
     * (sensorvärden kommer alltid fram lite sent, och då ska himlen fortsätta röra sig jämnt i
     * stället för att stanna upp). Långt efter, eller före det äldsta, ges det senaste värdet.
     * @return false om inget värde har kommit än
     */
    @Synchronized
    fun sample(timeNanos: Long, out: FloatArray): Boolean {
        if (count == 0) return false
        if (timeNanos >= times[newest]) {
            val ahead = timeNanos - times[newest]
            val previous = (newest - 1 + capacity) % capacity
            val span = times[newest] - times[previous]
            if (count < 2 || ahead > MAX_EXTRAPOLATION_NANOS || span <= 0L || span > MAX_EXTRAPOLATION_NANOS) {
                values[newest].copyInto(out)
            } else {
                Quaternion.slerp(values[previous], values[newest], 1f + ahead.toFloat() / span, out)
            }
            return true
        }
        // Gå bakåt från det senaste tills vi hittar paret som omger tiden.
        var later = newest
        for (step in 1 until count) {
            val earlier = (newest - step + capacity) % capacity
            if (times[earlier] <= timeNanos) {
                val span = (times[later] - times[earlier]).toFloat()
                val t = if (span > 0f) (timeNanos - times[earlier]) / span else 1f
                Quaternion.slerp(values[earlier], values[later], t, out)
                return true
            }
            later = earlier
        }
        // Före det äldsta sparade värdet: klockorna stämmer inte – ta det senaste.
        values[newest].copyInto(out)
        return true
    }

    private companion object {
        /** Längre fram än så här räknas inte riktningen (då har sensorn stannat eller hakat upp sig). */
        const val MAX_EXTRAPOLATION_NANOS = 40_000_000L
    }
}
