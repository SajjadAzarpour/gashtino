package ir.gashtino.app.domain.repo

import ir.gashtino.app.data.local.SettingsDao
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Singleton session state shared by screen ViewModels (user id, starting city).
 * ViewModels may not inject an @HiltViewModel, so this plain @Singleton holds the
 * process-scoped identity instead. Guest identity is a stable local UUID; favorites
 * and drafts are keyed by it and carry into the account on first sign-in (R16, §4).
 */
@Singleton
class UserSession @Inject constructor(
    private val auth: AuthRepository,
    private val settings: SettingsDao,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _userId = MutableStateFlow("local_guest")
    val userId: StateFlow<String> = _userId.asStateFlow()

    private val _startingCity = MutableStateFlow<String?>(null)
    val startingCity: StateFlow<String?> = _startingCity.asStateFlow()

    init {
        scope.launch {
            _userId.value = auth.currentUserId() ?: auth.ensureLocalUser()
            _startingCity.value = settings.get(KEY_CITY)
        }
    }

    /** Call after sign-in/logout so screen VMs observe the new identity. */
    fun refreshIdentity() = scope.launch { refreshIdentityNow() }

    /** Suspending variant: callers that must read the new id immediately use this. */
    suspend fun refreshIdentityNow() {
        _userId.value = auth.currentUserId() ?: auth.ensureLocalUser()
    }

    fun setStartingCity(id: String) {
        _startingCity.value = id
        scope.launch { settings.put(ir.gashtino.app.data.local.SettingsEntity(KEY_CITY, id)) }
    }

    companion object {
        const val KEY_CITY = "ui.starting_city"
    }
}
