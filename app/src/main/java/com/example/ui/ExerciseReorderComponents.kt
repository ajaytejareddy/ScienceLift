package com.example.ui

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitLongPressOrCancellation
import androidx.compose.foundation.gestures.awaitVerticalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DragIndicator
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.example.data.ExerciseReorderHelper
import com.example.ui.theme.LocalScienceLiftColors
import com.example.ui.theme.MonoMetricSmall
import com.example.viewmodel.LoggedExerciseDraft
import kotlinx.coroutines.CancellationException

/**
 * Reusable vertical reorder container supporting:
 * 1. Immediate vertical drag when grabbing any item's [handleModifier] grip (no long-press delay).
 * 2. Long-press and drag anywhere on a card (preserves normal parent scrolling & card clicks).
 *
 * Gesture tracking runs on the stationary parent [Column] so coordinate frames never jump when
 * child slots swap underneath the user's finger.
 */
@Composable
fun <T> DraggableReorderColumn(
    items: List<T>,
    itemKey: (Int, T) -> Any,
    onMove: (fromIndex: Int, toIndex: Int) -> Unit,
    modifier: Modifier = Modifier,
    itemSpacing: Dp = 12.dp,
    dragEnabled: Boolean = true,
    onDragStart: () -> Unit = {},
    onDragEnd: () -> Unit = {},
    onDragCancel: () -> Unit = {},
    itemContent: @Composable (
        index: Int,
        item: T,
        isDragging: Boolean,
        dragTranslationY: Float,
        handleModifier: Modifier
    ) -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val spacingPx = with(density) { itemSpacing.toPx() }
    val handleHitPadPx = with(density) { 8.dp.toPx() }

    val latestItems by rememberUpdatedState(items)
    val latestDragEnabled by rememberUpdatedState(dragEnabled)
    val latestOnMove by rememberUpdatedState(onMove)
    val latestOnDragStart by rememberUpdatedState(onDragStart)
    val latestOnDragEnd by rememberUpdatedState(onDragEnd)
    val latestOnDragCancel by rememberUpdatedState(onDragCancel)

    var draggedIndex by remember { mutableStateOf<Int?>(null) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }
    var columnCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    val rowTops = remember { mutableStateMapOf<Int, Float>() }
    val rowHeights = remember { mutableStateMapOf<Int, Float>() }
    val handleRects = remember { mutableStateMapOf<Int, Rect>() }

    LaunchedEffect(items.size) {
        rowTops.keys.filter { it >= items.size }.forEach { rowTops.remove(it) }
        rowHeights.keys.filter { it >= items.size }.forEach { rowHeights.remove(it) }
        handleRects.keys.filter { it >= items.size }.forEach { handleRects.remove(it) }
        if (draggedIndex != null && draggedIndex!! !in items.indices) {
            draggedIndex = null
            dragOffsetY = 0f
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .onGloballyPositioned { columnCoords = it }
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    if (!latestDragEnabled || latestItems.size <= 1) return@awaitEachGesture

                    val handleHitIdx = latestItems.indices.firstOrNull { idx ->
                        val rect = handleRects[idx] ?: return@firstOrNull false
                        down.position.x in (rect.left - handleHitPadPx)..(rect.right + handleHitPadPx) &&
                            down.position.y in (rect.top - handleHitPadPx)..(rect.bottom + handleHitPadPx)
                    }

                    val startIdx: Int
                    var initialDeltaY = 0f

                    if (handleHitIdx != null) {
                        val dragStart = awaitVerticalTouchSlopOrCancellation(down.id) { change, overSlop ->
                            change.consume()
                            initialDeltaY = overSlop
                        } ?: return@awaitEachGesture
                        if (!dragStart.pressed) return@awaitEachGesture
                        startIdx = handleHitIdx
                    } else {
                        val longPress = awaitLongPressOrCancellation(down.id) ?: return@awaitEachGesture
                        val cardHitIdx = latestItems.indices.firstOrNull { idx ->
                            val top = rowTops[idx] ?: return@firstOrNull false
                            val height = rowHeights[idx] ?: return@firstOrNull false
                            longPress.position.y in top..(top + height)
                        } ?: return@awaitEachGesture
                        startIdx = cardHitIdx
                    }

                    draggedIndex = startIdx
                    dragOffsetY = initialDeltaY
                    latestOnDragStart()
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)

                    var cancelled = false
                    try {
                        val completed = drag(down.id) { change ->
                            val currentIdx = draggedIndex ?: return@drag
                            val deltaY = change.positionChange().y
                            change.consume()
                            if (deltaY == 0f) return@drag

                            dragOffsetY += deltaY

                            val count = latestItems.size
                            if (count <= 1 || currentIdx !in 0 until count) return@drag

                            val firstTop = rowTops[0] ?: 0f
                            val lastIdx = count - 1
                            val lastBottom = (rowTops[lastIdx] ?: 0f) + (rowHeights[lastIdx] ?: 140f)
                            val currentTop = rowTops[currentIdx] ?: 0f
                            val currentHeight = rowHeights[currentIdx] ?: 140f

                            val minOffset = (firstTop - currentTop) - currentHeight * 0.25f
                            val maxOffset = (lastBottom - (currentTop + currentHeight)) + currentHeight * 0.25f
                            dragOffsetY = dragOffsetY.coerceIn(minOffset, maxOffset)

                            val draggedCenterY = currentTop + currentHeight / 2f + dragOffsetY

                            if (currentIdx > 0) {
                                val prevIdx = currentIdx - 1
                                val prevTop = rowTops[prevIdx] ?: 0f
                                val prevHeight = rowHeights[prevIdx] ?: 140f
                                val prevMidY = prevTop + prevHeight / 2f
                                if (draggedCenterY < prevMidY) {
                                    latestOnMove(currentIdx, prevIdx)
                                    // Keep height/top estimates synchronized before next layout frame
                                    rowHeights[prevIdx] = currentHeight
                                    rowHeights[currentIdx] = prevHeight
                                    rowTops[currentIdx] = prevTop + currentHeight + spacingPx
                                    dragOffsetY += (prevHeight + spacingPx)
                                    draggedIndex = prevIdx
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    return@drag
                                }
                            }

                            if (currentIdx < lastIdx) {
                                val nextIdx = currentIdx + 1
                                val nextTop = rowTops[nextIdx] ?: 0f
                                val nextHeight = rowHeights[nextIdx] ?: 140f
                                val nextMidY = nextTop + nextHeight / 2f
                                if (draggedCenterY > nextMidY) {
                                    latestOnMove(currentIdx, nextIdx)
                                    rowHeights[currentIdx] = nextHeight
                                    rowHeights[nextIdx] = currentHeight
                                    rowTops[nextIdx] = currentTop + nextHeight + spacingPx
                                    dragOffsetY -= (nextHeight + spacingPx)
                                    draggedIndex = nextIdx
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                            }
                        }
                        if (!completed) {
                            cancelled = true
                        }
                    } catch (e: CancellationException) {
                        cancelled = true
                        throw e
                    } finally {
                        draggedIndex = null
                        dragOffsetY = 0f
                        if (cancelled) {
                            latestOnDragCancel()
                        } else {
                            latestOnDragEnd()
                        }
                    }
                }
            },
        verticalArrangement = Arrangement.spacedBy(itemSpacing)
    ) {
        items.forEachIndexed { index, item ->
            val isDragging = draggedIndex == index
            val currentKey = itemKey(index, item)
            key(currentKey) {
                val handleModifier = Modifier.onGloballyPositioned { handleCoords ->
                    val parent = columnCoords
                    if (parent != null && parent.isAttached && handleCoords.isAttached) {
                        handleRects[index] = parent.localBoundingBoxOf(handleCoords, clipBounds = false)
                    }
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .zIndex(if (isDragging) 10f else 0f)
                        .onGloballyPositioned { coords ->
                            rowTops[index] = coords.positionInParent().y
                            rowHeights[index] = coords.size.height.toFloat()
                        }
                ) {
                    itemContent(
                        index,
                        item,
                        isDragging,
                        if (isDragging) dragOffsetY else 0f,
                        handleModifier
                    )
                }
            }
        }
    }
}

/**
 * Mid-workout bottom sheet allowing fast drag-and-drop or up/down reordering of exercises
 * (for example, when a bench or cable station is occupied), with an optional toggle to save
 * the new sequence permanently to the user's personal program template.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReorderActiveExercisesSheet(
    dayTitle: String,
    exercises: List<LoggedExerciseDraft>,
    canSaveToProgram: Boolean,
    differsFromProgramTemplate: Boolean,
    onDismiss: () -> Unit,
    onApplyOrder: (reordered: List<LoggedExerciseDraft>, saveToProgram: Boolean) -> Unit
) {
    val ext = LocalScienceLiftColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val initialKeys = remember(exercises) {
        ExerciseReorderHelper.stableExerciseKeys(exercises.map { it.exerciseId to it.name })
    }
    var workingItems by remember(exercises) {
        mutableStateOf(
            exercises.mapIndexed { idx, ex ->
                IndexedReorderExercise(
                    stableKey = initialKeys[idx],
                    exercise = ex
                )
            }
        )
    }
    var saveToProgram by remember { mutableStateOf(false) }

    val orderChangedFromCurrent = remember(workingItems, initialKeys) {
        workingItems.map { it.stableKey } != initialKeys
    }
    val canConfirm = orderChangedFromCurrent || (canSaveToProgram && saveToProgram && differsFromProgramTemplate)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Sheet Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Default.SwapVert,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Column {
                        Text(
                            text = "Reorder Exercises",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Drag handles or tap arrows • sets & progress stay intact",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (orderChangedFromCurrent) {
                    TextButton(
                        onClick = {
                            workingItems = exercises.mapIndexed { idx, ex ->
                                IndexedReorderExercise(stableKey = initialKeys[idx], exercise = ex)
                            }
                        },
                        modifier = Modifier.testTag("reorder_sheet_reset_button")
                    ) {
                        Text("Reset")
                    }
                }
            }

            // Scrollable Draggable Exercise List
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                DraggableReorderColumn(
                    items = workingItems,
                    itemKey = { _, entry -> entry.stableKey },
                    itemSpacing = 10.dp,
                    onMove = { from, to ->
                        workingItems = ExerciseReorderHelper.moveItem(workingItems, from, to)
                    },
                    modifier = Modifier
                        .padding(vertical = 4.dp)
                        .testTag("active_reorder_exercise_list")
                ) { index, entry, isDragging, dragTranslationY, handleModifier ->
                    val ex = entry.exercise
                    val scale by animateFloatAsState(
                        targetValue = if (isDragging) 1.025f else 1f,
                        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                        label = "reorder_row_scale"
                    )
                    val elevation by animateDpAsState(
                        targetValue = if (isDragging) 10.dp else 0.dp,
                        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                        label = "reorder_row_elevation"
                    )
                    val cardBg = when {
                        isDragging -> MaterialTheme.colorScheme.surfaceVariant
                        ex.allDone -> ext.emeraldSurface
                        else -> MaterialTheme.colorScheme.background
                    }
                    val borderColor = when {
                        isDragging -> MaterialTheme.colorScheme.primary
                        ex.allDone -> ext.emeraldBorder
                        else -> ext.cardBorder
                    }

                    Surface(
                        color = cardBg,
                        border = BorderStroke(if (isDragging) 2.dp else 1.dp, borderColor),
                        shape = RoundedCornerShape(14.dp),
                        shadowElevation = elevation,
                        modifier = Modifier
                            .fillMaxWidth()
                            .graphicsLayer {
                                translationY = dragTranslationY
                                scaleX = scale
                                scaleY = scale
                            }
                            .testTag("active_reorder_row_${ex.exerciseId}")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            // Drag handle grip + position number
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = handleModifier
                                    .padding(horizontal = 4.dp, vertical = 6.dp)
                                    .testTag("active_reorder_handle_${ex.exerciseId}")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.DragIndicator,
                                    contentDescription = "Drag to reorder ${ex.name}",
                                    tint = if (isDragging) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = Modifier.size(22.dp)
                                )
                                Box(
                                    modifier = Modifier
                                        .size(22.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (isDragging) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.surfaceVariant
                                            }
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "${index + 1}",
                                        style = MonoMetricSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isDragging) {
                                            MaterialTheme.colorScheme.onPrimary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        }
                                    )
                                }
                            }

                            Image(
                                painter = painterResource(
                                    id = drawableForExercise(
                                        exerciseId = ex.exerciseId,
                                        exerciseName = ex.name,
                                        primaryMuscle = ex.primaryMuscle,
                                        fallbackKey = ex.thumbnailKey
                                    )
                                ),
                                contentDescription = ex.name,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(9.dp))
                            )

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = ex.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    if (ex.allDone) {
                                        Icon(
                                            imageVector = Icons.Default.Check,
                                            contentDescription = null,
                                            tint = ext.emerald,
                                            modifier = Modifier.size(12.dp)
                                        )
                                        Text(
                                            text = "Done",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = ext.emerald,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    } else {
                                        val doneSets = ex.sets.count { it.completed }
                                        Text(
                                            text = if (doneSets > 0) {
                                                "$doneSets/${ex.sets.size} sets • ${ex.primaryMuscle}"
                                            } else {
                                                ex.primaryMuscle
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }

                            // Accessible 1-tap Up / Down controls
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = {
                                        if (index > 0) {
                                            workingItems = ExerciseReorderHelper.moveItem(workingItems, index, index - 1)
                                        }
                                    },
                                    enabled = index > 0,
                                    modifier = Modifier
                                        .size(44.dp)
                                        .testTag("active_reorder_up_${ex.exerciseId}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.KeyboardArrowUp,
                                        contentDescription = "Move ${ex.name} up",
                                        tint = if (index > 0) {
                                            MaterialTheme.colorScheme.onSurface
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.28f)
                                        }
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        if (index < workingItems.lastIndex) {
                                            workingItems = ExerciseReorderHelper.moveItem(workingItems, index, index + 1)
                                        }
                                    },
                                    enabled = index < workingItems.lastIndex,
                                    modifier = Modifier
                                        .size(44.dp)
                                        .testTag("active_reorder_down_${ex.exerciseId}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.KeyboardArrowDown,
                                        contentDescription = "Move ${ex.name} down",
                                        tint = if (index < workingItems.lastIndex) {
                                            MaterialTheme.colorScheme.onSurface
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.28f)
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (canSaveToProgram) {
                Surface(
                    color = if (saveToProgram) {
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.08f)
                    } else {
                        MaterialTheme.colorScheme.background
                    },
                    border = BorderStroke(
                        width = 1.dp,
                        color = if (saveToProgram) {
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                        } else {
                            ext.cardBorder
                        }
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Save order to my split",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Updates your personal ${dayTitle.ifBlank { "workout" }} template for future weeks",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = saveToProgram,
                            onCheckedChange = { saveToProgram = it },
                            modifier = Modifier.testTag("reorder_save_to_program_switch")
                        )
                    }
                }
            }

            HorizontalDivider(color = ext.cardBorder)

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("reorder_sheet_cancel_button")
                ) {
                    Text("Cancel")
                }
                Button(
                    onClick = {
                        onApplyOrder(workingItems.map { it.exercise }, saveToProgram && canSaveToProgram)
                    },
                    enabled = canConfirm,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1.4f)
                        .height(48.dp)
                        .testTag("reorder_sheet_apply_button")
                ) {
                    Text(
                        text = if (saveToProgram && canSaveToProgram) "Apply & Save" else "Apply for Today",
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

private data class IndexedReorderExercise(
    val stableKey: String,
    val exercise: LoggedExerciseDraft
)
