package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Comment
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PersonRemove
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.ExportService
import com.example.data.PublicProfile
import com.example.data.SocialComment
import com.example.data.SocialPost
import com.example.data.SocialVisibility
import com.example.data.UnitSystem
import com.example.data.UserProfile
import com.example.data.WorkoutProgram
import com.example.data.WorkoutSession
import com.example.ui.theme.LocalScienceLiftColors
import com.example.ui.theme.MonoMetricSmall

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FriendsSocialScreen(
    currentUid: String,
    profile: UserProfile?,
    activeProgram: WorkoutProgram?,
    latestWorkout: WorkoutSession?,
    friendProfiles: List<PublicProfile>,
    friendsFeed: List<SocialPost>,
    communityFeed: List<SocialPost>,
    selectedPostForComments: SocialPost?,
    comments: List<SocialComment>,
    unitSystem: UnitSystem,
    onAddFriendCode: (String) -> Unit,
    onRemoveFriend: (String) -> Unit = {},
    onShareWorkout: (WorkoutSession, String, SocialVisibility) -> Unit,
    onShareRoutine: (WorkoutProgram, String, SocialVisibility) -> Unit,
    onToggleKudos: (SocialPost) -> Unit,
    onOpenComments: (SocialPost?) -> Unit,
    onPostComment: (SocialPost, String) -> Unit,
    onCloneRoutine: (SocialPost) -> Unit,
    onDeletePost: (String) -> Unit,
    isDemoMode: Boolean = false,
    onSwitchToGoogleSignIn: () -> Unit = {}
) {
    val ext = LocalScienceLiftColors.current
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current

    var feedTab by remember { mutableIntStateOf(0) }
    var showAddFriendDialog by remember { mutableStateOf(false) }
    var showComposerDialog by remember { mutableStateOf(false) }
    var pendingRemoveFriend by remember { mutableStateOf<PublicProfile?>(null) }

    val posts = if (feedTab == 0) friendsFeed else communityFeed

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp)
                .testTag("friends_list"),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header & Friend Code Banner
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Friends & Motivation", style = MaterialTheme.typography.headlineLarge)
                        Text(
                            "Share workouts, cheer PRs, and clone routines",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = { showAddFriendDialog = true },
                        modifier = Modifier.testTag("add_friend_button")
                    ) {
                        Icon(Icons.Default.PersonAdd, contentDescription = "Add friend by code", tint = MaterialTheme.colorScheme.primary)
                    }
                }
            }

            if (isDemoMode) {
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                "Local Demo Mode Active",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                "Live friend codes, kudos, comments, and shared community feeds require a Google account for cloud sync.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Button(
                                onClick = onSwitchToGoogleSignIn,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("friends_demo_sign_in_button")
                            ) {
                                Text("Sign in with Google")
                            }
                        }
                    }
                }
            }

            // My Friend Code Card + Quick Share Post CTA
            item {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, ext.cardBorder),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text("YOUR FRIEND CODE", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(
                                    text = profile?.friendCode?.ifBlank { "Loading..." } ?: "Loading...",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                OutlinedButton(
                                    onClick = {
                                        profile?.friendCode?.let { code ->
                                            clipboard.setText(AnnotatedString(code))
                                        }
                                    }
                                ) {
                                    Icon(Icons.Default.ContentCopy, null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Copy")
                                }
                                Button(
                                    onClick = { showComposerDialog = true },
                                    modifier = Modifier.testTag("open_share_composer_button")
                                ) {
                                    Icon(Icons.Default.Share, null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Share")
                                }
                            }
                        }
                    }
                }
            }

            // Connected Friends Horizontal Strip
            if (friendProfiles.isNotEmpty()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Training Partners (${friendProfiles.size})", style = MaterialTheme.typography.titleSmall)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(friendProfiles, key = { it.userId }) { fp ->
                                Surface(
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, ext.cardBorder),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.width(178.dp)
                                ) {
                                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = fp.displayName,
                                                style = MaterialTheme.typography.titleSmall,
                                                maxLines = 1,
                                                modifier = Modifier.weight(1f)
                                            )
                                            IconButton(
                                                onClick = { pendingRemoveFriend = fp },
                                                modifier = Modifier
                                                    .size(32.dp)
                                                    .testTag("remove_friend_${fp.userId}")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.PersonRemove,
                                                    contentDescription = "Remove ${fp.displayName}",
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        }
                                        Text("${fp.totalWorkouts} workouts • ${fp.currentStreakDays}d streak", style = MaterialTheme.typography.bodySmall, color = ext.emerald)
                                        Text(fp.friendCode, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Feed Tabs: Friends & Mine vs Community
            item {
                TabRow(selectedTabIndex = feedTab, containerColor = MaterialTheme.colorScheme.background) {
                    Tab(
                        selected = feedTab == 0,
                        onClick = { feedTab = 0 },
                        text = { Text("Friends Feed (${friendsFeed.size})", maxLines = 1, overflow = TextOverflow.Ellipsis) }
                    )
                    Tab(
                        selected = feedTab == 1,
                        onClick = { feedTab = 1 },
                        text = { Text("Community (${communityFeed.size})", maxLines = 1, overflow = TextOverflow.Ellipsis) }
                    )
                }
            }

            if (posts.isEmpty()) {
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, ext.cardBorder),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text("No shared sessions here yet", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Share your latest workout or active 5-Day ULPPL split to inspire friends and start a streak together.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Button(onClick = { showComposerDialog = true }) {
                                Text("Share Routine or Workout")
                            }
                        }
                    }
                }
            } else {
                items(posts, key = { it.id.ifBlank { it.workoutTitle + it.authorId } }) { post ->
                    val hasKudos = currentUid in post.kudosUids
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, ext.cardBorder),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Surface(
                                        color = MaterialTheme.colorScheme.primaryContainer,
                                        shape = CircleShape,
                                        modifier = Modifier.size(38.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                text = post.authorName.take(1).uppercase(),
                                                style = MaterialTheme.typography.titleMedium,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                    Column {
                                        Text(post.authorName, style = MaterialTheme.typography.titleSmall)
                                        Text(
                                            text = "${post.postType.replace("_", " ")} • ${post.visibility}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                if (post.authorId == currentUid) {
                                    IconButton(onClick = { onDeletePost(post.id) }) {
                                        Icon(Icons.Default.Delete, contentDescription = "Delete post", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }

                            Text(post.workoutTitle, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                            if (post.caption.isNotBlank()) {
                                Text(post.caption, style = MaterialTheme.typography.bodyMedium)
                            }

                            // Stats Row
                            if (post.totalVolumeLbs > 0 || post.prCount > 0) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    if (post.totalVolumeLbs > 0) {
                                        Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = RoundedCornerShape(8.dp)) {
                                            Text(
                                                "${formatCompactVolume(unitSystem.fromLbs(post.totalVolumeLbs))} ${unitSystem.suffix}",
                                                style = MonoMetricSmall,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                            )
                                        }
                                    }
                                    if (post.durationMinutes > 0) {
                                        Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = RoundedCornerShape(8.dp)) {
                                            Text(
                                                "${post.durationMinutes} min",
                                                style = MonoMetricSmall,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                            )
                                        }
                                    }
                                    if (post.prCount > 0) {
                                        Surface(color = ext.prGoldSurface, border = BorderStroke(1.dp, ext.prGoldBorder), shape = RoundedCornerShape(8.dp)) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Icon(Icons.Default.EmojiEvents, null, tint = ext.prGold, modifier = Modifier.size(13.dp))
                                                Text("${post.prCount} PR", style = MaterialTheme.typography.labelSmall, color = ext.prGold)
                                            }
                                        }
                                    }
                                }
                            }

                            HorizontalDivider(color = ext.cardBorder)

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                                    Row(
                                        modifier = Modifier
                                            .clickable { onToggleKudos(post) }
                                            .padding(vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Icon(
                                            Icons.Default.LocalFireDepartment,
                                            contentDescription = "Send kudos",
                                            tint = if (hasKudos) ext.prGold else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Text(
                                            "${post.kudosUids.size}",
                                            style = MonoMetricSmall,
                                            color = if (hasKudos) ext.prGold else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Row(
                                        modifier = Modifier
                                            .clickable { onOpenComments(post) }
                                            .padding(vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Icon(Icons.AutoMirrored.Filled.Comment, contentDescription = "Comments", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(19.dp))
                                        Text("${post.commentCount}", style = MonoMetricSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }

                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    if (post.routineSnapshot != null) {
                                        OutlinedButton(
                                            onClick = { onCloneRoutine(post) },
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                        ) {
                                            Icon(Icons.Default.Download, null, modifier = Modifier.size(15.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Clone", style = MaterialTheme.typography.labelMedium)
                                        }
                                    }
                                    IconButton(
                                        onClick = {
                                            ExportService.shareTextSummary(
                                                context,
                                                "ScienceLift — ${post.workoutTitle}",
                                                "${post.authorName} completed ${post.workoutTitle} on ScienceLift! ${post.caption}"
                                            )
                                        }
                                    ) {
                                        Icon(Icons.Default.Share, contentDescription = "Share externally", modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(16.dp)) }
        }
    }

    if (showAddFriendDialog) {
        var codeInput by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddFriendDialog = false },
            title = { Text("Add Training Partner") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Enter your friend's ScienceLift code (e.g. SL-7K4M).", style = MaterialTheme.typography.bodySmall)
                    OutlinedTextField(
                        value = codeInput,
                        onValueChange = { codeInput = it.uppercase().take(20) },
                        label = { Text("Friend Code") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = codeInput.trim().length >= 4,
                    onClick = {
                        onAddFriendCode(codeInput.trim())
                        showAddFriendDialog = false
                    }
                ) { Text("Connect") }
            },
            dismissButton = { TextButton(onClick = { showAddFriendDialog = false }) { Text("Cancel") } }
        )
    }

    pendingRemoveFriend?.let { friend ->
        AlertDialog(
            onDismissRequest = { pendingRemoveFriend = null },
            title = { Text("Remove Training Partner?") },
            text = { Text("Remove ${friend.displayName} from your friends list? You can always reconnect later with their friend code.") },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    onClick = {
                        onRemoveFriend(friend.userId)
                        pendingRemoveFriend = null
                    }
                ) { Text("Remove") }
            },
            dismissButton = {
                TextButton(onClick = { pendingRemoveFriend = null }) { Text("Cancel") }
            }
        )
    }

    if (showComposerDialog) {
        var shareRoutine by remember { mutableStateOf(latestWorkout == null) }
        var caption by remember { mutableStateOf("") }
        var visibility by remember { mutableStateOf(SocialVisibility.FRIENDS) }

        AlertDialog(
            onDismissRequest = { showComposerDialog = false },
            title = { Text("Share to Feed") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    @OptIn(ExperimentalLayoutApi::class)
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (latestWorkout != null) {
                            FilterChip(
                                selected = !shareRoutine,
                                onClick = { shareRoutine = false },
                                label = { Text("Latest Workout", maxLines = 1, softWrap = false) }
                            )
                        }
                        if (activeProgram != null) {
                            FilterChip(
                                selected = shareRoutine,
                                onClick = { shareRoutine = true },
                                label = { Text("My Routine", maxLines = 1, softWrap = false) }
                            )
                        }
                    }
                    @OptIn(ExperimentalLayoutApi::class)
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        SocialVisibility.entries.forEach { vis ->
                            FilterChip(
                                selected = visibility == vis,
                                onClick = { visibility = vis },
                                label = { Text(vis.label, maxLines = 1, softWrap = false) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = caption,
                        onValueChange = { caption = it.take(400) },
                        label = { Text("Add a motivational note...") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (shareRoutine && activeProgram != null) {
                            onShareRoutine(activeProgram, caption, visibility)
                        } else if (latestWorkout != null) {
                            onShareWorkout(latestWorkout, caption, visibility)
                        }
                        showComposerDialog = false
                    }
                ) { Text("Post") }
            },
            dismissButton = { TextButton(onClick = { showComposerDialog = false }) { Text("Cancel") } }
        )
    }

    selectedPostForComments?.let { post ->
        var commentText by remember { mutableStateOf("") }
        ModalBottomSheet(onDismissRequest = { onOpenComments(null) }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .navigationBarsPadding(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Comments on ${post.workoutTitle}", style = MaterialTheme.typography.titleLarge)
                LazyColumn(modifier = Modifier.height(220.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (comments.isEmpty()) {
                        item {
                            Text("Be the first to drop some encouragement!", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    } else {
                        items(comments, key = { it.id.ifBlank { it.text } }) { c ->
                            Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Text(c.authorName, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                    Text(c.text, style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = commentText,
                        onValueChange = { commentText = it.take(300) },
                        placeholder = { Text("Write a comment...") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = {
                            if (commentText.isNotBlank()) {
                                onPostComment(post, commentText)
                                commentText = ""
                            }
                        }
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Post comment", tint = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }
    }
}
