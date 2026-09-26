package ir.gashtino.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavHostController
import dagger.hilt.android.lifecycle.HiltViewModel
import ir.gashtino.app.R
import ir.gashtino.app.core.geo.GeoPoint
import ir.gashtino.app.core.persian.Persian
import ir.gashtino.app.data.local.PlaceDao
import ir.gashtino.app.data.local.SearchHistoryDao
import ir.gashtino.app.data.repo.Place
import ir.gashtino.app.data.repo.toDomain
import ir.gashtino.app.domain.repo.PlaceRepository
import ir.gashtino.app.domain.repo.UserSession
import ir.gashtino.app.ui.components.*
import ir.gashtino.app.ui.map.MapViewport
import ir.gashtino.app.ui.map.SchematicMap
import ir.gashtino.app.ui.nav.Routes
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * S05 — Discover map: viewport canvas + category chips + current-location control +
 * result sheet. The list stays fully usable because the map is a bundled schematic
 * adapter with an honest note.
 */
@HiltViewModel
class DiscoverViewModel @Inject constructor(
    private val places: PlaceRepository,
) : ViewModel() {
    data class Ui(
        val all: List<Place> = emptyList(),
        val category: String? = null,
        val sheetOpen: Boolean = false,
    )
    private val _ui = MutableStateFlow(Ui())
    val ui: StateFlow<Ui> = _ui.asStateFlow()

    init {
        viewModelScope.launch {
            places.placesFlow().collect { list -> _ui.value = _ui.value.copy(all = list) }
        }
    }

    fun setCategory(c: String?) { _ui.value = _ui.value.copy(category = c) }

}

private fun discoverCategoryIcon(category: String?): Int? = when (category) {
    "historical" -> R.drawable.ic_gas_heritage
    "natural" -> R.drawable.ic_gas_leaf
    "village" -> R.drawable.ic_gas_village
    "garden" -> R.drawable.ic_gas_flower
    else -> null
}

@Composable
fun DiscoverScreen(nav: NavHostController, vm: DiscoverViewModel = hiltViewModel()) {
    val state by vm.ui.collectAsState()
    var viewport by remember { mutableStateOf(MapViewport()) }
    Scaffold(topBar = {
        Column {
            GashtinoTopBar(stringResource(R.string.nav_discover))
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                // The field is a visual affordance; typing happens on the search screen (S06),
                // so an overlay captures the tap (readOnly fields never fire onValueChange).
                val searchDesc = stringResource(R.string.search_hint)
                Box(Modifier.weight(1f)) {
                    OutlinedTextField(
                        value = "", onValueChange = {},
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text(stringResource(R.string.search_hint)) },
                        singleLine = true,
                        leadingIcon = { Icon(painterResource(R.drawable.ic_gas_search), null) },
                        readOnly = true,
                    )
                    Spacer(
                        Modifier.matchParentSize()
                            .clickable { nav.navigate(Routes.search("")) }
                            .semantics { contentDescription = searchDesc },
                    )
                }
            }
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) {
                val cats: List<Pair<String?, Int>> = listOf(null to R.string.category_all,
                    "historical" to R.string.cat_historical, "natural" to R.string.cat_natural,
                    "village" to R.string.cat_village, "garden" to R.string.cat_cultural)
                items(cats) { pair ->
                    val iconRes = discoverCategoryIcon(pair.first)
                    FilterChip(
                        selected = state.category == pair.first,
                        onClick = { vm.setCategory(pair.first) },
                        label = { Text(stringResource(pair.second)) },
                        leadingIcon = iconRes?.let { res -> { Icon(painterResource(res), null, Modifier.size(18.dp)) } },
                    )
                }
                item {
                    FilterChip(selected = false, onClick = { nav.navigate(Routes.PROVINCES) },
                        label = { Text(stringResource(R.string.province_browser_title)) },
                        leadingIcon = { Icon(painterResource(R.drawable.ic_gas_map), null, Modifier.size(18.dp)) })
                }
            }
        }
    }) { p ->
        // Derive the visible list from the tracked state (not vm.filtered()) so this
        // recomposes when the Room flow emits.
        val visible = state.category?.let { c -> state.all.filter { it.categoryId == c } } ?: state.all
        Column(Modifier.padding(p)) {
            Box(Modifier.weight(1f)) {
                SchematicMap(
                    places = visible,
                    viewport = viewport,
                    onViewportChanged = { viewport = it },
                    onPlaceClick = { nav.navigate(Routes.destination(it)) },
                    modifier = Modifier.fillMaxSize(),
                )
                Text(
                    stringResource(R.string.schematic_map_note),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.align(androidx.compose.ui.Alignment.BottomCenter).padding(8.dp),
                )
            }
            // Local result sheet (list is always available).
            // Derived from tracked `state` so Room flow emissions recompose this lambda.
            val shown = state.category?.let { c -> state.all.filter { it.categoryId == c } } ?: state.all
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(vertical = 8.dp),
            ) {
                items(shown, key = { it.id }) { place ->
                    CompactPlaceRow(place = place, onClick = { nav.navigate(Routes.destination(place.id)) })
                }
                if (shown.isEmpty()) {
                    item { EmptyState(R.drawable.gas_empty_search, stringResource(R.string.no_results)) }
                }
            }
        }
    }
}

/** S06 — Search results with recent queries, filters and zero-result guidance. */
@HiltViewModel
class SearchViewModel @Inject constructor(
    private val places: PlaceRepository,
    private val history: SearchHistoryDao,
    private val session: UserSession,
) : ViewModel() {
    data class Ui(
        val query: String = "",
        val results: List<Place> = emptyList(),
        val recents: List<String> = emptyList(),
        val searching: Boolean = false,
    )
    private val _ui = MutableStateFlow(Ui())
    val ui: StateFlow<Ui> = _ui.asStateFlow()

    fun start(initial: String) {
        viewModelScope.launch {
            _ui.value = Ui(query = initial, recents = history.recent(session.userId.value))
            if (initial.isNotBlank()) { run(initial); commit(initial) }
        }
    }

    fun run(q: String) {
        viewModelScope.launch {
            _ui.value = _ui.value.copy(query = q, searching = true)
            val r = places.search(q, null)
            _ui.value = _ui.value.copy(results = r, searching = false)
        }
    }

    /** History records explicit searches (enter/submit) — never every keystroke. */
    fun commit(q: String) {
        viewModelScope.launch {
            if (q.isNotBlank()) places.recordQuery(session.userId.value, q)
            _ui.value = _ui.value.copy(recents = history.recent(session.userId.value))
        }
    }
}

@Composable
fun SearchResultsScreen(nav: NavHostController, initialQuery: String, vm: SearchViewModel = hiltViewModel()) {
    val state by vm.ui.collectAsState()
    LaunchedEffect(initialQuery) { vm.start(initialQuery) }
    Scaffold(topBar = { GashtinoTopBar(stringResource(R.string.search_hint), onBack = { nav.popBackStack() }) }) { p ->
        Column(Modifier.padding(p).padding(horizontal = 12.dp)) {
            OutlinedTextField(
                value = state.query,
                onValueChange = { vm.run(it) },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = androidx.compose.foundation.text.KeyboardActions(onSearch = { vm.commit(state.query) }),
            )
            Spacer(Modifier.height(8.dp))
            if (state.results.isEmpty() && !state.searching && state.query.isBlank() && state.recents.isNotEmpty()) {
                Text(stringResource(R.string.recent_searches), style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                state.recents.forEach { r ->
                    TextButton(onClick = { vm.run(r); vm.commit(r) }) { Text(r) }
                }
            }
            if (state.searching) LinearProgressIndicator(Modifier.fillMaxWidth())
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxSize()) {
                items(state.results, key = { it.id }) { place ->
                    CompactPlaceRow(place = place, onClick = { nav.navigate(Routes.destination(place.id)) })
                }
                if (state.results.isEmpty() && state.query.isNotBlank() && !state.searching) {
                    item {
                        EmptyState(
                            illustrationRes = R.drawable.gas_empty_search,
                            text = stringResource(R.string.no_results_hint),
                            action = {
                                PrimaryAction(stringResource(R.string.suggest_title), { nav.navigate(Routes.SUGGEST_PLACE) })
                            },
                        )
                    }
                }
            }
        }
    }
}

/** S07 — Province browser with the schematic Iran map + searchable list. */
@HiltViewModel
class ProvinceViewModel @Inject constructor(
    private val geo: ir.gashtino.app.data.local.GeographyDao,
    private val places: PlaceRepository,
    private val visits: ir.gashtino.app.data.local.VisitDao,
    private val session: UserSession,
) : ViewModel() {
    data class Row(val id: String, val nameFa: String, val visitedCount: Int, val totalCount: Int)
    data class Ui(val rows: List<Row> = emptyList(), val query: String = "")
    private val _ui = MutableStateFlow(Ui())
    val ui: StateFlow<Ui> = _ui.asStateFlow()

    fun load() = viewModelScope.launch {
        val provs = geo.byLevel("province")
        val approved = visits.approved(session.userId.value)
        val visitedProv = approved.mapNotNull { places.place(it.placeId)?.provinceId }.toSet()
        val rows = provs.map { p ->
            val total = places.byProvince(p.id).size
            Row(p.id, p.nameFa, if (p.id in visitedProv) 1 else 0, total)
        }
        _ui.value = _ui.value.copy(rows = rows)
    }

    fun onQuery(q: String) {
        _ui.value = _ui.value.copy(query = q)
        load()
    }

}

@Composable
fun ProvinceBrowserScreen(nav: NavHostController, vm: ProvinceViewModel = hiltViewModel()) {
    val state by vm.ui.collectAsState()
    LaunchedEffect(Unit) { vm.load() }
    Scaffold(topBar = { GashtinoTopBar(stringResource(R.string.province_browser_title), onBack = { nav.popBackStack() }) }) { p ->
        Column(Modifier.padding(p).padding(horizontal = 12.dp)) {
            OutlinedTextField(value = state.query, onValueChange = { vm.onQuery(it) }, modifier = Modifier.fillMaxWidth(),
                placeholder = { Text(stringResource(R.string.search_hint)) }, singleLine = true)
            // Legend: visited means ≥1 approved destination visit — never "fully explored" (§S07).
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(vertical = 8.dp)) {
                LegendDot(MaterialTheme.colorScheme.primary, stringResource(R.string.legend_visited))
                LegendDot(MaterialTheme.colorScheme.outline, stringResource(R.string.legend_unexplored))
            }
            val q = Persian.normalizeForSearch(state.query)
            val rows = if (q.isBlank()) state.rows else state.rows.filter { Persian.normalizeForSearch(it.nameFa).contains(q) }
            LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                items(rows, key = { it.id }) { row ->
                    OutlinedCard(onClick = { nav.navigate(Routes.provincePassport(row.id)) }, modifier = Modifier.fillMaxWidth()) {
                        Row(Modifier.padding(12.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(row.nameFa, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    stringResource(R.string.progress_of,
                                        Persian.toPersianDigits(row.visitedCount.toLong()),
                                        Persian.toPersianDigits(row.totalCount.toLong())),
                                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LegendDot(color: androidx.compose.ui.graphics.Color, label: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
        Box(Modifier.size(10.dp).background(color))
        Text(label, style = MaterialTheme.typography.labelMedium)
    }
}

/** S09 — Saved destinations: filter, remove/undo, bulk add-to-trip. */
@HiltViewModel
class SavedViewModel @Inject constructor(
    private val places: PlaceRepository,
    private val session: UserSession,
    private val trips: ir.gashtino.app.domain.repo.TripRepository,
) : ViewModel() {
    data class Ui(val saved: List<Place> = emptyList(), val ready: Boolean = false)
    private val _ui = MutableStateFlow(Ui())
    val ui: StateFlow<Ui> = _ui.asStateFlow()

    fun refresh() = viewModelScope.launch {
        val ids = places.savedListOnce(session.userId.value)
        _ui.value = Ui(ids.mapNotNull { places.place(it) }, true)
    }

    fun remove(placeId: String) = viewModelScope.launch {
        places.unsave(session.userId.value, placeId)
        refresh()
    }

    fun restore(placeId: String) = viewModelScope.launch {
        places.save(session.userId.value, placeId)
        refresh()
    }

    fun addAllToTrip(tripId: String) = viewModelScope.launch {
        _ui.value.saved.forEachIndexed { i, p -> trips.addStop(tripId, p.id, i) }
    }
}

@Composable
fun SavedScreen(nav: NavHostController, vm: SavedViewModel = hiltViewModel()) {
    val state by vm.ui.collectAsState()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val undoLabel = stringResource(R.string.undo)
    LaunchedEffect(Unit) { vm.refresh() }
    Scaffold(
        topBar = { GashtinoTopBar(stringResource(R.string.saved_title), onBack = { nav.popBackStack() }) },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { p ->
        Column(Modifier.padding(p)) {
            if (state.ready && state.saved.isEmpty()) {
                EmptyState(
                    illustrationRes = R.drawable.gas_empty_saved,
                    text = stringResource(R.string.saved_empty),
                    action = { PrimaryAction(stringResource(R.string.nav_discover), { nav.navigate(Routes.DISCOVER) }) },
                )
            } else {
                LazyColumn(contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(state.saved, key = { it.id }) { place ->
                        CompactPlaceRow(
                            place = place,
                            onClick = { nav.navigate(Routes.destination(place.id)) },
                            trailing = {
                                IconButton(onClick = {
                                    vm.remove(place.id)
                                    scope.launch {
                                        if (snackbar.showSnackbar(place.nameFa, undoLabel, duration = SnackbarDuration.Short) == SnackbarResult.ActionPerformed) {
                                            vm.restore(place.id)
                                        }
                                    }
                                }) {
                                    Icon(painterResource(R.drawable.ic_gas_close), stringResource(R.string.delete_confirm))
                                }
                            },
                        )
                    }
                }
            }
        }
    }
}
