package ir.gashtino.app.ui.screens

import android.content.Context
import android.media.MediaPlayer
import android.media.MediaRecorder
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavHostController
import coil.compose.AsyncImage
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.isGranted
import com.google.accompanist.permissions.rememberPermissionState
import dagger.hilt.android.lifecycle.HiltViewModel
import ir.gashtino.app.R
import ir.gashtino.app.core.persian.Persian
import ir.gashtino.app.core.time.PersianDate
import ir.gashtino.app.core.time.persianFormat
import ir.gashtino.app.data.local.MemoryEntity
import ir.gashtino.app.data.local.VisitEntity
import ir.gashtino.app.data.media.MediaStore
import ir.gashtino.app.data.repo.Place
import ir.gashtino.app.data.repo.persianOf
import ir.gashtino.app.domain.repo.UserSession
import ir.gashtino.app.domain.repo.ContributionRepository
import ir.gashtino.app.domain.repo.MemoryRepository
import ir.gashtino.app.domain.repo.PlaceRepository
import ir.gashtino.app.domain.repo.RewardRepository
import ir.gashtino.app.ui.AppViewModel
import ir.gashtino.app.ui.components.*
import ir.gashtino.app.ui.nav.Routes
import ir.gashtino.app.ui.theme.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File
import java.time.LocalDate
import javax.inject.Inject

/* ============================================================== S27 === */

@HiltViewModel
class MemoriesViewModel @Inject constructor(
    private val memories: MemoryRepository,
    private val places: PlaceRepository,
    private val session: UserSession,
) : ViewModel() {
    data class Item(val memory: MemoryEntity, val placeName: String?, val dateFa: String)
    data class Ui(val ready: Boolean = false, val items: List<Item> = emptyList(), val filter: String = "all")
    private val _ui = MutableStateFlow(Ui())
    val ui: StateFlow<Ui> = _ui.asStateFlow()

    fun load() = viewModelScope.launch {
        val uid = session.userId.value
        val mem = memories.flowOnce(uid)
        _ui.value = Ui(
            ready = true,
            items = mem.map { m ->
                Item(m, m.placeId?.let { places.place(it)?.nameFa }, persianFormat(persianOf(m.createdAt)))
            },
        )
    }

    fun setFilter(f: String) { _ui.value = _ui.value.copy(filter = f); load() }

    fun delete(id: String) = viewModelScope.launch { memories.delete(id); load() }
}

@Composable
fun MemoriesScreen(nav: NavHostController, vm: MemoriesViewModel = hiltViewModel()) {
    val state by vm.ui.collectAsState()
    LaunchedEffect(Unit) { vm.load() }
    // Delete confirmation (memories are user content — never delete on a bare tap).
    var pendingDelete by rememberSaveable { mutableStateOf<String?>(null) }
    Scaffold(topBar = { GashtinoTopBar(stringResource(R.string.memories_title), onBack = { nav.popBackStack() }) }) { p ->
        Column(Modifier.padding(p)) {
            LazyRow(Modifier.padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                val filters = listOf("all" to R.string.filter_all, "photo" to R.string.f_photo, "voice" to R.string.f_voice,
                    "note" to R.string.f_note, "capsule" to R.string.f_capsule)
                items(filters) { (id, label) ->
                    FilterChip(state.filter == id, onClick = { vm.setFilter(id) }, label = { Text(stringResource(label)) })
                }
                item {
                    // S30 entry point: create a locked time capsule.
                    FilterChip(false, onClick = { nav.navigate(Routes.CAPSULE) }, label = { Text(stringResource(R.string.create_capsule)) })
                }
            }
            // Derive the visible list from tracked state so filter/delete recompose the list.
            val shown = if (state.filter == "all") state.items else state.items.filter { it.memory.kind == state.filter }
            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(shown, key = { it.memory.id }) { item ->
                    MemoryCard(
                        placeNameFa = item.placeName ?: stringResource(R.string.memories_title),
                        dateFa = item.dateFa,
                        kind = item.memory.kind,
                        private = item.memory.unlockEpochMs != null || item.memory.unlockOnNextEpisode,
                        onClick = { pendingDelete = item.memory.id },
                        image = item.memory.filePath?.let { path -> { UserPhoto(path, null, Modifier.size(56.dp)) } },
                    )
                }
                if (shown.isEmpty() && state.ready) {
                    item { EmptyState(R.drawable.gas_onboarding_memory, stringResource(R.string.memories_empty)) }
                }
            }
        }
    }
    if (pendingDelete != null) {
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            text = { Text(stringResource(R.string.memory_delete_confirm)) },
            confirmButton = {
                TextButton(onClick = {
                    val id = pendingDelete
                    if (id != null) vm.delete(id)
                    pendingDelete = null
                }) {
                    Text(stringResource(R.string.delete_confirm_word))
                }
            },
            dismissButton = { TextButton(onClick = { pendingDelete = null }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

/* ============================================================== S28 === */

@HiltViewModel
class VoiceMemoryViewModel @Inject constructor(
    private val memories: MemoryRepository,
    private val media: MediaStore,
    private val session: UserSession,
) : ViewModel() {
    enum class Phase { IDLE, RECORDING, PAUSED, PREVIEW, SAVING }
    data class Ui(
        val phase: Phase = Phase.IDLE,
        val seconds: Int = 0,
        val path: String? = null,
        val title: String = "",
        val error: String? = null,
    )
    private val _ui = MutableStateFlow(Ui())
    val ui: StateFlow<Ui> = _ui.asStateFlow()

    private var recorder: MediaRecorder? = null
    private var player: MediaPlayer? = null
    private var maxSeconds = 60
    private var job: kotlinx.coroutines.Job? = null
    private var accumulated = 0

    fun start(ctx: Context) {
        if (!ctx.packageManager.hasSystemFeature(android.content.pm.PackageManager.FEATURE_MICROPHONE)) {
            _ui.value = _ui.value.copy(error = ctx.getString(R.string.mic_unavailable)); return
        }
        val file = File(media.voiceDir(), "voice_${System.currentTimeMillis()}.m4a")
        @Suppress("DEPRECATION")
        val r = (if (android.os.Build.VERSION.SDK_INT >= 31) MediaRecorder(ctx) else MediaRecorder()).apply {
            setAudioSource(MediaRecorder.AudioSource.MIC)
            setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            setOutputFile(file.absolutePath)
            runCatching { prepare(); start() }.onFailure {
                _ui.value = _ui.value.copy(error = it.message)
                runCatching { release() }
                return
            }
        }
        recorder = r
        accumulated = 0
        _ui.value = _ui.value.copy(phase = Phase.RECORDING, path = file.absolutePath, error = null)
        job = viewModelScope.launch {
            while ((_ui.value.phase == Phase.RECORDING) && accumulated < maxSeconds) {
                delay(1000); accumulated++
                _ui.value = _ui.value.copy(seconds = accumulated)
            }
            if (accumulated >= maxSeconds) stop()
        }
    }

    fun pause() {
        runCatching { recorder?.pause() }
        job?.cancel()
        _ui.value = _ui.value.copy(phase = Phase.PAUSED)
    }

    fun resume(ctx: Context) {
        runCatching { recorder?.resume() }
        _ui.value = _ui.value.copy(phase = Phase.RECORDING)
        job = viewModelScope.launch {
            while ((_ui.value.phase == Phase.RECORDING) && accumulated < maxSeconds) {
                delay(1000); accumulated++
                _ui.value = _ui.value.copy(seconds = accumulated)
            }
        }
    }

    /** Stop keeps whatever was recorded (interruption rule: no data loss). */
    fun stop() {
        job?.cancel()
        runCatching { recorder?.stop() }
        runCatching { recorder?.release() }
        recorder = null
        _ui.value = _ui.value.copy(phase = Phase.PREVIEW)
    }

    fun togglePreview() {
        val path = _ui.value.path ?: return
        if (player != null) { player?.release(); player = null; return }
        player = MediaPlayer().apply {
            runCatching { setDataSource(path); prepare(); start() }
            setOnCompletionListener { player?.release(); player = null }
        }
    }

    fun save(placeId: String, onDone: () -> Unit) = viewModelScope.launch {
        val path = _ui.value.path ?: return@launch
        memories.addVoice(session.userId.value, placeId, path, accumulated)
        onDone()
    }

    override fun onCleared() {
        runCatching { recorder?.release() }
        runCatching { player?.release() }
    }
}

@OptIn(ExperimentalPermissionsApi::class)
@Composable
fun VoiceMemoryScreen(nav: NavHostController, placeId: String, vm: VoiceMemoryViewModel = hiltViewModel()) {
    val ctx = LocalContext.current
    val state by vm.ui.collectAsState()
    val mic = rememberPermissionState(android.Manifest.permission.RECORD_AUDIO)
    Scaffold(topBar = { GashtinoTopBar(stringResource(R.string.voice_title), onBack = { nav.popBackStack() }) }) { p ->
        Column(Modifier.padding(p).padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            if (!mic.status.isGranted) {
                Text(stringResource(R.string.mic_perm_body), style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
                Spacer(Modifier.height(12.dp))
                PrimaryAction(stringResource(R.string.record), { mic.launchPermissionRequest() })
            } else {
                Text(stringResource(R.string.voice_title), style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
                Spacer(Modifier.height(6.dp))
                Fa(stringResource(R.string.max_seconds, Persian.toPersianDigits(60L)), style = MaterialTheme.typography.bodySmall, color = Muted)
                Spacer(Modifier.height(24.dp))
                Waveform(playing = state.phase == VoiceMemoryViewModel.Phase.RECORDING, seconds = state.seconds)
                Spacer(Modifier.height(24.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    when (state.phase) {
                        VoiceMemoryViewModel.Phase.IDLE, VoiceMemoryViewModel.Phase.SAVING ->
                            IconButton(onClick = { vm.start(ctx) }) {
                                Icon(painterResource(R.drawable.ic_gas_record), stringResource(R.string.record),
                                    tint = Pomegranate, modifier = Modifier.size(56.dp))
                            }
                        VoiceMemoryViewModel.Phase.RECORDING -> {
                            IconButton(onClick = { vm.pause() }) { Icon(painterResource(R.drawable.ic_gas_pause), stringResource(R.string.pause_rec), modifier = Modifier.size(48.dp)) }
                            IconButton(onClick = { vm.stop() }) { Icon(painterResource(R.drawable.ic_gas_stop), stringResource(R.string.stop), modifier = Modifier.size(48.dp)) }
                        }
                        VoiceMemoryViewModel.Phase.PAUSED ->
                            IconButton(onClick = { vm.resume(ctx) }) { Icon(painterResource(R.drawable.ic_gas_play), stringResource(R.string.record), modifier = Modifier.size(48.dp)) }
                        VoiceMemoryViewModel.Phase.PREVIEW -> {
                            IconButton(onClick = { vm.togglePreview() }) { Icon(painterResource(R.drawable.ic_gas_play), null, modifier = Modifier.size(48.dp)) }
                            IconButton(onClick = { nav.popBackStack() }) { Icon(painterResource(R.drawable.ic_gas_trash), stringResource(R.string.delete_confirm), modifier = Modifier.size(48.dp)) }
                        }
                    }
                }
                state.error?.let { InlineError(it, onRetry = { vm.start(ctx) }) }
                if (state.phase == VoiceMemoryViewModel.Phase.PREVIEW && state.seconds > 0) {
                    Spacer(Modifier.height(16.dp))
                    PrimaryAction(stringResource(R.string.save_voice), {
                        vm.save(placeId) { nav.popBackStack() }
                    }, Modifier.fillMaxWidth())
                }
            }
        }
    }
}

@Composable
private fun Waveform(playing: Boolean, seconds: Int) {
    Canvas(Modifier.fillMaxWidth().height(64.dp)) {
        val n = 40
        val barW = size.width / (n * 2f)
        for (i in 0 until n) {
            val active = playing && i < (seconds * 2).coerceAtMost(n)
            val h = (Math.sin(i * 0.55).toFloat() * 0.42f + 0.5f) * size.height
            drawLine(
                color = if (active || !playing && i < seconds * 2) Teal else Color(0x33000000),
                start = Offset(i * barW * 2 + barW / 2, (size.height - h) / 2),
                end = Offset(i * barW * 2 + barW / 2, (size.height + h) / 2),
                strokeWidth = barW, cap = StrokeCap.Round,
            )
        }
    }
}

/* ============================================================== S29 === */

@HiltViewModel
class SameAngleViewModel @Inject constructor(
    private val places: PlaceRepository,
    private val memories: MemoryRepository,
    private val media: MediaStore,
    private val session: UserSession,
) : ViewModel() {
    data class Ui(
        val place: Place? = null,
        val previousPath: String? = null,
        val candidates: List<MemoryEntity> = emptyList(),
        val alpha: Float = 0.5f,
        val newPhoto: String? = null,
    )
    private val _ui = MutableStateFlow(Ui())
    val ui: StateFlow<Ui> = _ui.asStateFlow()

    fun load(placeId: String) = viewModelScope.launch {
        val uid = session.userId.value
        val cands = memories.byPlaceOnce(uid, placeId).filter { it.filePath != null && it.kind == "photo" }
        _ui.value = Ui(places.place(placeId), cands.firstOrNull()?.filePath, cands)
    }

    fun pick(m: MemoryEntity) { _ui.value = _ui.value.copy(previousPath = m.filePath) }
    fun setAlpha(v: Float) { _ui.value = _ui.value.copy(alpha = v) }
    fun saved(path: String) {
        viewModelScope.launch {
            val prev = _ui.value.candidates.firstOrNull { it.filePath == _ui.value.previousPath }
            memories.addPhotoMemory(session.userId.value, _ui.value.place?.id, path, null, prev?.id)
            _ui.value = _ui.value.copy(newPhoto = path)
        }
    }
}

@Composable
fun SameAngleScreen(nav: NavHostController, placeId: String, memoryId: String, vm: SameAngleViewModel = hiltViewModel()) {
    val state by vm.ui.collectAsState()
    LaunchedEffect(placeId) { vm.load(placeId) }
    Scaffold(topBar = { GashtinoTopBar(stringResource(R.string.same_angle), onBack = { nav.popBackStack() }) }) { p ->
        Column(Modifier.padding(p).padding(16.dp)) {
            Text(stringResource(R.string.previous_photo), style = MaterialTheme.typography.titleSmall)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(state.candidates, key = { it.id }) { m ->
                    UserPhoto(m.filePath, null,
                        Modifier.size(56.dp).pointerInput(m) { detectTapGestures { vm.pick(m) } })
                }
            }
            Spacer(Modifier.height(12.dp))
            Box(Modifier.fillMaxWidth().weight(1f).background(Color.Black)) {
                val newPath = state.newPhoto
                if (newPath != null) {
                    // Then/Now side-by-side (non-destructive: the old photo never changes).
                    Row(Modifier.fillMaxSize()) {
                        UserPhoto(state.previousPath, stringResource(R.string.previous_photo), Modifier.weight(1f))
                        UserPhoto(newPath, stringResource(R.string.comparison), Modifier.weight(1f))
                    }
                } else {
                    state.previousPath?.let {
                        UserPhoto(it, null, Modifier.fillMaxSize().graphicsLayer { this.alpha = state.alpha })
                    }
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
                        PrimaryAction(stringResource(R.string.record), {
                            // Reuse the visit camera with the selected previous photo overlaid
                            // (S29 overlay path). The overlay is guidance only; verification
                            // follows the normal visit flow.
                            val place = state.place
                            val overlayId = state.candidates.firstOrNull { it.filePath == state.previousPath }?.id
                            if (place != null && overlayId != null) nav.navigate(Routes.camera(place.id, overlayId))
                            else nav.popBackStack()
                        }, modifier = Modifier.padding(bottom = 16.dp))
                    }
                }
                if (state.newPhoto == null) {
                    Slider(
                        value = state.alpha, onValueChange = { vm.setAlpha(it) },
                        modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 72.dp, start = 16.dp, end = 16.dp),
                    )
                }
            }
            Text(stringResource(R.string.same_angle_note), style = MaterialTheme.typography.bodySmall, color = Muted)
        }
    }
}



/* ============================================================== S30 === */

@HiltViewModel
class CapsuleViewModel @Inject constructor(
    private val places: PlaceRepository,
    private val memories: MemoryRepository,
    private val session: UserSession,
) : ViewModel() {
    data class Ui(
        val ready: Boolean = false,
        val places: List<Place> = emptyList(),
        val placeId: String? = null,
        val text: String = "",
        val byDate: LocalDate = LocalDate.now().plusDays(30),
        val unlockOnEpisode: Boolean = false,
        val created: Boolean = false,
    )
    private val _ui = MutableStateFlow(Ui())
    val ui: StateFlow<Ui> = _ui.asStateFlow()

    fun load() = viewModelScope.launch { _ui.value = Ui(ready = true, places = places.listOnce()) }
    fun setText(v: String) { _ui.value = _ui.value.copy(text = v) }
    fun setPlace(id: String?) { _ui.value = _ui.value.copy(placeId = id) }
    fun setDate(d: LocalDate) { _ui.value = _ui.value.copy(byDate = d) }
    fun setEpisodeUnlock(v: Boolean) { _ui.value = _ui.value.copy(unlockOnEpisode = v) }

    fun create() = viewModelScope.launch {
        val u = _ui.value
        val unlockMs = if (u.unlockOnEpisode) 0L else
            u.byDate.atStartOfDay(ir.gashtino.app.core.time.Tehran).toInstant().toEpochMilli()
        memories.addCapsule(session.userId.value, u.placeId, u.text, unlockMs, u.unlockOnEpisode)
        _ui.value = u.copy(created = true)
    }
}

@Composable
fun CapsuleScreen(nav: NavHostController, vm: CapsuleViewModel = hiltViewModel()) {
    val state by vm.ui.collectAsState()
    LaunchedEffect(Unit) { vm.load() }
    Scaffold(topBar = { GashtinoTopBar(stringResource(R.string.capsule_title), onBack = { nav.popBackStack() }) }) { p ->
        if (!state.ready) { Loader(Modifier.padding(p)); return@Scaffold }
        Column(Modifier.padding(p).padding(16.dp).verticalScroll(rememberScrollState())) {
            Text(stringResource(R.string.capsule_note), style = MaterialTheme.typography.bodyMedium, color = Muted)
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(state.text, { vm.setText(it) }, label = { Text(stringResource(R.string.caption)) },
                modifier = Modifier.fillMaxWidth(), minLines = 3)
            Spacer(Modifier.height(10.dp))
            Text(stringResource(R.string.choose_place_optional), style = MaterialTheme.typography.titleSmall)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(state.places, key = { it.id }) { p2 ->
                    FilterChip(state.placeId == p2.id, onClick = { vm.setPlace(p2.id) }, label = { Text(p2.nameFa) })
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(!state.unlockOnEpisode, onClick = { vm.setEpisodeUnlock(false) }, label = { Text(stringResource(R.string.unlock_date)) })
                FilterChip(state.unlockOnEpisode, onClick = { vm.setEpisodeUnlock(true) }, label = { Text(stringResource(R.string.unlock_next_visit)) })
            }
            if (!state.unlockOnEpisode) {
                // Simple +/- date nudge (a proper RTL date picker ships with M3 DatePicker;
                // kept deterministic and dependency-free here).
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    IconButton(onClick = { vm.setDate(state.byDate.minusDays(7)) }) { Icon(painterResource(R.drawable.ic_gas_chevron_left), stringResource(R.string.week_earlier)) }
                    Fa(persianFormat(PersianDate.of(state.byDate)), style = MaterialTheme.typography.bodyMedium)
                    IconButton(onClick = { vm.setDate(state.byDate.plusDays(7)) }) { Icon(painterResource(R.drawable.ic_gas_chevron_right), stringResource(R.string.week_later)) }
                }
            }
            Spacer(Modifier.height(16.dp))
            PrimaryAction(stringResource(R.string.create_capsule), { vm.create() }, Modifier.fillMaxWidth(), enabled = state.text.isNotBlank())
            if (state.created) {
                Spacer(Modifier.height(8.dp))
                Text(stringResource(R.string.capsule_created), color = Success, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

/* ============================================================== S31 === */

@HiltViewModel
class PostcardViewModel @Inject constructor(
    private val places: PlaceRepository,
    private val memories: MemoryRepository,
    private val media: MediaStore,
    private val session: UserSession,
) : ViewModel() {
    data class Ui(
        val ready: Boolean = false,
        val place: Place? = null,
        val photos: List<String> = emptyList(),
        val chosenPhoto: String? = null,
        val caption: String = "",
        val showDate: Boolean = false,
        val exported: String? = null,
    )
    private val _ui = MutableStateFlow(Ui())
    val ui: StateFlow<Ui> = _ui.asStateFlow()

    fun load(placeId: String) = viewModelScope.launch {
        val p = places.place(placeId) ?: return@launch
        val photos = memories.byPlaceOnce(session.userId.value, placeId).mapNotNull { it.filePath }
            .ifEmpty { listOfNotNull(p.photoRes?.let { "res://$it" }) }
        _ui.value = Ui(true, p, photos, photos.firstOrNull())
    }

    fun choose(path: String) { _ui.value = _ui.value.copy(chosenPhoto = path) }
    fun setCaption(v: String) { _ui.value = _ui.value.copy(caption = v) }
    fun setShowDate(v: Boolean) { _ui.value = _ui.value.copy(showDate = v) }

    /**
     * Compose the postcard bitmap with the stamp + caption. EXIF GPS is stripped by the
     * media helper and exact coordinates are never drawn (rule 6). Returns the exported
     * file so the share flow never depends on state flowing back through the UI.
     */
    fun export(ctx: Context): File? {
        val u = _ui.value
        val p = u.place ?: return null
        val bmp = android.graphics.Bitmap.createBitmap(1080, 810, android.graphics.Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(bmp)
        canvas.drawColor(android.graphics.Color.parseColor("#FFF9EF"))
        u.chosenPhoto?.takeIf { !it.startsWith("res://") }?.let { f ->
            runCatching {
                android.graphics.BitmapFactory.decodeFile(f)?.let { b ->
                    canvas.drawBitmap(android.graphics.Bitmap.createScaledBitmap(b, 1080, 607, true), 0f, 0f, android.graphics.Paint())
                    b.recycle()
                }
            }
        }
        // Caption + date only if enabled; stamp corner uses the vector badge.
        val paint = android.graphics.Paint().apply {
            color = android.graphics.Color.parseColor("#10273A")
            textSize = 42f
            textAlign = android.graphics.Paint.Align.CENTER
        }
        canvas.drawText(faDigitsStatic(p.nameFa), 540f, 690f, paint)
        if (u.caption.isNotBlank()) canvas.drawText(faDigitsStatic(u.caption), 540f, 740f, paint)
        if (u.showDate) canvas.drawText(persianFormat(PersianDate.now()), 540f, 785f, paint)
        val file = File(media.exportDir(), "postcard_${System.currentTimeMillis()}.png")
        file.outputStream().use { bmp.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
        media.sanitizeForSharing(file, file)
        _ui.value = u.copy(exported = file.absolutePath)
        return file
    }
}

private fun faDigitsStatic(text: String): String =
    text.map { if (it in '0'..'9') "۰۱۲۳۴۵۶۷۸۹"[it - '0'] else it }.joinToString("")

@Composable
fun PostcardScreen(nav: NavHostController, placeId: String, vm: PostcardViewModel = hiltViewModel()) {
    val ctx = LocalContext.current
    val state by vm.ui.collectAsState()
    LaunchedEffect(placeId) { vm.load(placeId) }
    Scaffold(topBar = { GashtinoTopBar(stringResource(R.string.postcard_title), onBack = { nav.popBackStack() }) }) { p ->
        if (!state.ready) { Loader(Modifier.padding(p)); return@Scaffold }
        Column(Modifier.padding(p).padding(16.dp).verticalScroll(rememberScrollState())) {
            // Preview card: photo, name, optional date, stamp corner — no coordinates.
            Card(Modifier.fillMaxWidth().height(240.dp), shape = androidx.compose.foundation.shape.RoundedCornerShape(24.dp)) {
                Box(Modifier.fillMaxSize()) {
                    state.chosenPhoto?.let { path ->
                        if (!path.startsWith("res://")) {
                            UserPhoto(path, null, Modifier.fillMaxSize())
                        } else {
                            val res = photoResId(path.removePrefix("res://"))
                            // No resolvable photo → the shipped postcard artwork.
                            val art = if (res != 0) res else R.drawable.gas_postcard_default
                            Image(painterResource(art), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                        }
                    } ?: Image(painterResource(R.drawable.gas_postcard_default), null,
                        Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                    Column(Modifier.align(Alignment.BottomStart).padding(12.dp)) {
                        Text(state.place?.nameFa ?: "", style = MaterialTheme.typography.titleMedium, color = Color.White)
                        if (state.caption.isNotBlank()) Text(state.caption, style = MaterialTheme.typography.bodySmall, color = Color.White)
                    }
                    Image(painterResource(R.drawable.ic_gas_verified), null,
                        Modifier.align(Alignment.TopEnd).padding(10.dp).size(52.dp),
                        contentScale = ContentScale.Fit)
                }
            }
            Spacer(Modifier.height(10.dp))
            Text(stringResource(R.string.choose_photo), style = MaterialTheme.typography.titleSmall)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(state.photos, key = { it }) { path ->
                    UserPhoto(path.takeIf { !it.startsWith("res://") }, null,
                        Modifier.size(64.dp).pointerInput(path) { detectTapGestures { vm.choose(path) } })
                }
            }
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(state.caption, { vm.setCaption(it) }, label = { Text(stringResource(R.string.postcard_caption_hint)) },
                modifier = Modifier.fillMaxWidth(), singleLine = true)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(state.showDate, { vm.setShowDate(it) })
                Text(stringResource(R.string.postcard_date_toggle))
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PrimaryAction(stringResource(R.string.save_image), { vm.export(ctx) }, Modifier.weight(1f))
                SecondaryAction(stringResource(R.string.share), {
                    // Share the file export() just wrote — never race the UI state round-trip.
                    vm.export(ctx)?.let { file ->
                        val uri = androidx.core.content.FileProvider.getUriForFile(ctx, "${ctx.packageName}.fileprovider", file)
                        val intent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                            type = "image/png"
                            putExtra(android.content.Intent.EXTRA_STREAM, uri)
                            addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        ctx.startActivity(android.content.Intent.createChooser(intent, ctx.getString(R.string.share)))
                    }
                }, Modifier.weight(1f))
            }
            Spacer(Modifier.height(6.dp))
            Text(stringResource(R.string.export_privacy_note), style = MaterialTheme.typography.bodySmall, color = Muted)
        }
    }
}
