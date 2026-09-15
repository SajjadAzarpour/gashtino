package ir.gashtino.app.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavHostController
import dagger.hilt.android.lifecycle.HiltViewModel
import ir.gashtino.app.R
import ir.gashtino.app.core.geo.Geo
import ir.gashtino.app.core.persian.Persian
import ir.gashtino.app.core.time.PersianDate
import ir.gashtino.app.core.time.PersianSeason
import ir.gashtino.app.core.time.season
import ir.gashtino.app.core.time.tehranPersian
import ir.gashtino.app.data.local.GrantDao
import ir.gashtino.app.data.local.VisitDao
import ir.gashtino.app.data.repo.Place
import ir.gashtino.app.domain.repo.UserSession
import ir.gashtino.app.domain.repo.PassportRepository
import ir.gashtino.app.domain.repo.PlaceRepository
import ir.gashtino.app.domain.repo.SettingsRepository
import ir.gashtino.app.domain.repo.TripRepository
import ir.gashtino.app.ui.AppViewModel
import ir.gashtino.app.ui.components.*
import ir.gashtino.app.ui.riseIn
import ir.gashtino.app.ui.nav.Routes
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.time.Instant
import javax.inject.Inject

/**
 * S04 — Home. Priority order (UI/UX §S04): nearby recommendation, active trip/mission,
 * pending visit, latest stamp, saved places, seasonal goal. Never an empty home: when
 * location is unavailable the selected city is the basis and we explain it (§S04).
 */
@HiltViewModel
class HomeViewModel @Inject constructor(
    private val session: UserSession,
    private val places: PlaceRepository,
    private val visits: VisitDao,
    private val grants: GrantDao,
    private val trips: TripRepository,
    private val passport: PassportRepository,
    private val settings: SettingsRepository,
) : ViewModel() {

    data class Ui(
        val ready: Boolean = false,
        val nearby: List<Pair<Place, Double>> = emptyList(),
        val basisCityName: String? = null,
        val pendingCount: Int = 0,
        val latestStampRule: String? = null,
        val latestStampPlace: String? = null,
        val saved: List<Place> = emptyList(),
        val tripsOpen: Int = 0,
        val seasonsThisYear: Int = 0,
    )

    private val _ui = MutableStateFlow(Ui())
    val ui: StateFlow<Ui> = _ui.asStateFlow()

    fun refresh() = viewModelScope.launch {
        val uid = session.userId.value
        val placesList = places.listOnce()
        val cityId = session.startingCity.value
        val basisCity = cityId?.let { places.provinceNameFor(it) }
        val origin = cityId?.let { places.countyCenter(it) }
        val nearby = if (origin != null) {
            places.nearby(origin).take(6).map { it to Geo.distanceMeters(origin, it.point) }
        } else placesList.take(6).map { it to 0.0 }
        val pending = visits.pendingSyncCount()
        val grantList = grants.forUser(uid).maxByOrNull { it.grantedAt }
        val savedList = places.savedOnce(uid).mapNotNull { places.place(it) }.take(6)
        val openTrips = trips.flowOnce(uid).count { it.closedAt == null }
        val approved = visits.approved(uid)
        val seasons = approved.mapNotNull { v -> v.receiptAt?.let { Instant.ofEpochMilli(it).tehranPersian() } }
            .filter { it.year == Instant.now().tehranPersian().year }.map { it.season() }.toSet()
        _ui.value = Ui(
            ready = true,
            nearby = nearby,
            basisCityName = basisCity,
            pendingCount = pending,
            latestStampRule = grantList?.ruleId,
            latestStampPlace = grantList?.placeId?.let { places.place(it)?.nameFa },
            saved = savedList,
            tripsOpen = openTrips,
            seasonsThisYear = seasons.size,
        )
    }
}

/** Suspend-once helpers added to PlaceRepository for non-reactive reads. */
suspend fun PlaceRepository.listOnce(): List<Place> = allOnce()
suspend fun PlaceRepository.savedOnce(uid: String): List<String> = savedListOnce(uid)

@Composable
fun HomeScreen(nav: NavHostController, vm: HomeViewModel = hiltViewModel()) {
    val app: AppViewModel = hiltViewModel()
    val state by vm.ui.collectAsState()
    LaunchedEffect(Unit) { vm.refresh() }
    Scaffold { p ->
        if (!state.ready) { Loader(Modifier.padding(p)); return@Scaffold }
        Column(Modifier.padding(p).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
            Spacer(Modifier.height(12.dp))
            Text(stringResource(R.string.home_greeting), style = MaterialTheme.typography.headlineMedium,
                modifier = Modifier.riseIn(0))
            Text(stringResource(R.string.app_tagline), style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.riseIn(1))
            Spacer(Modifier.height(8.dp))
            val basis = state.basisCityName
            if (basis != null) {
                Text(stringResource(R.string.home_no_location, basis), style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.height(16.dp))

            SectionTitle(stringResource(R.string.home_nearby), modifier = Modifier.riseIn(2))
            if (state.nearby.isEmpty()) {
                Text(stringResource(R.string.home_empty), style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.riseIn(3)) {
                    items(state.nearby, key = { it.first.id }) { (place, distM) ->
                        DestinationCard(
                            place = place,
                            onClick = { nav.navigate(Routes.destination(place.id)) },
                            distanceKm = if (distM > 0) distM / 1000 else null,
                            modifier = Modifier.width(240.dp),
                        )
                    }
                }
            }
            Spacer(Modifier.height(16.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.riseIn(4)) {
                OutlinedCard(onClick = { nav.navigate(Routes.TRIPS) }, modifier = Modifier.weight(1f)) {
                    Column(Modifier.padding(14.dp)) {
                        Text(stringResource(R.string.active_trip), style = MaterialTheme.typography.titleSmall)
                        Fa(Persian.toPersianDigits(state.tripsOpen.toLong()), style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                OutlinedCard(onClick = { nav.navigate(Routes.UPLOAD_QUEUE) }, modifier = Modifier.weight(1f)) {
                    Column(Modifier.padding(14.dp)) {
                        Text(stringResource(R.string.home_pending), style = MaterialTheme.typography.titleSmall)
                        // Reactive count: the card must not go stale between refreshes
                        // (same flow that drives the bottom-nav badge).
                        val pendingNow = app.pendingCount.collectAsState().value
                        Fa(stringResource(R.string.pending_count, Persian.toPersianDigits(pendingNow.toLong())),
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                OutlinedCard(onClick = { nav.navigate(Routes.MISSIONS) }, modifier = Modifier.weight(1f)) {
                    Column(Modifier.padding(14.dp)) {
                        Text(stringResource(R.string.home_mission_next), style = MaterialTheme.typography.titleSmall)
                        Text(stringResource(R.string.missions_title), style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            Spacer(Modifier.height(16.dp))

            state.latestStampRule?.let { rule ->
                SectionTitle(stringResource(R.string.home_latest_stamp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    StampBadgeFor(rule)
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(stringResource(achievementTitle(rule)), style = MaterialTheme.typography.titleSmall)
                        state.latestStampPlace?.let {
                            Text(it, style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
            }

            if (state.saved.isNotEmpty()) {
                SectionTitle(stringResource(R.string.home_saved))
                LazyColumn(Modifier.heightIn(max = 260.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(state.saved, key = { it.id }) { place ->
                        CompactPlaceRow(place = place, onClick = { nav.navigate(Routes.destination(place.id)) })
                    }
                }
                Spacer(Modifier.height(16.dp))
            }

            SectionTitle(stringResource(R.string.home_season_goal))
            Card(Modifier.fillMaxWidth()) {
                Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(painterResource(R.drawable.ic_gas_sun), null, tint = MaterialTheme.colorScheme.secondary)
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.a_seasonal_traveler), style = MaterialTheme.typography.titleSmall)
                        val sName = stringResource(seasonRes(currentSeason()))
                        Fa(stringResource(R.string.seasonal_goal_hint, sName, Persian.toPersianDigits(state.seasonsThisYear.toLong())),
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            Spacer(Modifier.height(28.dp))
        }
    }
}

fun currentSeason(): PersianSeason =
    with(PersianDate.of(java.time.LocalDate.now())) { if (month in 1..3) PersianSeason.SPRING else if (month in 4..6) PersianSeason.SUMMER else if (month in 7..9) PersianSeason.AUTUMN else PersianSeason.WINTER }

@Composable private fun SectionTitle(text: String, modifier: Modifier = Modifier) =
    Text(text, style = MaterialTheme.typography.titleMedium, modifier = modifier.padding(bottom = 8.dp))

@Composable
private fun StampBadgeFor(ruleId: String) {
    val res = when {
        ruleId.contains("village") || ruleId.contains("landscape") -> R.drawable.gas_badge_nature
        ruleId.contains("photo") || ruleId.contains("memor") || ruleId.contains("voice") || ruleId.contains("written") -> R.drawable.gas_badge_memory
        ruleId.contains("return") || ruleId.contains("year") || ruleId.contains("same_place") || ruleId.contains("master") -> R.drawable.gas_badge_return
        else -> R.drawable.gas_badge_heritage
    }
    Image(painterResource(res), null, Modifier.size(40.dp))
}

@Composable
fun achievementTitle(ruleId: String): Int = when (ruleId) {
    "first_visit" -> R.string.a_first_visit
    "nearby_5" -> R.string.a_nearby_5
    "home_collection" -> R.string.a_home_collection
    "category_mix" -> R.string.a_category_mix
    "villages" -> R.string.a_villages
    "county_explorer" -> R.string.a_county_explorer
    "province_explorer" -> R.string.a_province_explorer
    "written_memories" -> R.string.a_written_memories
    "voice_memories" -> R.string.a_voice_memories
    "seasonal_traveler" -> R.string.a_seasonal_traveler
    "same_place_seasons" -> R.string.a_same_place_seasons
    "one_year_later" -> R.string.a_one_year_later
    "recreated_photo" -> R.string.a_recreated_photo
    "contributor" -> R.string.a_contributor
    "photo_collection" -> R.string.a_photo_collection
    "annual_return" -> R.string.a_one_year_later
    else -> R.string.achievements_title
}

@Composable
fun seasonRes(s: PersianSeason): Int = when (s) {
    PersianSeason.SPRING -> R.string.season_spring
    PersianSeason.SUMMER -> R.string.season_summer
    PersianSeason.AUTUMN -> R.string.season_autumn
    PersianSeason.WINTER -> R.string.season_winter
}
