package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AiProgressReview
import com.example.ui.theme.LocalScienceLiftColors
import com.example.ui.theme.MonoMetricMedium
import com.example.viewmodel.AiStreamState
import com.example.viewmodel.AiUsageQuota
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

internal fun formatReviewDateLabel(review: AiProgressReview, nowMillis: Long = System.currentTimeMillis()): String {
    val tsMillis = review.createdAt?.toDate()?.time
        ?: review.updatedAt?.toDate()?.time
        ?: return "Saved review"
    val diffDays = ((nowMillis - tsMillis) / (24L * 60L * 60L * 1000L)).coerceAtLeast(0L)
    val datePart = SimpleDateFormat("MMM d, yyyy", Locale.US).format(Date(tsMillis))
    return when {
        diffDays == 0L -> "Today • ${SimpleDateFormat("h:mm a", Locale.US).format(Date(tsMillis))}"
        diffDays == 1L -> "Yesterday • $datePart"
        diffDays < 7L -> "${diffDays}d ago • $datePart"
        else -> "${diffDays / 7L}w ago • $datePart"
    }
}

@Composable
fun AiCoachScreen(
    reviews: List<AiProgressReview>,
    isGeneratingReview: Boolean,
    reviewError: String?,
    chatHistory: List<Pair<Boolean, String>>,
    chatState: AiStreamState,
    onGenerateReview: () -> Unit,
    onApplyRecommendation: (AiProgressReview, Int) -> Unit,
    onAskCoach: (String) -> Unit,
    onBack: () -> Unit,
    onDeleteReview: (String) -> Unit = {},
    aiQuota: AiUsageQuota = AiUsageQuota(workoutsLoggedCount = 1),
    isDemoMode: Boolean = false,
    onSwitchToGoogleSignIn: () -> Unit = {}
) {
    BackHandler { onBack() }

    val ext = LocalScienceLiftColors.current
    var selectedTab by remember { mutableIntStateOf(0) }
    var questionInput by remember { mutableStateOf("") }
    var pendingDeleteReview by remember { mutableStateOf<AiProgressReview?>(null) }
    val reviewsListState = rememberLazyListState()
    var lastTopReviewId by remember { mutableStateOf(reviews.firstOrNull()?.id) }

    LaunchedEffect(reviews.firstOrNull()?.id) {
        val newestId = reviews.firstOrNull()?.id
        if (!newestId.isNullOrBlank() && newestId != lastTopReviewId) {
            reviewsListState.animateScrollToItem(0)
        }
        lastTopReviewId = newestId
    }

    pendingDeleteReview?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDeleteReview = null },
            title = { Text("Delete progress review?") },
            text = {
                Text(
                    "Remove \"${target.headline}\" from your history? You can generate a fresh adaptive review for this week right after.",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteReview(target.id)
                        pendingDeleteReview = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag("confirm_delete_ai_review_button")
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteReview = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Top Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 640.dp)
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
            }
            Icon(Icons.Default.AutoAwesome, null, tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(8.dp))
            Column {
                Text("ScienceLift AI Coach", style = MaterialTheme.typography.titleLarge)
                Text(
                    "Powered by Gemini • Evidence-Based Overload",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        TabRow(
            selectedTabIndex = selectedTab,
            containerColor = MaterialTheme.colorScheme.background,
            modifier = Modifier.widthIn(max = 640.dp)
        ) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                text = { Text("Progress Reviews (${reviews.size})", maxLines = 1, overflow = TextOverflow.Ellipsis) }
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                text = { Text("Ask Coach", maxLines = 1, overflow = TextOverflow.Ellipsis) }
            )
        }

        if (isDemoMode) {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 640.dp)
                    .padding(horizontal = 16.dp, vertical = 10.dp)
                    .testTag("ai_demo_signin_banner")
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            Icons.Default.Lock,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            "Sign in with Google for Live AI",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Text(
                        "Adaptive Progress Reviews and AI Coach chat are linked to your Google account so your logged training data syncs and fair usage limits apply.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(
                        onClick = onSwitchToGoogleSignIn,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.testTag("ai_sign_in_cta")
                    ) {
                        Text("Sign in with Google")
                    }
                }
            }
        }

        if (selectedTab == 0) {
            LazyColumn(
                state = reviewsListState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .widthIn(max = 640.dp)
                    .testTag("ai_reviews_list"),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    val canGenerate = !isGeneratingReview && !isDemoMode && aiQuota.canGenerateReview
                    val buttonLabel = when {
                        isDemoMode -> "Sign in to Generate Review"
                        !aiQuota.hasLoggedWorkouts -> "Log 1 Workout to Unlock Review"
                        aiQuota.weeklyReviewsRemaining <= 0 -> "Weekly Limit Reached (${aiQuota.weeklyReviewLimit}/${aiQuota.weeklyReviewLimit})"
                        else -> "Generate New Adaptive Review"
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Button(
                            onClick = onGenerateReview,
                            enabled = canGenerate,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("generate_ai_review_button")
                        ) {
                            if (isGeneratingReview) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    strokeWidth = 2.dp
                                )
                                Spacer(Modifier.width(10.dp))
                                Text("Analyzing training logs with Gemini...")
                            } else {
                                Icon(Icons.Default.AutoAwesome, null)
                                Spacer(Modifier.width(8.dp))
                                Text(buttonLabel, fontWeight = FontWeight.Bold)
                            }
                        }
                        if (!isDemoMode) {
                            val quotaCaption = when {
                                !aiQuota.hasLoggedWorkouts ->
                                    "Complete at least 1 workout session so Gemini can analyze real sets & loads."
                                aiQuota.weeklyReviewsRemaining <= 0 ->
                                    "You've used all ${aiQuota.weeklyReviewLimit} adaptive reviews in the last 7 days."
                                else ->
                                    "${aiQuota.weeklyReviewsRemaining} of ${aiQuota.weeklyReviewLimit} weekly adaptive reviews remaining"
                            }
                            Text(
                                text = quotaCaption,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier
                                    .padding(horizontal = 4.dp)
                                    .testTag("ai_review_quota_label")
                            )
                        }
                    }
                }

                if (!reviewError.isNullOrBlank()) {
                    item {
                        Surface(
                            color = MaterialTheme.colorScheme.error.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = reviewError,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                }

                if (reviews.isEmpty() && !isGeneratingReview) {
                    item {
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, ext.cardBorder),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(20.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = if (!isDemoMode && !aiQuota.hasLoggedWorkouts) {
                                        "Log your first workout to unlock AI reviews"
                                    } else {
                                        "Ready for your first AI review"
                                    },
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = if (!isDemoMode && !aiQuota.hasLoggedWorkouts) {
                                        "Finish at least one workout session first. Once you have real sets, weights, and RPE ratings logged, Gemini will build exact progressive overload recommendations for your split."
                                    } else {
                                        "Gemini inspects your active split, logged sets, RPE effort ratings, and weekly volume per muscle group to recommend exact progressive overload steps."
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                items(reviews, key = { it.id.ifBlank { it.headline } }) { review ->
                    val dateLabel = remember(review.id, review.createdAt, review.updatedAt) {
                        formatReviewDateLabel(review)
                    }
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)),
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = dateLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Surface(
                                        color = ext.emeraldSurface,
                                        border = BorderStroke(1.dp, ext.emeraldBorder),
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Text(
                                            text = "${review.readinessScore}/100",
                                            style = MonoMetricMedium,
                                            color = ext.emerald,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                        )
                                    }
                                    if (review.id.isNotBlank()) {
                                        IconButton(
                                            onClick = { pendingDeleteReview = review },
                                            modifier = Modifier.testTag("delete_ai_review_${review.id}")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.DeleteOutline,
                                                contentDescription = "Delete review",
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            Text(
                                text = review.headline,
                                style = MaterialTheme.typography.titleMedium
                            )

                            Text(
                                text = review.summary,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            review.recommendations.forEachIndexed { idx, rec ->
                                val actionBadge = when (rec.actionType.uppercase()) {
                                    "INCREASE_LOAD" -> "INCREASE LOAD"
                                    "ADD_VOLUME" -> "ADD VOLUME"
                                    "DELOAD" -> "DELOAD"
                                    "FORM_FOCUS" -> "FORM FOCUS"
                                    else -> rec.actionType.replace('_', ' ').uppercase()
                                }
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    border = BorderStroke(1.dp, if (rec.applied) ext.emeraldBorder else ext.cardBorder),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalAlignment = Alignment.Top
                                        ) {
                                            Text(
                                                text = rec.exerciseName,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                modifier = Modifier.weight(1f)
                                            )
                                            if (actionBadge.isNotBlank()) {
                                                Surface(
                                                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                                                    shape = RoundedCornerShape(8.dp)
                                                ) {
                                                    Text(
                                                        text = actionBadge,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.primary,
                                                        maxLines = 1,
                                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                                    )
                                                }
                                            }
                                        }
                                        if (rec.suggestedChange.isNotBlank()) {
                                            Surface(
                                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                                                shape = RoundedCornerShape(10.dp),
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Text(
                                                    text = rec.suggestedChange,
                                                    style = MaterialTheme.typography.labelLarge,
                                                    color = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                                )
                                            }
                                        }
                                        Text(
                                            text = rec.rationale,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        if (rec.applied) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Icon(Icons.Default.CheckCircle, null, tint = ext.emerald, modifier = Modifier.size(16.dp))
                                                Text("Applied to next session", style = MaterialTheme.typography.labelSmall, color = ext.emerald)
                                            }
                                        } else {
                                            OutlinedButton(
                                                onClick = { onApplyRecommendation(review, idx) },
                                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                                            ) {
                                                Text("Apply to Split")
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } else {
            // Streaming AI Science Coach Chat
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .widthIn(max = 640.dp)
                    .testTag("ai_coach_chat_list"),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (chatHistory.isEmpty()) {
                    item {
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, ext.cardBorder),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Ask Your Evidence-Based Coach", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "Try asking about progressive overload, exercise swaps for knee/shoulder comfort, deload timing, or optimal weekly volume.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                val isBusy = chatState is AiStreamState.Loading || chatState is AiStreamState.Streaming
                                val canSendQuestion = !isBusy && !isDemoMode && aiQuota.canAskCoach
                                listOf(
                                    "How should I progress my Back Squat this week?",
                                    "Is my hamstring vs quad volume balanced?",
                                    "When should I schedule a deload week?"
                                ).forEachIndexed { index, suggestion ->
                                    OutlinedButton(
                                        onClick = { onAskCoach(suggestion) },
                                        enabled = canSendQuestion,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("ai_suggested_prompt_$index")
                                    ) {
                                        Text(suggestion, style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                            }
                        }
                    }
                }

                items(chatHistory) { (isUser, message) ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
                    ) {
                        if (isUser) {
                            Surface(
                                color = MaterialTheme.colorScheme.primary,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.widthIn(max = 310.dp)
                            ) {
                                Text(
                                    text = message,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        } else {
                            Surface(
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, ext.cardBorder),
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.fillMaxWidth(0.94f)
                            ) {
                                CoachMarkdownText(
                                    markdown = message,
                                    modifier = Modifier.padding(14.dp)
                                )
                            }
                        }
                    }
                }

                when (chatState) {
                    is AiStreamState.Loading -> {
                        item {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                Text("Coach is thinking...", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                    is AiStreamState.Streaming -> {
                        item {
                            Surface(
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.fillMaxWidth(0.94f)
                            ) {
                                CoachMarkdownText(
                                    markdown = chatState.text,
                                    modifier = Modifier.padding(14.dp)
                                )
                            }
                        }
                    }
                    is AiStreamState.Error -> {
                        item {
                            Text(chatState.message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    else -> Unit
                }
            }

            val isStreamingOrLoading = chatState is AiStreamState.Loading || chatState is AiStreamState.Streaming
            val canAskNow = !isDemoMode && aiQuota.canAskCoach && !isStreamingOrLoading
            val chatQuotaText = when {
                isDemoMode -> "Sign in with Google to ask ScienceLift AI Coach"
                aiQuota.dailyChatRemaining <= 0 -> "Daily limit reached (${aiQuota.dailyChatLimit}/${aiQuota.dailyChatLimit}) • Resets tomorrow"
                else -> "${aiQuota.dailyChatRemaining} of ${aiQuota.dailyChatLimit} AI coach questions left today"
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 640.dp)
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = chatQuotaText,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (!isDemoMode && aiQuota.dailyChatRemaining <= 0) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier
                        .padding(horizontal = 4.dp)
                        .testTag("ai_chat_quota_label")
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = questionInput,
                        onValueChange = { questionInput = it },
                        enabled = !isDemoMode && aiQuota.canAskCoach,
                        placeholder = {
                            Text(
                                if (isDemoMode) "Sign in with Google to chat..."
                                else if (!aiQuota.canAskCoach) "Daily limit reached"
                                else "Ask about form, volume, or PRs..."
                            )
                        },
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("ai_coach_input")
                    )
                    IconButton(
                        onClick = {
                            if (questionInput.isNotBlank()) {
                                onAskCoach(questionInput)
                                questionInput = ""
                            }
                        },
                        enabled = canAskNow,
                        modifier = Modifier.testTag("ai_coach_send_button")
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.Send,
                            contentDescription = "Send question",
                            tint = if (canAskNow) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}
