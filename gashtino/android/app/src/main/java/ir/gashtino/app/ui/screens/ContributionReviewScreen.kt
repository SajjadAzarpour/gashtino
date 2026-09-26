package ir.gashtino.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavHostController
import dagger.hilt.android.lifecycle.HiltViewModel
import ir.gashtino.app.R
import ir.gashtino.app.core.time.persianFormat
import ir.gashtino.app.data.local.ContributionEntity
import ir.gashtino.app.data.local.GeographyDao
import ir.gashtino.app.data.repo.persianOf
import ir.gashtino.app.domain.repo.ContributionRepository
import ir.gashtino.app.domain.repo.PlaceRepository
import ir.gashtino.app.ui.components.EmptyState
import ir.gashtino.app.ui.components.Fa
import ir.gashtino.app.ui.components.GashtinoTopBar
import ir.gashtino.app.ui.components.InlineError
import ir.gashtino.app.ui.components.Loader
import ir.gashtino.app.ui.components.PrimaryAction
import ir.gashtino.app.ui.components.SecondaryAction
import ir.gashtino.app.ui.theme.Muted
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.json.JSONObject
import javax.inject.Inject

data class ReviewRow(
    val contribution: ContributionEntity,
    val title: String,
    val placeName: String?,
    val categoryId: String?,
    val provinceName: String?,
    val countyName: String?,
    val question: String?,
    val answer: String?,
    val dateFa: String,
)

@HiltViewModel
class ContributionReviewViewModel @Inject constructor(
    private val contributions: ContributionRepository,
    private val geography: GeographyDao,
    private val places: PlaceRepository,
) : ViewModel() {
    data class Ui(val ready: Boolean = false, val rows: List<ReviewRow> = emptyList(), val error: Boolean = false)

    private val _ui = MutableStateFlow(Ui())
    val ui: StateFlow<Ui> = _ui.asStateFlow()

    fun load() = viewModelScope.launch {
        runCatching {
            contributions.pendingReview().map { item ->
                val payload = runCatching { JSONObject(item.payload) }.getOrElse { JSONObject() }
                val suggestion = item.type == "place_suggestion"
                val place = item.targetPlaceId?.let { places.place(it) }
                val province = payload.optString("prov").takeIf { it.isNotBlank() }?.let { geography.byId(it)?.nameFa }
                val county = payload.optString("county").takeIf { it.isNotBlank() }?.let { geography.byId(it)?.nameFa }
                ReviewRow(
                    contribution = item,
                    title = if (suggestion) payload.optString("name") else place?.nameFa.orEmpty(),
                    placeName = place?.nameFa,
                    categoryId = payload.optString("cat").takeIf { suggestion && it.isNotBlank() },
                    provinceName = province,
                    countyName = county,
                    question = payload.optString("q").takeIf { !suggestion && it.isNotBlank() },
                    answer = payload.optString("a").takeIf { !suggestion && it.isNotBlank() },
                    dateFa = persianFormat(persianOf(item.createdAt)),
                )
            }
        }.onSuccess { rows -> _ui.value = Ui(ready = true, rows = rows) }
            .onFailure { _ui.value = Ui(ready = true, error = true) }
    }

    fun resolve(id: String, accepted: Boolean) = viewModelScope.launch {
        contributions.resolveReview(id, accepted)
        load()
    }
}

@Composable
fun ContributionReviewScreen(
    nav: NavHostController,
    vm: ContributionReviewViewModel = hiltViewModel(),
) {
    val state by vm.ui.collectAsState()
    var pendingDecision by remember { mutableStateOf<Pair<String, Boolean>?>(null) }
    LaunchedEffect(Unit) { vm.load() }

    Scaffold(topBar = { GashtinoTopBar(stringResource(R.string.local_review_title), onBack = { nav.popBackStack() }) }) { padding ->
        if (!state.ready) {
            Loader(Modifier.padding(padding))
            return@Scaffold
        }
        Column(Modifier.fillMaxSize().padding(padding)) {
            Fa(
                stringResource(R.string.local_review_note),
                style = MaterialTheme.typography.bodySmall,
                color = Muted,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )
            if (state.error) {
                InlineError(stringResource(R.string.local_review_failed), onRetry = { vm.load() })
            } else if (state.rows.isEmpty()) {
                EmptyState(R.drawable.gas_empty_search, stringResource(R.string.local_review_empty))
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(state.rows, key = { it.contribution.id }) { row ->
                        ReviewCard(row, onResolve = { accepted -> pendingDecision = row.contribution.id to accepted })
                    }
                }
            }
        }
    }

    pendingDecision?.let { (id, accepted) ->
        AlertDialog(
            onDismissRequest = { pendingDecision = null },
            title = { Text(stringResource(R.string.local_review_confirm_title)) },
            text = { Text(stringResource(if (accepted) R.string.local_review_accept_confirm else R.string.local_review_reject_confirm)) },
            confirmButton = {
                TextButton(onClick = {
                    vm.resolve(id, accepted)
                    pendingDecision = null
                }) { Text(stringResource(R.string.local_review_confirm_action)) }
            },
            dismissButton = {
                TextButton(onClick = { pendingDecision = null }) { Text(stringResource(R.string.cancel)) }
            },
        )
    }
}

@Composable
private fun ReviewCard(row: ReviewRow, onResolve: (Boolean) -> Unit) {
    val isSuggestion = row.contribution.type == "place_suggestion"
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp)) {
            Text(
                stringResource(if (isSuggestion) R.string.review_place_suggestion else R.string.review_visitor_update),
                style = MaterialTheme.typography.labelLarge,
                color = Muted,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                row.title.ifBlank { stringResource(R.string.place_unavailable) },
                style = MaterialTheme.typography.titleMedium,
            )
            if (isSuggestion) {
                row.categoryId?.let { id ->
                    val categoryRes = when (id) {
                        "historical" -> R.string.cat_historical
                        "natural" -> R.string.cat_natural
                        "village" -> R.string.cat_village
                        "garden" -> R.string.cat_garden
                        else -> 0
                    }
                    if (categoryRes != 0) Fa(stringResource(R.string.review_category, stringResource(categoryRes)), color = Muted)
                }
                row.provinceName?.let { Fa(stringResource(R.string.review_province, it), color = Muted) }
                row.countyName?.let { Fa(stringResource(R.string.review_county, it), color = Muted) }
            } else {
                row.question?.let { questionKey ->
                    val question = if (questionKey == "visitor_q1") stringResource(R.string.visitor_q1) else stringResource(R.string.visitor_update)
                    Fa(stringResource(R.string.review_question, question), color = Muted)
                }
                row.answer?.let { value ->
                    val answer = when (value) {
                        "yes" -> R.string.answer_yes
                        "no" -> R.string.answer_no
                        else -> R.string.answer_unknown
                    }
                    Fa(stringResource(R.string.review_answer, stringResource(answer)), color = Muted)
                }
                row.placeName?.takeIf { it != row.title }?.let { Fa(it, color = Muted) }
            }
            Spacer(Modifier.height(4.dp))
            Fa(stringResource(R.string.review_submitted_on, row.dateFa), style = MaterialTheme.typography.bodySmall, color = Muted)
            Spacer(Modifier.height(10.dp))
            Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                PrimaryAction(
                    stringResource(R.string.local_review_accept),
                    onClick = { onResolve(true) },
                    modifier = Modifier.fillMaxWidth(),
                )
                SecondaryAction(
                    stringResource(R.string.local_review_reject),
                    onClick = { onResolve(false) },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}
