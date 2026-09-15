package ir.gashtino.app.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.Spacer
import androidx.compose.ui.Modifier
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
import ir.gashtino.app.core.persian.Persian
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

@Composable
fun DestinationScreen(nav: NavHostController, placeId: String, vm: DestinationViewModel = hiltViewModel()) {
    val state by vm.ui.collectAsState()
    LaunchedEffect(placeId) { vm.load(placeId) }
    val place = state.place
    Scaffold(topBar = {
        GashtinoTopBar(place?.nameFa ?: "", onBack = { nav.popBackStack() }, actions = {
            IconButton(onClick = { vm.toggleSave() }) {
                Icon(
                    androidx.compose.ui.res.painterResource(
                        if (state.saved) R.drawable.ic_gas_bookmark_filled else R.drawable.ic_gas_bookmark,
                    ),
                    stringResource(if (state.saved) R.string.saved_dest else R.string.save_dest),
                )
            }
        })
    }) { p ->
        if (!state.ready || place == null) { Loader(Modifier.padding(p)); return@Scaffold }
        Column(Modifier.padding(p).verticalScroll(rememberScrollState())) {
            DestinationHero(place, Modifier.fillMaxWidth().height(240.dp))
            Column(Modifier.padding(16.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    PlaceStatusChip(place.accessStatus)
                    StatusPill(categoryLabel(place.categoryId), Teal)
                    if (place.sample) SampleBadge()
                }
                Spacer(Modifier.height(12.dp))
                Text(place.nameFa, style = MaterialTheme.typography.headlineSmall)
                Spacer(Modifier.height(4.dp))
                Text(place.introFa, style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(12.dp))

                // Reliable access info — unknown values stay unknown (spec §2).
                AccessInfoRow(place)
                Spacer(Modifier.height(12.dp))

                // Check-in zone + stamp progress (only shows real data).
                Card(Modifier.fillMaxWidth()) {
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
                SecondaryAction(stringResource(R.string.directions), { }, Modifier.fillMaxWidth())
                Spacer(Modifier.height(28.dp))
            }
        }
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
