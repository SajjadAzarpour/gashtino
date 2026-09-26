package ir.gashtino.app.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import ir.gashtino.app.ui.pressScale
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import ir.gashtino.app.R
import ir.gashtino.app.core.persian.Persian
import ir.gashtino.app.core.time.PersianDate
import ir.gashtino.app.core.time.persianFormat
import ir.gashtino.app.data.repo.Place
import ir.gashtino.app.ui.theme.*
import java.io.File

/**
 * Reusable component library (UI/UX spec §7). RTL-safe (icon placement follows
 * LocalLayoutDirection automatically via Material 3 containers), loading/disabled/
 * error/selected states, 48dp minimum touch targets, TalkBack semantics.
 */

/** Latin digits → Persian digits (display only; input never uses this). */
@Composable
fun faDigits(text: String): String = remember(text) {
    buildString(text.length) {
        for (c in text) append(if (c in '0'..'9') "۰۱۲۳۴۵۶۷۸۹"[c - '0'] else c)
    }
}

@Composable
fun Fa(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = LocalTextStyle.current,
    color: Color = Color.Unspecified,
    textAlign: TextAlign? = null,
    maxLines: Int = Int.MAX_VALUE,
    overflow: TextOverflow = TextOverflow.Clip,
    fontWeight: FontWeight? = null,
) {
    Text(
        faDigits(text), modifier, style = style, color = color, textAlign = textAlign,
        maxLines = maxLines, overflow = overflow,
        fontWeight = fontWeight,
    )
}

@Composable
fun PersianDateText(pd: PersianDate, modifier: Modifier = Modifier) {
    Fa(persianFormat(pd), modifier)
}

@Composable
fun GashtinoTopBar(
    title: String,
    onBack: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    CenterAlignedTopAppBar(
        title = { Text(title, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis) },
        navigationIcon = {
            if (onBack != null) {
                IconButton(onClick = onBack) {
                    Icon(painterResource(R.drawable.ic_gas_chevron_right), stringResource(R.string.back))
                }
            }
        },
        actions = actions,
        colors = TopAppBarDefaults.centerAlignedTopAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
    )
}

@Composable
fun PrimaryAction(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false,
) {
    // Juice: press-dip + spring-back so the main CTA feels physical.
    val pressSource = remember { MutableInteractionSource() }
    Button(
        onClick = onClick,
        enabled = enabled && !loading,
        interactionSource = pressSource,
        modifier = modifier
            .heightIn(min = 48.dp)
            .pressScale(pressSource, enabled && !loading),
        shape = MaterialTheme.shapes.medium,
    ) {
        if (loading) {
            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
            Spacer(Modifier.width(8.dp))
        }
        Text(text, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun SecondaryAction(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val pressSource = remember { MutableInteractionSource() }
    OutlinedButton(
        onClick = onClick, enabled = enabled,
        interactionSource = pressSource,
        modifier = modifier
            .heightIn(min = 48.dp)
            .pressScale(pressSource, enabled),
        shape = MaterialTheme.shapes.medium,
    ) { Text(text, fontWeight = FontWeight.SemiBold) }
}

@Composable
fun SampleBadge(modifier: Modifier = Modifier) = StatusPill(stringResource(R.string.sample_data_badge), Saffron, modifier)

@Composable
fun StatusPill(text: String, color: Color, modifier: Modifier = Modifier) {
    Surface(modifier, color = color.copy(alpha = 0.14f), shape = RoundedCornerShape(999.dp)) {
        Text(
            text, color = color, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
        )
    }
}

@Composable
fun PlaceStatusChip(accessStatus: String) {
    val (labelRes, color) = when (accessStatus) {
        "open" -> R.string.access_open to Success
        "closed" -> R.string.access_closed to ErrorColor
        "temp_closed" -> R.string.access_temp_closed to Warning
        else -> R.string.access_unknown to Muted
    }
    StatusPill(stringResource(labelRes), color)
}

/** Concept-led brand lockup used on working surfaces that do not need a title bar. */
@Composable
fun GashtinoBrandHeader(
    modifier: Modifier = Modifier,
    onNotifications: (() -> Unit)? = null,
) {
    Row(
        modifier = modifier.fillMaxWidth().padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    stringResource(R.string.app_name),
                    style = MaterialTheme.typography.headlineMedium,
                    color = Teal,
                    fontWeight = FontWeight.ExtraBold,
                )
                Text(
                    stringResource(R.string.brand_descriptor),
                    style = MaterialTheme.typography.labelMedium,
                    color = TealDark,
                )
            }
            Image(
                painterResource(R.drawable.gashtino_mark),
                contentDescription = stringResource(R.string.app_name),
                modifier = Modifier.size(52.dp),
            )
        }
        if (onNotifications != null) {
            IconButton(onClick = onNotifications) {
                Box {
                    Icon(
                        painterResource(R.drawable.ic_gas_bell),
                        contentDescription = stringResource(R.string.notifications),
                        tint = Ink,
                        modifier = Modifier.size(28.dp),
                    )
                    Surface(
                        modifier = Modifier.align(Alignment.TopStart).size(9.dp),
                        shape = CircleShape,
                        color = Pomegranate,
                    ) {}
                }
            }
        } else {
            Spacer(Modifier.size(48.dp))
        }
    }
}

/** Decorative editorial header used by the concept's collectible surfaces. */
@Composable
fun ScenicHeader(
    imageRes: Int,
    title: String,
    subtitle: String? = null,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier
            .fillMaxWidth()
            .height(148.dp)
            .clip(RoundedCornerShape(24.dp)),
    ) {
        Image(
            painterResource(imageRes),
            contentDescription = title,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop,
        )
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color.Transparent, Ink.copy(alpha = 0.82f)),
                    ),
                ),
        )
        Column(
            Modifier.align(Alignment.BottomEnd).padding(16.dp),
            horizontalAlignment = Alignment.End,
        ) {
            Text(title, style = MaterialTheme.typography.headlineSmall, color = Color.White)
            subtitle?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.88f))
            }
        }
    }
}

/** Consistent 3:2 destination photo, one crop per component. */
@Composable
fun DestinationHero(place: Place, modifier: Modifier = Modifier) {
    val resId = place.photoRes?.let { photoResId(it) } ?: 0
    if (resId != 0) {
        Image(painterResource(resId), place.nameFa, modifier, contentScale = ContentScale.Crop)
    } else {
        Box(modifier.background(MaterialTheme.colorScheme.primaryContainer), contentAlignment = Alignment.Center) {
            Icon(painterResource(R.drawable.ic_gas_map_pin), place.nameFa, Modifier.size(32.dp),
                tint = MaterialTheme.colorScheme.onPrimaryContainer)
        }
    }
}

private val photoResCache = HashMap<String, Int>()

@Composable
fun photoResId(name: String): Int {
    val ctx = LocalContext.current
    return remember(name) {
        photoResCache.getOrPut(name) {
            ctx.resources.getIdentifier(name, "drawable", ctx.packageName)
        }
    }
}

@Composable
fun UserPhoto(path: String?, contentDescription: String?, modifier: Modifier = Modifier) {
    if (path != null && File(path).exists()) {
        AsyncImage(model = File(path), contentDescription = contentDescription, modifier = modifier, contentScale = ContentScale.Crop)
    } else {
        Box(modifier.background(MaterialTheme.colorScheme.surfaceVariant), contentAlignment = Alignment.Center) {
            Icon(painterResource(R.drawable.ic_gas_image), contentDescription, Modifier.size(28.dp), tint = Muted)
        }
    }
}

@Composable
fun DestinationCard(
    place: Place,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    distanceKm: Double? = null,
    trailing: @Composable (() -> Unit)? = null,
) {
    val press = remember { MutableInteractionSource() }
    Card(
        onClick = onClick,
        interactionSource = press,
        modifier = modifier
            .fillMaxWidth()
            .pressScale(press)
            .semantics { contentDescription = place.nameFa },
        shape = MaterialTheme.shapes.large,
    ) {
        Column {
            Box(Modifier.fillMaxWidth().height(150.dp)) {
                DestinationHero(place, Modifier.fillMaxSize())
                Row(
                    Modifier.align(Alignment.TopStart).padding(8.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    PlaceStatusChip(place.accessStatus)
                    if (place.sample) SampleBadge()
                }
                if (trailing != null) Box(Modifier.align(Alignment.TopEnd).padding(4.dp)) { trailing() }
            }
            Column(Modifier.padding(12.dp)) {
                Text(place.nameFa, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                distanceKm?.let {
                    Text(
                        stringResource(R.string.distance_straight, Persian.toPersianDigits(it)),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

/** Large editorial destination treatment used by Home's first viewport. */
@Composable
fun FeaturedDestinationCard(
    place: Place,
    onClick: () -> Unit,
    distanceKm: Double? = null,
    modifier: Modifier = Modifier,
) {
    Card(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
    ) {
        Box(Modifier.fillMaxWidth().height(244.dp)) {
            DestinationHero(place, Modifier.fillMaxSize())
            Box(
                Modifier.fillMaxSize().background(
                    Brush.horizontalGradient(
                        colors = listOf(Color.Transparent, Ink.copy(alpha = 0.9f)),
                    ),
                ),
            )
            Surface(
                modifier = Modifier.align(Alignment.TopStart).padding(14.dp),
                color = Color.White.copy(alpha = 0.9f),
                shape = RoundedCornerShape(999.dp),
            ) {
                Row(
                    Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        painterResource(R.drawable.ic_gas_location_crosshair),
                        null,
                        Modifier.size(18.dp),
                        tint = Teal,
                    )
                    Fa(
                        distanceKm?.let { stringResource(R.string.distance_straight, Persian.toPersianDigits(it)) }
                            ?: stringResource(R.string.near_me),
                        style = MaterialTheme.typography.labelLarge,
                        color = Ink,
                    )
                }
            }
            Column(
                Modifier.align(Alignment.BottomEnd).padding(18.dp),
                horizontalAlignment = Alignment.End,
            ) {
                Text(
                    stringResource(R.string.home_featured_nearby),
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White.copy(alpha = 0.82f),
                )
                Text(
                    place.nameFa,
                    style = MaterialTheme.typography.headlineMedium,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    place.introFa,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.88f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(10.dp))
                Surface(color = Saffron, shape = RoundedCornerShape(999.dp)) {
                    Row(
                        Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            stringResource(R.string.home_feature_cta),
                            style = MaterialTheme.typography.labelLarge,
                            color = Color(0xFF3D2500),
                        )
                        Icon(
                            painterResource(R.drawable.ic_gas_chevron_left),
                            null,
                            Modifier.size(18.dp),
                            tint = Color(0xFF3D2500),
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun HomeHighlightCard(
    title: String,
    value: String,
    subtitle: String,
    iconRes: Int,
    tint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        onClick = onClick,
        modifier = modifier.heightIn(min = 118.dp),
        colors = CardDefaults.cardColors(containerColor = tint.copy(alpha = 0.10f)),
        border = BorderStroke(1.dp, tint.copy(alpha = 0.18f)),
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Icon(painterResource(iconRes), null, Modifier.size(28.dp), tint = tint)
            Text(title, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
            Text(value, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface, maxLines = 2)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = Muted)
        }
    }
}

@Composable
fun SavedDestinationTile(
    place: Place,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        onClick = onClick,
        modifier = modifier.width(156.dp),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Box(Modifier.fillMaxWidth().height(112.dp)) {
            DestinationHero(place, Modifier.fillMaxSize())
            Surface(
                Modifier.align(Alignment.BottomStart).padding(8.dp).size(32.dp),
                shape = CircleShape,
                color = Color.White.copy(alpha = 0.94f),
            ) {
                Icon(
                    painterResource(R.drawable.ic_gas_heart_filled),
                    contentDescription = stringResource(R.string.saved_dest),
                    tint = Pomegranate,
                    modifier = Modifier.padding(7.dp),
                )
            }
        }
        Column(Modifier.padding(horizontal = 10.dp, vertical = 9.dp)) {
            Text(place.nameFa, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(categoryLabelFor(place.categoryId), style = MaterialTheme.typography.labelSmall, color = Muted)
        }
    }
}

@Composable
private fun categoryLabelFor(categoryId: String): String = stringResource(
    when (categoryId) {
        "historical" -> R.string.cat_historical
        "natural" -> R.string.cat_natural
        "village" -> R.string.cat_village
        "garden" -> R.string.cat_garden
        else -> R.string.cat_cultural
    },
)

@Composable
fun SeasonalGoalCard(
    title: String,
    body: String,
    progress: Float,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
        shape = RoundedCornerShape(24.dp),
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(
                painterResource(R.drawable.ic_gas_pomegranate),
                null,
                Modifier.size(70.dp),
                tint = Pomegranate,
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
                Spacer(Modifier.height(4.dp))
                Text(body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onPrimaryContainer)
                Spacer(Modifier.height(9.dp))
                LinearProgressIndicator(
                    progress = { progress.coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth().height(9.dp).clip(CircleShape),
                    color = Teal,
                    trackColor = Teal.copy(alpha = 0.18f),
                )
            }
        }
    }
}

@Composable
fun CompactPlaceRow(
    place: Place,
    onClick: () -> Unit,
    distanceKm: Double? = null,
    modifier: Modifier = Modifier,
    trailing: @Composable (() -> Unit)? = null,
) {
    val press = remember { MutableInteractionSource() }
    Card(
        onClick = onClick,
        interactionSource = press,
        modifier = modifier
            .fillMaxWidth()
            .pressScale(press),
    ) {
        Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
            DestinationHero(place, Modifier.size(56.dp).clip(MaterialTheme.shapes.small))
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(place.nameFa, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                distanceKm?.let {
                    Text(
                        stringResource(R.string.distance_straight, Persian.toPersianDigits(it)),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            trailing?.invoke()
        }
    }
}

@Composable
fun StampTile(
    badgeRes: Int,
    titleFa: String,
    dateFa: String?,
    locked: Boolean = false,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
) {
    val lockWord = stringResource(R.string.locked)
    Box(
        modifier = modifier
            .aspectRatio(1f)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .semantics { contentDescription = if (locked) "$titleFa — $lockWord" else titleFa },
    ) {
        Image(painterResource(R.drawable.ornament_stamp_frame), null, Modifier.fillMaxSize())
        Column(
            Modifier.fillMaxSize().padding(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Image(painterResource(badgeRes), null, Modifier.size(52.dp), alpha = if (locked) 0.25f else 1f)
            Spacer(Modifier.height(2.dp))
            Text(titleFa, style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center,
                maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (!locked && dateFa != null) Fa(dateFa, style = MaterialTheme.typography.labelSmall, color = Muted)
        }
    }
}

@Composable
fun AchievementBadge(
    badgeRes: Int,
    titleFa: String,
    earned: Boolean,
    progress: Pair<Float, String>? = null,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
) {
    Card(
        onClick = onClick ?: {},
        modifier = modifier,
        colors = CardDefaults.cardColors(
            containerColor = if (earned) Card else MaterialTheme.colorScheme.surfaceVariant,
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
        shape = RoundedCornerShape(20.dp),
    ) {
        Column(Modifier.padding(14.dp).heightIn(min = 164.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Image(painterResource(badgeRes), null, Modifier.size(78.dp), alpha = if (earned) 1f else 0.35f)
            Spacer(Modifier.height(8.dp))
            Text(titleFa, style = MaterialTheme.typography.titleSmall, textAlign = TextAlign.Center,
                maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (!earned && progress != null) {
                Spacer(Modifier.height(6.dp))
                LinearProgressIndicator(
                    progress = { progress.first },
                    modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape),
                )
                Spacer(Modifier.height(4.dp))
                Fa(progress.second, style = MaterialTheme.typography.labelSmall, color = Muted)
            }
        }
    }
}

/** Progress ring with text fallback (never color-only). The arc sweeps in from zero. */
@Composable
fun ProgressRing(
    fraction: Float,
    label: String,
    size: Dp = 72.dp,
    color: Color = MaterialTheme.colorScheme.primary,
) {
    val animated by androidx.compose.animation.core.animateFloatAsState(
        targetValue = fraction.coerceIn(0f, 1f),
        animationSpec = if (ir.gashtino.app.ui.LocalReducedMotion.current)
            androidx.compose.animation.core.snap()
        else androidx.compose.animation.core.tween(700, easing = androidx.compose.animation.core.EaseOutCubic),
        label = "ring",
    )
    Box(Modifier.size(size), contentAlignment = Alignment.Center) {
        androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
            drawArc(color = color.copy(alpha = 0.18f), 0f, 360f, false,
                style = Stroke(width = size.toPx() * 0.09f))
            drawArc(color = color, -90f, 360f * animated, false,
                style = Stroke(width = size.toPx() * 0.09f, cap = StrokeCap.Round))
        }
        Text(faDigits("${(fraction * 100).toInt()}٪"), style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold, modifier = Modifier.semantics { contentDescription = label })
    }
}

@Composable
fun EvidenceStatus(labelRes: Int, value: String, ok: Boolean, modifier: Modifier = Modifier) {
    Row(modifier.heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(
            painterResource(if (ok) R.drawable.ic_gas_check_circle else R.drawable.ic_gas_question_circle),
            null, tint = if (ok) Success else Warning, modifier = Modifier.size(22.dp),
        )
        Spacer(Modifier.width(8.dp))
        Text(stringResource(labelRes), style = MaterialTheme.typography.bodyMedium)
        Spacer(Modifier.width(6.dp))
        Fa(value, style = MaterialTheme.typography.labelMedium, color = Muted)
    }
}

@Composable
fun SyncQueueCard(
    title: String,
    stageRes: Int,
    uploading: Boolean,
    onRetry: (() -> Unit)? = null,
    onCancel: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    Card(modifier = modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    painterResource(if (uploading) R.drawable.ic_gas_upload else R.drawable.ic_gas_clock),
                    null, Modifier.size(16.dp), tint = Muted,
                )
                Spacer(Modifier.width(6.dp))
                Text(stringResource(stageRes), style = MaterialTheme.typography.bodySmall, color = Muted)
            }
            if (uploading) {
                Spacer(Modifier.height(6.dp))
                LinearProgressIndicator(Modifier.fillMaxWidth().height(4.dp))
            }
            if (onRetry != null || onCancel != null) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
                    if (onRetry != null) SmallButton(stringResource(R.string.retry_upload), onRetry)
                    if (onCancel != null) TextButton(onClick = onCancel) { Text(stringResource(R.string.cancel)) }
                }
            }
        }
    }
}

@Composable
fun SmallButton(text: String, onClick: () -> Unit) {
    Button(onClick = onClick, modifier = Modifier.heightIn(min = 40.dp), contentPadding = PaddingValues(horizontal = 14.dp)) {
        Text(text, fontSize = 13.sp)
    }
}

@Composable
fun ReviewReasonCard(reasonKeys: List<String>, modifier: Modifier = Modifier) {
    Card(modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = Warning.copy(alpha = 0.10f))) {
        Column(Modifier.padding(12.dp)) {
            reasonKeys.forEach { key ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(painterResource(R.drawable.ic_gas_info), null, Modifier.size(16.dp), tint = Warning)
                    Spacer(Modifier.width(6.dp))
                    Text(reasonText(key), style = MaterialTheme.typography.bodyMedium)
                }
                Spacer(Modifier.height(4.dp))
            }
        }
    }
}

@Composable
private fun reasonText(key: String): String = when (key) {
    "OUTSIDE_ZONE" -> stringResource(R.string.review_outside)
    "STALE_SAMPLE" -> stringResource(R.string.review_stale)
    "POOR_ACCURACY" -> stringResource(R.string.review_accuracy)
    "GALLERY_ONLY" -> stringResource(R.string.review_gallery)
    "DUPLICATE_PHOTO" -> stringResource(R.string.review_duplicate)
    "IMPOSSIBLE_TRAVEL" -> stringResource(R.string.review_impossible)
    "MOCK_LOCATION" -> stringResource(R.string.review_mock)
    "SIMULATED" -> stringResource(R.string.review_simulated)
    "UNCERTAIN_BOUNDARY" -> stringResource(R.string.review_uncertain)
    "CLOSED_PLACE" -> stringResource(R.string.review_closed)
    else -> stringResource(R.string.review_generic)
}

@Composable
fun MissionCard(
    titleFa: String,
    bodyFa: String,
    stops: Int,
    enrolled: Boolean,
    sample: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    headerRes: Int = 0,
) {
    Card(onClick = onClick, modifier = modifier.fillMaxWidth()) {
        Column {
            if (headerRes != 0) {
                Image(
                    painterResource(headerRes), null,
                    Modifier.fillMaxWidth().height(96.dp)
                        .clip(RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp)),
                    contentScale = ContentScale.Crop,
                )
            }
            Column(Modifier.padding(14.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    StatusPill(stringResource(R.string.stops_count, Persian.toPersianDigits(stops)), Teal)
                    if (sample) SampleBadge()
                    if (enrolled) StatusPill(stringResource(R.string.enrolled), Success)
                }
                Spacer(Modifier.height(8.dp))
                Text(titleFa, style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(4.dp))
                Text(bodyFa, style = MaterialTheme.typography.bodyMedium, color = Muted, maxLines = 3, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
fun RouteStopRow(order: Int, placeName: String, done: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Surface(Modifier.size(28.dp), shape = CircleShape,
            color = if (done) Success else MaterialTheme.colorScheme.surfaceVariant) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                if (done) Icon(painterResource(R.drawable.ic_gas_check), null, Modifier.size(16.dp),
                    tint = MaterialTheme.colorScheme.onPrimary)
                else Fa(order.toString(), style = MaterialTheme.typography.labelMedium)
            }
        }
        Spacer(Modifier.width(10.dp))
        Text(placeName, style = MaterialTheme.typography.bodyLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
fun GroupProgressRow(displayNameFa: String, fraction: Float, you: Boolean, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        val selfTag = if (you) " (" + stringResource(R.string.member_you_tag) + ")" else ""
        Text(displayNameFa + selfTag, style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.width(96.dp), maxLines = 1, overflow = TextOverflow.Ellipsis)
        LinearProgressIndicator(progress = { fraction.coerceIn(0f, 1f) }, modifier = Modifier.weight(1f).height(8.dp).clip(CircleShape))
    }
}

@Composable
fun TripSummaryCard(title: String, stops: Int, stamps: Int, memories: Int, onShare: () -> Unit, modifier: Modifier = Modifier) {
    Card(modifier = modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Text(title, style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                StatItem(stringResource(R.string.f_photo), stops)
                StatItem(stringResource(R.string.total_stamps, ""), stamps)
                StatItem(stringResource(R.string.memories_title), memories)
            }
            Spacer(Modifier.height(12.dp))
            PrimaryAction(stringResource(R.string.share), onShare, Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun StatItem(label: String, value: Int) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Fa(value.toString(), style = MaterialTheme.typography.headlineMedium, color = Teal, textAlign = TextAlign.Center)
        Text(label, style = MaterialTheme.typography.labelMedium, color = Muted)
    }
}

@Composable
fun MemoryCard(
    placeNameFa: String,
    dateFa: String,
    kind: String,
    private: Boolean,
    onClick: () -> Unit,
    image: @Composable (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    Card(onClick = onClick, modifier = modifier.fillMaxWidth()) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(56.dp).clip(MaterialTheme.shapes.small)) {
                if (image != null) image()
                else Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceVariant), contentAlignment = Alignment.Center) {
                    Icon(
                        painterResource(
                            when (kind) {
                                "voice" -> R.drawable.ic_gas_microphone
                                "note" -> R.drawable.ic_gas_document
                                else -> R.drawable.ic_gas_image
                            },
                        ), null, tint = Muted,
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(placeNameFa, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Fa(dateFa, style = MaterialTheme.typography.bodySmall, color = Muted)
            }
            if (private) {
                Icon(painterResource(R.drawable.ic_gas_lock), stringResource(R.string.capsule_note), Modifier.size(18.dp), tint = Muted)
            }
        }
    }
}

@Composable
fun VoicePlayer(
    playing: Boolean,
    durationSec: Int,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(modifier.heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        IconButton(onClick = onToggle) {
            Icon(
                painterResource(if (playing) R.drawable.ic_gas_pause else R.drawable.ic_gas_play),
                stringResource(if (playing) R.string.pause else R.string.record),
                tint = Teal, modifier = Modifier.size(28.dp),
            )
        }
        androidx.compose.foundation.Canvas(Modifier.height(28.dp).weight(1f)) {
            val n = 24
            val barW = size.width / (n * 2f)
            for (i in 0 until n) {
                val h = (Math.sin(i * 0.7).toFloat() * 0.4f + 0.55f) * size.height
                drawRoundRect(
                    color = if (playing) Teal else Muted.copy(alpha = 0.6f),
                    topLeft = androidx.compose.ui.geometry.Offset(i * barW * 2, (size.height - h) / 2),
                    size = androidx.compose.ui.geometry.Size(barW, h),
                )
            }
        }
        Fa(stringResource(R.string.duration_seconds, ir.gashtino.app.core.persian.Persian.toPersianDigits(durationSec.toLong())), style = MaterialTheme.typography.labelMedium, color = Muted)
    }
}

@Composable
fun CapsuleCard(
    titleFa: String,
    unlockLabel: String,
    locked: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(onClick = onClick, modifier = modifier.fillMaxWidth()) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(painterResource(R.drawable.ic_gas_key), null, tint = if (locked) Muted else Teal)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(titleFa, style = MaterialTheme.typography.titleSmall)
                Fa(unlockLabel, style = MaterialTheme.typography.bodySmall, color = Muted)
            }
            if (locked) Icon(painterResource(R.drawable.ic_gas_lock), stringResource(R.string.locked), tint = Muted)
        }
    }
}

@Composable
fun RewardCard(
    titleFa: String,
    termsFa: String,
    locationFa: String,
    expiresFa: String,
    sample: Boolean,
    status: String,
    revealedCode: String?,
    onReveal: () -> Unit,
    modifier: Modifier = Modifier,
    headerArtRes: Int = 0,
) {
    Card(modifier = modifier.fillMaxWidth()) {
        if (headerArtRes != 0) {
            Image(
                painterResource(headerArtRes), null,
                Modifier.fillMaxWidth().height(96.dp),
                contentScale = androidx.compose.ui.layout.ContentScale.Crop,
            )
        }
        Column(Modifier.padding(14.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (sample) SampleBadge()
                StatusPill(
                    when (status) {
                        "active" -> stringResource(R.string.tab_active)
                        "used" -> stringResource(R.string.tab_used)
                        else -> stringResource(R.string.tab_expired)
                    },
                    when (status) { "active" -> Success; "used" -> Muted; else -> ErrorColor },
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(titleFa, style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(4.dp))
            Text(locationFa, style = MaterialTheme.typography.bodySmall, color = Muted)
            Fa(expiresFa, style = MaterialTheme.typography.bodySmall, color = Muted)
            Spacer(Modifier.height(6.dp))
            Text(termsFa, style = MaterialTheme.typography.bodySmall, maxLines = 3, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(8.dp))
            if (status == "active") {
                if (revealedCode == null) {
                    SecondaryAction(stringResource(R.string.reveal_code), onReveal, Modifier.fillMaxWidth())
                } else {
                    OutlinedTextField(
                        value = faDigits(revealedCode), onValueChange = {}, readOnly = true,
                        label = { Text(stringResource(R.string.redeem_hint)) }, singleLine = true,
                    )
                }
            }
        }
    }
}

@Composable
fun ContributionPrompt(
    question: String,
    onAnswer: (String) -> Unit,
    onSkip: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(modifier = modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Text(stringResource(R.string.visitor_update), style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(6.dp))
            Text(question, style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { onAnswer("yes") }, modifier = Modifier.weight(1f)) { Text(stringResource(R.string.answer_yes)) }
                OutlinedButton(onClick = { onAnswer("no") }, modifier = Modifier.weight(1f)) { Text(stringResource(R.string.answer_no)) }
                OutlinedButton(onClick = { onAnswer("unknown") }, modifier = Modifier.weight(1f)) { Text(stringResource(R.string.answer_unknown)) }
            }
            TextButton(onClick = onSkip, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                Text(stringResource(R.string.skip))
            }
        }
    }
}

@Composable
fun EmptyState(
    illustrationRes: Int?,
    text: String,
    action: (@Composable () -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (illustrationRes != null) {
            Image(painterResource(illustrationRes), null, Modifier.size(160.dp))
            Spacer(Modifier.height(16.dp))
        } else {
            Icon(painterResource(R.drawable.ic_gas_map_pin), null, Modifier.size(56.dp), tint = Muted.copy(alpha = 0.5f))
            Spacer(Modifier.height(16.dp))
        }
        Text(text, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center, color = Muted)
        if (action != null) {
            Spacer(Modifier.height(16.dp))
            action()
        }
    }
}

@Composable
fun OfflineBanner(cachedAgeFa: String, modifier: Modifier = Modifier) {
    Surface(modifier = modifier.fillMaxWidth(), color = Warning.copy(alpha = 0.12f)) {
        Row(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(painterResource(R.drawable.ic_gas_cloud_off), null, Modifier.size(18.dp), tint = Warning)
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.offline_banner, cachedAgeFa), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
        }
    }
}

@Composable
fun InlineError(text: String, onRetry: () -> Unit, modifier: Modifier = Modifier) {
    Surface(modifier = modifier.fillMaxWidth(), color = ErrorColor.copy(alpha = 0.08f)) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(painterResource(R.drawable.ic_gas_x_circle), null, tint = ErrorColor)
            Spacer(Modifier.width(8.dp))
            Text(text, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
            SmallButton(stringResource(R.string.retry), onRetry)
        }
    }
}

@Composable
fun SourceFreshness(lastVerifiedAt: Long, sourceRef: String, modifier: Modifier = Modifier) {
    Column(modifier.padding(horizontal = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(painterResource(R.drawable.ic_gas_document), null, Modifier.size(16.dp), tint = Muted)
            Spacer(Modifier.width(6.dp))
            val dateFa = if (lastVerifiedAt > 0) {
                faDigits(persianFormat(ir.gashtino.app.data.repo.persianOf(lastVerifiedAt)))
            } else stringResource(R.string.access_unknown)
            Text(stringResource(R.string.source_freshness, dateFa), style = MaterialTheme.typography.bodySmall, color = Muted)
        }
        if (sourceRef.isNotBlank()) {
            Spacer(Modifier.height(2.dp))
            Text(stringResource(R.string.photo_rights, sourceRef), style = MaterialTheme.typography.bodySmall, color = Muted)
        }
    }
}

@Composable
fun PermissionPrimer(
    title: String,
    body: String,
    onContinue: () -> Unit,
    onNotNow: () -> Unit,
    onWhy: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    Card(modifier = modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(painterResource(R.drawable.ic_gas_shield_check), null, tint = Teal, modifier = Modifier.size(28.dp))
                Spacer(Modifier.width(10.dp))
                Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            }
            Spacer(Modifier.height(8.dp))
            Text(body, style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PrimaryAction(stringResource(R.string.continue_btn), onContinue, Modifier.weight(1f))
                SecondaryAction(stringResource(R.string.perm_not_now), onNotNow)
            }
            if (onWhy != null) {
                TextButton(onClick = onWhy) { Text(stringResource(R.string.perm_why)) }
            }
        }
    }
}

@Composable
fun LevelChip(level: Int, modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Icon(painterResource(R.drawable.ic_gas_medal), null, tint = Saffron, modifier = Modifier.size(20.dp))
        Text(stringResource(R.string.traveler_level, Persian.toPersianDigits(level)),
            style = MaterialTheme.typography.labelLarge, color = Muted)
    }
}

@Composable
fun Loader(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(color = Teal)
    }
}
