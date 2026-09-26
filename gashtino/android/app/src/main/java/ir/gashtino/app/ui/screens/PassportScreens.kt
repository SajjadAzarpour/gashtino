package ir.gashtino.app.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavHostController
import dagger.hilt.android.lifecycle.HiltViewModel
import ir.gashtino.app.R
import ir.gashtino.app.core.award.AwardFamily
import ir.gashtino.app.core.award.SeedRules
import ir.gashtino.app.core.persian.Persian
import ir.gashtino.app.data.local.GrantEntity
import ir.gashtino.app.data.local.MemoryDao
import ir.gashtino.app.data.local.VisitEntity
import ir.gashtino.app.data.repo.Place
import ir.gashtino.app.domain.repo.UserSession
import ir.gashtino.app.domain.repo.PassportRepository
import ir.gashtino.app.domain.repo.PlaceRepository
import ir.gashtino.app.domain.repo.SettingsRepository
import ir.gashtino.app.ui.AppViewModel
import ir.gashtino.app.ui.badgeResFor
import ir.gashtino.app.ui.components.*
import ir.gashtino.app.ui.ruleExplanation
import ir.gashtino.app.ui.stampResFor
import ir.gashtino.app.ui.tierText
import ir.gashtino.app.ui.tierFrameRes
import ir.gashtino.app.ui.ruleVersionOf
import ir.gashtino.app.ui.isVerifiedPresence
import ir.gashtino.app.ui.nav.Routes
import ir.gashtino.app.ui.theme.*
import ir.gashtino.app.core.time.persianFormat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/* ============================================================== S17 === */

@HiltViewModel
class PassportViewModel @Inject constructor(
    private val visits: ir.gashtino.app.data.local.VisitDao,
    private val passport: PassportRepository,
    private val places: PlaceRepository,
    private val memories: MemoryDao,
    private val geo: ir.gashtino.app.data.local.GeographyDao,
    private val session: UserSession,
) : ViewModel() {
    data class StampRow(val place: Place, val episodes: Int, val tierKey: String?, val firstVisit: Long)
    data class Ui(
        val ready: Boolean = false,
        val level: Int = 1,
        val stampCount: Int = 0,
        val xp: Triple<Int, Int, Int> = Triple(0, 0, 0),
        val dims: Triple<Float, Float, Float> = Triple(0f, 0f, 0f),
        val recentStamps: List<StampRow> = emptyList(),
        val provinceIds: List<Pair<String, Int>> = emptyList(), // provinceId → visitedCount
        val geoNames: Map<String, String> = emptyMap(),         // geography id → nameFa
        val grants: List<GrantEntity> = emptyList(),
        val memoryCount: Int = 0,
    )
    private val _ui = MutableStateFlow(Ui())
    val ui: StateFlow<Ui> = _ui.asStateFlow()

    fun load() = viewModelScope.launch {
        val uid = session.userId.value
        val approved = visits.approved(uid)
        val grantsL = passport.grantsOnce(uid)
        val xp = passport.xp(uid)
        val stampRows = approved.map { it.placeId }.distinct().mapNotNull { pid ->
            val p = places.place(pid) ?: return@mapNotNull null
            val (tier, eps) = passport.tierFor(uid, pid)
            StampRow(p, eps, tier?.titleKey, approved.filter { it.placeId == pid }.minOf { it.receiptAt ?: it.capturedAt })
        }.sortedByDescending { it.firstVisit }
        val provCount = stampRows.groupBy { it.place.provinceId }.map { (id, rows) -> id to rows.size }
        // Resolve Persian geography names; unresolved ids stay out of the map (the screen
        // renders a localized fallback, so raw ids never reach users).
        val geoNames = (provCount.map { it.first } + places.listOnce().map { it.countyId }).distinct()
            .mapNotNull { id -> geo.byId(id)?.nameFa?.let { id to it } }.toMap()
        _ui.value = Ui(
            ready = true,
            level = (xp.first + xp.second + xp.third) / 100 + 1,
            stampCount = stampRows.size,
            xp = xp,
            dims = Triple(
                (stampRows.size / 10f).coerceAtMost(1f),
                (stampRows.count { it.episodes >= 2 } / 5f).coerceAtMost(1f),
                (memories.countFor(uid) / 10f).coerceAtMost(1f),
            ),
            recentStamps = stampRows.take(6),
            provinceIds = provCount,
            geoNames = geoNames,
            grants = grantsL,
            memoryCount = memories.countFor(uid),
        )
    }
}

@Composable
fun PassportScreen(nav: NavHostController, vm: PassportViewModel = hiltViewModel()) {
    val state by vm.ui.collectAsState()
    LaunchedEffect(Unit) { vm.load() }
    Scaffold(topBar = { GashtinoTopBar(stringResource(R.string.passport_title)) }) { p ->
        if (!state.ready) { Loader(Modifier.padding(p)); return@Scaffold }
        Column(Modifier.padding(p).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
            ScenicHeader(
                imageRes = R.drawable.gas_passport_header,
                title = stringResource(R.string.passport_title),
                subtitle = stringResource(R.string.app_tagline),
                modifier = Modifier.padding(bottom = 12.dp),
            )
            // Collectible-but-scannable: compact header then sections.
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    LevelChip(state.level)
                    Fa(stringResource(R.string.total_stamps, Persian.toPersianDigits(state.stampCount.toLong())),
                        style = MaterialTheme.typography.titleMedium)
                }
                OutlinedButton(onClick = { nav.navigate(Routes.PERSONAL_MAP) }) {
                    Text(stringResource(R.string.personal_map))
                }
            }
            Spacer(Modifier.height(12.dp))
            // Three equal pillars (R-pillars): کشف / بازگشت / خاطره.
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Pillar(stringResource(R.string.dim_discovery), state.dims.first, state.xp.first, Teal,
                    Modifier.weight(1f)) { nav.navigate(Routes.DISCOVER) }
                Pillar(stringResource(R.string.dim_return), state.dims.second, state.xp.second, Saffron,
                    Modifier.weight(1f)) { nav.navigate(Routes.MISSIONS) }
                Pillar(stringResource(R.string.dim_memory), state.dims.third, state.xp.third, Pomegranate,
                    Modifier.weight(1f)) { nav.navigate(Routes.MEMORIES) }
            }
            Spacer(Modifier.height(16.dp))

            Text(stringResource(R.string.recent_stamps), style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            if (state.recentStamps.isEmpty()) {
                EmptyState(illustrationRes = R.drawable.gas_onboarding_passport,
                    text = stringResource(R.string.home_empty),
                    action = { PrimaryAction(stringResource(R.string.nav_discover), { nav.navigate(Routes.DISCOVER) }) })
            } else {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(state.recentStamps, key = { it.place.id }) { row ->
                        StampTile(
                            badgeRes = stampResFor(row.place),
                            titleFa = row.place.nameFa,
                            dateFa = persianFormat(ir.gashtino.app.data.repo.persianOf(row.firstVisit)),
                            onClick = { nav.navigate(Routes.destCard(row.place.id)) },
                            modifier = Modifier.width(120.dp),
                        )
                    }
                }
            }
            Spacer(Modifier.height(16.dp))

            Text(stringResource(R.string.province_pages), style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            state.provinceIds.forEach { (provId, count) ->
                OutlinedCard(onClick = { nav.navigate(Routes.provincePassport(provId)) }, modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
                    Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(state.geoNames[provId] ?: stringResource(R.string.region_unavailable), style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                        Fa(Persian.toPersianDigits(count.toLong()), style = MaterialTheme.typography.bodyMedium, color = Teal)
                    }
                }
            }
            Spacer(Modifier.height(16.dp))

            Text(stringResource(R.string.pinned_achievements), style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            TextButton(onClick = { nav.navigate(Routes.ACHIEVEMENTS) }) {
                Text(stringResource(R.string.achievements_title))
            }
            Text(stringResource(R.string.verified_badge_note), style = MaterialTheme.typography.bodySmall, color = Muted)
            Spacer(Modifier.height(28.dp))
        }
    }
}

@Composable
private fun Pillar(label: String, fraction: Float, xp: Int, color: Color, modifier: Modifier, onClick: () -> Unit) {
    Card(onClick = onClick, modifier = modifier) {
        Column(Modifier.padding(10.dp).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            ProgressRing(fraction, label, size = 56.dp, color = color)
            Spacer(Modifier.height(6.dp))
            Text(label, style = MaterialTheme.typography.labelMedium)
            Fa(Persian.toPersianDigits(xp.toLong()) + " XP", style = MaterialTheme.typography.labelSmall, color = Muted)
        }
    }
}

/* ============================================================== S18 === */

@HiltViewModel
class PersonalMapViewModel @Inject constructor(
    private val visits: ir.gashtino.app.data.local.VisitDao,
    private val places: PlaceRepository,
    private val geo: ir.gashtino.app.data.local.GeographyDao,
    private val session: UserSession,
) : ViewModel() {
    data class Ui(
        val ready: Boolean = false,
        val visited: Set<String> = emptySet(),
        val saved: Set<String> = emptySet(),
        val all: List<Place> = emptyList(),
        val byProvince: List<Pair<String, List<Place>>> = emptyList(),
        val geoNames: Map<String, String> = emptyMap(),
    )
    private val _ui = MutableStateFlow(Ui())
    val ui: StateFlow<Ui> = _ui.asStateFlow()

    fun load() = viewModelScope.launch {
        val uid = session.userId.value
        val visited = visits.approved(uid).map { it.placeId }.toSet()
        val saved = places.savedListOnce(uid).toSet()
        val all = places.listOnce()
        val provIds = all.map { it.provinceId }.distinct()
        val names = provIds.mapNotNull { id -> geo.byId(id)?.nameFa?.let { id to it } }.toMap()
        _ui.value = Ui(
            true, visited, saved, all,
            byProvince = provIds.map { id -> id to all.filter { it.provinceId == id } },
            geoNames = names,
        )
    }

    fun stateOf(p: Place, visited: Set<String>, saved: Set<String>): String =
        if (p.id in visited) "visited" else if (p.id in saved) "saved" else "unexplored"
}

@Composable
fun PersonalMapScreen(nav: NavHostController, vm: PersonalMapViewModel = hiltViewModel()) {
    val state by vm.ui.collectAsState()
    LaunchedEffect(Unit) { vm.load() }
    var provincesMode by rememberSaveable { mutableStateOf(true) }
    Scaffold(topBar = { GashtinoTopBar(stringResource(R.string.personal_map), onBack = { nav.popBackStack() }) }) { p ->
        Column(Modifier.padding(p)) {
            Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(provincesMode, onClick = { provincesMode = true }, label = { Text(stringResource(R.string.toggle_provinces)) })
                FilterChip(!provincesMode, onClick = { provincesMode = false }, label = { Text(stringResource(R.string.toggle_destinations)) })
            }
            Row(Modifier.padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                LegendDot2(Teal, stringResource(R.string.legend_visited))
                LegendDot2(Saffron, stringResource(R.string.legend_saved))
                LegendDot2(MaterialTheme.colorScheme.outline, stringResource(R.string.legend_unexplored))
            }
            Spacer(Modifier.height(8.dp))
            if (provincesMode) {
                // Accessible list equivalent for every visual state (§S18 rule).
                LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(state.byProvince, key = { it.first }) { (provId, plist) ->
                        val visited = plist.any { it.id in state.visited }
                        val saved = plist.any { it.id in state.saved }
                        OutlinedCard(onClick = { nav.navigate(Routes.provincePassport(provId)) }, modifier = Modifier.fillMaxWidth()) {
                            Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.size(12.dp).clip(RoundedCornerShape(3.dp))
                                    .background(if (visited) Teal else if (saved) Saffron else MaterialTheme.colorScheme.outline))
                                Spacer(Modifier.width(10.dp))
                                Text(state.geoNames[provId] ?: stringResource(R.string.region_unavailable), modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                                Fa("${Persian.toPersianDigits(plist.count { it.id in state.visited }.toLong())}/${Persian.toPersianDigits(plist.size.toLong())}",
                                    style = MaterialTheme.typography.bodySmall, color = Muted)
                            }
                        }
                    }
                }
            } else {
                SchematicCanvas(
                    places = state.all, visited = state.visited, saved = state.saved,
                    modifier = Modifier.fillMaxWidth().weight(1f).padding(12.dp).clip(MaterialTheme.shapes.medium),
                )
                // Accessible list equivalent of the canvas states.
                LazyColumn(Modifier.height(180.dp)) {
                    items(state.all, key = { it.id }) { p ->
                        val st = vm.stateOf(p, state.visited, state.saved)
                        Row(Modifier.padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(10.dp).clip(RoundedCornerShape(5.dp))
                                .background(if (st == "visited") Teal else if (st == "saved") Saffron else MaterialTheme.colorScheme.outline))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                p.nameFa + " — " + stringResource(
                                    when (st) { "visited" -> R.string.legend_visited; "saved" -> R.string.legend_saved; else -> R.string.legend_unexplored },
                                ),
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Schematic personal map canvas: dots colored by state. Tapping is handled via the
 * list below (the canvas is the visual layer; the accessible list equivalent is
 * always provided, spec §S18).
 */
@Composable
private fun SchematicCanvas(
    places: List<Place>,
    visited: Set<String>,
    saved: Set<String>,
    modifier: Modifier = Modifier,
) {
    Box(modifier.background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f))) {
        Canvas(Modifier.fillMaxSize()) {
            if (places.isEmpty()) return@Canvas
            val minLat = places.minOf { it.point.lat }; val maxLat = places.maxOf { it.point.lat }
            val minLng = places.minOf { it.point.lng }; val maxLng = places.maxOf { it.point.lng }
            val spanLat = (maxLat - minLat).coerceAtLeast(0.001)
            val spanLng = (maxLng - minLng).coerceAtLeast(0.001)
            places.forEach { p ->
                val pos = Offset(
                    ((p.point.lng - minLng) / spanLng).toFloat() * size.width,
                    (1f - (p.point.lat - minLat) / spanLat).toFloat() * size.height,
                )
                when {
                    p.id in visited -> {
                        drawCircle(Teal, radius = 10f, center = pos)
                        drawCircle(Color.White, radius = 4f, center = pos)
                    }
                    p.id in saved -> drawCircle(Saffron, radius = 8f, center = pos)
                    else -> drawCircle(androidx.compose.ui.graphics.Color(0xFFCCC5B4), radius = 5f, center = pos)
                }
            }
        }
    }
}

@Composable
private fun LegendDot2(color: Color, label: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(10.dp).background(color, RoundedCornerShape(5.dp)))
        Text(label, style = MaterialTheme.typography.labelMedium)
    }
}

/* ============================================================== S19 === */

@HiltViewModel
class ProvincePassportViewModel @Inject constructor(
    private val geo: ir.gashtino.app.data.local.GeographyDao,
    private val places: PlaceRepository,
    private val visits: ir.gashtino.app.data.local.VisitDao,
    private val passport: PassportRepository,
    private val session: UserSession,
) : ViewModel() {
    data class Row(val place: Place, val visited: Boolean, val episodes: Int)
    data class Ui(
        val ready: Boolean = false,
        val nameFa: String = "",
        val rows: List<Row> = emptyList(),
        val countyRows: List<Pair<String, Int>> = emptyList(), // county → visited/total
        val countyTotals: List<Pair<String, Int>> = emptyList(),
    )
    private val _ui = MutableStateFlow(Ui())
    val ui: StateFlow<Ui> = _ui.asStateFlow()

    fun load(provinceId: String) = viewModelScope.launch {
        // Unresolved geography shows a localized label, never the raw id.
        val name = geo.byId(provinceId)?.nameFa ?: ""
        val uid = session.userId.value
        val approved = visits.approved(uid)
        val provPlaces = places.byProvince(provinceId)
        // Episodes (return journeys) are engine-derived, never raw photo counts (rule 5).
        val rows = provPlaces.map { p ->
            val vis = approved.any { it.placeId == p.id }
            val (_, eps) = passport.tierFor(uid, p.id)
            Row(p, vis, eps)
        }
        val counties = places.listOnce().filter { it.provinceId == provinceId }.groupBy { it.countyId }
        val approvedIds = approved.map { it.placeId }.toSet()
        val countyNames = counties.keys.map { cid -> geo.byId(cid)?.nameFa ?: "" }
        _ui.value = Ui(
            true, name, rows,
            countyRows = counties.entries.mapIndexed { i, (cid, ps) -> countyNames[i] to ps.count { it.id in approvedIds } },
            countyTotals = counties.entries.map { (cid, ps) -> cid to ps.size },
        )
    }
}

@Composable
fun ProvincePassportScreen(nav: NavHostController, provinceId: String, vm: ProvincePassportViewModel = hiltViewModel()) {
    val state by vm.ui.collectAsState()
    LaunchedEffect(provinceId) { vm.load(provinceId) }
    val titleFa = state.nameFa.ifBlank { stringResource(R.string.region_unavailable) }
    Scaffold(topBar = { GashtinoTopBar(titleFa, onBack = { nav.popBackStack() }) }) { p ->
        if (!state.ready) { Loader(Modifier.padding(p)); return@Scaffold }
        Column(Modifier.padding(p).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
            Text(stringResource(R.string.province_page_progress), style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            val visited = state.rows.count { it.visited }
            Row(verticalAlignment = Alignment.CenterVertically) {
                ProgressRing(if (state.rows.isEmpty()) 0f else visited.toFloat() / state.rows.size, stringResource(R.string.province_page_progress))
                Spacer(Modifier.width(12.dp))
                Fa(stringResource(R.string.progress_of, Persian.toPersianDigits(visited.toLong()), Persian.toPersianDigits(state.rows.size.toLong())),
                    style = MaterialTheme.typography.bodyMedium)
            }
            Spacer(Modifier.height(8.dp))
            Text(stringResource(R.string.region_fill_note), style = MaterialTheme.typography.bodySmall, color = Muted)
            Spacer(Modifier.height(16.dp))

            // Unlockable stamps with locked silhouettes + requirements (no essential info hidden).
            state.rows.forEach { row ->
                OutlinedCard(onClick = { nav.navigate(Routes.destination(row.place.id)) }, modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
                    Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        StampTile(
                            badgeRes = stampResFor(row.place),
                            titleFa = row.place.nameFa,
                            dateFa = null,
                            locked = !row.visited,
                            modifier = Modifier.width(64.dp),
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(row.place.nameFa, style = MaterialTheme.typography.titleSmall)
                            if (row.visited) {
                                Fa(stringResource(R.string.return_count, Persian.toPersianDigits(row.episodes.toLong())),
                                    style = MaterialTheme.typography.bodySmall, color = Success)
                            } else {
                                Text(stringResource(R.string.locked_silhouette), style = MaterialTheme.typography.bodySmall, color = Muted)
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(stringResource(R.string.county_progress), style = MaterialTheme.typography.titleMedium)
            state.countyRows.zip(state.countyTotals).forEach { (done, total) ->
                Row(Modifier.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(done.first.ifBlank { stringResource(R.string.region_unavailable) }, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                    Fa("${Persian.toPersianDigits(done.second.toLong())}/${Persian.toPersianDigits(total.second.toLong())}",
                        style = MaterialTheme.typography.bodySmall, color = Muted)
                }
            }
            Spacer(Modifier.height(16.dp))
            PrimaryAction(
                stringResource(R.string.continue_exploring, titleFa),
                { nav.navigate(Routes.DISCOVER) }, Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(28.dp))
        }
    }
}

/* ============================================================== S20 === */

@HiltViewModel
class DestCardViewModel @Inject constructor(
    private val places: PlaceRepository,
    private val visits: ir.gashtino.app.data.local.VisitDao,
    private val memories: MemoryDao,
    private val passport: PassportRepository,
    private val session: UserSession,
    private val settings: SettingsRepository,
) : ViewModel() {
    data class Ui(
        val ready: Boolean = false,
        val place: Place? = null,
        val tier: String? = null,
        val tierFrame: String? = null,
        val episodes: Int = 0,
        val firstVisit: Long? = null,
        val timeline: List<Long> = emptyList(),
        val selectedMemory: String? = null,
        val selectedMemoryIsPhoto: Boolean = false,
        val nextUnlockEpisodes: Int? = null,
        val pinned: Boolean = false,
    )
    private val _ui = MutableStateFlow(Ui())
    val ui: StateFlow<Ui> = _ui.asStateFlow()
    var flipped by mutableStateOf(false)

    fun load(placeId: String) = viewModelScope.launch {
        val p = places.place(placeId) ?: return@launch
        val uid = session.userId.value
        val (tier, eps) = passport.tierFor(uid, placeId)
        val approved = visits.approvedForPlace(uid, placeId)
        // Locked capsules never leak on the card: skip memories still behind an unlock rule.
        val now = System.currentTimeMillis()
        val mem = memories.forPlace(uid, placeId).firstOrNull { m ->
            m.capsuleUnlocked || (m.unlockEpochMs?.let { it <= now } ?: true) && !m.unlockOnNextEpisode
        }
        _ui.value = Ui(
            ready = true, place = p, tier = tier?.titleKey, tierFrame = tier?.frame, episodes = eps,
            firstVisit = approved.minOfOrNull { it.receiptAt ?: it.capturedAt },
            timeline = approved.map { it.receiptAt ?: it.capturedAt },
            selectedMemory = mem?.text ?: mem?.filePath?.let { "" },
            selectedMemoryIsPhoto = mem?.filePath != null && mem.text == null,
            nextUnlockEpisodes = ir.gashtino.app.core.award.RepeatTiers.TIERS.map { it.episodes }.firstOrNull { it > eps },
            pinned = settings.get(SettingsViewModel.KEY_PINNED_PLACE) == placeId,
        )
    }

    fun togglePinned() = viewModelScope.launch {
        val placeId = _ui.value.place?.id ?: return@launch
        val pinned = _ui.value.pinned
        settings.put(SettingsViewModel.KEY_PINNED_PLACE, if (pinned) "" else placeId)
        _ui.value = _ui.value.copy(pinned = !pinned)
    }
}

@Composable
fun DestinationCardScreen(nav: NavHostController, placeId: String, vm: DestCardViewModel = hiltViewModel()) {
    val state by vm.ui.collectAsState()
    LaunchedEffect(placeId) { vm.load(placeId); vm.flipped = false }
    Scaffold(topBar = { GashtinoTopBar(state.place?.nameFa ?: "", onBack = { nav.popBackStack() }) }) { p ->
        if (!state.ready || state.place == null) { Loader(Modifier.padding(p)); return@Scaffold }
        Column(Modifier.padding(p).padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Card(
                Modifier.fillMaxWidth().height(360.dp).clickable { vm.flipped = !vm.flipped },
                shape = RoundedCornerShape(24.dp),
            ) {
                if (!vm.flipped) {
                    // FRONT: artwork, name, first visit, return count, loyalty frame.
                    Box(Modifier.fillMaxSize()) {
                        DestinationHero(state.place!!, Modifier.fillMaxSize())
                        val frameRes = tierFrameRes(state.tierFrame)
                        if (frameRes != 0) {
                            Image(
                                painterResource(frameRes),
                                stringResource(R.string.loyalty_frame_desc),
                                Modifier.fillMaxSize().padding(6.dp),
                                contentScale = androidx.compose.ui.layout.ContentScale.FillBounds,
                            )
                        }
                        Column(Modifier.align(Alignment.BottomStart).padding(14.dp)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                state.tier?.let { StatusPill(tierText(it), Saffron) }
                                if (state.place!!.sample) SampleBadge()
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(state.place!!.nameFa, style = MaterialTheme.typography.headlineSmall, color = Color.White)
                            state.firstVisit?.let {
                                Text(faDigits(stringResource(R.string.first_visit_date, persianFormat(ir.gashtino.app.data.repo.persianOf(it)))),
                                    style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.9f))
                            }
                            Fa(stringResource(R.string.return_count, Persian.toPersianDigits(state.episodes.toLong())),
                                style = MaterialTheme.typography.bodyMedium, color = Color.White)
                        }
                    }
                } else {
                    // BACK: timeline, memories, next upgrade, privacy note.
                    Column(Modifier.padding(16.dp).verticalScroll(rememberScrollState())) {
                        Text(stringResource(R.string.eligible_timeline), style = MaterialTheme.typography.titleMedium)
                        state.timeline.forEach { t ->
                            Row(Modifier.padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.size(8.dp).clip(RoundedCornerShape(4.dp)).background(Teal))
                                Spacer(Modifier.width(8.dp))
                                Fa(persianFormat(ir.gashtino.app.data.repo.persianOf(t)), style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        state.selectedMemory?.let {
                            val text = if (state.selectedMemoryIsPhoto) stringResource(R.string.f_photo) else it
                            Text(stringResource(R.string.memories_title) + ": $text", style = MaterialTheme.typography.bodySmall,
                                maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                        Spacer(Modifier.height(10.dp))
                        Text(
                            stringResource(R.string.next_unlock) + ": " +
                                (state.nextUnlockEpisodes?.let {
                                    stringResource(R.string.progress_of, Persian.toPersianDigits(state.episodes.toLong()),
                                        Persian.toPersianDigits(it.toLong()))
                                } ?: ""),
                            style = MaterialTheme.typography.bodyMedium, color = Saffron)
                        Spacer(Modifier.height(8.dp))
                        Text(stringResource(R.string.card_privacy_note), style = MaterialTheme.typography.bodySmall, color = Muted)
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SecondaryAction(
                    stringResource(if (state.pinned) R.string.unpin_from_profile else R.string.pin_to_profile),
                    { vm.togglePinned() },
                    modifier = Modifier.weight(1f),
                )
                SecondaryAction(stringResource(R.string.export_safe), { nav.navigate(Routes.postcard(placeId)) }, modifier = Modifier.weight(1f))
            }
            Spacer(Modifier.height(8.dp))
            Text(stringResource(R.string.export_privacy_note), style = MaterialTheme.typography.bodySmall, color = Muted)
        }
    }
}

/* ============================================================== S21/S22 === */

@HiltViewModel
class AchievementsViewModel @Inject constructor(
    private val passport: PassportRepository,
    private val visits: ir.gashtino.app.data.local.VisitDao,
    private val session: UserSession,
) : ViewModel() {
    data class Entry(val ruleId: String, val earned: Boolean, val progressLabel: String?, val placeId: String?, val family: String)
    data class Ui(val ready: Boolean = false, val entries: List<Entry> = emptyList(), val filter: String = "all")
    private val _ui = MutableStateFlow(Ui())
    val ui: StateFlow<Ui> = _ui.asStateFlow()

    fun load() = viewModelScope.launch {
        val uid = session.userId.value
        val grants = passport.grantsOnce(uid)
        val entries = SeedRules.ALL.flatMap { rule ->
            when (rule.scope) {
                ir.gashtino.app.core.award.RuleScope.USER -> {
                    val g = grants.firstOrNull { it.ruleId == rule.id && it.ruleVersion == rule.version }
                    listOf(Entry(rule.id, g != null, progressFor(rule.id, uid, null, grants), null, rule.family.name))
                }
                ir.gashtino.app.core.award.RuleScope.USER_PLACE -> {
                    visits.approved(uid).map { it.placeId }.distinct().map { pid ->
                        val g = grants.firstOrNull { it.ruleId == rule.id && it.placeId == pid && it.ruleVersion == rule.version }
                        Entry(rule.id, g != null, progressFor(rule.id, uid, pid, grants), pid, rule.family.name)
                    }
                }
            }
        }
        _ui.value = Ui(true, entries)
    }

    private suspend fun progressFor(ruleId: String, uid: String, pid: String?, grants: List<GrantEntity>): String? {
        if (grants.any { it.ruleId == ruleId && it.placeId == pid }) return null
        val approved = visits.approvedForPlace(uid, pid ?: "").size
        return when (ruleId) {
            "first_visit" -> "${Persian.toPersianDigits(approved.toLong())}/۱"
            else -> null
        }
    }

    fun setFilter(f: String) { _ui.value = _ui.value.copy(filter = f) }
}

@Composable
fun AchievementsScreen(nav: NavHostController, vm: AchievementsViewModel = hiltViewModel()) {
    val state by vm.ui.collectAsState()
    LaunchedEffect(Unit) { vm.load() }
    Scaffold(topBar = { GashtinoTopBar(stringResource(R.string.achievements_title), onBack = { nav.popBackStack() }) }) { p ->
        Column(Modifier.padding(p)) {
            Box(
                Modifier.padding(horizontal = 12.dp).fillMaxWidth().height(148.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer),
            ) {
                Image(
                    painterResource(R.drawable.ornament_topographic),
                    null,
                    Modifier.fillMaxSize(),
                    alpha = 0.18f,
                )
                Row(
                    Modifier.fillMaxSize().padding(horizontal = 18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            stringResource(R.string.achievements_title),
                            style = MaterialTheme.typography.headlineLarge,
                            color = Ink,
                        )
                        Text(
                            stringResource(R.string.app_tagline),
                            style = MaterialTheme.typography.bodyMedium,
                            color = TealDark,
                        )
                    }
                    Image(
                        painterResource(R.drawable.gashtino_mark),
                        null,
                        Modifier.size(68.dp),
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            LazyRow(Modifier.padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                val filters = listOf("all" to R.string.filter_all, "DISCOVERY" to R.string.dim_discovery,
                    "RETURN" to R.string.dim_return, "MEMORY" to R.string.dim_memory,
                    "CONTRIBUTION" to R.string.filter_contribution, "COMMUNITY" to R.string.filter_contribution)
                items(filters) { (id, label) ->
                    FilterChip(state.filter == id, onClick = { vm.setFilter(id) }, label = { Text(stringResource(label)) })
                }
            }
            Text(
                stringResource(R.string.verified_badge_note),
                style = MaterialTheme.typography.bodySmall, color = Muted,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )
            LazyVerticalGrid(GridCells.Adaptive(150.dp), contentPadding = PaddingValues(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                // Derive from tracked state so filter changes + Room loads recompose the grid.
                val shown = if (state.filter == "all") state.entries else state.entries.filter { it.family == state.filter }
                items(shown, key = { "${it.ruleId}-${it.placeId}" }) { e ->
                    AchievementBadge(
                        badgeRes = badgeResFor(e.ruleId),
                        titleFa = stringResource(achievementTitle(e.ruleId)),
                        earned = e.earned,
                        progress = e.progressLabel?.let { 0f to it },
                        onClick = { nav.navigate(Routes.achievement(e.ruleId, e.placeId)) },
                    )
                }
            }
        }
    }
}

@HiltViewModel
class AchievementDetailViewModel @Inject constructor(
    private val passport: PassportRepository,
    private val visits: ir.gashtino.app.data.local.VisitDao,
    private val session: UserSession,
) : ViewModel() {
    data class Ui(val ready: Boolean = false, val earned: Boolean = false, val episodes: Int = 0, val timeline: List<Long> = emptyList())
    private val _ui = MutableStateFlow(Ui())
    val ui: StateFlow<Ui> = _ui.asStateFlow()

    fun load(ruleId: String, placeId: String?) = viewModelScope.launch {
        val uid = session.userId.value
        val earned = passport.grantsOnce(uid).any { it.ruleId == ruleId }
        val (tier, eps) = if (placeId != null) passport.tierFor(uid, placeId) else null to 0
        val timeline = placeId?.let { visits.approvedForPlace(uid, it).map { v -> v.receiptAt ?: v.capturedAt } } ?: emptyList()
        _ui.value = Ui(true, earned, eps, timeline)
    }
}

@Composable
fun AchievementDetailScreen(nav: NavHostController, ruleId: String, placeIdArg: String?, vm: AchievementDetailViewModel = hiltViewModel()) {
    val placeId = placeIdArg?.takeIf { it != "none" }
    val state by vm.ui.collectAsState()
    LaunchedEffect(ruleId, placeId) { vm.load(ruleId, placeId) }
    Scaffold(topBar = { GashtinoTopBar(stringResource(achievementTitle(ruleId)), onBack = { nav.popBackStack() }) }) { p ->
        if (!state.ready) { Loader(Modifier.padding(p)); return@Scaffold }
        Column(Modifier.padding(p).padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Image2(badgeResFor(ruleId))
                Spacer(Modifier.width(14.dp))
                Column {
                    Text(stringResource(achievementTitle(ruleId)), style = MaterialTheme.typography.titleLarge)
                    if (placeId != null && state.episodes > 0) {
                        val target = when (ruleId) {
                            "destination_master" -> 5
                            else -> 1
                        }
                        Fa(stringResource(R.string.progress_of, Persian.toPersianDigits(state.episodes.toLong()),
                            Persian.toPersianDigits(target.toLong())), style = MaterialTheme.typography.bodyMedium, color = Muted)
                    }
                    StatusPill(
                        stringResource(if (isVerifiedPresence(ruleId)) R.string.dim_return else R.string.separate_contribution),
                        if (isVerifiedPresence(ruleId)) Teal else Pomegranate,
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp)) {
                    Text(stringResource(R.string.rule_explanation), style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(4.dp))
                    Text(ruleExplanation(ruleId), style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(4.dp))
                    Fa(stringResource(R.string.rule_version, Persian.toPersianDigits(ruleVersionOf(ruleId).toLong())),
                        style = MaterialTheme.typography.bodySmall, color = Muted)
                }
            }
            if (state.timeline.isNotEmpty()) {
                Spacer(Modifier.height(16.dp))
                Text(stringResource(R.string.eligible_timeline), style = MaterialTheme.typography.titleSmall)
                state.timeline.forEach { t ->
                    Row(Modifier.padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(8.dp).clip(RoundedCornerShape(4.dp)).background(Teal))
                        Spacer(Modifier.width(8.dp))
                        Fa(persianFormat(ir.gashtino.app.data.repo.persianOf(t)), style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            if (state.earned) {
                Text(stringResource(R.string.stage_approved), color = Success, style = MaterialTheme.typography.titleSmall)
            } else {
                Text(stringResource(R.string.mission_incomplete_hint), color = Muted, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@Composable
private fun Image2(res: Int) {
    androidx.compose.foundation.Image(painterResource(res), null, Modifier.size(64.dp))
}
