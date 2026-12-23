/*
 * Copyright (c) 2026 Intro-Skipper Devs <intro-skipper.org>
 * SPDX-License-Identifier: GPL-3.0-only
 */

package org.introskipper.segmenteditor.ui.screen

import android.app.Activity
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.util.Log
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Audiotrack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenu
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScaffoldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.PlaybackException
import androidx.media3.common.VideoSize
import androidx.media3.exoplayer.ExoPlayer
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.introskipper.segmenteditor.R
import org.introskipper.segmenteditor.data.export.shareExport
import org.introskipper.segmenteditor.data.model.MediaItem
import org.introskipper.segmenteditor.data.model.MediaSource
import org.introskipper.segmenteditor.data.model.Segment
import org.introskipper.segmenteditor.data.model.SegmentType
import org.introskipper.segmenteditor.framecapture.FramePreview.onReleasePreviews
import org.introskipper.segmenteditor.ui.component.PlaybackSpeedDialog
import org.introskipper.segmenteditor.ui.component.SegmentSlider
import org.introskipper.segmenteditor.ui.component.SegmentTimeline
import org.introskipper.segmenteditor.ui.component.TrackSelectionSheet
import org.introskipper.segmenteditor.ui.component.VideoPlayerWithPreview
import org.introskipper.segmenteditor.ui.component.translatedString
import org.introskipper.segmenteditor.ui.navigation.Screen
import org.introskipper.segmenteditor.ui.preview.PreviewLoader
import org.introskipper.segmenteditor.ui.state.PlayerEvent
import org.introskipper.segmenteditor.ui.state.PlayerUiState
import org.introskipper.segmenteditor.ui.viewmodel.PlayerViewModel
import org.introskipper.segmenteditor.utils.getTranslatedString
import java.util.Locale
import kotlin.time.DurationUnit
import kotlin.time.toDuration


@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlayerScreen(
    itemId: String,
    navController: NavController,
    trackProgressEnabled: Boolean = false,
    initialFullscreen: Boolean = false,
    viewModel: PlayerViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val events by viewModel.events.collectAsState()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val coroutineScope = rememberCoroutineScope()
    var player by remember { mutableStateOf<ExoPlayer?>(null) }
    var isLandscapeVideo by remember(itemId) { mutableStateOf(false) }
    
    // Determine if we should use direct play (no HLS transcoding)
    // Allow fallback to HLS if direct play fails (with confirmation)
    var useDirectPlay by remember(itemId) { mutableStateOf(viewModel.shouldUseDirectPlay()) }
    var showDirectPlayFailedDialog by remember(itemId) { mutableStateOf(false) }
    var hasShownErrorDialog by remember(itemId) { mutableStateOf(false) }

    val isLandscapePlayback =
        LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE &&
            (uiState.isFullscreen || uiState.isUserLandscape)
    val ignoreCameraCutout =
        viewModel.shouldIgnoreCameraCutout() && isLandscapeVideo && isLandscapePlayback

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshWatchProgressSetting()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    
    // Stream URL with track parameters built in (changes when tracks or mode changes)
    val streamUrl = remember(uiState.mediaItem, uiState.selectedMediaSourceId, useDirectPlay, uiState.selectedAudioTrack, uiState.selectedSubtitleTrack) {
        viewModel.getStreamUrl(useHls = !useDirectPlay)
    }
    
    // Recreate the loader per media source so its metadata and tile caches cannot
    // leak previews from the previously selected version.
    val previewLoader = remember(itemId, uiState.selectedMediaSourceId) {
        viewModel.createPreviewLoader(itemId, uiState.selectedMediaSourceId)
    }
    
    // Handle automatic skipping
    LaunchedEffect(uiState.autoSkipToMs) {
        uiState.autoSkipToMs?.let { skipToMs ->
            player?.seekTo(skipToMs)
            viewModel.clearAutoSkip()
        }
    }

    // Clean up preview loader on dispose
    DisposableEffect(previewLoader) {
        onDispose {
            previewLoader.release()
            onReleasePreviews()
        }
    }

    // Initialise PreviewFrames independently. Prefer base URL for preview extraction
    // as HLS is unreliable for frame capture and we want to avoid re-init on track changes.
    LaunchedEffect(uiState.mediaItem, uiState.selectedMediaSourceId) {
        // Prefer static URL for preview extraction as HLS is unreliable for frame capture
        viewModel.getStreamUrl(useHls = !useDirectPlay, skipTracks = true)?.let {
            viewModel.setupFallbackPreviews(it)
        }
    }
    
    // Track selection state - keyed by itemId to reset when navigating
    var showAudioTracks by remember(itemId) { mutableStateOf(false) }
    var showSubtitleTracks by remember(itemId) { mutableStateOf(false) }
    
    // Segment editor state - keyed by itemId to reset when navigating
    var activeSegmentIndex by remember(itemId) { mutableIntStateOf(0) }
    
    // Local editing state for segments (unsaved changes)
    var editingSegments by remember(itemId) { mutableStateOf<List<Segment>>(emptyList()) }
    var segmentHasChanges by remember(itemId) { mutableStateOf<Map<String, Boolean>>(emptyMap()) }
    var showUnsavedChangesDialog by remember(itemId) { mutableStateOf(false) }
    var isSavingAndLeaving by remember(itemId) { mutableStateOf(false) }
    var pendingNavigation by remember(itemId) { mutableStateOf<(() -> Unit)?>(null) }
    // Stable keys for segments (used for tracking changes across segment updates/copies)
    var segmentKeys by remember(itemId) { mutableStateOf<Map<Segment, String>>(emptyMap()) }
    var nextClientId by remember(itemId) { mutableIntStateOf(0) }

    val leavePlayer: () -> Unit = {
        coroutineScope.launch {
            navigateBack(navController, uiState.mediaItem, viewModel, player?.currentPosition)
        }
    }
    val requestNavigation: (() -> Unit) -> Unit = { navigate ->
        if (segmentHasChanges.values.any { it }) {
            pendingNavigation = navigate
            showUnsavedChangesDialog = true
        } else {
            navigate()
        }
    }

    // Handle events from ViewModel after the local editor draft is available.
    LaunchedEffect(events) {
        when (val event = events) {
            is PlayerEvent.NavigateToPlayer -> {
                viewModel.clearEvent()
                requestNavigation {
                    navController.navigate(
                        Screen.Player.createRoute(
                            itemId = event.itemId,
                            trackProgress = event.trackProgressToServer,
                            fullscreen = event.fullscreen
                        )
                    ) {
                        // Pop current player from backstack to avoid loops
                        popUpTo("${Screen.Player.route}/{itemId}") { inclusive = true }
                    }
                }
            }
            is PlayerEvent.PlaybackEnded -> {
                viewModel.clearEvent()
                requestNavigation(leavePlayer)
            }
            is PlayerEvent.ShowToast -> {
                viewModel.clearEvent()
                Toast.makeText(context, event.message, Toast.LENGTH_SHORT).show()
            }
            is PlayerEvent.ShareExport -> {
                viewModel.clearEvent()
                context.shareExport(event.file)
            }
            else -> {}
        }
    }
    
    // Helper function to get or create a stable key for a segment
    fun getSegmentKey(segment: Segment): String {
        // If segment has an ID, use it
        if (segment.id != null) {
            return segment.id
        }
        // Check if we already have a key for this segment
        val existingKey = segmentKeys[segment]
        if (existingKey != null) {
            return existingKey
        }
        // Create a new client-side key
        val newKey = "client_${nextClientId}"
        nextClientId++
        segmentKeys = segmentKeys + (segment to newKey)
        return newKey
    }
    
    // Helper function to transfer key from old segment to new segment
    fun transferSegmentKey(oldSegment: Segment, newSegment: Segment) {
        val key = getSegmentKey(oldSegment)
        segmentKeys = if (newSegment.id == null) {
            // Only track unsaved segments
            segmentKeys - oldSegment + (newSegment to key)
        } else {
            // Saved segment, remove from tracking
            segmentKeys - oldSegment
        }
    }
    
    // Sync editing segments from server when data changes.
    // Only update local state when there are no unsaved changes to avoid overwriting
    // in-flight edits during server refreshes (e.g. triggered by a single-segment save).
    LaunchedEffect(uiState.segments) {
        if (segmentHasChanges.isEmpty()) {
            editingSegments = uiState.segments.sortedBy { it.startTicks }
        }
    }
    
    // Delete confirmation state
    var showDeleteConfirmation by remember(itemId) { mutableStateOf(false) }
    var segmentToDelete by remember(itemId) { mutableStateOf<Segment?>(null) }
    
    // FAB segment type menu state
    var showFabMenu by remember(itemId) { mutableStateOf(false) }
    
    // Load media item when itemId changes
    LaunchedEffect(itemId) {
        viewModel.loadMediaItem(
            itemId = itemId,
            trackProgressToServer = trackProgressEnabled,
            initialFullscreen = initialFullscreen
        )
    }

    var lastResumedItemId by remember(itemId) { mutableStateOf<String?>(null) }
    LaunchedEffect(
        player,
        uiState.mediaItem?.id,
        uiState.resumePositionMs,
        uiState.duration,
        uiState.trackProgressToServer
    ) {
        val currentPlayer = player ?: return@LaunchedEffect
        val mediaItemId = uiState.mediaItem?.id ?: return@LaunchedEffect
        if (!uiState.trackProgressToServer) return@LaunchedEffect
        if (lastResumedItemId == mediaItemId) return@LaunchedEffect
        val resumePosition = uiState.resumePositionMs
        val duration = uiState.duration
        if (duration <= 0L) return@LaunchedEffect
        if (resumePosition in 1..<duration) {
            currentPlayer.seekTo(resumePosition)
            lastResumedItemId = mediaItemId
        }
    }
    
    // Update playback state periodically
    LaunchedEffect(player) {
        player?.let { exoPlayer ->
            while (true) {
                viewModel.updatePlaybackState(
                    isPlaying = exoPlayer.isPlaying,
                    currentPosition = exoPlayer.currentPosition,
                    bufferedPosition = exoPlayer.bufferedPosition
                )
                delay(500)
            }
        }
    }

    // Handle fullscreen mode
    DisposableEffect(uiState.isFullscreen) {
        val activity = context as? Activity
        activity?.window?.let { window ->
            val windowInsetsController = WindowInsetsControllerCompat(window, window.decorView)
            if (uiState.isFullscreen) {
                window.decorView.keepScreenOn = true
                windowInsetsController.hide(WindowInsetsCompat.Type.systemBars())
                activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_USER_LANDSCAPE
            } else {
                activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                windowInsetsController.show(WindowInsetsCompat.Type.systemBars())
                window.decorView.keepScreenOn = false
            }
        }

        onDispose {
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            activity?.window?.let { window ->
                WindowInsetsControllerCompat(window, window.decorView)
                    .show(WindowInsetsCompat.Type.systemBars())
                window.decorView.keepScreenOn = false
            }
        }
    }

    // The display cutout is on a long edge in landscape on many devices. Allowing
    // the window into the cutout area removes the camera margin for landscape video.
    // The effect is gated by the actual video orientation so portrait video keeps
    // the normal safe area even when the player itself is rotated.
    DisposableEffect(ignoreCameraCutout) {
        val window = (context as? Activity)?.window
        val originalCutoutMode = window?.attributes?.layoutInDisplayCutoutMode

        if (window != null && ignoreCameraCutout) {
            window.attributes = window.attributes.apply {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            }
        }

        onDispose {
            if (window != null && originalCutoutMode != null) {
                window.attributes = window.attributes.apply {
                    layoutInDisplayCutoutMode = originalCutoutMode
                }
            }
        }
    }

    // Handle orientation change
    when (LocalConfiguration.current.orientation) {
        Configuration.ORIENTATION_LANDSCAPE -> {
            viewModel.setUserLandscape()
            if (!uiState.isFullscreen) {
                val activity = context as? Activity
                activity?.window?.let { window ->
                    WindowInsetsControllerCompat(window, window.decorView)
                        .hide(WindowInsetsCompat.Type.systemBars())
                    window.decorView.keepScreenOn = true
                }
            }
        }
        else -> {
            viewModel.setUserPortrait()
            if (!uiState.isFullscreen) {
                val activity = context as? Activity
                activity?.window?.let { window ->
                    WindowInsetsControllerCompat(window, window.decorView)
                        .show(WindowInsetsCompat.Type.systemBars())
                    window.decorView.keepScreenOn = false
                }
            }
        }
    }

    // Apply playback speed
    LaunchedEffect(uiState.playbackSpeed) {
        player?.setPlaybackSpeed(uiState.playbackSpeed)
    }

    // Mirror the back-icon behavior for the device back button.
    BackHandler {
        requestNavigation(leavePlayer)
    }

    Scaffold(
        contentWindowInsets = if (ignoreCameraCutout) {
            WindowInsets(0, 0, 0, 0)
        } else {
            ScaffoldDefaults.contentWindowInsets
        },
        topBar = {
            if (!uiState.isFullscreen && !uiState.isUserLandscape) {
                TopAppBar(
                    title = { Text(uiState.mediaItem?.name ?: translatedString(R.string.player_title)) },
                    navigationIcon = {
                        IconButton(onClick = { 
                            requestNavigation(leavePlayer)
                        }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, translatedString(R.string.back))
                        }
                    },
                    actions = {
                        IconButton(onClick = {
                            navController.navigate(Screen.Settings.route)
                        }) {
                            Icon(
                                imageVector = Icons.Default.Settings,
                                contentDescription = translatedString(R.string.home_settings)
                            )
                        }
                    }
                )
            }
        },
        floatingActionButton = {
            if (!uiState.isFullscreen && !uiState.isUserLandscape) {
                Box {
                    FloatingActionButton(
                        onClick = { showFabMenu = true },
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                    ) {
                        Icon(Icons.Default.Add, contentDescription = translatedString(R.string.player_create_segment))
                    }
                    
                    DropdownMenu(
                        expanded = showFabMenu,
                        onDismissRequest = { showFabMenu = false }
                    ) {
                        SegmentType.entries.filter { it != SegmentType.UNKNOWN }.forEach { type ->
                            DropdownMenuItem(
                                text = { Text(type.value) },
                                onClick = {
                                    showFabMenu = false
                                    val durationMs = uiState.duration
                                    val currentPosMs = uiState.currentPosition
                                    
                                    val (startMs, endMs) = if (currentPosMs >= durationMs) {
                                        val s = (durationMs - 1000L).coerceAtLeast(0L)
                                        s to durationMs
                                    } else {
                                        val e = (currentPosMs + 1000L).coerceAtMost(durationMs)
                                        currentPosMs to e
                                    }

                                    val newSegment = Segment(
                                        id = null,
                                        itemId = itemId,
                                        type = type.value,
                                        startTicks = Segment.secondsToTicks(startMs / 1000.0),
                                        endTicks = Segment.secondsToTicks(endMs / 1000.0)
                                    )
                                    val updated = (editingSegments + newSegment).sortedBy { it.startTicks }
                                    editingSegments = updated
                                    activeSegmentIndex = updated.indexOfFirst { it === newSegment }.coerceAtLeast(0)
                                    // Mark new segment as having changes using stable key
                                    val key = getSegmentKey(newSegment)
                                    segmentHasChanges = segmentHasChanges + (key to true)
                                }
                            )
                        }
                    }
                }
            }
        }
    ) { paddingValues ->
        if (uiState.isLoading) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
        } else if (uiState.error != null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Text(
                        text = translatedString(R.string.error_prefix, uiState.error!!),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.error
                    )
                    Button(onClick = {
                        viewModel.loadMediaItem(
                            itemId,
                            trackProgressToServer = trackProgressEnabled,
                            initialFullscreen = initialFullscreen
                        )
                    }) {
                        Text(translatedString(R.string.retry))
                    }
                }
            }
        } else {
            PlayerContent(
                uiState = uiState,
                viewModel = viewModel,
                player = player,
                streamUrl = streamUrl,
                previewLoader = previewLoader,
                activeSegmentIndex = activeSegmentIndex,
                editingSegments = editingSegments,
                segmentHasChanges = segmentHasChanges,
                segmentKeys = segmentKeys,
                useDirectPlay = useDirectPlay,
                isSaving = uiState.isBatchSaving,
                onPlayerReady = { player = it },
                onMediaSourceSelected = { mediaSourceId ->
                    // VideoPlayerWithPreview preserves its current position when the URL changes.
                    // Start the newly selected version from the beginning instead.
                    player?.seekTo(0L)
                    viewModel.selectMediaSource(mediaSourceId)
                },
                onAudioTracksClick = { showAudioTracks = true },
                onSubtitleTracksClick = { showSubtitleTracks = true },
                onUpdateSegment = { segment ->
                    val index = editingSegments.indexOfFirst { 
                        it.id == segment.id || (it.id == null && it === editingSegments[activeSegmentIndex])
                    }
                    if (index != -1) {
                        val originalSegment = editingSegments[index]
                        val key = getSegmentKey(originalSegment)
                        
                        // Transfer the key to the new segment
                        transferSegmentKey(originalSegment, segment)
                        
                        editingSegments = editingSegments.toMutableList().apply {
                            set(index, segment)
                        }
                        // Mark as having changes
                        segmentHasChanges = segmentHasChanges + (key to true)
                    }
                },
                onSaveSegment = { segment ->
                    // Save individual segment
                    val segmentIndex = editingSegments.indexOfFirst {
                        (it.id == null && it === segment) || it.id == segment.id
                    }
                    
                    viewModel.saveSegment(segment) { result ->
                        result.fold(
                            onSuccess = { savedSegment ->
                                // Update the local segment with the server ID
                                val index = editingSegments.indexOfFirst {
                                    (it.id == null && it === segment) || it.id == segment.id
                                }
                                if (index != -1) {
                                    // Get the key before updating the segment
                                    val key = getSegmentKey(segment)
                                    
                                    // Transfer key and update segment
                                    transferSegmentKey(segment, savedSegment)
                                    
                                    editingSegments = editingSegments.toMutableList().apply {
                                        set(index, savedSegment)
                                    }
                                    
                                    // Clear change flag
                                    segmentHasChanges = segmentHasChanges - key
                                }
                                
                                // Refresh from server
                                viewModel.refreshSegments(itemId)
                            },
                            onFailure = { error ->
                                Log.e("PlayerScreen", "Failed to save segment", error)
                            }
                        )
                    }
                },
                onSaveAll = {
                    // Save all segments with changes; isBatchSaving from ViewModel prevents
                    // concurrent saves and is reset via finally even if the job is cancelled
                    if (!uiState.isBatchSaving) {
                        viewModel.saveAllSegments(editingSegments, uiState.segments, uiState.segmentsEtag) { result ->
                            result.fold(
                                onSuccess = { savedSegments ->
                                    // Clear all change flags
                                    segmentHasChanges = emptyMap()
                                    
                                    // Refresh from server
                                    viewModel.refreshSegments(itemId)
                                },
                                onFailure = { error ->
                                    Log.e("PlayerScreen", "Failed to save all segments", error)
                                }
                            )
                        }
                    }
                },
                onDeleteSegment = { segment ->
                    // Find the segment in the current list (by ID if available, or by reference)
                    val index = editingSegments.indexOfFirst {
                        if (segment.id != null) {
                            // For saved segments, match by ID
                            it.id == segment.id
                        } else {
                            // For unsaved segments, match by reference
                            it === segment
                        }
                    }
                    
                    if (index != -1) {
                        val currentSegment = editingSegments[index]
                        
                        // If segment has no ID (unsaved), remove it directly from the list
                        if (currentSegment.id == null) {
                            // Get the key before removing
                            val key = getSegmentKey(currentSegment)
                            
                            editingSegments = editingSegments.toMutableList().apply { removeAt(index) }
                            
                            // Clear change flag and segment key
                            segmentHasChanges = segmentHasChanges - key
                            segmentKeys = segmentKeys - currentSegment
                            
                            // Adjust active index if needed
                            if (activeSegmentIndex >= editingSegments.size) {
                                activeSegmentIndex = (editingSegments.size - 1).coerceAtLeast(0)
                            }
                        } else {
                            // For saved segments, show confirmation dialog
                            segmentToDelete = currentSegment
                            showDeleteConfirmation = true
                        }
                    }
                },
                onSetActiveSegment = { index ->
                    activeSegmentIndex = index
                },
                onSetStartFromPlayer = { index ->
                    player?.currentPosition?.let { positionMs ->
                        val segment = editingSegments.getOrNull(index)
                        if (segment != null) {
                            val key = getSegmentKey(segment)
                            val updatedSegment = segment.copy(
                                startTicks = Segment.secondsToTicks(positionMs / 1000.0)
                            )
                            transferSegmentKey(segment, updatedSegment)
                            // Re-sort after start time change to keep list in chronological order
                            val updated = editingSegments.toMutableList().apply {
                                set(index, updatedSegment)
                            }.sortedBy { it.startTicks }
                            editingSegments = updated
                            activeSegmentIndex = updated.indexOfFirst { it === updatedSegment }.coerceAtLeast(0)
                            // Mark as having changes
                            segmentHasChanges = segmentHasChanges + (key to true)
                        }
                    }
                },
                onSetEndFromPlayer = { index ->
                    player?.currentPosition?.let { positionMs ->
                        val segment = editingSegments.getOrNull(index)
                        if (segment != null) {
                            val key = getSegmentKey(segment)
                            val updatedSegment = segment.copy(
                                endTicks = Segment.secondsToTicks(positionMs / 1000.0)
                            )
                            transferSegmentKey(segment, updatedSegment)
                            editingSegments = editingSegments.toMutableList().apply {
                                set(index, updatedSegment)
                            }
                            // Mark as having changes
                            segmentHasChanges = segmentHasChanges + (key to true)
                        }
                    }
                },
                onPlaybackError = { error ->
                    // Handle playback error - prompt user to switch to HLS if direct play fails
                    if (useDirectPlay && !hasShownErrorDialog) {
                        Log.w("PlayerScreen", "Direct play decoder error, prompting user to switch to HLS: errorCode=${error.errorCode}")
                        hasShownErrorDialog = true
                        showDirectPlayFailedDialog = true
                    }
                },
                onVideoSizeChanged = { videoSize ->
                    isLandscapeVideo = videoSize.isLandscapeVideo()
                },
                onPlayNextUp = {
                    viewModel.handlePlaybackEnded()
                },
                modifier = Modifier.padding(paddingValues)
            )
        }
    }
    
    // Audio track selection sheet
    if (showAudioTracks) {
        TrackSelectionSheet(
            title = translatedString(R.string.player_audio_tracks),
            tracks = uiState.audioTracks,
            selectedTrackIndex = uiState.selectedAudioTrack,
            onTrackSelected = { trackIndex ->
                viewModel.selectAudioTrack(trackIndex)
            },
            onDismiss = { showAudioTracks = false },
            allowDisable = false
        )
    }
    
    // Subtitle track selection sheet
    if (showSubtitleTracks) {
        TrackSelectionSheet(
            title = translatedString(R.string.player_subtitle_tracks),
            tracks = uiState.subtitleTracks,
            selectedTrackIndex = uiState.selectedSubtitleTrack,
            onTrackSelected = { trackIndex ->
                viewModel.selectSubtitleTrack(trackIndex)
            },
            onDismiss = { showSubtitleTracks = false },
            allowDisable = true
        )
    }
    
    // Playback speed dialog
    if (uiState.showSpeedSelection) {
        PlaybackSpeedDialog(
            currentSpeed = uiState.playbackSpeed,
            onSpeedSelected = { viewModel.setPlaybackSpeed(it) },
            onDismiss = { viewModel.showSpeedSelection(false) }
        )
    }
    
    // Delete confirmation dialog
    if (showDeleteConfirmation && segmentToDelete != null) {
        AlertDialog(
            onDismissRequest = { 
                showDeleteConfirmation = false
                segmentToDelete = null
            },
            icon = { Icon(Icons.Default.Delete, contentDescription = null) },
            title = { Text(translatedString(R.string.segment_delete_title)) },
            text = { 
                Text(translatedString(R.string.segment_delete_message, segmentToDelete?.type ?: ""))
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        segmentToDelete?.let { segment ->
                            // Optimistically remove from local editing state so the UI
                            // reflects the deletion immediately, regardless of whether other
                            // segments have pending unsaved changes.
                            val key = segment.id ?: getSegmentKey(segment)
                            editingSegments = editingSegments.filter {
                                if (segment.id != null) it.id != segment.id else it !== segment
                            }
                            segmentHasChanges = segmentHasChanges - key
                            if (activeSegmentIndex >= editingSegments.size) {
                                activeSegmentIndex = (editingSegments.size - 1).coerceAtLeast(0)
                            }
                            viewModel.deleteSegment(segment)
                            showDeleteConfirmation = false
                            segmentToDelete = null
                        }
                    },
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                    )
                ) {
                    Text(translatedString(R.string.delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { 
                    showDeleteConfirmation = false
                    segmentToDelete = null
                }) {
                    Text(translatedString(R.string.cancel))
                }
            }
        )
    }
    
    // Direct play failed dialog
    if (showDirectPlayFailedDialog) {
        AlertDialog(
            onDismissRequest = { 
                showDirectPlayFailedDialog = false
            },
            title = { Text(translatedString(R.string.player_direct_play_failed_title)) },
            text = { 
                Text(translatedString(R.string.player_direct_play_failed_message))
            },
            confirmButton = {
                Button(
                    onClick = {
                        useDirectPlay = false
                        showDirectPlayFailedDialog = false
                    }
                ) {
                    Text(translatedString(R.string.player_switch_to_hls))
                }
            },
            dismissButton = {
                TextButton(onClick = { 
                    showDirectPlayFailedDialog = false
                }) {
                    Text(translatedString(R.string.cancel))
                }
            }
        )
    }

    if (showUnsavedChangesDialog) {
        AlertDialog(
            onDismissRequest = {
                if (!isSavingAndLeaving) {
                    showUnsavedChangesDialog = false
                    pendingNavigation = null
                }
            },
            title = { Text(translatedString(R.string.segment_unsaved_title)) },
            text = { Text(translatedString(R.string.segment_unsaved_message)) },
            confirmButton = {
                TextButton(
                    enabled = !isSavingAndLeaving,
                    onClick = {
                        isSavingAndLeaving = true
                        viewModel.saveAllSegments(
                            editingSegments,
                            uiState.segments,
                            uiState.segmentsEtag
                        ) { result ->
                            isSavingAndLeaving = false
                            result.fold(
                                onSuccess = {
                                    segmentHasChanges = emptyMap()
                                    showUnsavedChangesDialog = false
                                    viewModel.refreshSegments(itemId)
                                    val navigate = pendingNavigation
                                    pendingNavigation = null
                                    navigate?.invoke()
                                },
                                onFailure = { error ->
                                    Toast.makeText(
                                        context,
                                        error.message ?: context.getTranslatedString(R.string.error_save_segment_failed),
                                        Toast.LENGTH_LONG
                                    ).show()
                                }
                            )
                        }
                    }
                ) {
                    Text(translatedString(R.string.segment_save_and_leave))
                }
            },
            dismissButton = {
                Row {
                    TextButton(
                        enabled = !isSavingAndLeaving,
                        onClick = {
                            segmentHasChanges = emptyMap()
                            showUnsavedChangesDialog = false
                            viewModel.refreshSegments(itemId)
                            val navigate = pendingNavigation
                            pendingNavigation = null
                            navigate?.invoke()
                        }
                    ) {
                        Text(translatedString(R.string.segment_discard_and_leave))
                    }
                    TextButton(
                        enabled = !isSavingAndLeaving,
                        onClick = {
                            showUnsavedChangesDialog = false
                            pendingNavigation = null
                        }
                    ) {
                        Text(translatedString(R.string.cancel))
                    }
                }
            }
        )
    }
}

@Composable
private fun NextUpCard(
    visible: Boolean,
    nextEpisodeName: String?,
    thumbnailUrl: String?,
    currentPosition: Long,
    duration: Long,
    showAtMs: Long?,
    onPlayNow: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val progress = remember(visible, currentPosition, duration, showAtMs) {
        if (!visible || showAtMs == null || duration <= showAtMs) 0f
        else {
            val elapsed = (currentPosition - showAtMs).coerceAtLeast(0)
            val total = (duration - showAtMs).coerceAtLeast(1)
            (elapsed.toFloat() / total.toFloat()).coerceIn(0f, 1f)
        }
    }

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn() + slideInHorizontally(initialOffsetX = { it }),
        exit = fadeOut() + slideOutHorizontally(targetOffsetX = { it }),
        modifier = modifier
    ) {
        Card(
            shape = RoundedCornerShape(12.dp),
            colors = CardDefaults.cardColors(
                containerColor = Color.Black.copy(alpha = 0.85f)
            ),
            modifier = Modifier
                .width(170.dp)
                .clickable { onPlayNow() }
        ) {
            Box {
                Column {
                    // Thumbnail
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(96.dp) // ~16:9 for a 170 dp wide card (170 * 9 / 16 = 95.625)
                            .clip(RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp))
                    ) {
                        if (thumbnailUrl != null) {
                            AsyncImage(
                                model = thumbnailUrl,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(MaterialTheme.colorScheme.surfaceVariant),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.PlayArrow,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(32.dp)
                                )
                            }
                        }
                        
                        // Progress bar at the bottom of the thumbnail
                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp)
                                .align(Alignment.BottomCenter),
                            color = MaterialTheme.colorScheme.primary,
                            trackColor = Color.White.copy(alpha = 0.3f),
                            strokeCap = StrokeCap.Round,
                        )
                    }

                    // Label + episode name
                    Column(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = translatedString(R.string.player_next_up),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.7f)
                        )
                        if (nextEpisodeName != null) {
                            Text(
                                text = nextEpisodeName,
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White,
                                maxLines = 2
                            )
                        }
                    }
                }

                // Dismiss button in top-right of card
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .size(28.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = translatedString(R.string.dismiss),
                        tint = Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }

}

suspend fun navigateBack(
    navController: NavController,
    mediaItem: MediaItem?,
    viewModel: PlayerViewModel,
    positionMs: Long? = null
) {
    viewModel.flushWatchProgress(positionMs)
    if (mediaItem?.seriesId != null) {
        // If it's an episode, go back to the series screen
        // We use popBackStack with the route template to find any existing SeriesScreen in the backstack
        val seriesRouteTemplate = "${Screen.Series.route}/{seriesId}"

        // Locate the series entry before popping so we can set the target season on it.
        // getBackStackEntry throws if the entry is not found, so we catch it.
        val seriesEntry = try {
            navController.getBackStackEntry(seriesRouteTemplate)
        } catch (_: IllegalArgumentException) {
            null
        }

        if (seriesEntry == null) {
            // If the series screen wasn't in the backstack, navigate to it explicitly,
            // passing the episode's season number so the correct tab is selected.
            // Tracking is always reset when manually navigating back to the series screen.
            navController.navigate(
                Screen.Series.createRoute(
                    seriesId = mediaItem.seriesId,
                    season = mediaItem.parentIndexNumber
                )
            ) {
                popUpTo("${Screen.Player.route}/{itemId}") { inclusive = true }
            }
        } else {
            // Series screen was in the backstack; communicate the target season via
            // savedStateHandle before popping so the correct tab is selected even when
            // auto-play has moved to a different season.
            // Tracking is always reset when manually navigating back (it only carries
            // through automatic next-episode transitions, not manual back-navigation).
            mediaItem.parentIndexNumber?.let { season ->
                seriesEntry.savedStateHandle["targetSeason"] = season
            }
            seriesEntry.savedStateHandle["trackProgress"] = false
            navController.popBackStack(seriesRouteTemplate, false)
        }
    } else {
        navController.popBackStack()
    }
}

@Composable
private fun PlayerContent(
    uiState: PlayerUiState,
    viewModel: PlayerViewModel,
    player: ExoPlayer?,
    streamUrl: String?,
    previewLoader: PreviewLoader?,
    activeSegmentIndex: Int,
    editingSegments: List<Segment>,
    segmentHasChanges: Map<String, Boolean>,
    segmentKeys: Map<Segment, String>,
    useDirectPlay: Boolean,
    isSaving: Boolean = false,
    onPlayerReady: (ExoPlayer) -> Unit,
    onMediaSourceSelected: (String) -> Unit,
    onAudioTracksClick: () -> Unit,
    onSubtitleTracksClick: () -> Unit,
    onUpdateSegment: (Segment) -> Unit,
    onSaveSegment: (Segment) -> Unit,
    onSaveAll: () -> Unit,
    onDeleteSegment: (Segment) -> Unit,
    onSetActiveSegment: (Int) -> Unit,
    onSetStartFromPlayer: (Int) -> Unit,
    onSetEndFromPlayer: (Int) -> Unit,
    onPlaybackError: (PlaybackException) -> Unit,
    onVideoSizeChanged: (VideoSize) -> Unit,
    onPlayNextUp: () -> Unit,
    modifier: Modifier = Modifier
) {
    // Use rememberUpdatedState to capture the current useDirectPlay value
    // This ensures callbacks always use the latest value even if they were captured before a state change
    val currentUseDirectPlay by rememberUpdatedState(useDirectPlay)
    
    Column(
        modifier = modifier.then(
            if (uiState.isFullscreen || uiState.isUserLandscape) {
                Modifier.fillMaxSize()
            } else {
                Modifier.fillMaxWidth()
            }
        )
    ) {
        // Video player
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color.Black).then(
                    if (uiState.isFullscreen || uiState.isUserLandscape) {
                        Modifier
                    } else {
                        Modifier.aspectRatio(16f / 9f)
                    }
                )
        ) {
            if (streamUrl != null) {
                VideoPlayerWithPreview(
                    streamUrl = streamUrl,
                    useController = true,
                    uiState = uiState,
                    viewModel = viewModel,
                    previewLoader = previewLoader,
                    useDirectPlay = useDirectPlay,
                    selectedAudioTrack = uiState.selectedAudioTrack,
                    selectedSubtitleTrack = uiState.selectedSubtitleTrack,
                    onPlayerReady = onPlayerReady,
                    onPlaybackStateChanged = { isPlaying, currentPos, bufferedPos ->
                        viewModel.updatePlaybackState(isPlaying, currentPos, bufferedPos)
                    },
                    onTracksChanged = { tracks ->
                        viewModel.updateTracksFromPlayer(tracks, currentUseDirectPlay)
                    },
                    onVideoSizeChanged = onVideoSizeChanged,
                    onPlaybackError = onPlaybackError
                )
                // Next Up card overlay in the top-right corner
                NextUpCard(
                    visible = uiState.showNextUpCard,
                    nextEpisodeName = uiState.nextItemName,
                    thumbnailUrl = uiState.nextItemImageUrl,
                    currentPosition = uiState.currentPosition,
                    duration = uiState.duration,
                    showAtMs = uiState.nextUpShowAtMs,
                    onPlayNow = onPlayNextUp,
                    onDismiss = { viewModel.dismissNextUpCard() },
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(12.dp)
                )
            } else {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = translatedString(R.string.player_error_load),
                        color = Color.White
                    )
                }
            }
        }
        
        // Segment timeline
        if (uiState.segments.isNotEmpty()) {
            SegmentTimeline(
                segments = uiState.segments,
                duration = uiState.duration,
                currentPosition = uiState.currentPosition,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
            )
        }
        
        if (!uiState.isFullscreen && !uiState.isUserLandscape) {
            // Controls and content
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                val mediaSources = uiState.mediaItem?.mediaSources.orEmpty()
                if (mediaSources.size > 1) {
                    item {
                        MediaSourceSelector(
                            mediaSources = mediaSources,
                            selectedMediaSourceId = uiState.selectedMediaSourceId,
                            onMediaSourceSelected = onMediaSourceSelected
                        )
                    }
                }

                // Control buttons
                item {
                    PlayerControlsRow(
                        playbackSpeed = uiState.playbackSpeed,
                        onSpeedClick = { viewModel.showSpeedSelection(true) },
                        onAudioTracksClick = onAudioTracksClick,
                        onSubtitleTracksClick = onSubtitleTracksClick
                    )
                }

                // Segments list or empty message
                if (editingSegments.isNotEmpty()) {
                    // uiState.duration is already in milliseconds, convert to seconds
                    val runtimeSeconds = uiState.duration / 1000.0
                    
                    items(
                        count = editingSegments.size,
                        key = { index ->
                            val segment = editingSegments[index]
                            // Use stable key: ID for saved segments, client key for unsaved
                            segment.id ?: (segmentKeys[segment] ?: "client_unknown_$index")
                        }
                    ) { index ->
                        val segment = editingSegments[index]
                        val hasChanges = segmentHasChanges[segment.id ?: (segmentKeys[segment] ?: "client_unknown_$index")] ?: false
                        
                        SegmentSlider(
                            segment = segment,
                            isActive = index == activeSegmentIndex,
                            runtimeSeconds = runtimeSeconds,
                            onUpdate = { updatedSegment ->
                                // Update local state only
                                onUpdateSegment(updatedSegment)
                            },
                            onDelete = { deletedSegment ->
                                // Trigger delete confirmation directly
                                onDeleteSegment(deletedSegment)
                            },
                            onSeekTo = { timeSeconds ->
                                player?.seekTo(timeSeconds.toDuration(DurationUnit.SECONDS).inWholeMilliseconds)
                            },
                            onSetActive = {
                                onSetActiveSegment(index)
                            },
                            onSetStartFromPlayer = {
                                onSetStartFromPlayer(index)
                            },
                            onSetEndFromPlayer = {
                                onSetEndFromPlayer(index)
                            },
                            onSave = {
                                onSaveSegment(segment)
                            },
                            onShare = {
                                viewModel.shareSegment(segment, uiState.mediaItem)
                            },
                            hasUnsavedChanges = hasChanges,
                            modifier = Modifier.padding(vertical = 4.dp)
                        )
                    }
                } else {
                    item {
                        Text(
                            text = translatedString(R.string.player_no_segments),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 8.dp)
                        )
                    }
                }
                
                // Save All button - only show if there are more than one unsaved changes
                if (segmentHasChanges.values.count { it } > 1) {
                    item {
                        Button(
                            onClick = onSaveAll,
                            enabled = !isSaving,
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary
                            )
                        ) {
                            Icon(Icons.Default.Save, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(translatedString(R.string.segment_save_all))
                        }
                    }
                }
            }
        }
    }
}

private fun VideoSize.isLandscapeVideo(): Boolean {
    val isRotated = unappliedRotationDegrees % 180 != 0
    val effectiveWidth = if (isRotated) height else width
    val effectiveHeight = if (isRotated) width else height
    return effectiveWidth * pixelWidthHeightRatio > effectiveHeight
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MediaSourceSelector(
    mediaSources: List<MediaSource>,
    selectedMediaSourceId: String?,
    onMediaSourceSelected: (String) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val selectedIndex = mediaSources.indexOfFirst { it.id == selectedMediaSourceId }
        .takeIf { it >= 0 }
        ?: 0
    val selectedSource = mediaSources.getOrNull(selectedIndex)
    val selectedFallback = translatedString(
        R.string.player_media_version_fallback,
        selectedIndex + 1
    )
    val selectedName = selectedSource?.displayName(selectedFallback) ?: selectedFallback

    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = it },
        modifier = Modifier.fillMaxWidth()
    ) {
        OutlinedTextField(
            value = selectedName,
            onValueChange = {},
            readOnly = true,
            label = { Text(translatedString(R.string.player_media_version)) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            modifier = Modifier
                .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                .fillMaxWidth()
        )

        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            mediaSources.forEachIndexed { index, mediaSource ->
                val fallback = translatedString(
                    R.string.player_media_version_fallback,
                    index + 1
                )
                DropdownMenuItem(
                    text = { Text(mediaSource.displayName(fallback)) },
                    onClick = {
                        expanded = false
                        onMediaSourceSelected(mediaSource.id)
                    }
                )
            }
        }
    }
}

private fun MediaSource.displayName(fallback: String): String {
    return name?.takeIf { it.isNotBlank() }
        ?: path?.substringAfterLast('/')?.substringAfterLast('\\')?.takeIf { it.isNotBlank() }
        ?: fallback
}

@Composable
private fun PlayerControlsRow(
    playbackSpeed: Float,
    onSpeedClick: () -> Unit,
    onAudioTracksClick: () -> Unit,
    onSubtitleTracksClick: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        OutlinedButton(
            onClick = onSpeedClick,
            modifier = Modifier.weight(1f)
        ) {
            Icon(Icons.Default.Speed, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text(translatedString(
                R.string.player_playback_speed,
                String.format(Locale.ROOT, "%.2f",playbackSpeed)
            ))
        }
        
        OutlinedButton(
            onClick = onAudioTracksClick,
            modifier = Modifier.weight(1f)
        ) {
            Icon(Icons.Default.Audiotrack, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text(translatedString(R.string.player_audio))
        }
        
        OutlinedButton(
            onClick = onSubtitleTracksClick,
            modifier = Modifier.weight(1f)
        ) {
            Icon(Icons.Default.Subtitles, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text(translatedString(R.string.player_subtitles))
        }
    }
}
