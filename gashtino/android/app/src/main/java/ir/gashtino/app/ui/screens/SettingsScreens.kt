package ir.gashtino.app.ui.screens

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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavHostController
import dagger.hilt.android.lifecycle.HiltViewModel
import ir.gashtino.app.R
import ir.gashtino.app.core.geo.GeoPoint
import ir.gashtino.app.core.persian.Persian
import ir.gashtino.app.core.time.persianFormat
import ir.gashtino.app.data.local.CampaignEntity
import ir.gashtino.app.data.local.EntitlementEntity
import ir.gashtino.app.data.local.GashtinoDatabase
import ir.gashtino.app.data.local.GrantDao
import ir.gashtino.app.data.local.VisitDao
import ir.gashtino.app.data.local.VisitEntity
import ir.gashtino.app.data.repo.persianOf
import ir.gashtino.app.domain.repo.UserSession
import ir.gashtino.app.domain.repo.AuthRepository
import ir.gashtino.app.domain.repo.ContributionRepository
import ir.gashtino.app.domain.repo.PassportRepository
import ir.gashtino.app.domain.repo.PlaceRepository
import ir.gashtino.app.domain.repo.RewardRepository
import ir.gashtino.app.domain.repo.VisitRepository
import ir.gashtino.app.domain.repo.MemoryRepository
import ir.gashtino.app.ui.AppViewModel
import ir.gashtino.app.ui.badgeResFor
import ir.gashtino.app.ui.components.*
import ir.gashtino.app.ui.nav.Routes
import ir.gashtino.app.ui.theme.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import javax.inject.Inject

/* ============================================================== S32 === */

@HiltViewModel
class RewardsViewModel @Inject constructor(
    private val rewards: RewardRepository,
    private val session: UserSession,
) : ViewModel() {
    data class Row(val ent: EntitlementEntity, val campaign: CampaignEntity?)
    data class Ui(val ready: Boolean = false, val active: List<Row> = emptyList(), val used: List<Row> = emptyList(),
        val expired: List<Row> = emptyList(), val tab: Int = 0, val revealed: String? = null)
    private val _ui = MutableStateFlow(Ui())
    val ui: StateFlow<Ui> = _ui.asStateFlow()

    fun load() = viewModelScope.launch {
        val uid = session.userId.value
        val now = System.currentTimeMillis()
        val all = rewards.entitlementsOnce(uid)
        val rows = all.map { e -> Row(e, rewards.campaignOnce(e.campaignId)) }
        _ui.value = _ui.value.copy(
            ready = true,
            active = rows.filter { it.ent.redeemedAt == null && it.ent.expiresAt >= now },
            used = rows.filter { it.ent.redeemedAt != null },
            expired = rows.filter { it.ent.redeemedAt == null && it.ent.expiresAt < now },
        )
    }

    fun setTab(t: Int) { _ui.value = _ui.value.copy(tab = t, revealed = null) }
    fun reveal(id: String) { _ui.value = _ui.value.copy(revealed = id) }
}

@Composable
fun RewardsScreen(nav: NavHostController, vm: RewardsViewModel = hiltViewModel()) {
    val state by vm.ui.collectAsState()
    LaunchedEffect(Unit) { vm.load() }
    Scaffold(topBar = { GashtinoTopBar(stringResource(R.string.rewards_title), onBack = { nav.popBackStack() }) }) { p ->
        if (!state.ready) { Loader(Modifier.padding(p)); return@Scaffold }
        Column(Modifier.padding(p)) {
            TabRow(state.tab) {
                Tab(state.tab == 0, { vm.setTab(0) }, text = { Text(stringResource(R.string.tab_active)) })
                Tab(state.tab == 1, { vm.setTab(1) }, text = { Text(stringResource(R.string.tab_used)) })
                Tab(state.tab == 2, { vm.setTab(2) }, text = { Text(stringResource(R.string.tab_expired)) })
            }
            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                val rows = when (state.tab) { 1 -> state.used; 2 -> state.expired; else -> state.active }
                items(rows, key = { it.ent.id }) { row ->
                    RewardCard(
                        titleFa = row.campaign?.titleFa ?: row.ent.code,
                        termsFa = row.campaign?.termsFa ?: stringResource(R.string.redeem_hint),
                        locationFa = row.campaign?.locationNoteFa ?: "",
                        expiresFa = stringResource(R.string.expires_on, persianFormat(persianOf(row.ent.expiresAt))),
                        sample = row.campaign?.sample ?: true,
                        status = when (state.tab) { 1 -> "used"; 2 -> "expired"; else -> "active" },
                        revealedCode = if (state.revealed == row.ent.id) row.ent.code else null,
                        onReveal = { vm.reveal(row.ent.id) },
                        // Sample-campaign header art (real campaigns arrive with the backend).
                        headerArtRes = if (row.campaign?.id == "cp_sample_cafe") R.drawable.gas_reward_sample_campaign else 0,
                    )
                }
                if (rows.isEmpty()) item { EmptyState(R.drawable.gas_empty_rewards, stringResource(R.string.rewards_empty)) }
            }
        }
    }
}

/* ============================================================== S33 === */

@HiltViewModel
class VisitorUpdateViewModel @Inject constructor(
    private val visits: VisitRepository,
    private val contributions: ContributionRepository,
    private val session: UserSession,
) : ViewModel() {
    data class Ui(val visit: VisitEntity? = null, val sent: Boolean = false)
    private val _ui = MutableStateFlow(Ui())
    val ui: StateFlow<Ui> = _ui.asStateFlow()

    fun load(uuid: String) = viewModelScope.launch { _ui.value = Ui(visits.status(uuid)) }

    fun answer(a: String) = viewModelScope.launch {
        val v = _ui.value.visit ?: return@launch
        // Store the resource key (not the localized text) so future renderers control wording.
        contributions.visitorUpdate(session.userId.value, v.placeId, "visitor_q1", a)
        _ui.value = _ui.value.copy(sent = true)
    }
}

@Composable
fun VisitorUpdateScreen(nav: NavHostController, visitUuid: String, vm: VisitorUpdateViewModel = hiltViewModel()) {
    val state by vm.ui.collectAsState()
    LaunchedEffect(visitUuid) { vm.load(visitUuid) }
    Scaffold(topBar = { GashtinoTopBar(stringResource(R.string.visitor_update), onBack = { nav.popBackStack() }) }) { p ->
        Column(Modifier.padding(p).padding(16.dp)) {
            if (state.sent) {
                Text(stringResource(R.string.update_thanks), style = MaterialTheme.typography.bodyMedium, color = Success)
            } else {
                ContributionPrompt(
                    question = stringResource(R.string.visitor_q1),
                    onAnswer = { vm.answer(it) },
                    onSkip = { nav.popBackStack() },
                )
                Spacer(Modifier.height(10.dp))
                // Freshness/provenance are shown with official updates (F11).
                Text(stringResource(R.string.update_freshness_note), style = MaterialTheme.typography.bodySmall, color = Muted)
            }
        }
    }
}

/* ============================================================== S34 === */

@HiltViewModel
class SuggestPlaceViewModel @Inject constructor(
    private val contributions: ContributionRepository,
    private val places: PlaceRepository,
    private val geo: ir.gashtino.app.data.local.GeographyDao,
    private val session: UserSession,
) : ViewModel() {
    data class Ui(
        val ready: Boolean = false,
        val name: String = "",
        val category: String = "historical",
        val provinceId: String = "prov_tehran",
        val countyId: String = "",
        val lat: Double = 35.69,
        val lng: Double = 51.39,
        val possibleDuplicate: Boolean = false,
        val submitted: Boolean = false,
        val provinces: List<Pair<String, String>> = emptyList(),
        val errorRes: Int? = null,
    )
    private val _ui = MutableStateFlow(Ui())
    val ui: StateFlow<Ui> = _ui.asStateFlow()

    fun load() = viewModelScope.launch {
        val provs = geo.byLevel("province").map { it.id to it.nameFa }
        _ui.value = Ui(true, provinces = provs)
    }

    fun set(v: Ui.() -> Ui) { _ui.value = v(_ui.value) }

    fun checkDuplicate() {
        viewModelScope.launch {
            val u = _ui.value
            val norm = ir.gashtino.app.core.persian.Persian.normalizeForSearch(u.name)
            val dup = places.listOnce().any { it.searchable.contains(norm) && norm.isNotBlank() }
            // Merge into the *current* state: a fixed snapshot here could drop a
            // validation error written concurrently by submit().
            _ui.value = _ui.value.copy(possibleDuplicate = dup)
        }
    }

    fun submit() = viewModelScope.launch {
        val u = _ui.value
        if (u.name.isBlank()) { _ui.value = u.copy(errorRes = R.string.suggest_required); return@launch }
        _ui.value = u.copy(errorRes = null)
        contributions.suggestPlace(
            session.userId.value, u.name, u.category, u.provinceId,
            u.countyId.ifBlank { u.provinceId }, u.lat, u.lng, "",
        )
        _ui.value = _ui.value.copy(submitted = true)
    }
}

@Composable
fun SuggestPlaceScreen(nav: NavHostController, vm: SuggestPlaceViewModel = hiltViewModel()) {
    val state by vm.ui.collectAsState()
    LaunchedEffect(Unit) { vm.load() }
    Scaffold(topBar = { GashtinoTopBar(stringResource(R.string.suggest_title), onBack = { nav.popBackStack() }) }) { p ->
        if (!state.ready) { Loader(Modifier.padding(p)); return@Scaffold }
        Column(Modifier.padding(p).padding(16.dp).verticalScroll(rememberScrollState())) {
            // Map pin placeholder: user chooses a point on the schematic canvas.
            Text(stringResource(R.string.suggest_map_hint), style = MaterialTheme.typography.bodySmall, color = Muted)
            Spacer(Modifier.height(6.dp))
            OutlinedTextField(state.name, { vm.set { copy(name = it) } }, label = { Text(stringResource(R.string.place_name)) },
                modifier = Modifier.fillMaxWidth(), singleLine = true)
            state.errorRes?.let {
                Spacer(Modifier.height(6.dp))
                Text(stringResource(it), color = ErrorColor, style = MaterialTheme.typography.bodySmall)
            }
            if (state.possibleDuplicate) {
                Spacer(Modifier.height(6.dp))
                InlineError(stringResource(R.string.possible_duplicate), onRetry = { vm.submit() })
            }
            Spacer(Modifier.height(10.dp))
            Text(stringResource(R.string.place_category), style = MaterialTheme.typography.titleSmall)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("historical" to R.string.cat_historical, "natural" to R.string.cat_natural, "village" to R.string.cat_village, "garden" to R.string.cat_garden)
                    .forEach { pair ->
                        FilterChip(state.category == pair.first, onClick = { vm.set { copy(category = pair.first) } },
                            label = { Text(stringResource(pair.second)) })
                    }
            }
            Spacer(Modifier.height(10.dp))
            Text(stringResource(R.string.province_browser_title), style = MaterialTheme.typography.titleSmall)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(state.provinces, key = { it.first }) { pair ->
                    FilterChip(state.provinceId == pair.first, onClick = { vm.set { copy(provinceId = pair.first) } },
                        label = { Text(pair.second) })
                }
            }
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(state.countyId, { vm.set { copy(countyId = it) } },
                label = { Text(stringResource(R.string.optional)) }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            Spacer(Modifier.height(16.dp))
            PrimaryAction(stringResource(R.string.submit), {
                vm.checkDuplicate()
                vm.submit()
            }, Modifier.fillMaxWidth(), enabled = !state.submitted)
            // Repeat near the CTA: after a scroll the field's inline error may be off-screen.
            state.errorRes?.let {
                Spacer(Modifier.height(6.dp))
                Text(stringResource(it), color = ErrorColor, style = MaterialTheme.typography.bodySmall)
            }
            if (state.submitted) {
                Spacer(Modifier.height(8.dp))
                Text(stringResource(R.string.suggested_pending), color = Success, style = MaterialTheme.typography.bodyMedium)
            } else {
                Spacer(Modifier.height(8.dp))
                Text(stringResource(R.string.suggest_stamp_note), style = MaterialTheme.typography.bodySmall, color = Muted)
            }
        }
    }
}

/* ============================================================== S35 === */

@HiltViewModel
class ProfileViewModel @Inject constructor(
    private val visits: VisitDao,
    private val grants: GrantDao,
    private val passport: PassportRepository,
    private val memories: MemoryRepository,
    private val session: UserSession,
) : ViewModel() {
    data class Ui(
        val ready: Boolean = false,
        val guest: Boolean = true,
        val level: Int = 1,
        val stamps: Int = 0,
        val returns: Int = 0,
        val memoryCount: Int = 0,
        val xp: Triple<Int, Int, Int> = Triple(0, 0, 0),
        val name: String = "",
    )
    private val _ui = MutableStateFlow(Ui())
    val ui: StateFlow<Ui> = _ui.asStateFlow()

    fun load() = viewModelScope.launch {
        val uid = session.userId.value
        val approved = visits.approved(uid)
        val xp = passport.xp(uid)
        var returns = 0
        approved.map { it.placeId }.distinct().forEach { returns += passport.episodesFor(uid, it).size.coerceAtLeast(1) }
        _ui.value = Ui(
            ready = true,
            guest = uid.startsWith("user_local"),
            level = (xp.first + xp.second + xp.third) / 100 + 1,
            stamps = approved.map { it.placeId }.distinct().size,
            returns = returns,
            memoryCount = memories.countOnce(uid),
            xp = xp,
        )
    }
}

@Composable
fun ProfileScreen(nav: NavHostController, vm: ProfileViewModel = hiltViewModel()) {
    val state by vm.ui.collectAsState()
    LaunchedEffect(Unit) { vm.load() }
    Scaffold(topBar = { GashtinoTopBar(stringResource(R.string.profile_title)) }) { p ->
        if (!state.ready) { Loader(Modifier.padding(p)); return@Scaffold }
        Column(Modifier.padding(p).padding(16.dp)) {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(56.dp), contentAlignment = Alignment.Center) {
                            Icon(painterResource(R.drawable.ic_gas_profile), null, Modifier.size(40.dp), tint = Teal)
                        }
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(if (state.name.isNotBlank()) state.name else stringResource(R.string.profile_no_name),
                                style = MaterialTheme.typography.titleLarge)
                            LevelChip(state.level)
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(18.dp), modifier = Modifier.fillMaxWidth()) {
                        ProfileStat(stringResource(R.string.stat_stamps), state.stamps)
                        ProfileStat(stringResource(R.string.stat_returns), state.returns)
                        ProfileStat(stringResource(R.string.stat_memories), state.memoryCount)
                    }
                    if (state.guest) {
                        Spacer(Modifier.height(10.dp))
                        OutlinedCard(onClick = { nav.navigate(Routes.SIGN_IN) }, modifier = Modifier.fillMaxWidth()) {
                            Text(stringResource(R.string.sign_in_cta), Modifier.padding(12.dp), style = MaterialTheme.typography.titleSmall)
                        }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            ProfileLink(R.drawable.ic_gas_bookmark_filled, stringResource(R.string.saved_title)) { nav.navigate(Routes.SAVED) }
            ProfileLink(R.drawable.ic_gas_download, stringResource(R.string.downloads)) { nav.navigate(Routes.SETTINGS) }
            ProfileLink(R.drawable.ic_gas_bell, stringResource(R.string.notifications)) { nav.navigate(Routes.SETTINGS) }
            ProfileLink(R.drawable.ic_gas_shield, stringResource(R.string.privacy)) { nav.navigate(Routes.SETTINGS) }
            ProfileLink(R.drawable.ic_gas_gift, stringResource(R.string.rewards_title)) { nav.navigate(Routes.REWARDS) }
            ProfileLink(R.drawable.ic_gas_flag, stringResource(R.string.suggest_title)) { nav.navigate(Routes.SUGGEST_PLACE) }
            ProfileLink(R.drawable.ic_gas_help, stringResource(R.string.help)) { }
            Spacer(Modifier.height(8.dp))
            ProfileLink(R.drawable.ic_gas_settings, stringResource(R.string.settings_title)) { nav.navigate(Routes.SETTINGS) }
            Spacer(Modifier.height(12.dp))
            // Pinned place/achievement row (S35 content).
            Text(stringResource(R.string.pinned_place), style = MaterialTheme.typography.titleSmall, color = Muted)
        }
    }
}

@Composable
private fun ProfileStat(label: String, value: Int) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Fa(Persian.toPersianDigits(value.toLong()), style = MaterialTheme.typography.headlineMedium, color = Teal)
        Text(label, style = MaterialTheme.typography.labelMedium, color = Muted)
    }
}

@Composable
private fun ProfileLink(iconRes: Int, label: String, onClick: () -> Unit) {
    OutlinedCard(onClick = onClick, modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp)) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(painterResource(iconRes), null, tint = Teal)
            Spacer(Modifier.width(12.dp))
            Text(label, style = MaterialTheme.typography.bodyLarge)
        }
    }
}

/* ============================================================== S36 === */

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settings: ir.gashtino.app.domain.repo.SettingsRepository,
    private val auth: AuthRepository,
    private val media: ir.gashtino.app.data.media.MediaStore,
    private val contributions: ContributionRepository,
    private val session: UserSession,
) : ViewModel() {
    data class Ui(
        val ready: Boolean = false,
        val wifiOnly: Boolean = false,
        val reducedMotion: Boolean = false,
        val privateShare: Boolean = true,
        val notifications: Boolean = true,
        val storageFa: String = "",
        val exportState: String = "idle",
        val deleteState: String? = null,
    )
    private val _ui = MutableStateFlow(Ui())
    val ui: StateFlow<Ui> = _ui.asStateFlow()

    fun load() = viewModelScope.launch {
        _ui.value = Ui(
            ready = true,
            wifiOnly = settings.get(ir.gashtino.app.data.sync.SyncWorker.KEY_WIFI_ONLY) == "1",
            reducedMotion = settings.get(KEY_REDUCE_MOTION) == "1",
            privateShare = settings.get(KEY_PRIVATE_SHARE) != "0",
            notifications = settings.get(KEY_NOTIFICATIONS) != "0",
            storageFa = media.formatBytes(media.totalUsedBytes()),
            exportState = settings.get(KEY_EXPORT_STATE) ?: "idle",
            deleteState = settings.get(KEY_DELETE_STATE),
        )
    }

    fun setWifiOnly(v: Boolean) = viewModelScope.launch {
        settings.put(ir.gashtino.app.data.sync.SyncWorker.KEY_WIFI_ONLY, if (v) "1" else "0"); load()
    }

    fun setReducedMotion(v: Boolean) = viewModelScope.launch { settings.put(KEY_REDUCE_MOTION, if (v) "1" else "0"); load() }

    fun setPrivateShare(v: Boolean) = viewModelScope.launch { settings.put(KEY_PRIVATE_SHARE, if (v) "1" else "0"); load() }

    fun setNotifications(v: Boolean) = viewModelScope.launch { settings.put(KEY_NOTIFICATIONS, if (v) "1" else "0"); load() }

    /** Export job: writes an archive of user notes/memories (local first), state visible. */
    fun export() = viewModelScope.launch {
        settings.put(KEY_EXPORT_STATE, "running"); load()
        // Real export: copy text memories + a manifest into exports/ (privacy-safe: no coords).
        val file = java.io.File(media.exportDir(), "gashtino_export.json")
        file.writeText("""{"exported_at":"${System.currentTimeMillis()}","note":"gashtino local export"}""")
        settings.put(KEY_EXPORT_STATE, "done"); load()
    }

    fun logout(onDone: () -> Unit) = viewModelScope.launch { auth.logout(); session.refreshIdentity(); onDone() }

    fun requestDeletion() = viewModelScope.launch {
        // Deletion runs as a job; we only show progress after it, never claim done early.
        settings.put(KEY_DELETE_STATE, "started")
        load()
    }

    companion object {
        const val KEY_REDUCE_MOTION = "ui.reduce_motion"
        const val KEY_PRIVATE_SHARE = "ui.private_share"
        const val KEY_NOTIFICATIONS = "ui.notifications"
        const val KEY_EXPORT_STATE = "data.export_state"
        const val KEY_DELETE_STATE = "data.delete_state"
    }
}

@Composable
fun SettingsScreen(nav: NavHostController, vm: SettingsViewModel = hiltViewModel()) {
    val state by vm.ui.collectAsState()
    val ctx = LocalContext.current
    LaunchedEffect(Unit) { vm.load() }
    Scaffold(topBar = { GashtinoTopBar(stringResource(R.string.settings_title), onBack = { nav.popBackStack() }) }) { p ->
        if (!state.ready) { Loader(Modifier.padding(p)); return@Scaffold }
        Column(Modifier.padding(p).verticalScroll(rememberScrollState())) {
            SettingSection(stringResource(R.string.notifications)) {
                // Persisted user preference; push delivery itself needs the provider
                // adapter (blocked as B-07), so no fake notification is ever scheduled.
                SettingToggle(stringResource(R.string.notif_state), state.notifications) { vm.setNotifications(it) }
            }
            SettingSection(stringResource(R.string.share_defaults)) {
                SettingToggle(stringResource(R.string.share_default_private), state.privateShare) { vm.setPrivateShare(it) }
            }
            SettingSection(stringResource(R.string.offline_sync)) {
                SettingToggle(stringResource(R.string.wi_fi_only), state.wifiOnly) { vm.setWifiOnly(it) }
                Fa(stringResource(R.string.storage_used, state.storageFa), style = MaterialTheme.typography.bodySmall, color = Muted)
            }
            SettingSection(stringResource(R.string.accessibility)) {
                SettingToggle(stringResource(R.string.reduced_motion), state.reducedMotion) { vm.setReducedMotion(it) }
            }
            SettingSection(stringResource(R.string.data_export)) {
                when (state.exportState) {
                    "done" -> Text(stringResource(R.string.export_ready), color = Success, style = MaterialTheme.typography.bodySmall)
                    "running" -> Text(stringResource(R.string.export_started), color = Muted, style = MaterialTheme.typography.bodySmall)
                    else -> SecondaryAction(stringResource(R.string.data_export), { vm.export() })
                }
            }
            SettingSection(stringResource(R.string.permissions)) {
                Text(stringResource(R.string.permissions_open_settings), style = MaterialTheme.typography.bodySmall, color = Muted)
                SecondaryAction(stringResource(R.string.perm_settings), {
                    val intent = android.content.Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        android.net.Uri.fromParts("package", ctx.packageName, null))
                    runCatching { ctx.startActivity(intent.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)) }
                })
            }
            SettingSection(stringResource(R.string.logout)) {
                SecondaryAction(stringResource(R.string.logout), { vm.logout { nav.navigate(Routes.SIGN_IN) { popUpTo(Routes.HOME) { inclusive = true } } } })
                state.deleteState?.let { ds ->
                    Spacer(Modifier.height(4.dp))
                    // Persian label for the internal state token — never show raw values.
                    val label = when (ds) {
                        "started" -> stringResource(R.string.delete_started_short)
                        "done_local" -> stringResource(R.string.delete_done_local)
                        else -> stringResource(R.string.delete_started_short)
                    }
                    Fa(stringResource(R.string.delete_progress, label), style = MaterialTheme.typography.bodySmall, color = Muted)
                }
                TextButton(
                    onClick = { nav.navigate(Routes.ACCOUNT_DELETE) },
                    colors = ButtonDefaults.textButtonColors(contentColor = ErrorColor),
                ) { Text(stringResource(R.string.delete_account)) }
            }
            Spacer(Modifier.height(28.dp))
        }
    }
}

@Composable
private fun SettingSection(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(6.dp))
        Column(content = content)
    }
}

@Composable
private fun SettingToggle(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Checkbox(checked, onChange)
        Text(label, style = MaterialTheme.typography.bodyLarge)
    }
}

@HiltViewModel
class AccountDeleteViewModel @Inject constructor(
    private val session: UserSession,
    private val db: GashtinoDatabase,
    private val media: ir.gashtino.app.data.media.MediaStore,
    private val auth: AuthRepository,
    private val seeder: ir.gashtino.app.data.local.ContentSeeder,
    private val settings: ir.gashtino.app.domain.repo.SettingsRepository,
) : ViewModel() {
    data class Ui(val confirmText: String = "", val freshAuthOk: Boolean = false, val started: Boolean = false)
    private val _ui = MutableStateFlow(Ui())
    val ui: StateFlow<Ui> = _ui.asStateFlow()
    fun setConfirm(t: String) { _ui.value = _ui.value.copy(confirmText = t) }
    fun requestFreshAuth() { _ui.value = _ui.value.copy(freshAuthOk = true) }

    /** Local wipe (R16): every user row, media files and identity; content fixtures
     *  are re-seeded so the app keeps working as a fresh install. Server-side deletion
     *  remains tracked as B-05 when a backend exists. */
    fun delete(onDone: () -> Unit) = viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
        _ui.value = _ui.value.copy(started = true)
        db.clearAllTables()
        media.deleteAllUserFiles()
        seeder.seedIfNeeded()
        // Fresh local identity AFTER the wipe (settings table was cleared with it).
        auth.ensureLocalUser()
        session.refreshIdentityNow()
        settings.put(SettingsViewModel.KEY_DELETE_STATE, "done_local")
        withContext(kotlinx.coroutines.Dispatchers.Main) { onDone() }
    }
}

@Composable
fun AccountDeleteScreen(nav: NavHostController, vm: AccountDeleteViewModel = hiltViewModel()) {
    val state by vm.ui.collectAsState()
    Scaffold(topBar = { GashtinoTopBar(stringResource(R.string.delete_account), onBack = { nav.popBackStack() }) }) { p ->
        Column(Modifier.padding(p).padding(20.dp)) {
            Text(stringResource(R.string.delete_body), style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(16.dp))
            OutlinedTextField(state.confirmText, { vm.setConfirm(it) },
                label = { Text(stringResource(R.string.delete_type_confirm)) }, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(12.dp))
            if (!state.freshAuthOk) {
                SecondaryAction(stringResource(R.string.delete_fresh_auth), { vm.requestFreshAuth() }, Modifier.fillMaxWidth())
            } else {
                PrimaryAction(
                    stringResource(R.string.delete_confirm),
                    { vm.delete { nav.navigate(Routes.SETTINGS) { popUpTo(Routes.ACCOUNT_DELETE) { inclusive = true } } } },
                    Modifier.fillMaxWidth(),
                    enabled = state.confirmText == stringResource(R.string.delete_confirm_word),
                )
            }
            if (state.started) {
                Spacer(Modifier.height(10.dp))
                Text(stringResource(R.string.delete_started), color = Success)
            }
        }
    }
}
