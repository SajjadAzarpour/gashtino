package ir.gashtino.app.ui.nav

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import ir.gashtino.app.ui.screens.*

/** Route constants — every deep-linkable destination from UI/UX spec §3. */
object Routes {
    const val SPLASH_GATE = "gate"
    const val ONBOARDING = "onboarding"
    const val SIGN_IN = "sign_in"
    const val HOME = "home"
    const val DISCOVER = "discover"
    const val SEARCH = "search?query={query}"
    const val PROVINCES = "provinces"
    const val DESTINATION = "destination/{placeId}"
    const val SAVED = "saved"
    const val PERMISSION_PRIMER = "permission_primer/{placeId}"
    const val CHECKIN_READY = "checkin/{placeId}"
    const val CAMERA = "camera/{placeId}?overlayOf={memoryId}&sim={sim}"
    const val PHOTO_PREVIEW = "preview/{visitUuid}"
    const val UPLOAD_QUEUE = "upload_queue"
    const val APPROVED = "approved/{visitUuid}"
    const val REVIEW = "review/{visitUuid}"
    const val PASSPORT = "passport"
    const val PERSONAL_MAP = "personal_map"
    const val PROVINCE_PASSPORT = "province_passport/{provinceId}"
    const val DEST_CARD = "dest_card/{placeId}"
    const val ACHIEVEMENTS = "achievements"
    const val ACHIEVEMENT_DETAIL = "achievement/{ruleId}/{placeId}"
    const val MISSIONS = "missions"
    const val MISSION_DETAIL = "mission/{missionId}"
    const val TRIP_PLANNER = "trip_planner"
    const val GROUP_MISSION = "group/{groupId}"
    const val TRIPS = "trips"
    const val TRIP_DETAIL = "trip/{tripId}"
    const val MEMORIES = "memories"
    const val VOICE_MEMORY = "voice/{placeId}"
    const val SAME_ANGLE = "same_angle/{placeId}/{memoryId}"
    const val CAPSULE = "capsule"
    const val POSTCARD = "postcard/{placeId}"
    const val REWARDS = "rewards"
    const val VISITOR_UPDATE = "visitor_update/{visitUuid}"
    const val SUGGEST_PLACE = "suggest_place"
    const val LOCAL_REVIEW_QUEUE = "local_review_queue"
    const val PROFILE = "profile"
    const val SETTINGS = "settings"
    const val ACCOUNT_DELETE = "account_delete"

    fun destination(id: String) = "destination/$id"
    fun checkin(id: String) = "checkin/$id"
    fun permission(id: String) = "permission_primer/$id"
    fun camera(id: String, memoryId: String? = null, simulated: Boolean = false) =
        "camera/$id?overlayOf=${memoryId ?: "none"}&sim=${if (simulated) 1 else 0}"
    fun preview(v: String) = "preview/$v"
    fun approved(v: String) = "approved/$v"
    fun review(v: String) = "review/$v"
    fun search(q: String) = "search?query=${java.net.URLEncoder.encode(q, "UTF-8")}"
    fun destCard(id: String) = "dest_card/$id"
    fun provincePassport(id: String) = "province_passport/$id"
    fun achievement(id: String, place: String?) = "achievement/$id/${place ?: "none"}"
    fun mission(id: String) = "mission/$id"
    fun group(id: String) = "group/$id"
    fun trip(id: String) = "trip/$id"
    fun voice(place: String) = "voice/$place"
    fun sameAngle(place: String, memory: String) = "same_angle/$place/$memory"
    fun postcard(id: String) = "postcard/$id"
    fun visitorUpdate(v: String) = "visitor_update/$v"
}

@Composable
fun GashtinoNavHost(
    modifier: Modifier = Modifier,
    nav: NavHostController = rememberNavController(),
    startAtHome: Boolean,
) {
    // Juice pass: screens fade + slide gently in RTL flow; reduced-motion disables all.
    val reduced = ir.gashtino.app.ui.LocalReducedMotion.current
    NavHost(
        navController = nav,
        startDestination = if (startAtHome) Routes.HOME else Routes.ONBOARDING,
        modifier = modifier,
        enterTransition = {
            if (reduced) androidx.compose.animation.EnterTransition.None else {
                androidx.compose.animation.fadeIn(animationSpec = androidx.compose.animation.core.tween(220)) +
                    androidx.compose.animation.slideInHorizontally(
                        animationSpec = androidx.compose.animation.core.tween(280, easing = androidx.compose.animation.core.CubicBezierEasing(0.2f, 0f, 0f, 1f)),
                        // RTL: forward pushes read as content moving leftward.
                        initialOffsetX = { -it / 16 },
                    )
            }
        },
        exitTransition = {
            if (reduced) androidx.compose.animation.ExitTransition.None else {
                androidx.compose.animation.fadeOut(animationSpec = androidx.compose.animation.core.tween(140))
            }
        },
        popEnterTransition = {
            if (reduced) androidx.compose.animation.EnterTransition.None else {
                androidx.compose.animation.fadeIn(animationSpec = androidx.compose.animation.core.tween(200))
            }
        },
        popExitTransition = {
            if (reduced) androidx.compose.animation.ExitTransition.None else {
                androidx.compose.animation.fadeOut(animationSpec = androidx.compose.animation.core.tween(140)) +
                    androidx.compose.animation.slideOutHorizontally(
                        animationSpec = androidx.compose.animation.core.tween(240, easing = androidx.compose.animation.core.CubicBezierEasing(0.2f, 0f, 0f, 1f)),
                        // Mirror of the push (RTL): the popped screen leaves to the right.
                        targetOffsetX = { it / 16 },
                    )
            }
        },
    ) {
        composable(Routes.ONBOARDING) { OnboardingScreen(nav) }
        composable(Routes.SIGN_IN) { SignInScreen(nav) }
        composable(Routes.HOME) { HomeScreen(nav) }
        composable(Routes.DISCOVER) { DiscoverScreen(nav) }
        composable(
            Routes.SEARCH,
            arguments = listOf(navArgument("query") { defaultValue = "" }),
        ) { entry -> SearchResultsScreen(nav, entry.arguments?.getString("query").orEmpty()) }
        composable(Routes.PROVINCES) { ProvinceBrowserScreen(nav) }
        composable(
            Routes.DESTINATION,
            arguments = listOf(navArgument("placeId") {}),
        ) { entry -> DestinationScreen(nav, entry.arguments!!.getString("placeId")!!) }
        composable(Routes.SAVED) { SavedScreen(nav) }
        composable(
            Routes.PERMISSION_PRIMER,
            arguments = listOf(navArgument("placeId") {}),
        ) { entry -> PermissionPrimerScreen(nav, entry.arguments!!.getString("placeId")!!) }
        composable(
            Routes.CHECKIN_READY,
            arguments = listOf(navArgument("placeId") {}),
        ) { entry -> CheckInReadyScreen(nav, entry.arguments!!.getString("placeId")!!) }
        composable(
            Routes.CAMERA,
            arguments = listOf(
                navArgument("placeId") {},
                navArgument("overlayOf") { defaultValue = "none" },
                navArgument("sim") { defaultValue = "0" },
            ),
        ) { entry ->
            CameraScreen(
                nav,
                entry.arguments!!.getString("placeId")!!,
                entry.arguments?.getString("overlayOf"),
                simulated = entry.arguments?.getString("sim") == "1",
            )
        }
        composable(
            Routes.PHOTO_PREVIEW,
            arguments = listOf(navArgument("visitUuid") {}),
        ) { entry -> PhotoPreviewScreen(nav, entry.arguments!!.getString("visitUuid")!!) }
        composable(Routes.UPLOAD_QUEUE) { UploadQueueScreen(nav) }
        composable(
            Routes.APPROVED,
            arguments = listOf(navArgument("visitUuid") {}),
        ) { entry -> ApprovedScreen(nav, entry.arguments!!.getString("visitUuid")!!) }
        composable(
            Routes.REVIEW,
            arguments = listOf(navArgument("visitUuid") {}),
        ) { entry -> ReviewScreen(nav, entry.arguments!!.getString("visitUuid")!!) }
        composable(Routes.PASSPORT) { PassportScreen(nav) }
        composable(Routes.PERSONAL_MAP) { PersonalMapScreen(nav) }
        composable(
            Routes.PROVINCE_PASSPORT,
            arguments = listOf(navArgument("provinceId") {}),
        ) { entry -> ProvincePassportScreen(nav, entry.arguments!!.getString("provinceId")!!) }
        composable(
            Routes.DEST_CARD,
            arguments = listOf(navArgument("placeId") {}),
        ) { entry -> DestinationCardScreen(nav, entry.arguments!!.getString("placeId")!!) }
        composable(Routes.ACHIEVEMENTS) { AchievementsScreen(nav) }
        composable(
            Routes.ACHIEVEMENT_DETAIL,
            arguments = listOf(navArgument("ruleId") {}, navArgument("placeId") { defaultValue = "none" }),
        ) { entry -> AchievementDetailScreen(nav, entry.arguments!!.getString("ruleId")!!, entry.arguments?.getString("placeId")) }
        composable(Routes.MISSIONS) { MissionsScreen(nav) }
        composable(
            Routes.MISSION_DETAIL,
            arguments = listOf(navArgument("missionId") {}),
        ) { entry -> MissionDetailScreen(nav, entry.arguments!!.getString("missionId")!!) }
        composable(Routes.TRIP_PLANNER) { TripPlannerScreen(nav) }
        composable(
            Routes.GROUP_MISSION,
            arguments = listOf(navArgument("groupId") {}),
        ) { entry -> GroupMissionScreen(nav, entry.arguments!!.getString("groupId")!!) }
        composable(Routes.TRIPS) { TripsScreen(nav) }
        composable(
            Routes.TRIP_DETAIL,
            arguments = listOf(navArgument("tripId") {}),
        ) { entry -> TripDetailScreen(nav, entry.arguments!!.getString("tripId")!!) }
        composable(Routes.MEMORIES) { MemoriesScreen(nav) }
        composable(
            Routes.VOICE_MEMORY,
            arguments = listOf(navArgument("placeId") {}),
        ) { entry -> VoiceMemoryScreen(nav, entry.arguments!!.getString("placeId")!!) }
        composable(
            Routes.SAME_ANGLE,
            arguments = listOf(navArgument("placeId") {}, navArgument("memoryId") {}),
        ) { entry -> SameAngleScreen(nav, entry.arguments!!.getString("placeId")!!, entry.arguments!!.getString("memoryId")!!) }
        composable(Routes.CAPSULE) { CapsuleScreen(nav) }
        composable(
            Routes.POSTCARD,
            arguments = listOf(navArgument("placeId") {}),
        ) { entry -> PostcardScreen(nav, entry.arguments!!.getString("placeId")!!) }
        composable(Routes.REWARDS) { RewardsScreen(nav) }
        composable(
            Routes.VISITOR_UPDATE,
            arguments = listOf(navArgument("visitUuid") {}),
        ) { entry -> VisitorUpdateScreen(nav, entry.arguments!!.getString("visitUuid")!!) }
        composable(Routes.SUGGEST_PLACE) { SuggestPlaceScreen(nav) }
        composable(Routes.LOCAL_REVIEW_QUEUE) { ContributionReviewScreen(nav) }
        composable(Routes.PROFILE) { ProfileScreen(nav) }
        composable(Routes.SETTINGS) { SettingsScreen(nav) }
        composable(Routes.ACCOUNT_DELETE) { AccountDeleteScreen(nav) }
    }
}
