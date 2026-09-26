package ir.gashtino.app.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavHostController
import dagger.hilt.android.lifecycle.HiltViewModel
import ir.gashtino.app.R
import ir.gashtino.app.core.geo.OfflineRoutePlan
import ir.gashtino.app.core.geo.OfflineRoutePlanner
import ir.gashtino.app.core.persian.Persian
import ir.gashtino.app.core.recommend.RecommendEngine
import ir.gashtino.app.core.recommend.RecommendRequest
import ir.gashtino.app.core.recommend.Recommendation
import ir.gashtino.app.data.local.GroupEntity
import ir.gashtino.app.data.local.GroupMembershipEntity
import ir.gashtino.app.data.local.MissionEntity
import ir.gashtino.app.data.local.PlaceEntity
import ir.gashtino.app.data.local.TripEntity
import ir.gashtino.app.data.local.TripStopEntity
import ir.gashtino.app.data.repo.Place
import ir.gashtino.app.data.repo.parseSteps
import ir.gashtino.app.core.time.persianFormat
import ir.gashtino.app.core.time.PersianDate
import ir.gashtino.app.data.repo.toDomain
import ir.gashtino.app.domain.repo.UserSession
import ir.gashtino.app.domain.repo.MissionRepository
import ir.gashtino.app.domain.repo.PlaceRepository
import ir.gashtino.app.domain.repo.TripRepository
import ir.gashtino.app.ui.AppViewModel
import ir.gashtino.app.ui.components.*
import ir.gashtino.app.ui.nav.Routes
import ir.gashtino.app.ui.theme.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

/* ============================================================== S23 === */

private fun missionHeaderRes(missionId: String): Int = when (missionId) {
    "ms_route_gardens" -> R.drawable.gas_mission_gardens
    "ms_story_fortress" -> R.drawable.gas_mission_fortress
    "ms_season_four" -> R.drawable.gas_mission_seasons
    "ms_group_village" -> R.drawable.gas_mission_village
    else -> 0
}

@HiltViewModel
class MissionsViewModel @Inject constructor(
    private val missions: MissionRepository,
    private val visits: ir.gashtino.app.data.local.VisitDao,
    private val session: UserSession,
) : ViewModel() {
    data class Ui(
        val ready: Boolean = false,
        val byKind: Map<String, List<MissionEntity>> = emptyMap(),
        val enrolled: Set<String> = emptySet(),
        val progress: Map<String, Pair<Int, Int>> = emptyMap(), // missionId → (done, total)
    )
    private val _ui = MutableStateFlow(Ui())
    val ui: StateFlow<Ui> = _ui.asStateFlow()

    fun load() = viewModelScope.launch {
        val uid = session.userId.value
        val all = missions.all().first()
        val enrolled = missions.enrollmentsOnce(uid)
        val progress = all.associate { m ->
            m.id to (missions.stepProgress(uid, m) to parseSteps(m.steps).size)
        }
        _ui.value = Ui(true, all.groupBy { it.kind }, enrolled, progress)
    }
}

@Composable
fun MissionsScreen(nav: NavHostController, vm: MissionsViewModel = hiltViewModel()) {
    val state by vm.ui.collectAsState()
    LaunchedEffect(Unit) { vm.load() }
    Scaffold(topBar = { GashtinoTopBar(stringResource(R.string.missions_title)) }) { p ->
        if (!state.ready) { Loader(Modifier.padding(p)); return@Scaffold }
        Column(Modifier.padding(p).padding(horizontal = 12.dp).verticalScroll(rememberScrollState())) {
            listOf(
                "narrative" to R.string.mission_featured,
                "thematic" to R.string.mission_thematic,
                "seasonal" to R.string.mission_seasonal,
                "group" to R.string.mission_group,
            ).forEach { (kind, label) ->
                val list = state.byKind[kind].orEmpty()
                if (list.isNotEmpty()) {
                    Text(stringResource(label), style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 12.dp, bottom = 6.dp))
                    list.forEach { m ->
                        val prog = state.progress[m.id]
                        MissionCard(
                            titleFa = m.titleFa,
                            bodyFa = m.bodyFa,
                            stops = prog?.second ?: 0,
                            enrolled = m.id in state.enrolled,
                            sample = m.sample,
                            onClick = { nav.navigate(Routes.mission(m.id)) },
                            headerRes = missionHeaderRes(m.id),
                        )
                        Spacer(Modifier.height(8.dp))
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@HiltViewModel
class MissionDetailViewModel @Inject constructor(
    private val missions: MissionRepository,
    private val places: PlaceRepository,
    private val visits: ir.gashtino.app.data.local.VisitDao,
    private val session: UserSession,
) : ViewModel() {
    data class Stop(val place: Place?, val done: Boolean, val story: String?, val order: Int)
    data class Ui(
        val ready: Boolean = false,
        val mission: MissionEntity? = null,
        val stops: List<Stop> = emptyList(),
        val enrolled: Boolean = false,
        val group: GroupEntity? = null,
    )
    private val _ui = MutableStateFlow(Ui())
    val ui: StateFlow<Ui> = _ui.asStateFlow()

    fun load(missionId: String) = viewModelScope.launch {
        val m = missions.byId(missionId) ?: return@launch
        val uid = session.userId.value
        val approved = visits.approved(uid).map { it.placeId }.toSet()
        val steps = parseSteps(m.steps)
        val unlockedCount = if (m.ordered) steps.takeWhile { it.placeId in approved }.count() else steps.count { it.placeId in approved }
        val stops = steps.mapIndexed { i, st ->
            Stop(places.place(st.placeId), st.placeId in approved, st.storyFa, i)
        }
        _ui.value = Ui(
            ready = true, mission = m, stops = stops,
            enrolled = missionId in missions.enrollmentsOnce(uid),
            group = if (m.kind == "group") missions.groupForMission(missionId) else null,
        )
    }

    fun enroll() = viewModelScope.launch {
        missions.enroll(session.userId.value, _ui.value.mission!!.id)
        load(_ui.value.mission!!.id)
    }

    fun createGroup() = viewModelScope.launch {
        val m = _ui.value.mission ?: return@launch
        val existing = missions.groupForMission(m.id)
        _ui.value = _ui.value.copy(group = existing ?: missions.createGroup(session.userId.value, m.titleFa, m.id))
    }
}

@Composable
fun MissionDetailScreen(nav: NavHostController, missionId: String, vm: MissionDetailViewModel = hiltViewModel()) {
    val state by vm.ui.collectAsState()
    LaunchedEffect(missionId) { vm.load(missionId) }
    Scaffold(topBar = { GashtinoTopBar(state.mission?.titleFa ?: "", onBack = { nav.popBackStack() }) }) { p ->
        if (!state.ready) { Loader(Modifier.padding(p)); return@Scaffold }
        val m = state.mission!!
        Column(Modifier.padding(p).padding(16.dp).verticalScroll(rememberScrollState())) {
            val headerRes = missionHeaderRes(m.id)
            if (headerRes != 0) {
                Image(
                    painterResource(headerRes), null,
                    Modifier.fillMaxWidth().height(180.dp).clip(RoundedCornerShape(16.dp)),
                    contentScale = ContentScale.Crop,
                )
                Spacer(Modifier.height(12.dp))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (m.sample) SampleBadge()
                if (m.storyFictional) StatusPill(stringResource(R.string.fiction_label), Pomegranate)
                StatusPill(stringResource(R.string.verification_required), Teal)
            }
            Spacer(Modifier.height(8.dp))
            Text(m.bodyFa, style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(4.dp))
            Text(stringResource(R.string.award_label, Persian.toPersianDigits(m.awardXp.toLong())),
                style = MaterialTheme.typography.bodySmall, color = Muted)
            if (m.availabilityWindow != null) {
                Fa(m.availabilityWindow!!, style = MaterialTheme.typography.bodySmall, color = Muted)
            }
            Spacer(Modifier.height(16.dp))
            state.stops.forEachIndexed { i, stop ->
                // Each stop remains useful independently (F03).
                OutlinedCard(onClick = { stop.place?.let { nav.navigate(Routes.destination(it.id)) } }, modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
                    Column(Modifier.padding(12.dp)) {
                        RouteStopRow(
                            i + 1,
                            stop.place?.nameFa ?: stringResource(R.string.place_unavailable),
                            stop.done,
                            onClick = { stop.place?.let { nav.navigate(Routes.destination(it.id)) } },
                        )
                        // Narrative unlocks only after approved visit at that stop.
                        if (m.kind == "narrative" && stop.story != null) {
                            if (stop.done) {
                                Text(stop.story, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            } else {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(painterResource(R.drawable.ic_gas_lock), null, Modifier.size(14.dp), tint = Muted)
                                    Spacer(Modifier.width(4.dp))
                                    Text(stringResource(R.string.story_locked), style = MaterialTheme.typography.bodySmall, color = Muted)
                                }
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            if (m.kind == "group") {
                val g = state.group
                if (g == null) {
                    Text(stringResource(R.string.group_completion_rule), style = MaterialTheme.typography.titleSmall)
                    Text(stringResource(R.string.rule_everyone), style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(8.dp))
                    PrimaryAction(stringResource(R.string.group_mission), { vm.createGroup() }, Modifier.fillMaxWidth())
                } else {
                    PrimaryAction(stringResource(R.string.group_mission), { nav.navigate(Routes.group(g.id)) }, Modifier.fillMaxWidth())
                }
            } else if (!state.enrolled) {
                PrimaryAction(stringResource(R.string.enroll), { vm.enroll() }, Modifier.fillMaxWidth())
            } else {
                StatusPill(stringResource(R.string.enrolled), Success)
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

/* ============================================================== S24 === */

@HiltViewModel
class TripPlannerViewModel @Inject constructor(
    private val places: PlaceRepository,
    private val trips: TripRepository,
    private val session: UserSession,
) : ViewModel() {
    data class Ui(
        val placeOptions: List<Place> = emptyList(),
        val candidates: List<Recommendation> = emptyList(),
        val selected: List<Place> = emptyList(),
        val minutes: Int = 240,
        val interests: Set<String> = emptySet(),
        val detourKm: Double = 60.0,
        val startPlace: String = "",
        val endPlace: String = "",
        val transport: String = "car",
        val startDay: LocalDate? = null,
        val endDay: LocalDate? = null,
        val routePlan: OfflineRoutePlan? = null,
    )
    private val _ui = MutableStateFlow(Ui())
    val ui: StateFlow<Ui> = _ui.asStateFlow()

    fun compute() = viewModelScope.launch {
        val all = places.listOnce()
        val current = _ui.value
        val origin = all.firstOrNull { it.id == current.startPlace }?.point
        val req = RecommendRequest(
            origin = origin, availableMinutes = current.minutes, interests = current.interests,
            maxDetourKm = current.detourKm, differentCategoryNudge = "natural",
            transport = current.transport,
        )
        val next = _ui.value.copy(placeOptions = all, candidates = RecommendEngine().rank(all, req))
        _ui.value = next.copy(routePlan = routeFor(next, all))
    }

    fun toggleMinutes(v: Int) { _ui.value = _ui.value.copy(minutes = v); compute() }
    fun toggleInterest(id: String) {
        val cur = _ui.value.interests.toMutableSet()
        if (!cur.remove(id)) cur.add(id)
        _ui.value = _ui.value.copy(interests = cur); compute()
    }
    fun toggleDetour(km: Double) { _ui.value = _ui.value.copy(detourKm = km); compute() }
    fun setStartPlace(id: String) {
        _ui.value = _ui.value.copy(startPlace = if (_ui.value.startPlace == id) "" else id)
        compute()
    }
    fun setEndPlace(id: String) {
        val next = _ui.value.copy(endPlace = if (_ui.value.endPlace == id) "" else id)
        _ui.value = next.copy(routePlan = routeFor(next))
    }
    fun setTransport(id: String) {
        _ui.value = _ui.value.copy(transport = id)
        compute()
    }
    fun toggleDates(enabled: Boolean) {
        _ui.value = if (enabled) {
            _ui.value.copy(startDay = LocalDate.now(), endDay = LocalDate.now().plusDays(1))
        } else {
            _ui.value.copy(startDay = null, endDay = null)
        }
    }
    fun shiftStart(days: Long) {
        val start = _ui.value.startDay ?: return
        val end = _ui.value.endDay ?: start.plusDays(1)
        val next = start.plusDays(days)
        _ui.value = _ui.value.copy(startDay = next, endDay = if (end.isBefore(next)) next else end)
    }
    fun shiftEnd(days: Long) {
        val start = _ui.value.startDay ?: return
        val end = (_ui.value.endDay ?: start.plusDays(1)).plusDays(days)
        _ui.value = _ui.value.copy(endDay = if (end.isBefore(start)) start else end)
    }
    fun toggleSelect(p: Place) {
        val cur = _ui.value.selected.toMutableList()
        if (!cur.removeAll { it.id == p.id }) cur.add(p)
        val next = _ui.value.copy(selected = cur)
        _ui.value = next.copy(routePlan = routeFor(next))
    }

    private fun routeFor(state: Ui, all: List<Place> = state.placeOptions): OfflineRoutePlan? {
        val byId = all.associateBy { it.id }
        val ordered = buildList {
            byId[state.startPlace]?.let(::add)
            state.selected.forEach { selected ->
                byId[selected.id]?.let { place -> if (none { it.id == place.id }) add(place) }
            }
            byId[state.endPlace]?.let { end -> if (none { it.id == end.id }) add(end) }
        }
        return OfflineRoutePlanner.plan(ordered.map { it.point }, state.transport)
    }

    fun createTripWithResult(nameFa: String, onDone: (String) -> Unit) = viewModelScope.launch {
        val state = _ui.value
        val start = state.placeOptions.firstOrNull { it.id == state.startPlace }
        val end = state.placeOptions.firstOrNull { it.id == state.endPlace }
        val planNote = listOfNotNull(
            start?.let { "مبدأ: ${it.nameFa}" },
            end?.let { "مقصد: ${it.nameFa}" },
            "وسیله: ${state.transport}",
        ).joinToString("، ")
        val t = trips.create(
            userId = session.userId.value,
            nameFa = nameFa,
            startDay = state.startDay?.toEpochDay(),
            endDay = state.endDay?.toEpochDay(),
            startPlaceId = start?.id,
            endPlaceId = end?.id,
            transportMode = state.transport,
            notesFa = planNote,
        )
        val itinerary = state.selected.toMutableList()
        if (end != null && itinerary.none { it.id == end.id }) itinerary += end
        itinerary.forEachIndexed { i, p -> trips.addStop(t.id, p.id, i) }
        onDone(t.id)
    }
}

@Composable
fun TripPlannerScreen(nav: NavHostController, vm: TripPlannerViewModel = hiltViewModel()) {
    val state by vm.ui.collectAsState()
    LaunchedEffect(Unit) { vm.compute() }
    var name by remember { mutableStateOf("") }
    Scaffold(topBar = { GashtinoTopBar(stringResource(R.string.trip_planner), onBack = { nav.popBackStack() }) }) { p ->
        Column(Modifier.padding(p).padding(16.dp).verticalScroll(rememberScrollState())) {
            Text(stringResource(R.string.available_time), style = MaterialTheme.typography.titleSmall)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(60, 240, 480).forEach { m ->
                    FilterChip(state.minutes == m, onClick = { vm.toggleMinutes(m) },
                        label = { Text(stringResource(R.string.hours_value, Persian.toPersianDigits((m / 60).toLong()))) })
                }
            }
            Text(stringResource(R.string.trip_dates), style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 10.dp))
            FilterChip(
                selected = state.startDay != null,
                onClick = { vm.toggleDates(state.startDay == null) },
                label = { Text(stringResource(R.string.trip_dates_enable)) },
            )
            val startDay = state.startDay
            val endDay = state.endDay
            if (startDay != null && endDay != null) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(stringResource(R.string.trip_start_date), style = MaterialTheme.typography.bodySmall)
                    IconButton(onClick = { vm.shiftStart(-1) }) { Icon(painterResource(R.drawable.ic_gas_chevron_left), stringResource(R.string.day_earlier)) }
                    Fa(persianFormat(PersianDate.of(startDay)), style = MaterialTheme.typography.bodySmall)
                    IconButton(onClick = { vm.shiftStart(1) }) { Icon(painterResource(R.drawable.ic_gas_chevron_right), stringResource(R.string.day_later)) }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(stringResource(R.string.trip_end_date), style = MaterialTheme.typography.bodySmall)
                    IconButton(onClick = { vm.shiftEnd(-1) }) { Icon(painterResource(R.drawable.ic_gas_chevron_left), stringResource(R.string.day_earlier)) }
                    Fa(persianFormat(PersianDate.of(endDay)), style = MaterialTheme.typography.bodySmall)
                    IconButton(onClick = { vm.shiftEnd(1) }) { Icon(painterResource(R.drawable.ic_gas_chevron_right), stringResource(R.string.day_later)) }
                }
            }
            Text(stringResource(R.string.start_point), style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 10.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(state.placeOptions, key = { it.id }) { place ->
                    FilterChip(
                        selected = state.startPlace == place.id,
                        onClick = { vm.setStartPlace(place.id) },
                        label = { Text(place.nameFa) },
                    )
                }
            }
            Text(stringResource(R.string.end_point), style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 10.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(state.placeOptions, key = { it.id }) { place ->
                    FilterChip(
                        selected = state.endPlace == place.id,
                        onClick = { vm.setEndPlace(place.id) },
                        label = { Text(place.nameFa) },
                    )
                }
            }
            Text(stringResource(R.string.transport_mode), style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("car" to R.string.transport_car, "bicycle" to R.string.transport_bicycle, "walk" to R.string.transport_walk)
                    .forEach { (id, label) ->
                        FilterChip(state.transport == id, onClick = { vm.setTransport(id) }, label = { Text(stringResource(label)) })
                    }
            }
            state.routePlan?.let { plan ->
                Spacer(Modifier.height(6.dp))
                Fa(
                    stringResource(
                        R.string.offline_route_summary,
                        Persian.toPersianDigits(plan.legCount.toLong()),
                        Persian.toPersianDigits((plan.distanceMeters / 1_000.0).toLong()),
                        Persian.toPersianDigits(plan.durationMinutes.toLong()),
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = Teal,
                )
                Fa(stringResource(R.string.offline_route_note), style = MaterialTheme.typography.bodySmall, color = Muted)
            }
            Text(stringResource(R.string.interests), style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("historical" to R.string.cat_historical, "natural" to R.string.cat_natural,
                    "village" to R.string.cat_village, "garden" to R.string.cat_cultural)
                    .forEach { (id, label) ->
                        FilterChip(id in state.interests, onClick = { vm.toggleInterest(id) }, label = { Text(stringResource(label)) })
                    }
            }
            Text(stringResource(R.string.max_detour), style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(15.0, 60.0, 200.0).forEach { km ->
                    FilterChip(state.detourKm == km, onClick = { vm.toggleDetour(km) },
                        label = { Text(stringResource(R.string.km_value, Persian.toPersianDigits(km.toLong()))) })
                }
            }
            Spacer(Modifier.height(12.dp))
            Text(stringResource(R.string.routing_unavailable), style = MaterialTheme.typography.bodySmall, color = Warning)
            Spacer(Modifier.height(8.dp))
            state.candidates.forEach { rec ->
                val sel = rec.place in state.selected
                OutlinedCard(onClick = { vm.toggleSelect(rec.place) }, modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp)) {
                    Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        DestinationHero(rec.place, Modifier.size(48.dp))
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(rec.place.nameFa, style = MaterialTheme.typography.titleSmall)
                            rec.reasonKeys.forEach { r ->
                                Text(
                                    stringResource(
                                        when (r) {
                                            "interest" -> R.string.reason_interest
                                            "nearby" -> R.string.reason_nearby
                                            "nearby_region" -> R.string.reason_nearby_region
                                            "time_fit" -> R.string.reason_time_fit
                                            "novelty" -> R.string.reason_novelty
                                            else -> R.string.reason_generic
                                        },
                                    ),
                                    style = MaterialTheme.typography.bodySmall, color = Muted,
                                )
                            }
                        }
                        if (sel) Icon(painterResource(R.drawable.ic_gas_check), stringResource(R.string.create_trip), tint = Teal)
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text(stringResource(R.string.trip_name)) }, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(8.dp))
            val defaultTripName = stringResource(R.string.trip_default_name)
            PrimaryAction(stringResource(R.string.create_trip), {
                vm.createTripWithResult(name.ifBlank { defaultTripName }) { tripId ->
                    nav.navigate(Routes.trip(tripId)) { popUpTo(Routes.TRIP_PLANNER) }
                }
            }, Modifier.fillMaxWidth(), enabled = state.selected.isNotEmpty())
            Spacer(Modifier.height(24.dp))
        }
    }
}



/* ============================================================== S25 === */

@HiltViewModel
class GroupMissionViewModel @Inject constructor(
    private val missions: MissionRepository,
    private val session: UserSession,
) : ViewModel() {
    data class Ui(
        val ready: Boolean = false,
        val group: GroupEntity? = null,
        val members: List<GroupMembershipEntity> = emptyList(),
        val progress: Map<String, Int> = emptyMap(),
        val stepCount: Int = 0,
        val joined: Boolean = false,
        val myUserId: String = "",
    )
    private val _ui = MutableStateFlow(Ui())
    val ui: StateFlow<Ui> = _ui.asStateFlow()

    fun load(groupId: String) = viewModelScope.launch {
        val g = missions.groupById(groupId) ?: return@launch
        val uid = session.userId.value
        val members = missions.membersOf(groupId)
        val stepCount = g.missionId?.let { missions.byId(it)?.let { mission -> parseSteps(mission.steps).size } } ?: 0
        _ui.value = Ui(
            ready = true, group = g, members = members,
            progress = missions.memberProgress(groupId).associate { (m, count) -> m.userId to count },
            stepCount = stepCount,
            joined = members.any { it.userId == uid && it.leftAt == null },
            myUserId = uid,
        )
    }

    fun joinByCode(displayNameFa: String, code: String) = viewModelScope.launch {
        val uid = session.userId.value
        val g = missions.joinByCode(uid, displayNameFa, code) ?: return@launch
        load(g.id)
    }

    fun leave() = viewModelScope.launch {
        missions.leave(_ui.value.group!!.id, session.userId.value)
        load(_ui.value.group!!.id)
    }

}

@Composable
fun GroupMissionScreen(nav: NavHostController, groupId: String, vm: GroupMissionViewModel = hiltViewModel()) {
    val state by vm.ui.collectAsState()
    val ctx = androidx.compose.ui.platform.LocalContext.current
    LaunchedEffect(groupId) { vm.load(groupId) }
    Scaffold(topBar = { GashtinoTopBar(stringResource(R.string.group_mission), onBack = { nav.popBackStack() }) }) { p ->
        if (!state.ready || state.group == null) { Loader(Modifier.padding(p)); return@Scaffold }
        Column(Modifier.padding(p).padding(16.dp).verticalScroll(rememberScrollState())) {
            // The rule is shown BEFORE joining (F05).
            Text(stringResource(R.string.group_completion_rule), style = MaterialTheme.typography.titleSmall)
            Text(stringResource(R.string.rule_everyone), style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(painterResource(R.drawable.ic_gas_shield), null, Modifier.size(16.dp), tint = Teal)
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.no_live_tracking), style = MaterialTheme.typography.bodySmall, color = Muted)
            }
            Spacer(Modifier.height(12.dp))
            Text(stringResource(R.string.members), style = MaterialTheme.typography.titleSmall)
            state.members.forEach { m ->
                val denominator = state.stepCount.coerceAtLeast(1)
                val steps = (state.progress[m.userId] ?: 0).coerceAtMost(denominator)
                val isMe = m.userId == state.myUserId
                // "من" is a self-label rendered from resources, never stored per-member text.
                val nameFa = if (isMe) stringResource(R.string.member_self) else m.displayNameFa
                GroupProgressRow(nameFa, steps / denominator.toFloat(), you = isMe)
            }
            Spacer(Modifier.height(12.dp))
            if (state.group!!.ownerId == state.myUserId) {
                OutlinedCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp)) {
                        Text(stringResource(R.string.invite_code, state.group!!.inviteCode), style = MaterialTheme.typography.titleSmall)
                        Spacer(Modifier.height(6.dp))
                        SecondaryAction(stringResource(R.string.copy), {
                            val cm = ctx.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                            cm.setPrimaryClip(android.content.ClipData.newPlainText("invite", state.group!!.inviteCode))
                        })
                    }
                }
            } else if (!state.joined) {
                var code by remember { mutableStateOf("") }
                val newMemberName = stringResource(R.string.group_new_member)
                OutlinedTextField(value = code, onValueChange = { code = it }, label = { Text(stringResource(R.string.invite_join)) })
                Spacer(Modifier.height(6.dp))
                PrimaryAction(stringResource(R.string.join), { vm.joinByCode(newMemberName, code) }, Modifier.fillMaxWidth(), enabled = code.isNotBlank())
            } else {
                SecondaryAction(stringResource(R.string.leave_group), { vm.leave() })
                Text(stringResource(R.string.leave_warning), style = MaterialTheme.typography.bodySmall, color = Warning)
            }
            Spacer(Modifier.height(8.dp))
            Text(stringResource(R.string.activity_history), style = MaterialTheme.typography.titleSmall)
        }
    }
}

/* ============================================================== S26/S12 === */

@HiltViewModel
class TripsViewModel @Inject constructor(
    private val trips: TripRepository,
    private val places: PlaceRepository,
    private val session: UserSession,
) : ViewModel() {
    data class Ui(val ready: Boolean = false, val trips: List<TripEntity> = emptyList())
    private val _ui = MutableStateFlow(Ui())
    val ui: StateFlow<Ui> = _ui.asStateFlow()
    fun load() = viewModelScope.launch { _ui.value = Ui(true, trips.flowOnce(session.userId.value)) }
}

@Composable
fun TripsScreen(nav: NavHostController, vm: TripsViewModel = hiltViewModel()) {
    val state by vm.ui.collectAsState()
    LaunchedEffect(Unit) { vm.load() }
    Scaffold(topBar = { GashtinoTopBar(stringResource(R.string.trip_planner), onBack = { nav.popBackStack() }) }) { p ->
        if (!state.ready) { Loader(Modifier.padding(p)); return@Scaffold }
        if (state.trips.isEmpty()) {
            EmptyState(R.drawable.gas_empty_trips, stringResource(R.string.trips_empty),
                action = { PrimaryAction(stringResource(R.string.create_trip), { nav.navigate(Routes.TRIP_PLANNER) }) },
                modifier = Modifier.padding(p))
        } else {
            LazyColumn(Modifier.padding(p).padding(horizontal = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(state.trips, key = { it.id }) { t ->
                    OutlinedCard(onClick = { nav.navigate(Routes.trip(t.id)) }, modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(12.dp)) {
                            Text(t.nameFa, style = MaterialTheme.typography.titleMedium)
                            val range = listOfNotNull(
                                t.startEpochDay?.let { ir.gashtino.app.core.time.PersianDate.of(java.time.LocalDate.ofEpochDay(it)) }
                                    ?.let { persianFormat(it) },
                                t.endEpochDay?.let { ir.gashtino.app.core.time.PersianDate.of(java.time.LocalDate.ofEpochDay(it)) }
                                    ?.let { persianFormat(it) },
                            )
                            if (range.isNotEmpty()) Fa(range.joinToString(" — "), style = MaterialTheme.typography.bodySmall, color = Muted)
                        }
                    }
                }
            }
        }
    }
}

@HiltViewModel
class TripDetailViewModel @Inject constructor(
    private val trips: TripRepository,
    private val places: PlaceRepository,
    private val visits: ir.gashtino.app.data.local.VisitDao,
    private val memories: ir.gashtino.app.data.local.MemoryDao,
    private val session: UserSession,
) : ViewModel() {
    data class StopRow(val place: Place, val approved: Boolean, val plannedMin: Int?)
    data class Ui(
        val ready: Boolean = false,
        val trip: TripEntity? = null,
        val stops: List<StopRow> = emptyList(),
        val memoryCount: Int = 0,
        val startPlace: Place? = null,
        val endPlace: Place? = null,
    )
    private val _ui = MutableStateFlow(Ui())
    val ui: StateFlow<Ui> = _ui.asStateFlow()

    fun load(tripId: String) = viewModelScope.launch {
        val t = trips.byId(tripId) ?: return@launch
        val uid = session.userId.value
        val approved = visits.approved(uid).map { it.placeId }.toSet()
        val stops = trips.stopsOnce(tripId).mapNotNull { s ->
            val p = places.place(s.placeId) ?: return@mapNotNull null
            StopRow(p, p.id in approved, p.typicalMinutes)
        }
        _ui.value = Ui(
            ready = true,
            trip = t,
            stops = stops,
            memoryCount = memories.countFor(uid),
            startPlace = t.startPlaceId?.let { places.place(it) },
            endPlace = t.endPlaceId?.let { places.place(it) },
        )
    }

    fun closeTrip(onDone: () -> Unit) = viewModelScope.launch {
        trips.close(_ui.value.trip!!.id)
        onDone()
    }

    fun moveStop(placeId: String, delta: Int) = viewModelScope.launch {
        val tripId = _ui.value.trip?.id ?: return@launch
        val stops = trips.stopsOnce(tripId).toMutableList()
        val index = stops.indexOfFirst { it.placeId == placeId }
        val target = index + delta
        if (index < 0 || target !in stops.indices) return@launch
        val moved = stops.removeAt(index)
        stops.add(target, moved)
        trips.replaceStops(tripId, stops.map { it.placeId })
        load(tripId)
    }

    fun removeStop(placeId: String) = viewModelScope.launch {
        val tripId = _ui.value.trip?.id ?: return@launch
        trips.removeStop(tripId, placeId)
        load(tripId)
    }

    fun saveNotes(notesFa: String) = viewModelScope.launch {
        val trip = _ui.value.trip ?: return@launch
        val clean = notesFa.trim()
        trips.updateNotes(trip.id, clean)
        _ui.value = _ui.value.copy(trip = trip.copy(notesFa = clean))
    }
}

@Composable
fun TripDetailScreen(nav: NavHostController, tripId: String, vm: TripDetailViewModel = hiltViewModel()) {
    val state by vm.ui.collectAsState()
    var notesOpen by remember { mutableStateOf(false) }
    var notes by remember { mutableStateOf("") }
    LaunchedEffect(tripId) { vm.load(tripId) }
    Scaffold(topBar = { GashtinoTopBar(state.trip?.nameFa ?: "", onBack = { nav.popBackStack() }) }) { p ->
        if (!state.ready) { Loader(Modifier.padding(p)); return@Scaffold }
        Column(Modifier.padding(p).padding(16.dp).verticalScroll(rememberScrollState())) {
            if (state.trip!!.closedAt != null) {
                Text(stringResource(R.string.trip_closed), style = MaterialTheme.typography.titleSmall, color = Success)
            }
            val dates = listOfNotNull(
                state.trip!!.startEpochDay?.let { persianFormat(PersianDate.of(LocalDate.ofEpochDay(it))) },
                state.trip!!.endEpochDay?.let { persianFormat(PersianDate.of(LocalDate.ofEpochDay(it))) },
            )
            if (dates.isNotEmpty()) Fa(dates.joinToString(" — "), style = MaterialTheme.typography.bodySmall, color = Muted)
            val routePlaces = listOfNotNull(state.startPlace?.nameFa, state.endPlace?.nameFa)
            if (routePlaces.isNotEmpty()) {
                val transportLabel = stringResource(
                    when (state.trip!!.transportMode) {
                        "walk" -> R.string.transport_walk
                        "bicycle" -> R.string.transport_bicycle
                        else -> R.string.transport_car
                    },
                )
                Fa(
                    stringResource(R.string.trip_route_info, routePlaces.joinToString(" ← "), transportLabel),
                    style = MaterialTheme.typography.bodySmall,
                    color = Muted,
                )
            }
            // Editing the itinerary never changes verified evidence (§S26).
            Text(stringResource(R.string.stops_order_hint), style = MaterialTheme.typography.bodySmall, color = Muted)
            Spacer(Modifier.height(12.dp))
            state.stops.forEachIndexed { i, row ->
                OutlinedCard(onClick = { nav.navigate(Routes.destination(row.place.id)) }, modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
                    Column(Modifier.padding(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            RouteStopRow(i + 1, row.place.nameFa, row.approved, onClick = { nav.navigate(Routes.destination(row.place.id)) }, modifier = Modifier.weight(1f))
                            if (state.trip!!.closedAt == null) {
                                Column {
                                    IconButton(enabled = i > 0, onClick = { vm.moveStop(row.place.id, -1) }) {
                                        Icon(painterResource(R.drawable.ic_gas_chevron_up), stringResource(R.string.move_stop_up))
                                    }
                                    IconButton(enabled = i < state.stops.lastIndex, onClick = { vm.moveStop(row.place.id, 1) }) {
                                        Icon(painterResource(R.drawable.ic_gas_chevron_down), stringResource(R.string.move_stop_down))
                                    }
                                }
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (row.approved) StatusPill(stringResource(R.string.stage_approved), Success)
                            row.plannedMin?.let {
                                Fa(stringResource(R.string.planned_time, Persian.toPersianDigits(it.toLong())),
                                    style = MaterialTheme.typography.bodySmall, color = Muted)
                            }
                        }
                        if (state.trip!!.closedAt == null) {
                            TextButton(onClick = { vm.removeStop(row.place.id) }) { Text(stringResource(R.string.remove_stop)) }
                        }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            SecondaryAction(stringResource(R.string.notes_label), {
                notes = state.trip!!.notesFa
                notesOpen = true
            }, Modifier.fillMaxWidth())
            Spacer(Modifier.height(16.dp))
            if (state.trip!!.closedAt == null) {
                PrimaryAction(stringResource(R.string.close_trip), {
                    vm.closeTrip {
                        // Postcard only makes sense with a captured destination; otherwise
                        // the closed-trip summary on this screen is the endpoint.
                        state.stops.firstOrNull()?.place?.id?.let { nav.navigate(Routes.postcard(it)) }
                    }
                }, Modifier.fillMaxWidth())
            }
            Spacer(Modifier.height(24.dp))
        }
    }
    if (notesOpen) {
        AlertDialog(
            onDismissRequest = { notesOpen = false },
            title = { Text(stringResource(R.string.notes_label)) },
            text = {
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 4,
                    label = { Text(stringResource(R.string.note_hint)) },
                )
            },
            confirmButton = {
                TextButton(onClick = { vm.saveNotes(notes); notesOpen = false }) { Text(stringResource(R.string.save)) }
            },
            dismissButton = { TextButton(onClick = { notesOpen = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}
