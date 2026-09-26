package ir.gashtino.app.ui.screens

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavHostController
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.isGranted
import com.google.accompanist.permissions.rememberPermissionState
import com.google.accompanist.permissions.shouldShowRationale
import dagger.hilt.android.lifecycle.HiltViewModel
import ir.gashtino.app.R
import ir.gashtino.app.core.geo.Geo
import ir.gashtino.app.core.geo.GeoPoint
import ir.gashtino.app.core.persian.Persian
import ir.gashtino.app.data.location.LocationProvider
import ir.gashtino.app.data.local.PlaceDao
import ir.gashtino.app.data.local.VisitDao
import ir.gashtino.app.data.local.VisitEntity
import ir.gashtino.app.data.media.MediaStore
import ir.gashtino.app.data.repo.Place
import ir.gashtino.app.data.repo.toDomain
import ir.gashtino.app.data.sync.SyncWorker
import ir.gashtino.app.domain.repo.UserSession
import ir.gashtino.app.domain.repo.PassportRepository
import ir.gashtino.app.domain.repo.VisitRepository
import ir.gashtino.app.ui.AppViewModel
import ir.gashtino.app.ui.components.*
import ir.gashtino.app.ui.stampEntrance
import ir.gashtino.app.ui.stampResFor
import ir.gashtino.app.ui.riseIn
import ir.gashtino.app.ui.nav.Routes
import ir.gashtino.app.ui.theme.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.io.File
import java.time.Instant
import javax.inject.Inject

/* ============================================================== S10 === */

@OptIn(ExperimentalPermissionsApi::class)
@Composable
fun PermissionPrimerScreen(nav: NavHostController, placeId: String) {
    val fine = rememberPermissionState(Manifest.permission.ACCESS_FINE_LOCATION)
    var whyOpen by remember { mutableStateOf(false) }
    Scaffold(topBar = { GashtinoTopBar(stringResource(R.string.check_in_cta), onBack = { nav.popBackStack() }) }) { p ->
        Column(Modifier.padding(p).padding(20.dp)) {
            PermissionPrimer(
                title = stringResource(R.string.perm_loc_title),
                body = stringResource(R.string.perm_loc_body),
                onContinue = {
                    if (fine.status.isGranted) nav.navigate(Routes.checkin(placeId)) { popUpTo(Routes.PERMISSION_PRIMER) { inclusive = true } }
                    else fine.launchPermissionRequest()
                },
                onNotNow = { nav.popBackStack() },
                onWhy = { whyOpen = true },
            )
            if (fine.status.shouldShowRationale) {
                Spacer(Modifier.height(10.dp))
                Text(stringResource(R.string.perm_approx_hint), textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            LaunchedEffect(fine.status.isGranted) {
                if (fine.status.isGranted) {
                    nav.navigate(Routes.checkin(placeId)) { popUpTo(Routes.PERMISSION_PRIMER) { inclusive = true } }
                }
            }
            if (whyOpen) {
                AlertDialog(
                    onDismissRequest = { whyOpen = false },
                    title = { Text(stringResource(R.string.perm_why)) },
                    text = { Text(stringResource(R.string.perm_why_body)) },
                    confirmButton = { TextButton(onClick = { whyOpen = false }) { Text(stringResource(R.string.close)) } },
                )
            }
        }
    }
}

/* ============================================================== S11 === */

@HiltViewModel
class CheckInReadyViewModel @Inject constructor(
    private val places: PlaceDao,
    private val locations: LocationProvider,
) : ViewModel() {
    data class Ui(
        val place: Place? = null,
        val sample: ir.gashtino.app.core.geo.LocationSample? = null,
        val inside: Boolean? = null,
        val outsideMeters: Double? = null,
        val accuracyOk: Boolean? = null,
        val simulated: Boolean = false,
        val cameraOk: Boolean = true,
    )
    private val _ui = MutableStateFlow(Ui())
    val ui: StateFlow<Ui> = _ui.asStateFlow()

    fun load(placeId: String, ctx: Context) {
        viewModelScope.launch {
            val p = places.byId(placeId)?.toDomain()
            _ui.value = _ui.value.copy(place = p, cameraOk = ctx.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY))
            refreshLocation()
        }
    }

    fun refreshLocation() = viewModelScope.launch {
        val p = _ui.value.place ?: return@launch
        if (!locations.hasLocationPermission) {
            _ui.value = _ui.value.copy(sample = null, inside = null, outsideMeters = null, accuracyOk = null)
            return@launch
        }
        val s = try {
            locations.requestFresh()
        } catch (_: SecurityException) {
            null
        } ?: return@launch
        val inside = Geo.containsPoint(p.zone, s.point, p.policy.zoneBufferMeters)
        val uncertainInside = Geo.containsPoint(p.zone, s.point, (p.policy.zoneBufferMeters + s.accuracyMeters).coerceAtMost(300.0))
        val centroid = GeoPoint(p.zone.map { it.lat }.average(), p.zone.map { it.lng }.average())
        _ui.value = _ui.value.copy(
            sample = s,
            inside = inside || uncertainInside,
            outsideMeters = if (inside || uncertainInside) null else Geo.distanceMeters(centroid, s.point),
            accuracyOk = s.accuracyMeters <= p.policy.maxAccuracyMeters,
            simulated = s.simulated,
        )
    }

    fun simulate() {
        val p = _ui.value.place ?: return
        _ui.value = _ui.value.copy(
            sample = locations.simulated(p.point), inside = true, outsideMeters = null,
            accuracyOk = true, simulated = true,
        )
    }
}

@Composable
fun CheckInReadyScreen(nav: NavHostController, placeId: String, vm: CheckInReadyViewModel = hiltViewModel()) {
    val ctx = LocalContext.current
    val state by vm.ui.collectAsState()
    LaunchedEffect(placeId) { vm.load(placeId, ctx) }
    Scaffold(topBar = { GashtinoTopBar(stringResource(R.string.checkin_ready, state.place?.nameFa ?: ""), onBack = { nav.popBackStack() }) }) { p ->
        Column(Modifier.padding(p).padding(16.dp).verticalScroll(rememberScrollState())) {
            Text(state.place?.nameFa ?: "", style = MaterialTheme.typography.headlineSmall)
            Spacer(Modifier.height(16.dp))
            val s = state.sample
            if (s == null) {
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp)) {
                        Text(stringResource(R.string.no_location_sample), style = MaterialTheme.typography.bodyMedium)
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            PrimaryAction(stringResource(R.string.retry), { vm.refreshLocation() })
                            SecondaryAction(stringResource(R.string.test_simulate), { vm.simulate() })
                        }
                    }
                }
            } else {
                EvidenceStatus(
                    R.string.accuracy,
                    stringResource(R.string.accuracy_value, Persian.toPersianDigits(s.accuracyMeters.toLong())),
                    state.accuracyOk == true,
                )
                if (state.inside == true) {
                    EvidenceStatus(R.string.inside_zone, "", true)
                } else {
                    state.outsideMeters?.let {
                        EvidenceStatus(R.string.outside_zone, stringResource(R.string.meters, Persian.toPersianDigits(it.toLong())), false)
                    }
                    Text(stringResource(R.string.outside_hint), style = MaterialTheme.typography.bodySmall, color = Warning)
                    // Dev affordance when no realistic location is available (emulator far from fixture anchors).
                    SecondaryAction(stringResource(R.string.test_simulate), { vm.simulate() })
                }
                if (state.simulated) Text(stringResource(R.string.simulated_warning), style = MaterialTheme.typography.bodySmall, color = Warning)
                Spacer(Modifier.height(12.dp))
                PrimaryAction(
                    stringResource(R.string.open_camera),
                    { nav.navigate(Routes.camera(placeId, simulated = state.simulated)) },
                    Modifier.fillMaxWidth(),
                    enabled = state.inside == true && state.accuracyOk == true,
                )
                Spacer(Modifier.height(6.dp))
                TextButton(onClick = { vm.refreshLocation() }) { Text(stringResource(R.string.retry)) }
            }
            Spacer(Modifier.height(16.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    painterResource(if (state.cameraOk) R.drawable.ic_gas_check_circle else R.drawable.ic_gas_camera_off),
                    null, tint = if (state.cameraOk) Success else ErrorColor, modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.camera_status), style = MaterialTheme.typography.bodySmall)
            }
            Spacer(Modifier.height(6.dp))
            Text(stringResource(R.string.offline_ok), style = MaterialTheme.typography.bodySmall, color = Muted)
        }
    }
}

/* ============================================================== S12 === */

@HiltViewModel
class CameraViewModel @Inject constructor(
    private val places: PlaceDao,
    private val locations: LocationProvider,
    private val visits: VisitRepository,
    private val media: MediaStore,
    private val memories: ir.gashtino.app.domain.repo.MemoryRepository,
    private val session: UserSession,
) : ViewModel() {
    data class Ui(
        val place: Place? = null,
        val overlayPath: String? = null,
        val overlayMemoryId: String? = null,
        val overlayAlpha: Float = 0.5f,
        val flash: Boolean = false,
        val capturing: Boolean = false,
        val error: String? = null,
        val capturedUuid: String? = null,
        val simulated: Boolean = false,
    )
    private val _ui = MutableStateFlow(Ui())
    val ui: StateFlow<Ui> = _ui.asStateFlow()

    var imageCapture: ImageCapture? = null

    fun load(placeId: String, overlayOf: String?, simulated: Boolean) = viewModelScope.launch {
        _ui.value = _ui.value.copy(place = places.byId(placeId)?.toDomain(), simulated = simulated)
        if (overlayOf != null && overlayOf != "none") {
            memories.byId(overlayOf)?.filePath?.let {
                _ui.value = _ui.value.copy(overlayPath = it, overlayMemoryId = overlayOf)
            }
        }
    }

    fun setAlpha(v: Float) { _ui.value = _ui.value.copy(overlayAlpha = v) }
    fun toggleFlash() { _ui.value = _ui.value.copy(flash = !_ui.value.flash) }
    fun resetCapture() { _ui.value = _ui.value.copy(capturedUuid = null, error = null, capturing = false) }

    /** Capture → durable local draft (S13 rule: save before local evaluation). */
    fun onCaptured(path: String) = viewModelScope.launch {
        val p = _ui.value.place ?: return@launch
        val uid = session.userId.value
        // Reuse the S11 sample semantics: if readiness was established via the
        // marked-simulate dev affordance, keep that simulated evidence (never
        // silently swap in a real fix). Otherwise take a fresh real sample.
        val sample = when {
            _ui.value.simulated -> locations.simulated(p.point)
            locations.hasLocationPermission -> try {
                locations.requestFresh()
            } catch (_: SecurityException) {
                null
            }
            else -> null
        }
        val now = Instant.now()
        val ageS = sample?.let { java.time.Duration.between(it.capturedAt, now).seconds.coerceAtLeast(0) } ?: 9999
        val checksum = media.checksumOf(path)
        val v = visits.createDraft(
            userId = uid, placeId = p.id,
            lat = sample?.point?.lat ?: p.point.lat, lng = sample?.point?.lng ?: p.point.lng,
            accuracyMeters = sample?.accuracyMeters ?: Double.MAX_VALUE,
            sampleAgeSeconds = ageS,
            liveCamera = true, simulated = sample?.simulated ?: false, mockFlag = false,
        )
        visits.attachPhoto(v.uuid, path, checksum)
        _ui.value = _ui.value.copy(capturedUuid = v.uuid)
    }

    fun error(msg: String) { _ui.value = _ui.value.copy(error = msg, capturing = false) }
    fun clearError() { _ui.value = _ui.value.copy(error = null) }
    fun captureFile(): java.io.File = media.newPhotoFile()
}

@OptIn(ExperimentalPermissionsApi::class)
@Composable
fun CameraScreen(nav: NavHostController, placeId: String, overlayOf: String?, simulated: Boolean, vm: CameraViewModel = hiltViewModel()) {
    val ctx = LocalContext.current
    val state by vm.ui.collectAsState()
    val camPerm = rememberPermissionState(Manifest.permission.CAMERA)
    LaunchedEffect(Unit) { vm.load(placeId, overlayOf, simulated) }
    LaunchedEffect(camPerm.status) { if (!camPerm.status.isGranted) camPerm.launchPermissionRequest() }

    val captured by remember { derivedStateOf { state.capturedUuid } }
    LaunchedEffect(captured) {
        captured?.let { uuid ->
            nav.navigate(Routes.preview(uuid)) { popUpTo(Routes.CAMERA) }
        }
    }
    Scaffold { p ->
        Box(Modifier.padding(p).fillMaxSize().background(Color.Black)) {
            if (!camPerm.status.isGranted) {
                Column(Modifier.align(Alignment.Center).padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(stringResource(R.string.camera_perm_needed), color = Color.White, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(12.dp))
                    PrimaryAction(stringResource(R.string.retry), { camPerm.launchPermissionRequest() })
                }
            } else {
                // Compose snapshot state: when the CameraX provider future resolves after
                // this composition begins, the write invalidates and the bind effect re-runs
                // (a plain @Volatile holder can miss the recomposition → black preview).
                var provider by remember { mutableStateOf<ProcessCameraProvider?>(null) }
                LaunchedEffect(Unit) {
                    provider = ProcessCameraProvider.getInstance(ctx).get()
                }
                val previewView = remember { PreviewView(ctx) }
                val imageCapture = remember(state.flash) {
                    ImageCapture.Builder()
                        .setFlashMode(if (state.flash) ImageCapture.FLASH_MODE_ON else ImageCapture.FLASH_MODE_OFF)
                        .build().also { vm.imageCapture = it }
                }
                val lifecycleOwner = LocalLifecycleOwner.current
                LaunchedEffect(provider, lifecycleOwner, imageCapture) {
                    provider?.let { cam ->
                        cam.unbindAll()
                        val preview = Preview.Builder().build()
                        preview.setSurfaceProvider(previewView.surfaceProvider)
                        cam.bindToLifecycle(
                            lifecycleOwner,
                            CameraSelector.DEFAULT_BACK_CAMERA,
                            preview,
                            imageCapture,
                        )
                    }
                }
                AndroidView(factory = { previewView }, modifier = Modifier.fillMaxSize())

                // Optional previous-photo overlay with adjustable opacity (S29/F09).
                if (state.overlayPath != null) {
                    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 1f - state.overlayAlpha))) {
                        UserPhoto(state.overlayPath, null, Modifier.fillMaxSize())
                    }
                    Slider(
                        value = state.overlayAlpha, onValueChange = { vm.setAlpha(it) },
                        modifier = Modifier.align(Alignment.BottomCenter).padding(horizontal = 24.dp, vertical = 90.dp),
                    )
                }

                // Shutter + flash + help + close; ONE task only, no face boxes (§S12).
                Box(
                    Modifier.align(Alignment.TopCenter).padding(8.dp).fillMaxWidth(),
                ) {
                    IconButton(onClick = { nav.popBackStack() }, modifier = Modifier.align(Alignment.CenterStart)) {
                        Icon(painterResource(R.drawable.ic_gas_close), stringResource(R.string.close), tint = Color.White)
                    }
                    IconButton(onClick = { vm.toggleFlash() }, modifier = Modifier.align(Alignment.CenterEnd)) {
                        Icon(painterResource(if (state.flash) R.drawable.ic_gas_flash else R.drawable.ic_gas_flash),
                            stringResource(R.string.camera_flash), tint = if (state.flash) Saffron else Color.White)
                    }
                }
                Text(
                    stringResource(R.string.camera_hint), color = Color.White, textAlign = TextAlign.Center,
                    modifier = Modifier.align(Alignment.TopCenter).padding(top = 64.dp, start = 32.dp, end = 32.dp),
                )
                Surface(
                    modifier = Modifier.align(Alignment.BottomCenter).padding(20.dp),
                    shape = androidx.compose.foundation.shape.CircleShape,
                    color = Color.White.copy(alpha = if (state.capturing) 0.5f else 1f),
                ) {
                    Box(
                        Modifier.size(68.dp).pointerInput(state.capturing) {
                            if (!state.capturing) detectTapGestures {
                                vm.imageCapture?.let { cap ->
                                    state.error?.let { vm.clearError() }
                                    val file = vm.captureFile()
                                    val opts = ImageCapture.OutputFileOptions.Builder(file).build()
                                    cap.takePicture(opts,
                                        ContextCompat.getMainExecutor(ctx),
                                        object : ImageCapture.OnImageSavedCallback {
                                            override fun onImageSaved(output: ImageCapture.OutputFileResults) {
                                                vm.onCaptured(file.absolutePath)
                                            }
                                            override fun onError(exc: ImageCaptureException) {
                                                vm.error(ctx.getString(R.string.camera_error))
                                            }
                                        })
                                }
                            }
                        },
                        contentAlignment = Alignment.Center,
                    ) { Icon(painterResource(R.drawable.ic_gas_camera), null, tint = Ink, modifier = Modifier.size(36.dp)) }
                }
                state.error?.let {
                    InlineError(it, onRetry = { vm.clearError() }, modifier = Modifier.align(Alignment.BottomCenter).padding(8.dp))
                }
            }
        }
    }
}

/* ============================================================== S13 === */

@HiltViewModel
class PhotoPreviewViewModel @Inject constructor(
    private val visits: VisitRepository,
    private val places: PlaceDao,
    private val memories: ir.gashtino.app.domain.repo.MemoryRepository,
    private val session: UserSession,
) : ViewModel() {
    data class Ui(val visit: VisitEntity? = null, val place: Place? = null, val note: String = "", val ready: Boolean = false)
    private val _ui = MutableStateFlow(Ui())
    val ui: StateFlow<Ui> = _ui.asStateFlow()

    fun load(uuid: String) = viewModelScope.launch {
        val v = visits.status(uuid) ?: return@launch
        _ui.value = Ui(v, places.byId(v.placeId)?.toDomain(), v.noteFa ?: "", true)
    }

    fun onNote(text: String) { _ui.value = _ui.value.copy(note = text) }

    /** Save draft + persist note, then hand to the local evaluation queue (S14). */
    fun submit(ctx: Context, onDone: (String) -> Unit) = viewModelScope.launch {
        val v = _ui.value.visit ?: return@launch
        val withNote = v.copy(noteFa = _ui.value.note.ifBlank { null }, syncState = "submitted")
        visits.upsertNote(withNote)
        SyncWorker.enqueue(ctx)
        onDone(v.uuid)
    }

    fun saveMemory(ctx: Context, sameAngleOf: String? = null) = viewModelScope.launch {
        val v = _ui.value.visit ?: return@launch
        v.photoPath?.let { memories.addPhotoMemory(session.userId.value, v.placeId, it, v.uuid, sameAngleOf) }
    }
}

@Composable
fun PhotoPreviewScreen(nav: NavHostController, visitUuid: String, vm: PhotoPreviewViewModel = hiltViewModel()) {
    val ctx = LocalContext.current
    val state by vm.ui.collectAsState()
    // The camera entry remains below this preview so a retake can reset its
    // one-shot navigation state before returning to it.
    val cameraVm = nav.previousBackStackEntry?.let { hiltViewModel<CameraViewModel>(it) }
    val cameraState = cameraVm?.ui?.collectAsState()
    LaunchedEffect(visitUuid) { vm.load(visitUuid) }
    Scaffold(topBar = { GashtinoTopBar(stringResource(R.string.photo_good), onBack = { nav.popBackStack() }) }) { p ->
        if (!state.ready || state.visit == null) { Loader(Modifier.padding(p)); return@Scaffold }
        Column(Modifier.padding(p).padding(16.dp).verticalScroll(rememberScrollState())) {
            UserPhoto(state.visit!!.photoPath, null, Modifier.fillMaxWidth().height(300.dp).padding(bottom = 12.dp))
            state.place?.let { Text(it.nameFa, style = MaterialTheme.typography.titleMedium) }
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = state.note, onValueChange = { vm.onNote(it) },
                modifier = Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.note_hint)) }, minLines = 2,
            )
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = {
                    cameraVm?.resetCapture()
                    nav.popBackStack()
                }) {
                    Icon(painterResource(R.drawable.ic_gas_camera_retake), null)
                    Spacer(Modifier.width(4.dp))
                    Text(stringResource(R.string.retake))
                }
                TextButton(onClick = { nav.navigate(Routes.voice(state.visit!!.placeId)) }) {
                    Icon(painterResource(R.drawable.ic_gas_microphone), null)
                    Spacer(Modifier.width(4.dp))
                    Text(stringResource(R.string.record_voice))
                }
            }
            // Compact evidence + privacy summary (S13).
            Text(stringResource(R.string.privacy_summary), style = MaterialTheme.typography.bodySmall, color = Muted)
            Spacer(Modifier.height(12.dp))
            PrimaryAction(stringResource(R.string.check_in_cta), {
                vm.submit(ctx) { _ ->
                    nav.navigate(Routes.UPLOAD_QUEUE) { popUpTo(Routes.HOME) }
                }
            }, Modifier.fillMaxWidth())
            Spacer(Modifier.height(6.dp))
            SecondaryAction(
                stringResource(R.string.save_photo_memory),
                { vm.saveMemory(ctx, cameraState?.value?.overlayMemoryId) },
                Modifier.fillMaxWidth(),
            )
        }
    }
}

/* ============================================================== S14 === */

@HiltViewModel
class UploadQueueViewModel @Inject constructor(
    private val visits: VisitDao,
    private val places: PlaceDao,
    private val repo: VisitRepository,
    private val session: UserSession,
) : ViewModel() {
    data class Item(val visit: VisitEntity, val titleFa: String?)
    data class Ui(val items: List<Item> = emptyList(), val ready: Boolean = false)
    private val _ui = MutableStateFlow(Ui())
    val ui: StateFlow<Ui> = _ui.asStateFlow()

    fun load(ctx: Context) = viewModelScope.launch {
        visits.forUserFlow(session.userId.value)
            .map { l ->
            // Resolve Persian place names for queue rows (raw ids never reach the UI:
            // unresolvable rows carry null and the screen shows a localized label).
            val names = l.map { it.placeId }.distinct().mapNotNull { pid -> places.byId(pid)?.nameFa?.let { pid to it } }.toMap()
            Ui(
                l.filter { it.syncState != "draft" || it.photoPath != null }
                    .sortedByDescending { it.capturedAt }
                    .map { Item(it, names[it.placeId]) },
                true,
            )
            }
            .collect { _ui.value = it }
    }

    fun retry(uuid: String, ctx: Context) = viewModelScope.launch {
        visits.setSyncState(uuid, "queued")
        runCatching { repo.retry(uuid) }
            .onFailure { visits.setSyncState(uuid, "retryable_error") }
        SyncWorker.enqueue(ctx)
    }

    fun cancel(uuid: String) = viewModelScope.launch { repo.cancel(uuid) }

}

@Composable
fun UploadQueueScreen(nav: NavHostController, vm: UploadQueueViewModel = hiltViewModel()) {
    val ctx = LocalContext.current
    val state by vm.ui.collectAsState()
    LaunchedEffect(Unit) { vm.load(ctx) }
    Scaffold(topBar = { GashtinoTopBar(stringResource(R.string.upload_screen), onBack = { nav.popBackStack() }) }) { p ->
        if (!state.ready) { Loader(Modifier.padding(p)); return@Scaffold }
        if (state.items.isEmpty()) {
            EmptyState(R.drawable.gas_empty_queue, stringResource(R.string.queue_empty_hint), modifier = Modifier.padding(p))
            return@Scaffold
        }
        LazyColumn(Modifier.padding(p).padding(horizontal = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(bottom = 24.dp)) {
            items(state.items, key = { it.visit.uuid }) { item ->
                val v = item.visit
                SyncQueueCard(
                    title = item.titleFa ?: stringResource(R.string.place_unavailable),
                    stageRes = when (v.decision) {
                        "approved" -> R.string.stage_approved
                        "needs_review" -> R.string.stage_needs_review
                        "rejected" -> R.string.stage_rejected
                        else -> when (v.syncState) {
                            "draft" -> R.string.stage_saved
                            "submitted" -> R.string.stage_pending_review
                            else -> R.string.stage_uploading
                        }
                    },
                    uploading = v.syncState == "uploading" || v.syncState == "queued",
                    onRetry = if (v.syncState == "retryable_error") ({ vm.retry(v.uuid, ctx) }) else null,
                    onCancel = if (v.syncState != "submitted") ({ vm.cancel(v.uuid) }) else null,
                )
                LaunchedEffect(v.decision) {
                    if (v.decision == "approved" || v.decision == "needs_review" || v.decision == "rejected") {
                        nav.context // keep screen; tapping card below routes
                    }
                }
                TextButton(
                    onClick = {
                        when (v.decision) {
                            "approved" -> nav.navigate(Routes.approved(v.uuid))
                            "needs_review", "rejected" -> nav.navigate(Routes.review(v.uuid))
                            else -> {}
                        }
                    },
                ) { Text(stringResource(R.string.view_visit_detail)) }
            }
        }
    }
}

/* ============================================================== S15 === */

@HiltViewModel
class ApprovedViewModel @Inject constructor(
    private val visits: VisitRepository,
    private val places: PlaceDao,
    private val passport: PassportRepository,
    private val session: UserSession,
) : ViewModel() {
    data class Ui(
        val visit: VisitEntity? = null,
        val place: Place? = null,
        val tierTitleKey: String? = null,
        val episodes: Int = 0,
        val xp: List<Pair<Int, Int>> = emptyList(), // (labelRes, amount)
    )
    private val _ui = MutableStateFlow(Ui())
    val ui: StateFlow<Ui> = _ui.asStateFlow()

    fun load(uuid: String) = viewModelScope.launch {
        val v = visits.status(uuid) ?: return@launch
        val p = places.byId(v.placeId)?.toDomain()
        val uid = session.userId.value
        val (tier, eps) = passport.tierFor(uid, v.placeId)
        val grant = passport.grantsOnce(uid).maxByOrNull { it.grantedAt }
        _ui.value = Ui(
            visit = v, place = p, tierTitleKey = tier?.titleKey, episodes = eps,
            xp = listOfNotNull(
                grant?.explorationXp?.takeIf { it > 0 }?.let { R.string.xp_kind_explore to it },
                grant?.loyaltyXp?.takeIf { it > 0 }?.let { R.string.xp_kind_loyal to it },
            ),
        )
    }
}

@Composable
fun ApprovedScreen(nav: NavHostController, visitUuid: String, vm: ApprovedViewModel = hiltViewModel()) {
    val state by vm.ui.collectAsState()
    var celebrated by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(visitUuid) { vm.load(visitUuid) }
    // Win juice: one haptic + stamp-thump when the approved view first appears.
    val winHaptic = ir.gashtino.app.ui.rememberWinHaptic()
    LaunchedEffect(state.visit?.decision) {
        if (state.visit?.decision == "approved" && !celebrated) {
            celebrated = true
            winHaptic()
        }
    }
    Scaffold(topBar = { GashtinoTopBar(state.place?.nameFa ?: "", onBack = { nav.popBackStack() }) }) { p ->
        if (state.visit?.decision != "approved") { Loader(Modifier.padding(p)); return@Scaffold }
        Column(
            Modifier.padding(p).padding(24.dp).verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(stringResource(R.string.approved_title), style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
            Spacer(Modifier.height(16.dp))
            StampTile(
                badgeRes = stampResFor(state.place),
                titleFa = state.place?.nameFa ?: "",
                dateFa = ir.gashtino.app.data.repo.persianOf(state.visit!!.receiptAt ?: state.visit!!.capturedAt)
                    .let { ir.gashtino.app.core.time.persianFormat(it) },
                // Stamp "pressed into paper": oversized+tilted → settles with spring overshoot.
                modifier = Modifier.width(170.dp).stampEntrance(visitUuid),
            )
            Spacer(Modifier.height(12.dp))
            state.tierTitleKey?.let { tier -> Text(ir.gashtino.app.ui.tierText(tier), style = MaterialTheme.typography.titleMedium) }
            // Next tier threshold from the award rule catalog, never a hardcoded literal.
            run {
                val nextEp = ir.gashtino.app.core.award.RepeatTiers.TIERS.map { it.episodes }
                    .firstOrNull { it > state.episodes } ?: state.episodes
                Fa(stringResource(R.string.progress_of, Persian.toPersianDigits(state.episodes.toLong()),
                    Persian.toPersianDigits(nextEp.toLong())),
                    style = MaterialTheme.typography.bodySmall, color = Muted)
            }
            state.xp.forEachIndexed { i, (labelRes, amount) ->
                Fa(
                    stringResource(R.string.reward_granted, ir.gashtino.app.ui.animatedPersianInt(amount), stringResource(labelRes)),
                    style = MaterialTheme.typography.bodyMedium, color = Success,
                    modifier = Modifier.riseIn(i),
                )
            }
            Spacer(Modifier.height(20.dp))
            PrimaryAction(stringResource(R.string.view_in_passport), { nav.navigate(Routes.PASSPORT) }, Modifier.fillMaxWidth())
            Spacer(Modifier.height(8.dp))
            SecondaryAction(stringResource(R.string.make_postcard), {
                state.place?.let { nav.navigate(Routes.postcard(it.id)) }
            }, Modifier.fillMaxWidth())
            // one concise post-visit question (F11/S33) — skippable
            if (state.place != null) {
                Spacer(Modifier.height(16.dp))
                ContributionPrompt(
                    question = stringResource(R.string.visitor_q1),
                    onAnswer = { ans -> nav.navigate(Routes.visitorUpdate(visitUuid)) },
                    onSkip = { nav.popBackStack() },
                )
            }
        }
    }
}

/* ============================================================== S16 === */

@HiltViewModel
class ReviewViewModel @Inject constructor(
    private val visits: VisitRepository,
    private val places: PlaceDao,
    private val audit: ir.gashtino.app.data.local.AuditDao,
    private val session: UserSession,
) : ViewModel() {
    data class Ui(
        val visit: VisitEntity? = null,
        val place: Place? = null,
        val reasons: List<String> = emptyList(),
        val history: List<String> = emptyList(),
        val appealState: String? = null,
    )
    private val _ui = MutableStateFlow(Ui())
    val ui: StateFlow<Ui> = _ui.asStateFlow()

    fun load(uuid: String) = viewModelScope.launch {
        val v = visits.status(uuid) ?: return@launch
        val p = places.byId(v.placeId)?.toDomain()
        _ui.value = Ui(
            visit = v, place = p,
            reasons = parseReasons(v.reasonKeys),
            history = audit.recent().filter { it.subjectId == uuid }.map {
                // Persian date + Tehran wall-clock time instead of raw epoch millis;
                // event type rendered via string res on the composable side.
                val t = java.time.ZonedDateTime.ofInstant(
                    java.time.Instant.ofEpochMilli(it.at), java.time.ZoneId.of("Asia/Tehran"),
                )
                val timeFa = Persian.toPersianDigits(t.hour.toLong()) +
                    ":" + Persian.toPersianDigits(t.minute.toLong()).padStart(2, '۰')
                "${it.type}|${ir.gashtino.app.core.time.persianFormat(ir.gashtino.app.data.repo.persianOf(it.at))} ${timeFa}"
            },
            appealState = v.appealState,
        )
    }

    fun appeal() = viewModelScope.launch {
        visits.appeal(_ui.value.visit!!.uuid, session.userId.value)
        load(_ui.value.visit!!.uuid)
    }
}

private fun parseReasons(json: String): List<String> = runCatching {
    org.json.JSONArray(json).let { a -> (0 until a.length()).map { a.getString(it) } }
}.getOrDefault(emptyList())

@Composable
fun ReviewScreen(nav: NavHostController, visitUuid: String, vm: ReviewViewModel = hiltViewModel()) {
    val state by vm.ui.collectAsState()
    LaunchedEffect(visitUuid) { vm.load(visitUuid) }
    Scaffold(topBar = { GashtinoTopBar(stringResource(R.string.review_title), onBack = { nav.popBackStack() }) }) { p ->
        val v = state.visit
        if (v == null) { Loader(Modifier.padding(p)); return@Scaffold }
        Column(Modifier.padding(p).padding(16.dp).verticalScroll(rememberScrollState())) {
            Text(stringResource(R.string.review_title), style = MaterialTheme.typography.headlineSmall)
            Spacer(Modifier.height(12.dp))
            ReviewReasonCard(state.reasons)
            Spacer(Modifier.height(12.dp))
            Text(stringResource(R.string.review_evidence_summary, state.place?.nameFa ?: stringResource(R.string.place_unavailable)),
                style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(4.dp))
            Fa(stringResource(R.string.accuracy_value, Persian.toPersianDigits(v.accuracyMeters.toLong())),
                style = MaterialTheme.typography.bodySmall, color = Muted)
            if (state.appealState == "submitted") {
                Spacer(Modifier.height(8.dp))
                StatusPill(stringResource(R.string.appeal_pending_state), Warning)
            }
            Spacer(Modifier.height(16.dp))
            if (v.decision != "approved") {
                PrimaryAction(stringResource(R.string.appeal), { vm.appeal() }, Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                SecondaryAction(stringResource(R.string.new_visit), {
                    state.place?.let { nav.navigate(Routes.permission(it.id)) }
                }, Modifier.fillMaxWidth())
            }
            if (state.history.isNotEmpty()) {
                Spacer(Modifier.height(16.dp))
                Text(stringResource(R.string.rejected_appeal_history), style = MaterialTheme.typography.titleSmall)
                state.history.forEach { row ->
                    val (type, whenFa) = row.split("|", limit = 2).let { it[0] to (it.getOrNull(1) ?: "") }
                    val labelRes = when (type) {
                        "visit_draft" -> R.string.audit_visit_draft
                        "visit_decision" -> R.string.audit_visit_decision
                        "appeal" -> R.string.audit_appeal
                        "visit_revoked" -> R.string.audit_visit_revoked
                        else -> R.string.audit_generic
                    }
                    val text = stringResource(labelRes) + " · $whenFa"
                    Fa(text, style = MaterialTheme.typography.bodySmall, color = Muted)
                }
            }
        }
    }
}
