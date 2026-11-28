package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.data.AllowedEmailRecord
import com.example.data.AppAccessAndUpdateManager
import com.example.data.AppAccessAndUpdatePolicy
import com.example.data.ClientAppConfig
import com.example.ui.theme.LocalScienceLiftColors
import kotlinx.coroutines.launch

@Composable
fun OwnerBetaAdminScreen(
    currentAdminEmail: String,
    onFeedback: (String) -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val ext = LocalScienceLiftColors.current
    val manager = remember(context) { AppAccessAndUpdateManager(context) }
    val normalizedSelf = remember(currentAdminEmail) { currentAdminEmail.trim().lowercase() }

    var isLoading by remember { mutableStateOf(true) }
    var isSaving by remember { mutableStateOf(false) }
    var allowedEmails by remember { mutableStateOf<List<AllowedEmailRecord>>(emptyList()) }

    var newEmailInput by remember { mutableStateOf("") }
    var newNoteInput by remember { mutableStateOf("") }

    var minVersionInput by remember { mutableStateOf(BuildConfig.VERSION_CODE.toString()) }
    var latestVersionInput by remember { mutableStateOf(BuildConfig.VERSION_CODE.toString()) }
    var latestNameInput by remember { mutableStateOf(BuildConfig.VERSION_NAME) }
    var githubUrlInput by remember { mutableStateOf("") }
    var releaseNotesInput by remember { mutableStateOf("") }

    fun reloadAll() {
        scope.launch {
            isLoading = true
            val emailsRes = manager.loadAdminAllowedEmails()
            emailsRes.onSuccess { allowedEmails = it }
                .onFailure { onFeedback(it.localizedMessage ?: "Failed to load allowlist") }

            val configRes = manager.loadAdminClientConfig()
            configRes.onSuccess { cfg ->
                minVersionInput = cfg.minVersionCode.toString()
                latestVersionInput = cfg.latestVersionCode.toString()
                latestNameInput = cfg.latestVersionName
                githubUrlInput = cfg.githubReleaseUrl
                releaseNotesInput = cfg.releaseNotes
            }.onFailure {
                onFeedback(it.localizedMessage ?: "Failed to load update config")
            }
            isLoading = false
        }
    }

    LaunchedEffect(Unit) { reloadAll() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("owner_beta_admin_screen"),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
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
            Icon(Icons.Default.AdminPanelSettings, null, tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text("Beta Access & Update Admin", style = MaterialTheme.typography.titleLarge)
                Text(
                    "Owner-only controls • Synced live to Firestore",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(onClick = { reloadAll() }, enabled = !isLoading && !isSaving) {
                Icon(Icons.Default.Refresh, contentDescription = "Refresh admin config")
            }
        }

        if (isLoading) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                CircularProgressIndicator()
                Spacer(Modifier.height(10.dp))
                Text(
                    "Loading Firestore allowlist & config...",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .widthIn(max = 640.dp),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Section 1: Add Friend Email
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, ext.cardBorder),
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Default.PersonAdd, null, tint = MaterialTheme.colorScheme.primary)
                                Text(
                                    "Invite Friend Email",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            Text(
                                "Only allowlisted Google emails (plus your owner account) can access Firestore cloud sync and Gemini AI.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            OutlinedTextField(
                                value = newEmailInput,
                                onValueChange = { newEmailInput = it },
                                label = { Text("Friend's Google Email") },
                                placeholder = { Text("friend@gmail.com") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("admin_add_email_input")
                            )
                            OutlinedTextField(
                                value = newNoteInput,
                                onValueChange = { newNoteInput = it },
                                label = { Text("Label (Optional)") },
                                placeholder = { Text("Gym partner") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Button(
                                onClick = {
                                    scope.launch {
                                        isSaving = true
                                        val res = manager.upsertAllowedEmail(
                                            email = newEmailInput,
                                            enabled = true,
                                            note = newNoteInput
                                        )
                                        res.onSuccess {
                                            newEmailInput = ""
                                            newNoteInput = ""
                                            onFeedback("Friend email allowlisted!")
                                            reloadAll()
                                        }.onFailure {
                                            onFeedback(it.localizedMessage ?: "Could not add email")
                                        }
                                        isSaving = false
                                    }
                                },
                                enabled = !isSaving && newEmailInput.isNotBlank(),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("admin_add_email_button")
                            ) {
                                Text("Add to Allowlist", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                // Section 2: Current Allowlisted Emails
                item {
                    Text(
                        text = "Allowlisted Friends (${allowedEmails.size})",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                }

                items(allowedEmails, key = { it.email }) { record ->
                    val isSelfAdmin = record.email == normalizedSelf
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, if (record.enabled) ext.emeraldBorder else ext.cardBorder),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = record.email,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium
                                )
                                val subtitle = buildString {
                                    append(if (record.enabled) "Active" else "Paused")
                                    if (record.isAdmin) append(" • Admin")
                                    if (isSelfAdmin) append(" (You)")
                                    if (record.note.isNotBlank()) append(" • ${record.note}")
                                }
                                Text(
                                    text = subtitle,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (record.enabled) ext.emerald else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (!isSelfAdmin) {
                                Switch(
                                    checked = record.enabled,
                                    enabled = !isSaving,
                                    onCheckedChange = { nextEnabled ->
                                        scope.launch {
                                            isSaving = true
                                            val res = manager.upsertAllowedEmail(
                                                email = record.email,
                                                enabled = nextEnabled,
                                                role = record.role,
                                                note = record.note
                                            )
                                            res.onSuccess {
                                                onFeedback(
                                                    if (nextEnabled) "Enabled ${record.email}" else "Paused ${record.email}"
                                                )
                                                reloadAll()
                                            }.onFailure {
                                                onFeedback(it.localizedMessage ?: "Failed to update access")
                                            }
                                            isSaving = false
                                        }
                                    }
                                )
                                IconButton(
                                    enabled = !isSaving,
                                    onClick = {
                                        scope.launch {
                                            isSaving = true
                                            val res = manager.removeAllowedEmail(record.email)
                                            res.onSuccess {
                                                onFeedback("Removed ${record.email}")
                                                reloadAll()
                                            }.onFailure {
                                                onFeedback(it.localizedMessage ?: "Failed to remove email")
                                            }
                                            isSaving = false
                                        }
                                    }
                                ) {
                                    Icon(
                                        Icons.Default.DeleteOutline,
                                        contentDescription = "Remove ${record.email}",
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }
                    }
                }

                // Section 3: Remote App Update Gate (appConfig/client)
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, ext.cardBorder),
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Default.SystemUpdate, null, tint = MaterialTheme.colorScheme.primary)
                                Text(
                                    "Remote Version Update Gate",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            Text(
                                "Current installed build: v${BuildConfig.VERSION_NAME} (versionCode ${BuildConfig.VERSION_CODE}). Builds below Min Version Code are strictly blocked; builds below Latest Version Code see a dismissible banner.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = minVersionInput,
                                    onValueChange = { minVersionInput = it.filter { ch -> ch.isDigit() } },
                                    label = { Text("Min Code") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = latestVersionInput,
                                    onValueChange = { latestVersionInput = it.filter { ch -> ch.isDigit() } },
                                    label = { Text("Latest Code") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            OutlinedTextField(
                                value = latestNameInput,
                                onValueChange = { latestNameInput = it },
                                label = { Text("Latest Version Name") },
                                placeholder = { Text("1.4") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = githubUrlInput,
                                onValueChange = { githubUrlInput = it },
                                label = { Text("GitHub Releases URL (for APK installs)") },
                                placeholder = { Text(AppAccessAndUpdatePolicy.DEFAULT_GITHUB_RELEASES_URL) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = releaseNotesInput,
                                onValueChange = { releaseNotesInput = it },
                                label = { Text("Release Notes (Optional)") },
                                placeholder = { Text("Bug fixes and AI coach upgrades") },
                                maxLines = 3,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Button(
                                onClick = {
                                    scope.launch {
                                        isSaving = true
                                        val normalizedUrl = AppAccessAndUpdatePolicy
                                            .normalizeHttpUrl(githubUrlInput)
                                            .ifBlank { AppAccessAndUpdatePolicy.DEFAULT_GITHUB_RELEASES_URL }
                                        githubUrlInput = normalizedUrl
                                        val cfg = ClientAppConfig(
                                            minVersionCode = minVersionInput.toIntOrNull() ?: 0,
                                            latestVersionCode = latestVersionInput.toIntOrNull() ?: 0,
                                            latestVersionName = latestNameInput.trim(),
                                            releaseNotes = releaseNotesInput.trim(),
                                            githubReleaseUrl = normalizedUrl
                                        )
                                        val res = manager.saveAdminClientConfig(cfg)
                                        res.onSuccess {
                                            onFeedback("Saved appConfig/client update rules!")
                                        }.onFailure {
                                            onFeedback(it.localizedMessage ?: "Failed to save update config")
                                        }
                                        isSaving = false
                                    }
                                },
                                enabled = !isSaving,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("admin_save_config_button")
                            ) {
                                Icon(Icons.Default.Save, null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Save Update Config", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}
