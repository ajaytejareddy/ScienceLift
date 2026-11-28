package com.example.ui

import android.annotation.SuppressLint
import android.content.Intent
import android.net.Uri
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.PlayCircleOutline
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.data.EffortLevel
import com.example.data.ExerciseDefinition
import com.example.data.ExportService
import com.example.data.StarterCatalog
import com.example.data.UnitSystem
import com.example.data.ValidatedYouTubeMedia
import com.example.data.WorkoutSession
import com.example.data.YouTubeUrlHelper
import com.example.ui.theme.LocalScienceLiftColors
import com.example.ui.theme.MonoMetricMedium
import com.example.ui.theme.MonoMetricSmall
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
fun ExerciseFormGuideScreen(
    exercise: ExerciseDefinition,
    workouts: List<WorkoutSession>,
    unitSystem: UnitSystem,
    onSaveExercise: (ExerciseDefinition) -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    val ext = LocalScienceLiftColors.current
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Form Guide, 1 = History
    var showEditVideoDialog by remember { mutableStateOf(false) }

    val effectiveUrl = remember(exercise.id, exercise.name, exercise.youtubeUrl) {
        if (exercise.youtubeUrl.isBlank() || StarterCatalog.isLegacyMismatchedPlaylistUrl(exercise.youtubeUrl)) {
            StarterCatalog.defaultYoutubeUrlFor(exercise.id, exercise.name)
        } else {
            exercise.youtubeUrl
        }
    }
    val validatedMedia = remember(effectiveUrl) {
        YouTubeUrlHelper.parseAndValidate(effectiveUrl)
    }
    val guideContent = remember(exercise) {
        StarterCatalog.formGuideFor(exercise)
    }

    val matchingSessions = remember(workouts, exercise.id, exercise.name) {
        workouts.mapNotNull { session ->
            val matched = session.exercises.firstOrNull {
                (exercise.id.isNotBlank() && it.exerciseId == exercise.id) ||
                    it.name.equals(exercise.name, ignoreCase = true)
            }
            if (matched != null) session to matched else null
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Top Header Bar matching screenshot
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 640.dp)
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("form_guide_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back"
                    )
                }
                Text(
                    text = exercise.name,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(end = 8.dp)
                )
            }
            IconButton(
                onClick = { showEditVideoDialog = true },
                modifier = Modifier.testTag("edit_form_guide_video_button")
            ) {
                Icon(
                    imageVector = Icons.Default.Edit,
                    contentDescription = "Edit video link and notes",
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }

        // Segmented Pill Switcher: Form Guide | History
        Surface(
            color = MaterialTheme.colorScheme.surfaceVariant,
            shape = RoundedCornerShape(28.dp),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 608.dp)
                .padding(horizontal = 16.dp, vertical = 4.dp)
        ) {
            Row(
                modifier = Modifier.padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                SegmentedGuidePill(
                    label = "Form Guide",
                    icon = Icons.Default.PlayCircleOutline,
                    selected = selectedTab == 0,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("tab_form_guide"),
                    onClick = { selectedTab = 0 }
                )
                SegmentedGuidePill(
                    label = "History",
                    icon = Icons.Default.History,
                    selected = selectedTab == 1,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("tab_exercise_history"),
                    onClick = { selectedTab = 1 }
                )
            }
        }

        Spacer(Modifier.height(8.dp))

        if (selectedTab == 0) {
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .widthIn(max = 640.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                // 1. Embedded YouTube Video Player + Share / Open in YouTube Controls
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (validatedMedia != null) {
                            Surface(
                                color = Color(0xFF0B0F14),
                                border = BorderStroke(1.dp, ext.cardBorder),
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(16f / 9f)
                                    .clip(RoundedCornerShape(16.dp))
                                    .testTag("youtube_embed_player")
                            ) {
                                EmbeddedYouTubePlayer(media = validatedMedia)
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        ExportService.shareTextSummary(
                                            context = context,
                                            title = "${exercise.name} — Form Guide",
                                            text = "Watch ${exercise.name} form demonstration: ${validatedMedia.openInYouTubeUrl}"
                                        )
                                    },
                                    shape = RoundedCornerShape(24.dp),
                                    modifier = Modifier.testTag("share_youtube_button")
                                ) {
                                    Icon(Icons.Default.Share, null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Share")
                                }

                                Button(
                                    onClick = {
                                        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(validatedMedia.openInYouTubeUrl))
                                        runCatching { context.startActivity(intent) }
                                    },
                                    shape = RoundedCornerShape(24.dp),
                                    modifier = Modifier.testTag("open_in_youtube_button")
                                ) {
                                    Text("Open in YouTube", fontWeight = FontWeight.SemiBold)
                                    Spacer(Modifier.width(6.dp))
                                    Icon(Icons.AutoMirrored.Filled.OpenInNew, null, modifier = Modifier.size(16.dp))
                                }
                            }
                        } else {
                            Surface(
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, ext.cardBorder),
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(20.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.PlayCircleOutline,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(40.dp)
                                    )
                                    Text(
                                        "No YouTube form video linked yet",
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                    Text(
                                        "Add any YouTube video or playlist URL to watch form cues right here.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Button(onClick = { showEditVideoDialog = true }) {
                                        Text("Add YouTube Link")
                                    }
                                }
                            }
                        }
                    }
                }

                // 2. Muscle Groups Section (PRIMARY & SECONDARY anatomy cards)
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            text = "Muscle Groups",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                            item {
                                MuscleGroupBadgeCard(
                                    muscleName = exercise.primaryMuscle,
                                    isPrimary = true
                                )
                            }
                            items(exercise.secondaryMuscles) { secMuscle ->
                                MuscleGroupBadgeCard(
                                    muscleName = secMuscle,
                                    isPrimary = false
                                )
                            }
                        }
                    }
                }

                // 3. Exercise Instructions (Pro-tip lightbulb + numbered 01, 02, 03 steps)
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Text(
                            text = "Exercise Instructions",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Icon(
                                imageVector = Icons.Default.Lightbulb,
                                contentDescription = "Form tip",
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier
                                    .padding(top = 2.dp)
                                    .size(22.dp)
                            )
                            Text(
                                text = guideContent.proTip,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        guideContent.steps.forEachIndexed { idx, stepText ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Text(
                                    text = String.format(Locale.US, "%02d", idx + 1),
                                    style = MonoMetricSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(top = 2.dp)
                                )
                                Text(
                                    text = stepText,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }

                item { Spacer(Modifier.height(16.dp)) }
            }
        } else {
            // Exercise-Specific History Tab
            val allSets = matchingSessions.flatMap { it.second.sets }.filter { it.completed }
            val bestSet = allSets.maxByOrNull { it.estimatedOneRm() }
            val dateFmt = remember { SimpleDateFormat("MMM d, yyyy", Locale.US) }

            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .widthIn(max = 640.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, ext.cardBorder),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("EST. 1RM", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(
                                    text = bestSet?.let { "${unitSystem.formatWeight(it.estimatedOneRm())} ${unitSystem.suffix}" } ?: "—",
                                    style = MonoMetricMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("BEST SET", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(
                                    text = bestSet?.let { "${unitSystem.formatWeight(it.weightLbs)} × ${it.reps}" } ?: "—",
                                    style = MonoMetricMedium,
                                    color = ext.prGold
                                )
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("SESSIONS", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(
                                    text = "${matchingSessions.size}",
                                    style = MonoMetricMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }

                if (matchingSessions.isEmpty()) {
                    item {
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, ext.cardBorder),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text("No history logged yet", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "Complete sets of ${exercise.name} during a workout to track 1RM progression and PRs here.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                } else {
                    items(matchingSessions, key = { it.first.id.ifBlank { it.first.title + it.first.weekKey } }) { (session, loggedEx) ->
                        val dateLabel = session.createdAt?.toDate()?.let { dateFmt.format(it) } ?: session.weekKey
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, ext.cardBorder),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text(session.title, style = MaterialTheme.typography.titleSmall)
                                        Text(dateLabel, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    if (loggedEx.hitPr) {
                                        Surface(
                                            color = ext.prGoldSurface,
                                            border = BorderStroke(1.dp, ext.prGoldBorder),
                                            shape = RoundedCornerShape(16.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Icon(Icons.Default.EmojiEvents, null, tint = ext.prGold, modifier = Modifier.size(13.dp))
                                                Text("PR", style = MaterialTheme.typography.labelSmall, color = ext.prGold)
                                            }
                                        }
                                    }
                                }
                                if (loggedEx.warmupSets.isNotEmpty()) {
                                    loggedEx.warmupSets.forEach { wSet ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "W${wSet.setNumber}: ${unitSystem.formatWeight(wSet.weightLbs)} ${unitSystem.suffix} × ${wSet.reps}",
                                                style = MonoMetricSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Surface(
                                                color = ext.effortModerate.copy(alpha = 0.14f),
                                                shape = RoundedCornerShape(10.dp)
                                            ) {
                                                Text(
                                                    text = "Warm-up",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = ext.effortModerate,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                                loggedEx.sets.forEach { set ->
                                    val eff = EffortLevel.safeValueOf(set.effortLevel)
                                    val effLabel = when (eff) {
                                        EffortLevel.EASY -> "Easy"
                                        EffortLevel.FAILURE -> "Max Effort"
                                        else -> "Ideal"
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Set ${set.setNumber}: ${unitSystem.formatWeight(set.weightLbs)} ${unitSystem.suffix} × ${set.reps}",
                                            style = MonoMetricSmall
                                        )
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(8.dp)
                                                    .clip(CircleShape)
                                                    .background(colorForEffort(eff))
                                            )
                                            Text(
                                                text = effLabel,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showEditVideoDialog) {
        var urlInput by remember(effectiveUrl) { mutableStateOf(effectiveUrl) }
        var notesInput by remember(exercise.notes) { mutableStateOf(exercise.notes) }
        var validationError by remember { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = { showEditVideoDialog = false },
            title = { Text("Edit Form Guide") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = urlInput,
                        onValueChange = {
                            urlInput = it.take(300)
                            validationError = null
                        },
                        label = { Text("YouTube Video or Playlist URL") },
                        placeholder = { Text("https://youtu.be/... or youtube.com/playlist?list=...") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (validationError != null) {
                        Text(
                            text = validationError!!,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                    OutlinedTextField(
                        value = notesInput,
                        onValueChange = { notesInput = it.take(500) },
                        label = { Text("Coaching Tip / Form Cue") },
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val trimmed = urlInput.trim()
                        if (trimmed.isNotEmpty() && YouTubeUrlHelper.parseAndValidate(trimmed) == null) {
                            validationError = "Please enter a valid https:// YouTube video or playlist URL."
                        } else {
                            onSaveExercise(exercise.copy(youtubeUrl = trimmed, notes = notesInput.trim()))
                            showEditVideoDialog = false
                        }
                    }
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showEditVideoDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun SegmentedGuidePill(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        color = if (selected) MaterialTheme.colorScheme.surface else Color.Transparent,
        shape = RoundedCornerShape(24.dp),
        modifier = modifier
            .height(42.dp)
            .clip(RoundedCornerShape(24.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun MuscleGroupBadgeCard(
    muscleName: String,
    isPrimary: Boolean
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.width(96.dp)
    ) {
        Image(
            painter = painterResource(id = drawableForAnatomyKey(StarterCatalog.imageKeyForMuscle(muscleName))),
            contentDescription = "$muscleName muscle group",
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(86.dp)
                .clip(RoundedCornerShape(14.dp))
        )
        Text(
            text = muscleName,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Surface(
            color = if (isPrimary) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
            shape = RoundedCornerShape(20.dp)
        ) {
            Text(
                text = if (isPrimary) "PRIMARY" else "SECONDARY",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = if (isPrimary) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
            )
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun EmbeddedYouTubePlayer(media: ValidatedYouTubeMedia) {
    val html = remember(media.embedUrl) { YouTubeUrlHelper.buildSafeEmbedHtml(media) }
    var isLoading by remember(media.embedUrl) { mutableStateOf(true) }

    Box(modifier = Modifier.fillMaxSize()) {
        AndroidView(
            factory = { ctx ->
                WebView(ctx).apply {
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                    setBackgroundColor(android.graphics.Color.parseColor("#0B0F14"))
                    isVerticalScrollBarEnabled = false
                    isHorizontalScrollBarEnabled = false
                    CookieManager.getInstance().setAcceptCookie(true)
                    CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                    settings.apply {
                        javaScriptEnabled = true
                        domStorageEnabled = true
                        mediaPlaybackRequiresUserGesture = false
                        allowFileAccess = false
                        allowContentAccess = false
                        mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                        loadWithOverviewMode = true
                        useWideViewPort = true
                        cacheMode = WebSettings.LOAD_DEFAULT
                    }
                    webChromeClient = WebChromeClient()
                    webViewClient = object : WebViewClient() {
                        override fun onPageFinished(view: WebView?, url: String?) {
                            super.onPageFinished(view, url)
                            isLoading = false
                        }

                        override fun shouldOverrideUrlLoading(
                            view: WebView?,
                            request: WebResourceRequest?
                        ): Boolean {
                            val reqUrl = request?.url?.toString() ?: return true
                            // Allow HTTPS iframe subframes required by YouTube's internal player
                            if (request.isForMainFrame == false) {
                                return request.url?.scheme?.lowercase() != "https"
                            }
                            // For main-frame clicks (e.g., tapping YouTube logo / Watch on YouTube), open in YouTube app
                            val parsed = YouTubeUrlHelper.parseAndValidate(reqUrl)
                            if (parsed != null && !reqUrl.contains("/embed/")) {
                                runCatching {
                                    ctx.startActivity(
                                        Intent(Intent.ACTION_VIEW, Uri.parse(parsed.openInYouTubeUrl))
                                    )
                                }
                                return true
                            }
                            return !YouTubeUrlHelper.isAllowedYouTubeHost(reqUrl)
                        }
                    }
                    tag = media.embedUrl
                    loadDataWithBaseURL(
                        YouTubeUrlHelper.APP_EMBED_ORIGIN,
                        html,
                        "text/html",
                        "UTF-8",
                        null
                    )
                }
            },
            update = { webView ->
                if (webView.tag != media.embedUrl) {
                    isLoading = true
                    webView.tag = media.embedUrl
                    webView.loadDataWithBaseURL(
                        YouTubeUrlHelper.APP_EMBED_ORIGIN,
                        html,
                        "text/html",
                        "UTF-8",
                        null
                    )
                }
            },
            onRelease = { webView ->
                webView.stopLoading()
                webView.loadUrl("about:blank")
                webView.onPause()
                webView.destroy()
            },
            modifier = Modifier.fillMaxSize()
        )

        if (isLoading) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFF0B0F14)),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(
                    color = MaterialTheme.colorScheme.primary,
                    strokeWidth = 3.dp,
                    modifier = Modifier.size(32.dp)
                )
            }
        }
    }
}
