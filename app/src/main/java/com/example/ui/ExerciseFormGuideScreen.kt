package com.example.ui

import android.annotation.SuppressLint
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import java.util.concurrent.atomic.AtomicBoolean
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.PlayCircleOutline
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.rounded.PlayArrow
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import coil.compose.AsyncImage
import coil.request.ImageRequest
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.EffortLevel
import com.example.data.ExerciseDefinition
import com.example.data.ExportService
import com.example.data.MuscleAnatomyBadge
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
    var selectedTab by remember(exercise.id) { mutableIntStateOf(0) } // 0 = Form Guide, 1 = History
    var showEditVideoDialog by remember(exercise.id) { mutableStateOf(false) }

    val effectiveUrl = remember(exercise.id, exercise.name, exercise.youtubeUrl) {
        if (exercise.youtubeUrl.isBlank() ||
            StarterCatalog.isLegacyMismatchedUrl(exercise.id, exercise.name, exercise.youtubeUrl)
        ) {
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
                                EmbeddedYouTubePlayer(
                                    media = validatedMedia,
                                    exerciseId = exercise.id,
                                    exerciseName = exercise.name
                                )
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
                            ExercisePoseDemoCard(
                                exerciseId = exercise.id,
                                exerciseName = exercise.name,
                                primaryMuscle = exercise.primaryMuscle,
                                fallbackKey = exercise.thumbnailKey
                            )
                            OutlinedButton(
                                onClick = { showEditVideoDialog = true },
                                shape = RoundedCornerShape(24.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("add_youtube_link_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.PlayCircleOutline,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text("Add Custom YouTube Form Video")
                            }
                        }
                    }
                }

                // 2. Muscle Groups Section (PRIMARY & SECONDARY anatomy cards)
                if (guideContent.muscles.isNotEmpty()) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text(
                                text = "Muscle Groups",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                                items(
                                    items = guideContent.muscles,
                                    key = { "${it.label}_${it.isPrimary}" }
                                ) { badge ->
                                    MuscleGroupBadgeCard(badge = badge)
                                }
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

                        if (guideContent.proTip.isNotBlank()) {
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
                                    style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 21.sp),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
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
                                    style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 22.sp),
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
        var notesInput by remember(guideContent.proTip) { mutableStateOf(guideContent.proTip) }
        var validationError by remember { mutableStateOf<String?>(null) }

        Dialog(
            onDismissRequest = { showEditVideoDialog = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            val dialogFocusRequester = remember { FocusRequester() }
            val focusManager = LocalFocusManager.current
            LaunchedEffect(Unit) {
                focusManager.clearFocus(force = true)
                dialogFocusRequester.requestFocus()
            }
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 6.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .widthIn(max = 520.dp)
                    .focusRequester(dialogFocusRequester)
                    .focusable()
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    Text(
                        text = "Edit Form Guide",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    OutlinedTextField(
                        value = urlInput,
                        onValueChange = {
                            urlInput = it.take(300)
                            validationError = null
                        },
                        label = { Text("YouTube Video or Playlist URL") },
                        placeholder = { Text("https://youtu.be/... or youtube.com/playlist?list=...") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("edit_form_guide_url_input")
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
                        maxLines = 5,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("edit_form_guide_notes_input")
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(onClick = { showEditVideoDialog = false }) { Text("Cancel") }
                        Spacer(Modifier.width(8.dp))
                        Button(
                            onClick = {
                                val trimmed = urlInput.trim()
                                if (trimmed.isNotEmpty() && YouTubeUrlHelper.parseAndValidate(trimmed) == null) {
                                    validationError = "Please enter a valid https:// YouTube video or playlist URL."
                                } else {
                                    onSaveExercise(exercise.copy(youtubeUrl = trimmed, notes = notesInput.trim()))
                                    showEditVideoDialog = false
                                }
                            },
                            modifier = Modifier.testTag("save_form_guide_button")
                        ) { Text("Save") }
                    }
                }
            }
        }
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
    badge: MuscleAnatomyBadge
) {
    val ext = LocalScienceLiftColors.current
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(7.dp),
        modifier = Modifier
            .width(102.dp)
            .testTag("muscle_badge_${badge.anatomyKey}")
    ) {
        Surface(
            color = Color(0xFF1C222B),
            border = BorderStroke(1.dp, ext.cardBorder),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.size(92.dp)
        ) {
            Image(
                painter = painterResource(id = drawableForAnatomyKey(badge.anatomyKey)),
                contentDescription = "${badge.label} muscle anatomy",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(38.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = badge.label,
                style = MaterialTheme.typography.titleSmall.copy(lineHeight = 17.sp),
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        Surface(
            color = if (badge.isPrimary) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
            shape = RoundedCornerShape(20.dp)
        ) {
            Text(
                text = if (badge.isPrimary) "PRIMARY" else "SECONDARY",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = if (badge.isPrimary) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
            )
        }
    }
}

private object WebViewPlaybackHealth {
    @Volatile
    var rendererFailed: Boolean = false
}

private fun isSoftwareRenderedEmulator(): Boolean {
    val fingerprint = Build.FINGERPRINT.lowercase(Locale.US)
    val model = Build.MODEL.lowercase(Locale.US)
    val hardware = Build.HARDWARE.lowercase(Locale.US)
    val product = Build.PRODUCT.lowercase(Locale.US)
    return fingerprint.contains("generic") ||
        fingerprint.contains("emulator") ||
        hardware.contains("ranchu") ||
        hardware.contains("goldfish") ||
        model.contains("emulator") ||
        model.contains("android sdk built for") ||
        product.contains("sdk_gphone") ||
        product.contains("emulator")
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun EmbeddedYouTubePlayer(
    media: ValidatedYouTubeMedia,
    exerciseId: String,
    exerciseName: String
) {
    val context = LocalContext.current
    val html = remember(media.embedUrl) { YouTubeUrlHelper.buildSafeEmbedHtml(media, autoplay = true) }
    val posterUrl = remember(media.thumbnailUrl, exerciseId, exerciseName) {
        media.thumbnailUrl ?: com.example.data.ExerciseCatalogData.poseImageUrlsFor(exerciseId, exerciseName)?.first
    }
    var isEmbeddedActive by remember(media.embedUrl) { mutableStateOf(false) }
    var retryNonce by remember(media.embedUrl) { mutableIntStateOf(0) }
    var isLoading by remember(media.embedUrl, retryNonce, isEmbeddedActive) { mutableStateOf(isEmbeddedActive) }
    var rendererCrashed by remember(media.embedUrl, retryNonce) {
        mutableStateOf(WebViewPlaybackHealth.rendererFailed)
    }

    LaunchedEffect(media.embedUrl, retryNonce, isEmbeddedActive) {
        if (!isEmbeddedActive) return@LaunchedEffect
        delay(4_000L)
        isLoading = false
    }

    val openExternally: () -> Unit = {
        runCatching {
            context.startActivity(
                Intent(Intent.ACTION_VIEW, Uri.parse(media.openInYouTubeUrl))
            )
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        if (!isEmbeddedActive || rendererCrashed) {
            // Instant, zero-WebView click-to-play video poster card
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFF0B0F14))
                    .clickable {
                        if (WebViewPlaybackHealth.rendererFailed || rendererCrashed) {
                            openExternally()
                        } else {
                            isLoading = true
                            isEmbeddedActive = true
                        }
                    }
                    .testTag("play_form_video_poster"),
                contentAlignment = Alignment.Center
            ) {
                if (!posterUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = ImageRequest.Builder(context)
                            .data(posterUrl)
                            .crossfade(true)
                            .build(),
                        contentDescription = "$exerciseName form video preview",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                // Scrim for crisp contrast over YouTube thumbnail
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.Black.copy(alpha = 0.25f),
                                    Color.Black.copy(alpha = 0.35f),
                                    Color.Black.copy(alpha = 0.72f)
                                )
                            )
                        )
                )

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(16.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.94f),
                        shadowElevation = 6.dp,
                        modifier = Modifier.size(60.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = if (rendererCrashed) "Watch on YouTube" else "Play form video",
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(34.dp)
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = Color.Black.copy(alpha = 0.65f)
                    ) {
                        Text(
                            text = if (rendererCrashed) {
                                "Tap to watch in YouTube"
                            } else {
                                "Tap to play form demo"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                        )
                    }
                }
            }
        } else {
            key(media.embedUrl, retryNonce) {
                val destroyedFlag = remember(media.embedUrl, retryNonce) { AtomicBoolean(false) }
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
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                                setRendererPriorityPolicy(WebView.RENDERER_PRIORITY_IMPORTANT, false)
                            }
                            if (isSoftwareRenderedEmulator()) {
                                setLayerType(View.LAYER_TYPE_SOFTWARE, null)
                            }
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

                                override fun onReceivedError(
                                    view: WebView?,
                                    request: WebResourceRequest?,
                                    error: WebResourceError?
                                ) {
                                    super.onReceivedError(view, request, error)
                                    if (request?.isForMainFrame == true) {
                                        isLoading = false
                                    }
                                }

                                override fun onRenderProcessGone(
                                    view: WebView?,
                                    detail: RenderProcessGoneDetail?
                                ): Boolean {
                                    WebViewPlaybackHealth.rendererFailed = true
                                    isLoading = false
                                    rendererCrashed = true
                                    isEmbeddedActive = false
                                    if (destroyedFlag.compareAndSet(false, true)) {
                                        runCatching {
                                            (view?.parent as? ViewGroup)?.removeView(view)
                                            view?.webChromeClient = null
                                            view?.destroy()
                                        }
                                    }
                                    return true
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
                        if (!destroyedFlag.get() && webView.tag != media.embedUrl) {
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
                        if (destroyedFlag.compareAndSet(false, true)) {
                            runCatching {
                                webView.stopLoading()
                                webView.webViewClient = WebViewClient()
                                webView.webChromeClient = null
                                webView.loadUrl("about:blank")
                                webView.onPause()
                                webView.removeAllViews()
                                webView.destroy()
                            }
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }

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
}
