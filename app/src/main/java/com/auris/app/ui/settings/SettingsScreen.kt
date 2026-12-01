package com.auris.app.ui.settings

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.auris.app.BuildConfig
import com.auris.app.ui.components.PermissionDeniedCard
import com.auris.app.ui.theme.AurisAccent
import com.auris.app.ui.theme.AurisBackdrop
import com.auris.app.ui.theme.AurisOnSurface
import com.auris.app.ui.theme.AurisOnSurfaceVariant
import com.auris.app.ui.theme.AurisRadii
import com.auris.app.ui.theme.AurisSurface

/**
 * Settings.
 *
 * ### Why security state is on this screen rather than buried
 * "Are the extensions I'm running actually the ones their authors published?" is the question a
 * user should be able to answer without leaving the app. Showing a per-extension verdict next to
 * the repository it came from makes the security model legible: what is verified against a
 * published key, what is only pinned, and what is unknown because it predates checking.
 *
 * It also makes the limits visible. A screen that simply said "extensions are verified" would be
 * lying whenever the repository publishes no signing key.
 */
@Composable
fun SettingsScreen(
    state: SettingsUiState,
    onRepoUrlChange: (String) -> Unit,
    onBeginRepoEdit: () -> Unit,
    onCancelRepoEdit: () -> Unit,
    onFingerprintChange: (String) -> Unit,
    onResetRepo: () -> Unit = {},
    onOpenExtensions: () -> Unit,
    onOpenDiagnostics: () -> Unit,
    modifier: Modifier = Modifier,
    nsfwVisible: Boolean = false,
    onNsfwVisibleChange: (Boolean) -> Unit = {},
    onSignOut: () -> Unit = {},
    onDeleteAccount: () -> Unit = {},
    onCheckForUpdates: () -> Unit = {},
) {
    val context = LocalContext.current

    AurisBackdrop(modifier = modifier) {
        LazyColumn(
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 56.dp, bottom = 130.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item { SectionTitle("Account") }

            item {
                SettingRow(
                    title = state.accountEmail ?: "Signed in",
                    subtitle = "Your library syncs to this account",
                    onClick = null,
                )
            }

            item { BrandButton(text = "Sign out", onClick = onSignOut) }

            item {
                DestructiveButton(
                    text = "Delete account",
                    enabled = !state.isDeletingAccount,
                    onClick = onDeleteAccount,
                )
            }

            item { SectionTitle("Extension repository") }

            item {
                RepoSection(
                    state = state,
                    onRepoUrlChange = onRepoUrlChange,
                    onBeginRepoEdit = onBeginRepoEdit,
                    onCancelRepoEdit = onCancelRepoEdit,
                    onFingerprintChange = onFingerprintChange,
                    onResetRepo = onResetRepo,
                )
            }

            item {
                SettingRow(
                    title = "Manage extensions",
                    subtitle = "${state.extensions.size} installed",
                    onClick = onOpenExtensions,
                )
            }

            item { SectionTitle("Security") }

            item { SecuritySummary(state) }

            if (state.isEmpty) {
                item {
                    Text(
                        text = "No extensions installed yet, so there is nothing to verify.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = AurisOnSurfaceVariant,
                    )
                }
            } else {
                items(state.extensions.size) { index ->
                    val extension = state.extensions[index]
                    ExtensionSecurityRow(extension)
                }
            }

            item { SectionTitle("Content") }

            item {
                SettingRow(
                    title = "Show adult content",
                    subtitle = if (nsfwVisible) "Visible" else "Hidden",
                    trailing = {
                        Switch(checked = nsfwVisible, onCheckedChange = onNsfwVisibleChange)
                    },
                    onClick = { onNsfwVisibleChange(!nsfwVisible) },
                )
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                item { SectionTitle("Notifications") }
                item { NotificationsSection() }
            }

            item { SectionTitle("Diagnostics") }

            item {
                SettingRow(
                    title = "Logs and app state",
                    subtitle = "Export redacted diagnostics",
                    onClick = onOpenDiagnostics,
                )
            }

            item { SectionTitle("About Auris") }

            item {
                SettingRow(
                    title = "App version",
                    subtitle = "v${BuildConfig.VERSION_NAME}",
                    onClick = null,
                )
            }

            when (val status = state.updateStatus) {
                is UpdateCheckStatus.Checking -> {
                    item {
                        SettingRow(
                            title = "Checking for updates…",
                            subtitle = "Connecting to GitHub",
                            onClick = null,
                        )
                    }
                }
                is UpdateCheckStatus.UpdateAvailable -> {
                    item {
                        UpdateAvailableCard(
                            status = status,
                            onViewRelease = {
                                runCatching {
                                    // html_url comes from the release JSON; only launch
                                    // https github.com URLs.
                                    if (com.auris.app.core.network.HttpsUrl.isAllowed(
                                            status.htmlUrl, setOf("github.com"),
                                        )
                                    ) {
                                        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(status.htmlUrl)).apply {
                                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                        }
                                        context.startActivity(intent)
                                    }
                                }
                            },
                        )
                    }
                }
                is UpdateCheckStatus.UpToDate -> {
                    item {
                        SettingRow(
                            title = "Auris is up to date (v${status.version})",
                            subtitle = "You are on the latest version",
                            onClick = null,
                            trailing = {
                                Icon(
                                    imageVector = Icons.Filled.CheckCircle,
                                    contentDescription = null,
                                    tint = AurisAccent,
                                    modifier = Modifier.size(18.dp),
                                )
                            },
                        )
                    }
                }
                is UpdateCheckStatus.Error -> {
                    item {
                        InfoBanner(
                            text = "Could not check for updates: ${status.message}",
                            isWarning = true,
                        )
                    }
                }
                is UpdateCheckStatus.Idle -> {
                    // Non-intrusive: no extra banner
                }
            }

            item {
                BrandButton(
                    text = if (state.updateStatus is UpdateCheckStatus.Checking) "Checking…" else "Check for updates",
                    onClick = onCheckForUpdates,
                )
            }
        }

        state.message?.let { message ->
            Surface(
                shape = RoundedCornerShape(AurisRadii.chip),
                color = AurisSurface,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(horizontal = 20.dp, vertical = 48.dp),
            ) {
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodySmall,
                    color = AurisOnSurface,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                )
            }
        }
    }
}

// ---- Notifications -----------------------------------------------------------

/**
 * The notification permission, which is what puts playback controls in the shade.
 *
 * The permission is not required to play anything: audio keeps working and the in-app player
 * still has every control. It is presented as a denied state rather than hidden, because a user
 * who dismissed the prompt has no other place in the app to discover that it can be re-enabled.
 */
@Composable
private fun NotificationsSection() {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var granted by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED,
        )
    }

    // Re-read on resume: the user may have changed the permission in system settings and come
    // straight back. The launcher callback covers the in-app prompt, not that route.
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                granted = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS,
                ) == PackageManager.PERMISSION_GRANTED
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { result -> granted = result }

    if (granted) {
        SettingRow(
            title = "Playback notifications",
            subtitle = "Allowed \u2014 controls appear in the notification shade",
            onClick = null,
        )
    } else {
        PermissionDeniedCard(
            title = "Notifications are off",
            description = "Auris shows playback controls in the notification shade so you can " +
                "pause, skip or stop without reopening the app. Playback still works without " +
                "this permission; the controls simply stay inside Auris.",
            onAllow = { launcher.launch(Manifest.permission.POST_NOTIFICATIONS) },
            onOpenSettings = {
                runCatching {
                    context.startActivity(
                        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                            putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        },
                    )
                }
            },
        )
    }
}

// ---- Repository --------------------------------------------------------------

@Composable
private fun RepoSection(
    state: SettingsUiState,
    onRepoUrlChange: (String) -> Unit,
    onBeginRepoEdit: () -> Unit,
    onCancelRepoEdit: () -> Unit,
    onFingerprintChange: (String) -> Unit,
    onResetRepo: () -> Unit = {},
) {
    Column {
        if (state.repoEditing) {
            var field by remember { mutableStateOf(TextFieldValue(state.repoUrl)) }

            Surface(
                shape = RoundedCornerShape(AurisRadii.button),
                color = AurisSurface,
                modifier = Modifier.fillMaxWidth(),
            ) {
                BasicTextField(
                    value = field,
                    onValueChange = { value ->
                        field = value
                        onRepoUrlChange(value.text)
                    },
                    singleLine = true,
                    textStyle = androidx.compose.ui.text.TextStyle(color = AurisOnSurface),
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                )
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SmallButton(text = "Save", onClick = onBeginRepoEdit)
                SmallButton(text = "Cancel", onClick = onCancelRepoEdit)
            }
        } else {
            SettingRow(
                title = state.repoName,
                subtitle = state.repoUrl,
                onClick = onBeginRepoEdit,
            )
        }

        Spacer(Modifier.height(12.dp))

        // Stated rather than implied. A repository with no published key cannot produce a
        // verified verdict, and a user deserves to know that before trusting the list.
        InfoBanner(
            text = if (state.repoHasNoKey) {
                "No signing key is set for this repository. Extensions are pinned to the key " +
                    "they were first installed with, which detects a later swap but cannot " +
                    "confirm the publisher."
            } else {
                "Extensions are checked against this repository's signing key."
            },
            isWarning = state.repoHasNoKey,
        )

        Spacer(Modifier.height(12.dp))
        SigningKeyField(state, onFingerprintChange)

        Spacer(Modifier.height(8.dp))
        SmallButton(text = "Reset to default repository", onClick = onResetRepo)
    }
}

/**
 * The repository's signing key fingerprint.
 *
 * ### Why this is a manual field rather than something we fetch
 * The fingerprint is what identifies the *publisher*. Fetching it from the repository we are
 * asking to trust would make the check circular — the server would supply the value used to
 * validate the server's own files. It has to come from somewhere the user already trusts:
 * the repository's own site, a keyserver, or the maintainer.
 *
 * That is why it is not auto-populated from `index.json`, even though Keiyoushi's index does
 * carry a `signingKey` field. This manually configured key is enforced during installation.
 */
@Composable
private fun SigningKeyField(
    state: SettingsUiState,
    onFingerprintChange: (String) -> Unit,
) {
    var field by remember(state.repoDeclaredKey) {
        mutableStateOf(TextFieldValue(state.repoDeclaredKey.orEmpty()))
    }

    Column {
        Text(
            text = "Signing key fingerprint",
            style = MaterialTheme.typography.bodyLarge,
            color = AurisOnSurface,
        )
        Text(
            text = "64 hex characters. Colons are accepted and ignored.",
            style = MaterialTheme.typography.bodySmall,
            color = AurisOnSurfaceVariant,
        )
        Spacer(Modifier.height(8.dp))

        Surface(
            shape = RoundedCornerShape(AurisRadii.button),
            color = AurisSurface,
            modifier = Modifier.fillMaxWidth(),
        ) {
            BasicTextField(
                value = field,
                onValueChange = { value ->
                    field = value
                    // Passed straight through: the view model owns validation so the rule lives
                    // beside SignatureVerifier rather than being restated in the UI.
                    onFingerprintChange(value.text)
                },
                singleLine = true,
                textStyle = androidx.compose.ui.text.TextStyle(color = AurisOnSurface),
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            )
        }

        if (!state.repoHasNoKey) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Saved. Installs signed by a different key are refused.",
                style = MaterialTheme.typography.labelSmall,
                color = AurisAccent,
            )
        }
    }
}

// ---- Security ----------------------------------------------------------------

@Composable
private fun SecuritySummary(state: SettingsUiState) {
    Column {
        if (state.extensions.isEmpty()) {
            Text(
                text = "Nothing installed yet.",
                style = MaterialTheme.typography.bodyMedium,
                color = AurisOnSurfaceVariant,
            )
            return@Column
        }

        CountRow(label = "Verified against repository key", count = state.verifiedCount)
        CountRow(label = "Pinned on first install", count = state.pinnedCount)
        CountRow(label = "Installed before verification", count = state.unrecordedCount)
    }
}

@Composable
private fun CountRow(label: String, count: Int) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = AurisOnSurfaceVariant,
        )
        Text(
            text = count.toString(),
            style = MaterialTheme.typography.titleSmall,
            color = AurisOnSurface,
        )
    }
}

@Composable
private fun ExtensionSecurityRow(extension: ExtensionSecurity) {
    val (icon, tint, label) = when (extension.trust) {
        ExtensionTrust.VERIFIED ->
            Triple(Icons.Filled.CheckCircle, AurisAccent, "Verified")

        // Deliberately not styled as a success. Pinned means "unchanged since first install",
        // which is weaker and must not read as a clean bill of health.
        ExtensionTrust.PINNED ->
            Triple(Icons.Filled.Lock, AurisOnSurfaceVariant, "Pinned")

        ExtensionTrust.UNRECORDED ->
            Triple(Icons.Filled.Warning, MaterialTheme.colorScheme.error, "Not verified")
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = extension.label,
                style = MaterialTheme.typography.bodyLarge,
                color = AurisOnSurface,
            )
            Text(
                text = extension.fingerprintShort ?: "no fingerprint recorded",
                style = MaterialTheme.typography.bodySmall,
                color = AurisOnSurfaceVariant,
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = tint,
        )
    }
}

// ---- Updater -----------------------------------------------------------------

@Composable
private fun UpdateAvailableCard(
    status: UpdateCheckStatus.UpdateAvailable,
    onViewRelease: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(AurisRadii.button),
        color = AurisSurface,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Filled.SystemUpdate,
                    contentDescription = null,
                    tint = AurisAccent,
                    modifier = Modifier.size(20.dp),
                )
                Text(
                    text = "Update available: ${status.version}",
                    style = MaterialTheme.typography.titleMedium,
                    color = AurisOnSurface,
                )
            }
            if (!status.bodySnippet.isNullOrBlank()) {
                Text(
                    text = status.bodySnippet,
                    style = MaterialTheme.typography.bodySmall,
                    color = AurisOnSurfaceVariant,
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            BrandButton(
                text = "View Release on GitHub",
                onClick = onViewRelease,
            )
        }
    }
}

// ---- Shared pieces -----------------------------------------------------------

@Composable
private fun SettingRow(
    title: String,
    subtitle: String?,
    onClick: (() -> Unit)? = null,
    trailing: @Composable (() -> Unit)? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (onClick != null) {
                    Modifier.clickable(onClick = onClick)
                } else {
                    Modifier
                },
            )
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = AurisOnSurface,
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = AurisOnSurfaceVariant,
                )
            }
        }
        trailing?.invoke()
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        color = AurisAccent,
        modifier = Modifier.padding(top = 10.dp),
    )
}

@Composable
private fun InfoBanner(text: String, isWarning: Boolean) {
    Surface(
        shape = RoundedCornerShape(AurisRadii.chip),
        color = if (isWarning) {
            MaterialTheme.colorScheme.error.copy(alpha = 0.12f)
        } else {
            AurisSurface
        },
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = if (isWarning) MaterialTheme.colorScheme.error else AurisOnSurfaceVariant,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
        )
    }
}

@Composable
private fun SmallButton(text: String, onClick: () -> Unit) {
    com.auris.app.ui.components.StateActionButton(text, onClick, filled = false)
}

@Composable
private fun BrandButton(text: String, onClick: () -> Unit) {
    com.auris.app.ui.components.StateActionButton(text, onClick)
}

/**
 * Irreversible action styling: error container, disabled while running so a
 * second tap cannot fire a duplicate delete mid-handover to the login gate.
 */
@Composable
private fun DestructiveButton(text: String, enabled: Boolean, onClick: () -> Unit) {
    androidx.compose.material3.Button(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(AurisRadii.button),
        colors = androidx.compose.material3.ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.error,
            contentColor = MaterialTheme.colorScheme.onError,
        ),
    ) {
        Text(text, maxLines = 1)
    }
}
