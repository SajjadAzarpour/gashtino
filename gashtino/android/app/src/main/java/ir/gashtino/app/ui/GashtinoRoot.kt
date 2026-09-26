package ir.gashtino.app.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavHostController
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import dagger.hilt.android.lifecycle.HiltViewModel
import ir.gashtino.app.R
import ir.gashtino.app.data.local.SettingsDao
import ir.gashtino.app.data.local.SettingsEntity
import ir.gashtino.app.data.local.VisitDao
import ir.gashtino.app.domain.repo.AuthRepository
import ir.gashtino.app.ui.components.Loader
import ir.gashtino.app.ui.nav.GashtinoNavHost
import ir.gashtino.app.ui.nav.Routes
import ir.gashtino.app.ui.theme.*
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * App-level state: local identity, onboarding flag, starting city, pending-evaluation badge.
 * The UI is forced RTL (Persian-first product) regardless of OS locale (R01).
 */
@HiltViewModel
class AppViewModel @Inject constructor(
    private val auth: AuthRepository,
    private val settings: SettingsDao,
    visits: VisitDao,
) : ViewModel() {

    val userId: StateFlow<String> = kotlinx.coroutines.flow.flow {
        emit(auth.ensureLocalUser())
    }.stateIn(viewModelScope, SharingStarted.Eagerly, "local_guest")

    val onboardingDone: StateFlow<Boolean> = kotlinx.coroutines.flow.flow {
        emit(settings.get(KEY_ONBOARDED) == "1")
    }.stateIn(viewModelScope, SharingStarted.Eagerly, false)

    // The NavHost start destination is decided once from real loaded state, so a new
    // user always sees onboarding (default false until the DB answers, never "true").
    val ready: StateFlow<Boolean> = kotlinx.coroutines.flow.combine(userId, onboardingDone) { _, _ -> true }
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    val pendingCount: StateFlow<Int> = visits.pendingSyncCountFlow()
        .stateIn(viewModelScope, SharingStarted.Eagerly, 0)

    // «کاهش انیمیشن» setting reacts live: Motion kit reads it via LocalReducedMotion.
    val reducedMotion: StateFlow<Boolean> =
        settings.valueFlow(ir.gashtino.app.ui.screens.SettingsViewModel.KEY_REDUCE_MOTION)
            .map { it == "1" }
            .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    val startingCity: StateFlow<String?> = kotlinx.coroutines.flow.flow {
        emit(settings.get(KEY_CITY))
    }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private val onboardingOverride = MutableStateFlow<Boolean?>(null)

    fun markOnboarded() = viewModelScope.launch {
        settings.put(SettingsEntity(KEY_ONBOARDED, "1"))
        onboardingOverride.value = true
    }

    val onboardedNow: StateFlow<Boolean> = kotlinx.coroutines.flow.combine(onboardingDone, onboardingOverride) { done, override ->
        override ?: done
    }.stateIn(viewModelScope, SharingStarted.Eagerly, false)

    fun setStartingCity(id: String) = viewModelScope.launch {
        settings.put(SettingsEntity(KEY_CITY, id))
    }

    companion object {
        const val KEY_ONBOARDED = "ui.onboarded"
        const val KEY_CITY = "ui.starting_city"
    }
}

private val TOP_LEVEL_ROUTES = listOf(Routes.HOME, Routes.DISCOVER, Routes.PASSPORT, Routes.PROFILE)

@Composable
fun GashtinoRoot() {
    val app: AppViewModel = hiltViewModel()
    val ready by app.ready.collectAsState()
    val onboarded by app.onboardedNow.collectAsState()
    val reduced by app.reducedMotion.collectAsState()
    if (!ready) {
        CompositionLocalProvider(LocalReducedMotion provides reduced) {
            GashtinoTheme { Loader() }
        }
        return
    }
    val nav = rememberNavController()
    val backStack by nav.currentBackStackEntryAsState()
    val route = backStack?.destination?.route
    val topLevel = TOP_LEVEL_ROUTES.any { route != null && route.startsWith(it) }

    // Persian-first: whole app is RTL (R01). SchematicMap opts back to LTR for artwork.
    // LocalReducedMotion gates the whole Motion kit from the accessibility setting.
    CompositionLocalProvider(
        LocalLayoutDirection provides LayoutDirection.Rtl,
        LocalReducedMotion provides reduced,
    ) {
        GashtinoTheme {
            Scaffold(
                bottomBar = {
                    if (topLevel) GashtinoBottomNav(
                        nav = nav,
                        currentRoute = route,
                        pendingCount = app.pendingCount.collectAsState().value,
                    )
                },
            ) { padding ->
                Box(Modifier.padding(padding)) {
                    GashtinoNavHost(nav = nav, startAtHome = onboarded, modifier = Modifier.fillMaxSize())
                }
            }
        }
    }
}

@Composable
fun GashtinoBottomNav(nav: NavHostController, currentRoute: String?, pendingCount: Int) {
    NavigationBar(
        containerColor = MaterialTheme.colorScheme.surface,
        tonalElevation = 0.dp,
    ) {
        NavigationBarItem(
            selected = currentRoute?.startsWith(Routes.HOME) == true,
            onClick = { nav.navigate(Routes.HOME) { launchSingleTop = true; restoreState = true } },
            icon = { Icon(painterResource(R.drawable.ic_gas_home), stringResource(R.string.nav_home)) },
            label = { Text(stringResource(R.string.nav_home)) },
            colors = NavigationBarItemDefaults.colors(
                selectedIconColor = Teal,
                selectedTextColor = Teal,
                indicatorColor = Teal.copy(alpha = 0.13f),
                unselectedIconColor = Muted,
                unselectedTextColor = Muted,
            ),
        )
        NavigationBarItem(
            selected = currentRoute?.startsWith(Routes.DISCOVER) == true ||
                currentRoute?.startsWith(Routes.SEARCH) == true ||
                currentRoute?.startsWith(Routes.PROVINCES) == true,
            onClick = { nav.navigate(Routes.DISCOVER) { launchSingleTop = true; restoreState = true } },
            icon = { Icon(painterResource(R.drawable.ic_gas_discover), stringResource(R.string.nav_discover)) },
            label = { Text(stringResource(R.string.nav_discover)) },
            colors = NavigationBarItemDefaults.colors(
                selectedIconColor = Teal,
                selectedTextColor = Teal,
                indicatorColor = Teal.copy(alpha = 0.13f),
                unselectedIconColor = Muted,
                unselectedTextColor = Muted,
            ),
        )
        NavigationBarItem(
            // Central contextual action: opens place selection when no destination active
            selected = false,
            onClick = { nav.navigate(Routes.DISCOVER) { launchSingleTop = true } },
            icon = {
                Box(contentAlignment = Alignment.Center) {
                    Surface(
                        modifier = Modifier.size(48.dp),
                        shape = CircleShape,
                        color = Teal,
                        shadowElevation = 4.dp,
                    ) {
                        Icon(
                            painterResource(R.drawable.ic_gas_add),
                            stringResource(R.string.nav_check_in),
                            tint = Color.White,
                            modifier = Modifier.padding(12.dp),
                        )
                    }
                    if (pendingCount > 0) {
                        Badge(
                            modifier = Modifier.align(Alignment.TopEnd),
                            containerColor = MaterialTheme.colorScheme.error,
                        ) { Text(ir.gashtino.app.core.persian.Persian.toPersianDigits(pendingCount.coerceAtMost(99).toLong()), color = MaterialTheme.colorScheme.onError) }
                    }
                }
            },
            label = { Text(stringResource(R.string.nav_check_in)) },
            colors = NavigationBarItemDefaults.colors(
                selectedIconColor = Teal,
                selectedTextColor = Teal,
                indicatorColor = Color.Transparent,
                unselectedIconColor = Teal,
                unselectedTextColor = Muted,
            ),
        )
        NavigationBarItem(
            selected = currentRoute?.startsWith(Routes.PASSPORT) == true,
            onClick = { nav.navigate(Routes.PASSPORT) { launchSingleTop = true; restoreState = true } },
            icon = { Icon(painterResource(R.drawable.ic_gas_passport), stringResource(R.string.nav_passport)) },
            label = { Text(stringResource(R.string.nav_passport)) },
            colors = NavigationBarItemDefaults.colors(
                selectedIconColor = Teal,
                selectedTextColor = Teal,
                indicatorColor = Teal.copy(alpha = 0.13f),
                unselectedIconColor = Muted,
                unselectedTextColor = Muted,
            ),
        )
        NavigationBarItem(
            selected = currentRoute?.startsWith(Routes.PROFILE) == true,
            onClick = { nav.navigate(Routes.PROFILE) { launchSingleTop = true; restoreState = true } },
            icon = { Icon(painterResource(R.drawable.ic_gas_profile), stringResource(R.string.nav_me)) },
            label = { Text(stringResource(R.string.nav_me)) },
            colors = NavigationBarItemDefaults.colors(
                selectedIconColor = Teal,
                selectedTextColor = Teal,
                indicatorColor = Teal.copy(alpha = 0.13f),
                unselectedIconColor = Muted,
                unselectedTextColor = Muted,
            ),
        )
    }
}
