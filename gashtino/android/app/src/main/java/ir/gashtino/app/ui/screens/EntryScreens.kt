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
import ir.gashtino.app.core.persian.Persian
import ir.gashtino.app.domain.repo.AuthRepository
import ir.gashtino.app.ui.AppViewModel
import ir.gashtino.app.ui.theme.Muted
import ir.gashtino.app.ui.components.*
import ir.gashtino.app.ui.nav.Routes
import kotlinx.coroutines.delay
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
    data class Idle(val phone: String) : Ui
    data class OtpSent(val phone: String, val secondsLeft: Int) : Ui
    data class RateLimited(val phone: String) : Ui
    data class CodeError(val phone: String) : Ui
    data class SignedIn(val userId: String) : Ui
    data class InvalidNumber(val phone: String) : Ui

    private val _ui = MutableStateFlow<Ui>(Idle(""))
    val ui: StateFlow<Ui> = _ui

    fun onPhone(v: String) {
        val cleaned = Persian.normalizeDigits(v).filter { it.isDigit() || it == '+' }
        _ui.value = Idle(cleaned)
    }

    fun requestOtp() {
        val phone = (_ui.value as? Idle)?.phone ?: return
        viewModelScope.launch {
            when (auth.requestOtp(phone)) {
                AuthRepository.OtpOutcome.SENT_DEV -> startResend(phone, 60)
                AuthRepository.OtpOutcome.RATE_LIMITED -> _ui.value = RateLimited(phone)
                AuthRepository.OtpOutcome.INVALID_NUMBER -> _ui.value = InvalidNumber(phone)
            }
        }
    }

    private fun startResend(phone: String, secs: Int) {
        _ui.value = OtpSent(phone, secs)
        viewModelScope.launch {
            var s = secs
            while (s > 0) {
                delay(1000); s--
                _ui.value = OtpSent(phone, s)
            }
        }
    }

    fun verify(code: String) {
        viewModelScope.launch {
            if (auth.verifyOtp(Persian.normalizeDigits(code))) {
                session.refreshIdentity() // all screen VMs must observe the signed-in id
                _ui.value = SignedIn(session.userId.value)
            } else {
                (_ui.value as? OtpSent)?.let { _ui.value = CodeError(it.phone) }
            }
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
                is SignInViewModel.Idle -> SignInForm(s.phone, vm)
                is SignInViewModel.InvalidNumber -> {
                    SignInForm(s.phone, vm)
                    InlineError(stringResource(R.string.invalid_phone), onRetry = { })
                }
                is SignInViewModel.OtpSent -> {
                    OtpForm(s.phone, s.secondsLeft, vm)
                    Text(stringResource(R.string.dev_otp_note), style = MaterialTheme.typography.bodySmall, color = Muted,
                        modifier = Modifier.padding(top = 16.dp))
                }
                is SignInViewModel.RateLimited -> {
                    SignInForm(s.phone, vm)
                    Spacer(Modifier.height(8.dp))
                    InlineError(stringResource(R.string.otp_rate_limited), onRetry = {})
                }
                is SignInViewModel.CodeError -> {
                    OtpForm(s.phone, 0, vm)
                    Spacer(Modifier.height(8.dp))
                    InlineError(stringResource(R.string.otp_invalid), onRetry = {})
                }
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
private fun SignInForm(phone: String, vm: SignInViewModel) {
    var text by remember(phone) { mutableStateOf(phone) }
    Column {
        Text(stringResource(R.string.sign_in_body), style = MaterialTheme.typography.bodyMedium)
        Spacer(Modifier.height(24.dp))
        OutlinedTextField(
            value = text,
            onValueChange = { vm.onPhone(it) },
            label = { Text(stringResource(R.string.phone_label)) },
            singleLine = true,
            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Phone),
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(16.dp))
        PrimaryAction(stringResource(R.string.get_code), { vm.requestOtp() }, Modifier.fillMaxWidth())
    }
}

@Composable
private fun OtpForm(phone: String, secondsLeft: Int, vm: SignInViewModel) {
    var code by remember { mutableStateOf("") }
    Column {
        Fa(stringResource(R.string.otp_sent_to, phone), style = MaterialTheme.typography.bodyMedium)
        Spacer(Modifier.height(16.dp))
        OutlinedTextField(
            value = code,
            onValueChange = { if (it.length <= 4) { vm.verify(it); code = it } },
            label = { Text(stringResource(R.string.otp_title)) },
            singleLine = true,
            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.NumberPassword),
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(8.dp))
        TextButton(
            onClick = { vm.requestOtp() },
            enabled = secondsLeft == 0,
        ) {
            Text(if (secondsLeft > 0) stringResource(R.string.otp_resend, Persian.toPersianDigits(secondsLeft.toLong()))
            else stringResource(R.string.otp_resend, "۰"))
        }
    }
}
