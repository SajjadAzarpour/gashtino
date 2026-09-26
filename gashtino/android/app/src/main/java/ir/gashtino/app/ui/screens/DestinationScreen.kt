package ir.gashtino.app.ui.screens

import android.annotation.SuppressLint
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.Spacer
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.first
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavHostController
import dagger.hilt.android.lifecycle.HiltViewModel
import ir.gashtino.app.R
import ir.gashtino.app.core.geo.Geo
import ir.gashtino.app.core.geo.GeoPoint
import ir.gashtino.app.core.persian.Persian
import ir.gashtino.app.data.location.LocationProvider
import ir.gashtino.app.data.local.PlaceDao
import ir.gashtino.app.data.repo.MissionStep
import ir.gashtino.app.data.repo.Place
import ir.gashtino.app.data.repo.parseSteps
import ir.gashtino.app.data.repo.toDomain
import ir.gashtino.app.domain.repo.UserSession
import ir.gashtino.app.domain.repo.PlaceRepository
import ir.gashtino.app.domain.repo.PassportRepository
import ir.gashtino.app.ui.AppViewModel
import ir.gashtino.app.ui.components.*
import ir.gashtino.app.ui.theme.*
import ir.gashtino.app.ui.nav.Routes
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import javax.inject.Inject

/**
 * S08 — Destination detail. Content order per UI/UX §S08: photo, name/location,
 * category + access chips, concise description, reliable access info, check-in zone,
 * stamp progress, related missions, source/last update, CTA. Capture is disabled or
 * explained for closed/photography-restricted states (§S08 states).
 */
@HiltViewModel
class DestinationViewModel @Inject constructor(
    private val places: PlaceRepository,
    private val visits: ir.gashtino.app.data.local.VisitDao,
    private val missionDao: ir.gashtino.app.data.local.MissionDao,
    private val passport: PassportRepository,
    private val session: UserSession,
) : ViewModel() {
    data class Ui(
        val place: Place? = null,
        val ready: Boolean = false,
        val saved: Boolean = false,
        val episodes: Int = 0,
        val tierTitleKey: String? = null,
        val relatedMissions: List<Pair<String, String>> = emptyList(),
        val distanceFromCity: Double? = null,
        val visited: Boolean = false,
    )
    private val _ui = MutableStateFlow(Ui())
    val ui: StateFlow<Ui> = _ui.asStateFlow()

    fun load(placeId: String) = viewModelScope.launch {
        val p = places.place(placeId) ?: return@launch
        val uid = session.userId.value
        val (tier, eps) = passport.tierFor(uid, placeId)
        val all: List<ir.gashtino.app.data.local.MissionEntity> = missionDao.allFlow().first()
        val related = all.filter { m -> parseSteps(m.steps).any { it.placeId == placeId } }.map { m -> m.id to m.titleFa }
        _ui.value = Ui(
            place = p, ready = true,
            saved = places.isSaved(uid, placeId),
            episodes = eps,
            tierTitleKey = tier?.titleKey,
            relatedMissions = related,
            visited = visits.approved(uid).any { it.placeId == placeId },
        )
    }

    fun toggleSave() = viewModelScope.launch {
        val p = _ui.value.place ?: return@launch
        val uid = session.userId.value
        if (_ui.value.saved) places.unsave(uid, p.id) else places.save(uid, p.id)
        _ui.value = _ui.value.copy(saved = !_ui.value.saved)
    }
}

/** Offline turn-free guidance: distance and compass bearing from the current GPS fix. */
@HiltViewModel
class OfflineDirectionsViewModel @Inject constructor(
    private val locations: LocationProvider,
) : ViewModel() {
    data class Ui(
        val open: Boolean = false,
        val loading: Boolean = false,
        val distanceMeters: Double? = null,
        val bearingDegrees: Double? = null,
        val unavailable: Boolean = false,
    )
    private val _ui = MutableStateFlow(Ui())
    val ui: StateFlow<Ui> = _ui.asStateFlow()

    @SuppressLint("MissingPermission")
    fun measure(target: GeoPoint) = viewModelScope.launch {
        _ui.value = Ui(open = true, loading = true)
        if (!locations.hasLocationPermission) {
            _ui.value = Ui(open = true, unavailable = true)
            return@launch
        }
        val sample = runCatching { locations.requestFresh() }.getOrNull()
        if (sample == null) {
            _ui.value = Ui(open = true, unavailable = true)
            return@launch
        }
        _ui.value = Ui(
            open = true,
            distanceMeters = Geo.distanceMeters(sample.point, target),
            bearingDegrees = bearing(sample.point, target),
        )
    }

    fun close() { _ui.value = Ui() }

    private fun bearing(from: GeoPoint, to: GeoPoint): Double {
        val lat1 = Math.toRadians(from.lat)
        val lat2 = Math.toRadians(to.lat)
        val dLng = Math.toRadians(to.lng - from.lng)
        val y = sin(dLng) * cos(lat2)
        val x = cos(lat1) * sin(lat2) - sin(lat1) * cos(lat2) * cos(dLng)
        return (Math.toDegrees(atan2(y, x)) + 360.0) % 360.0
    }
}

@Composable
fun DestinationScreen(
    nav: NavHostController,
    placeId: String,
    vm: DestinationViewModel = hiltViewModel(),
    directionsVm: OfflineDirectionsViewModel = hiltViewModel(),
) {
    val state by vm.ui.collectAsState()
    val directions by directionsVm.ui.collectAsState()
    LaunchedEffect(placeId) { vm.load(placeId) }
    val place = state.place
    Scaffold(containerColor = MaterialTheme.colorScheme.background) { p ->
        if (!state.ready || place == null) { Loader(Modifier.padding(p)); return@Scaffold }
        Column(Modifier.padding(p).verticalScroll(rememberScrollState())) {
            Box(Modifier.fillMaxWidth().height(286.dp)) {
                DestinationHero(place, Modifier.fillMaxSize())
                Box(
                    Modifier.fillMaxSize().background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, Ink.copy(alpha = 0.82f)),
                        ),
                    ),
                )
                Surface(
                    Modifier.align(Alignment.TopStart).padding(12.dp).size(48.dp),
                    shape = CircleShape,
                    color = Color.White.copy(alpha = 0.92f),
                ) {
                    IconButton(onClick = { nav.popBackStack() }) {
                        Icon(
                            androidx.compose.ui.res.painterResource(R.drawable.ic_gas_chevron_right),
                            stringResource(R.string.back),
                            tint = Ink,
                        )
                    }
                }
                Surface(
                    Modifier.align(Alignment.TopEnd).padding(12.dp).size(48.dp),
                    shape = CircleShape,
                    color = Color.White.copy(alpha = 0.92f),
                ) {
                    IconButton(onClick = { vm.toggleSave() }) {
                        Icon(
                            androidx.compose.ui.res.painterResource(
                                if (state.saved) R.drawable.ic_gas_bookmark_filled else R.drawable.ic_gas_bookmark,
                            ),
                            stringResource(if (state.saved) R.string.saved_dest else R.string.save_dest),
                            tint = if (state.saved) Pomegranate else Ink,
                        )
                    }
                }
                Column(
                    Modifier.align(Alignment.BottomEnd).padding(18.dp),
                    horizontalAlignment = Alignment.End,
                ) {
                    Text(
                        place.nameFa,
                        style = MaterialTheme.typography.headlineLarge,
                        color = Color.White,
                        maxLines = 2,
                    )
                    Text(
                        place.introFa,
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.9f),
                        maxLines = 2,
                    )
                }
            }
            Column(Modifier.padding(16.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    PlaceStatusChip(place.accessStatus)
                    StatusPill(categoryLabel(place.categoryId), Teal)
                    if (place.sample) SampleBadge()
                }
                Spacer(Modifier.height(14.dp))

                // Reliable access info — unknown values stay unknown (spec §2).
                Card(
                    Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.24f)),
                ) {
                    Column(Modifier.padding(14.dp)) {
                        Text(stringResource(R.string.access_notes_title), style = MaterialTheme.typography.titleSmall)
                        Spacer(Modifier.height(4.dp))
                        AccessInfoRow(place)
                    }
                }
                Spacer(Modifier.height(12.dp))

                // Check-in zone + stamp progress (only shows real data).
                Card(
                    Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                ) {
                    Column(Modifier.padding(12.dp)) {
                        Text(stringResource(R.string.stamp_progress), style = MaterialTheme.typography.titleSmall)
                        Spacer(Modifier.height(6.dp))
                        if (state.episodes == 0) {
                            Text(stringResource(R.string.tier_1), style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(stringResource(R.string.next_unlock) + ": " + stringResource(R.string.tier_3),
                                style = MaterialTheme.typography.bodySmall, color = Muted())
                        } else {
                            Fa(
                                stringResource(R.string.progress_of,
                                    Persian.toPersianDigits(state.episodes.toLong()),
                                    nextTierThreshold(state.episodes)),
                                style = MaterialTheme.typography.bodyMedium,
                            )
                            state.tierTitleKey?.let { Text(stringResource(tierTitleRes(it)), style = MaterialTheme.typography.titleSmall) }
                        }
                        Spacer(Modifier.height(4.dp))
                        TextButton(onClick = { nav.navigate(Routes.destCard(place.id)) }) {
                            Text(stringResource(R.string.export_safe))
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))

                // Related missions
                if (state.relatedMissions.isNotEmpty()) {
                    Text(stringResource(R.string.related_missions), style = MaterialTheme.typography.titleSmall)
                    state.relatedMissions.forEach { (id, title) ->
                        TextButton(onClick = { nav.navigate(Routes.mission(id)) }) { Text(title) }
                    }
                    Spacer(Modifier.height(8.dp))
                }

                SourceFreshness(place.lastVerifiedAt, place.sourceRef)
                if (place.archived) {
                    InlineError(stringResource(R.string.archived_notice), onRetry = { nav.popBackStack() })
                }
                Spacer(Modifier.height(16.dp))

                // Capture CTA: disabled/explained by state (§S08).
                when {
                    place.accessStatus == "closed" || place.accessStatus == "temp_closed" -> {
                        PrimaryAction(stringResource(R.string.check_in_cta), {}, enabled = false, modifier = Modifier.fillMaxWidth())
                        Text(stringResource(R.string.check_in_closed), style = MaterialTheme.typography.bodySmall, color = Warning())
                    }
                    place.photographyRestricted -> {
                        PrimaryAction(stringResource(R.string.check_in_cta), { startCheckIn(nav, place.id) }, modifier = Modifier.fillMaxWidth())
                        Text(stringResource(R.string.check_in_restricted), style = MaterialTheme.typography.bodySmall, color = Warning())
                    }
                    else -> {
                        PrimaryAction(stringResource(R.string.check_in_cta), { startCheckIn(nav, place.id) }, modifier = Modifier.fillMaxWidth())
                    }
                }
                Spacer(Modifier.height(8.dp))
                SecondaryAction(stringResource(R.string.directions), { directionsVm.measure(place.point) }, Modifier.fillMaxWidth())
                Spacer(Modifier.height(28.dp))
            }
        }
    }
    if (directions.open) {
        AlertDialog(
            onDismissRequest = { directionsVm.close() },
            title = { Text(stringResource(R.string.offline_directions_title)) },
            text = {
                when {
                    directions.loading -> Text(stringResource(R.string.offline_directions_loading))
                    directions.unavailable -> Text(stringResource(R.string.offline_directions_unavailable))
                    else -> Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        directions.distanceMeters?.let {
                            Text(stringResource(R.string.offline_directions_distance, Persian.toPersianDigits(it.toLong())))
                        }
                        directions.bearingDegrees?.let {
                            Text(stringResource(R.string.offline_directions_bearing, Persian.toPersianDigits(it.toLong())))
                        }
                        Text(stringResource(R.string.offline_directions_note), style = MaterialTheme.typography.bodySmall, color = Muted)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { directionsVm.close() }) { Text(stringResource(R.string.close)) }
            },
        )
    }
}

private fun startCheckIn(nav: NavHostController, placeId: String) {
    // Permission primer first (S10), then readiness (S11) — spec flow order.
    nav.navigate(Routes.permission(placeId))
}

@Composable
private fun AccessInfoRow(place: Place) {
    Column {
        Text(stringResource(R.string.access_notes_title), style = MaterialTheme.typography.titleSmall)
        Spacer(Modifier.height(4.dp))
        place.typicalMinutes?.let {
            AccessLine(R.drawable.ic_gas_clock, stringResource(R.string.visit_duration, Persian.toPersianDigits(it.toLong())))
        }
        place.openingHours?.let { AccessLine(R.drawable.ic_gas_clock, it) }
            ?: AccessLine(R.drawable.ic_gas_question_circle, stringResource(R.string.hours_unknown))
        place.accessNotesFa?.let { AccessLine(R.drawable.ic_gas_info, it) }
        place.entranceCostFa?.let { AccessLine(R.drawable.ic_gas_ticket, it) }
        place.bestSeason?.let { AccessLine(R.drawable.ic_gas_flower, stringResource(R.string.best_season_label, it)) }
        place.accessNotesFa ?: AccessLine(R.drawable.ic_gas_question_circle, stringResource(R.string.access_unknown))
    }
}

@Composable
private fun AccessLine(iconRes: Int, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(androidx.compose.ui.res.painterResource(iconRes), null, Modifier.size(16.dp), tint = Muted())
        Spacer(Modifier.width(6.dp))
        Fa(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun categoryLabel(cat: String): String = stringResource(
    when (cat) {
        "historical" -> R.string.cat_historical
        "natural" -> R.string.cat_natural
        "village" -> R.string.cat_village
        "garden" -> R.string.cat_garden
        else -> R.string.cat_cultural
    },
)
private fun tierTitleRes(key: String): Int = when (key) {
    "tier_1" -> R.string.tier_1
    "tier_3" -> R.string.tier_3
    "tier_5" -> R.string.tier_5
    "tier_10" -> R.string.tier_10
    else -> R.string.tier_20
}
private fun nextTierThreshold(current: Int): String {
    // Thresholds come from the award rule catalog, never duplicated here.
    val nexts = ir.gashtino.app.core.award.RepeatTiers.TIERS.map { it.episodes }
    return Persian.toPersianDigits(nexts.firstOrNull { it > current }?.toLong() ?: nexts.last().toLong())
}

@Composable
private fun Muted() = MaterialTheme.colorScheme.onSurfaceVariant
@Composable
private fun Warning() = MaterialTheme.colorScheme.error
