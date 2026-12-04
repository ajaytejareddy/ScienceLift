package com.example.ui

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.CachePolicy
import coil.request.ImageRequest
import com.example.data.ExerciseCatalogData
import com.example.ui.theme.LocalScienceLiftColors
import kotlinx.coroutines.delay

/**
 * Reusable exercise visual thumbnail that loads public-domain open-source HTTPS pose imagery
 * cached via Coil, with instant offline/error fallback to ScienceLift's bundled anatomy diagram.
 */
@Composable
fun ExerciseThumbnail(
    exerciseId: String,
    exerciseName: String,
    primaryMuscle: String,
    fallbackKey: String = "",
    size: Dp = 56.dp,
    cornerRadius: Dp = 12.dp,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val fallbackRes = remember(exerciseId, exerciseName, primaryMuscle, fallbackKey) {
        drawableForExercise(
            exerciseId = exerciseId,
            exerciseName = exerciseName,
            primaryMuscle = primaryMuscle,
            fallbackKey = fallbackKey
        )
    }
    val poseUrl = remember(exerciseId, exerciseName) {
        ExerciseCatalogData.poseImageUrlsFor(exerciseId, exerciseName)?.first
    }
    val shape = RoundedCornerShape(cornerRadius)

    if (poseUrl.isNullOrBlank()) {
        Image(
            painter = painterResource(id = fallbackRes),
            contentDescription = exerciseName,
            contentScale = ContentScale.Crop,
            modifier = modifier
                .size(size)
                .clip(shape)
        )
    } else {
        val fallbackPainter = painterResource(id = fallbackRes)
        val request = remember(poseUrl, context) {
            ImageRequest.Builder(context)
                .data(poseUrl)
                .crossfade(true)
                .diskCachePolicy(CachePolicy.ENABLED)
                .memoryCachePolicy(CachePolicy.ENABLED)
                .build()
        }
        AsyncImage(
            model = request,
            contentDescription = exerciseName,
            placeholder = fallbackPainter,
            error = fallbackPainter,
            fallback = fallbackPainter,
            contentScale = ContentScale.Crop,
            modifier = modifier
                .size(size)
                .clip(shape)
        )
    }
}

/**
 * Animated 2-frame open-source exercise pose demonstration card (Start -> Peak/Finish)
 * used on Form Guide screens when no custom YouTube video is configured, with automatic
 * offline fallback to ScienceLift's bundled muscle anatomy diagram.
 */
@Composable
fun ExercisePoseDemoCard(
    exerciseId: String,
    exerciseName: String,
    primaryMuscle: String,
    fallbackKey: String = "",
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val ext = LocalScienceLiftColors.current
    val posePair = remember(exerciseId, exerciseName) {
        ExerciseCatalogData.poseImageUrlsFor(exerciseId, exerciseName)
    }
    val fallbackRes = remember(exerciseId, exerciseName, primaryMuscle, fallbackKey) {
        drawableForExercise(exerciseId, exerciseName, primaryMuscle, fallbackKey)
    }
    var isPlaying by remember(exerciseId, exerciseName) { mutableStateOf(true) }
    var frameIndex by remember(exerciseId, exerciseName) { mutableIntStateOf(0) }

    LaunchedEffect(isPlaying, posePair) {
        if (posePair != null && isPlaying) {
            while (true) {
                delay(1450L)
                frameIndex = (frameIndex + 1) % 2
            }
        }
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("exercise_pose_demo_card"),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, ext.cardBorder)
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(210.dp)
                    .background(MaterialTheme.colorScheme.surfaceVariant)
            ) {
                val fallbackPainter = painterResource(id = fallbackRes)
                if (posePair != null) {
                    val activeUrl = if (frameIndex == 0) posePair.first else posePair.second
                    Crossfade(
                        targetState = activeUrl,
                        animationSpec = tween(durationMillis = 360),
                        label = "pose_frame_crossfade"
                    ) { url ->
                        val req = remember(url, context) {
                            ImageRequest.Builder(context)
                                .data(url)
                                .diskCachePolicy(CachePolicy.ENABLED)
                                .memoryCachePolicy(CachePolicy.ENABLED)
                                .build()
                        }
                        AsyncImage(
                            model = req,
                            contentDescription = "$exerciseName demonstration frame ${frameIndex + 1}",
                            placeholder = fallbackPainter,
                            error = fallbackPainter,
                            fallback = fallbackPainter,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    Surface(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(12.dp),
                        shape = RoundedCornerShape(8.dp),
                        color = Color.Black.copy(alpha = 0.65f)
                    ) {
                        Text(
                            text = if (frameIndex == 0) "Start Position" else "Peak / Finish",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                    Surface(
                        onClick = { isPlaying = !isPlaying },
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(12.dp)
                            .testTag("pose_demo_toggle_btn"),
                        shape = CircleShape,
                        color = Color.Black.copy(alpha = 0.72f),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.2f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = if (isPlaying) "Pause pose preview" else "Play pose preview",
                                tint = Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = if (isPlaying) "Pause" else "Animate",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                } else {
                    Image(
                        painter = fallbackPainter,
                        contentDescription = exerciseName,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = if (posePair != null) "Animated Form Reference (Start ↔ Finish)" else "Target Muscle Anatomy Reference",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (posePair != null) {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        repeat(2) { idx ->
                            Box(
                                modifier = Modifier
                                    .size(if (idx == frameIndex) 8.dp else 6.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (idx == frameIndex) MaterialTheme.colorScheme.primary
                                        else ext.cardBorder
                                    )
                            )
                        }
                    }
                }
            }
        }
    }
}
