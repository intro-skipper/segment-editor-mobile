/*
 * Copyright (c) 2026 Intro-Skipper Devs <intro-skipper.org>
 * SPDX-License-Identifier: GPL-3.0-only
 */

package org.introskipper.segmenteditor.ui.screen

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenu
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import coil3.compose.AsyncImage
import org.introskipper.segmenteditor.R
import org.introskipper.segmenteditor.ui.component.settings.ClickableSettingItem
import org.introskipper.segmenteditor.ui.component.settings.DropdownSettingsItem
import org.introskipper.segmenteditor.ui.component.settings.SettingItem
import org.introskipper.segmenteditor.ui.component.settings.SettingsSection
import org.introskipper.segmenteditor.ui.component.settings.SwitchSettingItem
import org.introskipper.segmenteditor.ui.state.AppTheme
import org.introskipper.segmenteditor.ui.state.BrowseLayout
import org.introskipper.segmenteditor.ui.state.ExportFormat
import org.introskipper.segmenteditor.ui.state.SkipBehavior
import org.introskipper.segmenteditor.ui.state.WatchProgressMode
import org.introskipper.segmenteditor.ui.viewmodel.SettingsViewModel
import org.introskipper.segmenteditor.ui.viewmodel.UserInfo
import org.introskipper.segmenteditor.ui.component.translatedString
import org.introskipper.segmenteditor.ui.viewmodel.SettingsEvent

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onNavigateBack: () -> Unit,
    onThemeChanged: (AppTheme) -> Unit,
    onRestartConnection: () -> Unit = {},
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var showAboutDialog by remember { mutableStateOf(false) }
    var showChangeServerDialog by remember { mutableStateOf(false) }
    var showCodecSheet by remember { mutableStateOf(false) }
    var showSwitchAccountSheet by remember { mutableStateOf(false) }
    
    // Handle events from ViewModel
    LaunchedEffect(viewModel.events) {
        viewModel.events.collect { event ->
            when (event) {
                is SettingsEvent.ShowToast -> {
                    Toast.makeText(context, event.message.asString(context), Toast.LENGTH_SHORT).show()
                }
            }
        }
    }
    
    // Refresh preferences when returning to the screen (e.g. from system language settings)
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.loadPreferences()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }
    
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(translatedString(R.string.settings)) },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = translatedString(R.string.back)
                        )
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            // Connection Section
            item {
                SettingsSection(title = translatedString(R.string.settings_section_connection)) {
                    if (uiState.serverName.isNotEmpty()) {
                        SettingItem(
                            title = translatedString(R.string.settings_server_info, uiState.serverName),
                            subtitle = if (uiState.serverVersion.isNotEmpty()) {
                                translatedString(R.string.settings_server_version, uiState.serverVersion)
                            } else {
                                uiState.serverUrl
                            }
                        )
                    } else if (uiState.serverUrl.isNotEmpty()) {
                        SettingItem(
                            title = uiState.serverUrl,
                            subtitle = null
                        )
                    }

                    if (uiState.isApiKeyLogin) {
                        UserSelectionSettingItem(
                            users = uiState.availableUsers,
                            selectedUserId = uiState.selectedUserId,
                            hasExplicitUserSelection = uiState.hasExplicitUserSelection,
                            isLoading = uiState.isLoadingUsers,
                            onUserSelected = { user -> viewModel.selectUser(user.id, user.name) }
                        )
                    } else {
                        SwitchAccountSettingItem(
                            currentUsername = uiState.selectedUsername,
                            onClick = { showSwitchAccountSheet = true }
                        )
                    }

                    ClickableSettingItem(
                        title = translatedString(R.string.settings_change_server),
                        subtitle = translatedString(R.string.settings_change_server_subtitle),
                        onClick = { showChangeServerDialog = true }
                    )
                }
            }

            // Theme Section
            item {
                SettingsSection(title = translatedString(R.string.settings_section_appearance)) {
                    DropdownSettingsItem(
                        title = translatedString(R.string.settings_theme),
                        options = listOf(
                            AppTheme.LIGHT to translatedString(R.string.settings_theme_light),
                            AppTheme.DARK to translatedString(R.string.settings_theme_dark),
                            AppTheme.SYSTEM to translatedString(R.string.settings_theme_system)
                        ),
                        selectedOption = uiState.theme,
                        onOptionSelected = { theme ->
                            viewModel.setTheme(theme)
                            onThemeChanged(theme)
                        }
                    )

                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        ClickableSettingItem(
                            title = translatedString(R.string.settings_language),
                            subtitle = uiState.currentLocaleName.ifEmpty { translatedString(R.string.settings_language_subtitle) },
                            onClick = {
                                val intent = Intent(Settings.ACTION_APP_LOCALE_SETTINGS).apply {
                                    data = Uri.fromParts("package", context.packageName, null)
                                }
                                context.startActivity(intent)
                            }
                        )
                    }

                    if (uiState.isDownloadingModel) {
                        Text(
                            text = translatedString(R.string.settings_downloading_translation_model),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .padding(horizontal = 16.dp, vertical = 4.dp)
                        )
                        LinearProgressIndicator(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 4.dp)
                        )
                    }

                    SwitchSettingItem(
                        title = translatedString(R.string.settings_dynamic_translation),
                        subtitle = translatedString(R.string.settings_dynamic_translation_subtitle),
                        checked = uiState.dynamicTranslationEnabled,
                        onCheckedChange = viewModel::setDynamicTranslationEnabled
                    )
                }
            }
            
            // Hidden Libraries Section
            item {
                if (uiState.availableLibraries.isNotEmpty()) {
                    SettingsSection(title = translatedString(R.string.settings_hidden_libraries)) {
                        Text(
                            text = translatedString(R.string.settings_hidden_libraries_subtitle),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                        )
                        uiState.availableLibraries.forEach { library ->
                            SwitchSettingItem(
                                title = library.name.asString(),
                                subtitle = null,
                                checked = !uiState.hiddenLibraryIds.contains(library.id),
                                onCheckedChange = { viewModel.toggleLibraryVisibility(library.id) }
                            )
                        }
                    }
                }
            }

            // Pagination Section
            item {
                SettingsSection(title = translatedString(R.string.settings_section_browsing)) {
                    DropdownSettingsItem(
                        title = translatedString(R.string.settings_items_per_page),
                        options = listOf(
                            10 to "10",
                            20 to "20",
                            30 to "30",
                            50 to "50",
                            100 to "100",
                            Int.MAX_VALUE to translatedString(R.string.settings_show_all)
                        ),
                        selectedOption = uiState.itemsPerPage,
                        onOptionSelected = viewModel::setItemsPerPage
                    )

                    DropdownSettingsItem(
                        title = translatedString(R.string.settings_browse_layout),
                        options = listOf(
                            BrowseLayout.CARD to translatedString(R.string.settings_browse_layout_card),
                            BrowseLayout.LIST to translatedString(R.string.settings_browse_layout_list)
                        ),
                        selectedOption = uiState.browseLayout,
                        onOptionSelected = viewModel::setBrowseLayout
                    )
                }
            }
            
            // Playback Section
            item {
                SettingsSection(title = translatedString(R.string.settings_section_playback)) {
                    DropdownSettingsItem(
                        title = translatedString(R.string.settings_preferred_audio_language),
                        options = listOf(
                            "" to translatedString(R.string.settings_audio_language_default),
                            "eng" to translatedString(R.string.settings_audio_language_english),
                            "spa" to translatedString(R.string.settings_audio_language_spanish),
                            "fra" to translatedString(R.string.settings_audio_language_french),
                            "deu" to translatedString(R.string.settings_audio_language_german),
                            "ita" to translatedString(R.string.settings_audio_language_italian),
                            "por" to translatedString(R.string.settings_audio_language_portuguese),
                            "rus" to translatedString(R.string.settings_audio_language_russian),
                            "jpn" to translatedString(R.string.settings_audio_language_japanese),
                            "kor" to translatedString(R.string.settings_audio_language_korean),
                            "zho" to translatedString(R.string.settings_audio_language_chinese)
                        ),
                        selectedOption = uiState.preferredAudioLanguage,
                        onOptionSelected = viewModel::setPreferredAudioLanguage
                    )

                    DropdownSettingsItem(
                        title = translatedString(R.string.settings_skip_behavior),
                        subtitle = translatedString(R.string.settings_skip_behavior_subtitle),
                        options = listOf(
                            SkipBehavior.SHOW_BUTTON to translatedString(R.string.settings_skip_behavior_show_button),
                            SkipBehavior.AUTO_SKIP to translatedString(R.string.settings_skip_behavior_auto_skip),
                            SkipBehavior.NONE to translatedString(R.string.settings_skip_behavior_none)
                        ),
                        selectedOption = uiState.skipBehavior,
                        onOptionSelected = viewModel::setSkipBehavior
                    )

                    SwitchSettingItem(
                        title = translatedString(R.string.settings_autoplay_next),
                        checked = uiState.autoPlayNextEpisode,
                        onCheckedChange = viewModel::setAutoPlayNextEpisode
                    )

                    DropdownSettingsItem(
                        title = translatedString(R.string.settings_watch_progress_mode),
                        options = listOf(
                            WatchProgressMode.ALL_PLAYBACK to translatedString(R.string.settings_watch_progress_mode_all),
                            WatchProgressMode.CONTINUE_WATCHING to translatedString(R.string.settings_watch_progress_mode_continue),
                            WatchProgressMode.NONE to translatedString(R.string.settings_watch_progress_mode_none)
                        ),
                        selectedOption = uiState.watchProgressMode,
                        onOptionSelected = viewModel::setWatchProgressMode
                    )

                    SwitchSettingItem(
                        title = translatedString(R.string.settings_prefer_direct_play),
                        subtitle = translatedString(R.string.settings_prefer_direct_play_subtitle),
                        checked = uiState.preferDirectPlay,
                        onCheckedChange = viewModel::setPreferDirectPlay
                    )

                    SwitchSettingItem(
                        title = translatedString(R.string.settings_ignore_camera_cutout),
                        subtitle = translatedString(R.string.settings_ignore_camera_cutout_subtitle),
                        checked = uiState.ignoreCameraCutout,
                        onCheckedChange = viewModel::setIgnoreCameraCutout
                    )

                    SwitchSettingItem(
                        title = translatedString(R.string.settings_prefer_local_previews),
                        subtitle = translatedString(R.string.settings_prefer_local_previews_subtitle),
                        checked = uiState.preferLocalPreviews,
                        onCheckedChange = viewModel::setPreferLocalPreviews
                    )
                }
            }
            
            // Export Section
            item {
                SettingsSection(title = translatedString(R.string.settings_section_export)) {
                    DropdownSettingsItem(
                        title = translatedString(R.string.settings_export_format),
                        subtitle = translatedString(R.string.settings_export_format_subtitle),
                        options = listOf(
                            ExportFormat.JSON to translatedString(R.string.settings_export_json),
                            ExportFormat.CSV to translatedString(R.string.settings_export_csv),
                            ExportFormat.XML to translatedString(R.string.settings_export_xml)
                        ),
                        selectedOption = uiState.exportFormat,
                        onOptionSelected = viewModel::setExportFormat
                    )
                    
                    if (uiState.exportFormat == ExportFormat.JSON) {
                        SwitchSettingItem(
                            title = translatedString(R.string.settings_pretty_print),
                            subtitle = translatedString(R.string.settings_pretty_print_subtitle),
                            checked = uiState.prettyPrintJson,
                            onCheckedChange = viewModel::setPrettyPrintJson
                        )
                    }
                }
            }
            
            // SkipMe.db
            item {
                SettingsSection(title = translatedString(R.string.settings_section_admin)) {
                    SwitchSettingItem(
                        title = translatedString(R.string.settings_disable_skipme_segments),
                        subtitle = translatedString(R.string.settings_disable_skipme_segments_subtitle),
                        checked = uiState.disableSkipMeSegments,
                        onCheckedChange = viewModel::setDisableSkipMeSegments
                    )
                }
            }
            
            // Codecs Section
            item {
                SettingsSection(title = translatedString(R.string.settings_section_codecs)) {
                    ClickableSettingItem(
                        title = translatedString(R.string.settings_section_codecs),
                        subtitle = translatedString(R.string.settings_codecs_subtitle),
                        onClick = { showCodecSheet = true }
                    )
                }
            }
            
            // About Section
            item {
                SettingsSection(title = translatedString(R.string.settings_section_about)) {
                    ClickableSettingItem(
                        title = translatedString(R.string.settings_about),
                        subtitle = translatedString(R.string.settings_about_subtitle),
                        onClick = { showAboutDialog = true }
                    )
                }
            }
            
            // Add bottom padding
            item {
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
    
    if (showAboutDialog) {
        AboutDialog(onDismiss = { showAboutDialog = false })
    }
    
    if (showCodecSheet) {
        CodecSheet(
            videoCodecs = uiState.supportedVideoCodecs,
            audioCodecs = uiState.supportedAudioCodecs,
            onDismiss = { showCodecSheet = false }
        )
    }
    
    if (showChangeServerDialog) {
        AlertDialog(
            onDismissRequest = { showChangeServerDialog = false },
            title = { Text(translatedString(R.string.settings_change_server)) },
            text = { Text(translatedString(R.string.settings_change_server_dialog_message)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showChangeServerDialog = false
                        viewModel.clearAuthenticationAndRestart()
                        onRestartConnection()
                    }
                ) {
                    Text(translatedString(R.string.continue_button))
                }
            },
            dismissButton = {
                TextButton(onClick = { showChangeServerDialog = false }) {
                    Text(translatedString(R.string.cancel))
                }
            }
        )
    }

    var switchRequested by remember { mutableStateOf(false) }

    if (showSwitchAccountSheet) {
        SwitchAccountSheet(
            isSwitching = uiState.isSwitchingUser,
            onDismiss = {
                showSwitchAccountSheet = false
                switchRequested = false
            },
            onSwitch = { username, password ->
                switchRequested = true
                viewModel.switchUserWithCredentials(username, password)
            }
        )

        // Auto-dismiss once switching completes (only after it was actually started)
        LaunchedEffect(uiState.isSwitchingUser, switchRequested) {
            if (switchRequested && !uiState.isSwitchingUser) {
                showSwitchAccountSheet = false
                switchRequested = false
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun UserSelectionSettingItem(
    users: List<UserInfo>,
    selectedUserId: String,
    hasExplicitUserSelection: Boolean,
    isLoading: Boolean,
    onUserSelected: (UserInfo) -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }
    val selectedUser = if (hasExplicitUserSelection) users.firstOrNull { it.id == selectedUserId } else null

    Column(modifier = modifier.fillMaxWidth()) {
        when {
            isLoading -> CircularProgressIndicator(
                modifier = Modifier
                    .padding(horizontal = 16.dp, vertical = 12.dp)
                    .size(24.dp)
            )
            users.isEmpty() -> Text(
                text = translatedString(R.string.settings_active_user_none),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
            )
            else -> ExposedDropdownMenuBox(
                expanded = expanded,
                onExpandedChange = { expanded = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                OutlinedTextField(
                    value = selectedUser?.name ?: "",
                    onValueChange = {},
                    readOnly = true,
                    placeholder = { Text(translatedString(R.string.settings_select_user)) },
                    leadingIcon = {
                        UserAvatar(
                            avatarUrl = selectedUser?.avatarUrl,
                            size = 28
                        )
                    },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                    modifier = Modifier
                        .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                        .fillMaxWidth()
                )

                ExposedDropdownMenu(
                    expanded = expanded,
                    onDismissRequest = { expanded = false }
                ) {
                    users.forEach { user ->
                        DropdownMenuItem(
                            text = {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    UserAvatar(avatarUrl = user.avatarUrl, size = 32)
                                    Text(
                                        text = user.name,
                                        modifier = Modifier.padding(start = 12.dp),
                                        style = MaterialTheme.typography.bodyLarge
                                    )
                                }
                            },
                            onClick = {
                                onUserSelected(user)
                                expanded = false
                            },
                            contentPadding = ExposedDropdownMenuDefaults.ItemContentPadding
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SwitchAccountSettingItem(
    currentUsername: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth()) {
        ClickableSettingItem(
            title = currentUsername.ifEmpty { translatedString(R.string.settings_switch_account) },
            subtitle = translatedString(R.string.settings_switch_account_subtitle),
            onClick = onClick
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SwitchAccountSheet(
    isSwitching: Boolean,
    onDismiss: () -> Unit,
    onSwitch: (username: String, password: String) -> Unit
) {
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = translatedString(R.string.settings_switch_account),
                style = MaterialTheme.typography.headlineSmall
            )
            OutlinedTextField(
                value = username,
                onValueChange = { username = it },
                label = { Text(translatedString(R.string.auth_username)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = password,
                onValueChange = { password = it },
                label = { Text(translatedString(R.string.auth_password)) },
                singleLine = true,
                visualTransformation = if (passwordVisible) androidx.compose.ui.text.input.VisualTransformation.None else PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                trailingIcon = {
                    IconButton(onClick = { passwordVisible = !passwordVisible }) {
                        Icon(
                            imageVector = if (passwordVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                            contentDescription = null
                        )
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )
            if (isSwitching) {
                CircularProgressIndicator(modifier = Modifier.align(Alignment.CenterHorizontally))
            } else {
                Button(
                    onClick = { onSwitch(username, password) },
                    enabled = username.isNotBlank(),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(translatedString(R.string.auth_sign_in_button))
                }
            }
        }
    }
}

@Composable
private fun UserAvatar(
    avatarUrl: String?,
    size: Int,
    modifier: Modifier = Modifier
) {
    val sizeDp = size.dp
    if (avatarUrl != null) {
        AsyncImage(
            model = avatarUrl,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = modifier
                .size(sizeDp)
                .clip(CircleShape)
        )
    } else {
        Box(
            contentAlignment = Alignment.Center,
            modifier = modifier
                .size(sizeDp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.secondaryContainer)
        ) {
            Icon(
                imageVector = Icons.Filled.Person,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.size((sizeDp * 0.65f))
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CodecSheet(
    videoCodecs: List<String>,
    audioCodecs: List<String>,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
        ) {
            Text(
                text = translatedString(R.string.settings_section_codecs),
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.padding(bottom = 16.dp)
            )
            CodecTable(videoCodecs = videoCodecs, audioCodecs = audioCodecs)
            Spacer(modifier = Modifier.height(16.dp))
            Button(
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(translatedString(R.string.done))
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
fun CodecTable(videoCodecs: List<String>, audioCodecs: List<String>) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.small)
    ) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .padding(8.dp)
        ) {
            Text(
                text = translatedString(R.string.settings_video_codecs),
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = translatedString(R.string.settings_audio_codecs),
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
        }

        val maxRows = maxOf(videoCodecs.size, audioCodecs.size)
        if (maxRows == 0) {
            Row(modifier = Modifier.padding(8.dp)) {
                Text(translatedString(R.string.none), style = MaterialTheme.typography.bodyMedium)
            }
        } else {
            for (i in 0 until maxRows) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(8.dp)
                ) {
                    Text(
                        text = videoCodecs.getOrNull(i) ?: "",
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        text = audioCodecs.getOrNull(i) ?: "",
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        }
    }
}
