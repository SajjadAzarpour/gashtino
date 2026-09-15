package ir.gashtino.app.core.episodes

import ir.gashtino.app.core.time.PersianDate
import ir.gashtino.app.core.time.tehranPersian
import java.time.Duration
import java.time.Instant

/**
 * Server-derived return episodes (spec §5).
 *
 * Default rule: sorted eligible approved captures stay in the same episode until at
 * least [gapHours] (72h default) elapsed since the last eligible visit; a new episode
 * also requires a different Tehran calendar date. Late offline approvals are handled by
 * recomputing purely from capture times — deterministic and order-independent for the
 * *sorted* input set, so replaying out-of-order events cannot fabricate trips.
 * User-edited trip dates are never inputs here.
 */
data class EligibleCapture(
    val destinationId: String,
    val instant: Instant,
)

data class Episode(
    val destinationId: String,
    val startedAt: Instant,
    val endedAt: Instant,
    val visits: List<Instant>,
) {
    val startTehranDate: PersianDate get() = startedAt.tehranPersian()
}

class EpisodeEngine(private val gap: Duration = Duration.ofHours(72)) {

    /**
     * Groups all eligible captures per destination into episodes. Deterministic given
     * the capture instants; duplicates at the same instant collapse to one visit day.
     */
    fun group(captures: List<EligibleCapture>): Map<String, List<Episode>> {
        val byPlace = captures.groupBy { it.destinationId }
        val out = mutableMapOf<String, List<Episode>>()
        for ((place, list) in byPlace) {
            val sorted = list.map { it.instant }.distinct().sorted()
            if (sorted.isEmpty()) { out[place] = emptyList(); continue }
            val episodes = mutableListOf<MutableList<Instant>>()
            var current = mutableListOf(sorted.first())
            for (i in 1 until sorted.size) {
                val prev = current.last()
                val t = sorted[i]
                val gapOk = Duration.between(prev, t) >= gap
                val dayOk = prev.tehranPersian() != t.tehranPersian()
                if (gapOk && dayOk) {
                    episodes += current
                    current = mutableListOf(t)
                } else {
                    current += t
                }
            }
            episodes += current
            out[place] = episodes.map {
                Episode(place, it.first(), it.last(), it)
            }
        }
        return out
    }
}
