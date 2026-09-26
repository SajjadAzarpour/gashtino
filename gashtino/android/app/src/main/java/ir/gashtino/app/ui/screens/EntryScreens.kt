package ir.gashtino.app.ui.screens

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavHostController
import dagger.hilt.android.lifecycle.HiltViewModel
import ir.gashtino.app.R
import ir.gashtino.app.domain.repo.AuthRepository
import ir.gashtino.app.ui.AppViewModel
import ir.gashtino.app.ui.components.*
import ir.gashtino.app.ui.nav.Routes
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/* ---------------------------------------------------------------- S02 */

@Composable
fun OnboardingScreen(nav: NavHostController) {
    val app: ir.gashtino.app.ui.AppViewModel = hiltViewModel()
    val pages = remember {
        listOf(
            Triple(R.drawable.gas_onboarding_discover, R.string.onb1_title, R.string.onb1_body),
            Triple(R.drawable.gas_onboarding_passport, R.string.onb2_title, R.string.onb2_body),
            Triple(R.drawable.gas_onboarding_memory, R.string.onb3_title, R.string.onb3_body),
        )
    }
    // RTL pager: reversed order so content flows right-to-left like the layout.
    val pager = rememberPagerState(pageCount = { pages.size })
    val scope = rememberCoroutineScope()
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface)) {
        Box(Modifier.weight(1f)) {
            HorizontalPager(state = pager, modifier = Modifier.fillMaxSize()) { i ->
                val (img, title, body) = pages[i]
                // Juice: current page art scales up / neighbors shrink (parallax).
                val offset = (pager.currentPage - i) + pager.currentPageOffsetFraction
                val pageScale = ir.gashtino.app.ui.parallaxScale(offset)
                Column(
                    Modifier.fillMaxSize().padding(28.dp)
                        .graphicsLayer {
                            scaleX = pageScale; scaleY = pageScale
                            alpha = 1f - kotlin.math.abs(offset).coerceIn(0f, 1f) * 0.35f
                        },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Image(painterResource(img), null, Modifier.size(240.dp))
                    Spacer(Modifier.height(24.dp))
                    Text(stringResource(title), style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center,
                        fontWeight = FontWeight.ExtraBold)
                    Spacer(Modifier.height(10.dp))
                    Text(stringResource(body), style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
                }
            }
            TextButton(
                onClick = { app.markOnboarded(); nav.navigate(Routes.HOME) { popUpTo(Routes.ONBOARDING) { inclusive = true } } },
                modifier = Modifier.align(Alignment.TopEnd).padding(8.dp),
            ) { Text(stringResource(R.string.onb_skip)) }
        }
        Row(
            Modifier.fillMaxWidth().padding(24.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                repeat(pages.size) { idx ->
                    val selected = pager.currentPage == idx
                    // Juice: dot size animates between pages (tween; motion kit respects reduced).
                    val size by animateDpAsState(
                        if (selected) 12.dp else 7.dp,
                        animationSpec = if (ir.gashtino.app.ui.LocalReducedMotion.current)
                            androidx.compose.animation.core.snap() else androidx.compose.animation.core.spring(dampingRatio = 0.5f),
                        label = "dot",
                    )
                    Box(
                        Modifier.size(size).clip(CircleShape)
                            .background(if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline),
                    )
                }
            }
            Spacer(Modifier.weight(1f))
            if (pager.currentPage < pages.lastIndex) {
                PrimaryAction(stringResource(R.string.onb_next), { scope.launch { pager.animateScrollToPage(pager.currentPage + 1) } })
            } else {
                PrimaryAction(stringResource(R.string.onb_start), {
                    app.markOnboarded(); nav.navigate(Routes.SIGN_IN) { popUpTo(Routes.ONBOARDING) { inclusive = true } }
                }, modifier = Modifier.width(150.dp))
            }
        }
    }
}

/* ---------------------------------------------------------------- S03 */

@HiltViewModel
class SignInViewModel @Inject constructor(
    private val auth: AuthRepository,
    private val session: ir.gashtino.app.domain.repo.UserSession,
) : ViewModel() {
    sealed interface Ui
    data class Idle(val name: String) : Ui
    data class SignedIn(val userId: String) : Ui

    private val _ui = MutableStateFlow<Ui>(Idle(""))
    val ui: StateFlow<Ui> = _ui

    fun onName(v: String) {
        _ui.value = Idle(v.take(40))
    }

    fun continueOffline() {
        val name = (_ui.value as? Idle)?.name.orEmpty()
        viewModelScope.launch {
            val id = auth.continueOffline(name)
            session.refreshIdentityNow()
            _ui.value = SignedIn(id)
        }
    }

    fun stayGuest(nav: NavHostController) {
        viewModelScope.launch {
            nav.navigate(Routes.HOME) { popUpTo(Routes.SIGN_IN) { inclusive = true } }
        }
    }
}

@Composable
fun SignInScreen(nav: NavHostController, vm: SignInViewModel = hiltViewModel()) {
    val ui by vm.ui.collectAsState()
    Scaffold(topBar = { GashtinoTopBar(stringResource(R.string.sign_in_title), onBack = { nav.popBackStack() }) }) { p ->
        Column(
            Modifier.padding(p).fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
        ) {
            when (val s = ui) {
                is SignInViewModel.Idle -> SignInForm(s.name, vm)
                is SignInViewModel.SignedIn -> {
                    LaunchedEffect(s.userId) {
                        nav.navigate(Routes.HOME) { popUpTo(Routes.SIGN_IN) { inclusive = true } }
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            if (ui !is SignInViewModel.SignedIn) {
                TextButton(onClick = { vm.stayGuest(nav) }, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.stay_guest))
                }
            }
        }
    }
}

@Composable
private fun SignInForm(name: String, vm: SignInViewModel) {
    var text by remember(name) { mutableStateOf(name) }
    Column {
        Text(stringResource(R.string.sign_in_body), style = MaterialTheme.typography.bodyMedium)
        Spacer(Modifier.height(24.dp))
        OutlinedTextField(
            value = text,
            onValueChange = { text = it; vm.onName(it) },
            label = { Text(stringResource(R.string.display_name_label)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(16.dp))
        PrimaryAction(stringResource(R.string.continue_offline), { vm.continueOffline() }, Modifier.fillMaxWidth())
    }
}
