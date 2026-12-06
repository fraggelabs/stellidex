package com.stellidex.app.photo

import com.stellidex.astro.TimeWindow
import com.stellidex.data.CloudHour

/**
 * Den längsta klara stunden (högst två åttondelar moln) inom [window], enligt prognosens timmar.
 * Varje värde gäller timmen fram till sin tid (`[timeMillis - 1 h, timeMillis]`).
 *
 * Den räknas bara om den är värd att gå ut för: minst två timmar, eller minst 70 % av ett kortare
 * fönster. Annars null.
 */
internal fun clearStretch(window: TimeWindow, hours: List<CloudHour>): TimeWindow? {
    val hour = 3_600_000L
    var best: TimeWindow? = null
    var start: Long? = null
    var end = 0L
    for (h in hours.sortedBy { it.timeMillis }) {
        val from = maxOf(h.timeMillis - hour, window.startMillis)
        val to = minOf(h.timeMillis, window.endMillis)
        if (to <= from) continue
        val clear = h.total <= 2
        if (clear && start != null && from <= end) {
            end = to
        } else if (clear) {
            start = from
            end = to
        } else {
            start = null
        }
        if (start != null && (best == null || end - start > best.durationMillis)) best = TimeWindow(start, end)
    }
    val needed = minOf(2 * hour, (window.durationMillis * 0.7).toLong())
    return best?.takeIf { it.durationMillis >= needed }
}
