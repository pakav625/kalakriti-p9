package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.theme.AntiqueGold
import com.example.ui.theme.DarkBrown
import com.example.ui.theme.DeepMaroon
import com.example.ui.theme.MutedBrown
import com.example.ui.theme.SandBeige
import com.example.ui.theme.WarmIvory

/**
 * Compact dismissible retry banner for temporary cloud auth/sync errors.
 * Keeps the main UI unobstructed while offering one-tap Retry and an optional
 * setup checklist dialog when backend configuration is still missing.
 */
@Composable
fun RetryBanner(
    visible: Boolean,
    message: String,
    actionLabel: String = "Retry",
    onRetry: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector = Icons.Outlined.CloudOff,
    testTag: String = "retry_banner",
    isRetrying: Boolean = false,
    errorCodeLabel: String? = null,
    supabaseHost: String? = null,
    firebaseProjectId: String = "gen-lang-client-0784315203"
) {
    var showDetailsDialog by remember { mutableStateOf(false) }

    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter = expandVertically(),
        exit = shrinkVertically()
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(enabled = !isRetrying) { showDetailsDialog = true }
                .testTag(testTag),
            shape = RoundedCornerShape(14.dp),
            color = SandBeige,
            shadowElevation = 4.dp,
            border = BorderStroke(1.dp, AntiqueGold.copy(alpha = 0.7f))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = 2.dp, top = 4.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = DeepMaroon,
                    modifier = Modifier.size(18.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = message,
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                        color = DarkBrown,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!errorCodeLabel.isNullOrBlank()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = errorCodeLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = DeepMaroon,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            Icon(
                                imageVector = Icons.Outlined.Info,
                                contentDescription = "View sync details",
                                tint = DeepMaroon.copy(alpha = 0.8f),
                                modifier = Modifier.size(12.dp)
                            )
                        }
                    }
                }
                TextButton(
                    onClick = onRetry,
                    enabled = !isRetrying,
                    modifier = Modifier.testTag("${testTag}_action")
                ) {
                    if (isRetrying) {
                        CircularProgressIndicator(
                            color = DeepMaroon,
                            strokeWidth = 2.dp,
                            modifier = Modifier
                                .padding(end = 4.dp)
                                .size(13.dp)
                        )
                        Text(
                            text = "Syncing…",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = DeepMaroon,
                            maxLines = 1
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Outlined.Refresh,
                            contentDescription = null,
                            tint = DeepMaroon,
                            modifier = Modifier
                                .padding(end = 3.dp)
                                .size(15.dp)
                        )
                        Text(
                            text = actionLabel,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = DeepMaroon,
                            maxLines = 1
                        )
                    }
                }
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = "Dismiss",
                        tint = MutedBrown,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }

    if (showDetailsDialog) {
        val targetHost = supabaseHost?.removePrefix("https://")?.trimEnd('/')
            ?.takeIf { it.isNotBlank() } ?: "your configured Supabase project"
        AlertDialog(
            onDismissRequest = { showDetailsDialog = false },
            containerColor = WarmIvory,
            title = {
                Text(
                    text = "Cloud Sync Status",
                    style = MaterialTheme.typography.headlineSmall,
                    color = DarkBrown
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Your profile, photos, and drafts are safely saved on this device. They will upload automatically once Supabase finishes connecting.",
                        style = MaterialTheme.typography.bodySmall,
                        color = DarkBrown
                    )
                    if (!errorCodeLabel.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = SandBeige
                        ) {
                            Text(
                                text = "Latest status: $errorCodeLabel",
                                style = MaterialTheme.typography.labelMedium,
                                color = DeepMaroon,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                    Text(
                        text = "Checklist for $targetHost:",
                        style = MaterialTheme.typography.labelLarge,
                        color = DarkBrown
                    )
                    Text(
                        text = "1. Open SQL Editor and run supabase/schema.sql (creates tables, RLS, and storage buckets).\n" +
                            "2. Open Authentication → Sign In / Providers → Third-Party Auth, enable Firebase Auth with project ID $firebaseProjectId.\n" +
                            "3. Confirm this app's SUPABASE_URL & SUPABASE_PUBLISHABLE_KEY in AI Studio Secrets point to that exact project, then tap Retry.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MutedBrown
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDetailsDialog = false
                        onRetry()
                    }
                ) {
                    Text("Retry Sync", color = DeepMaroon, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDetailsDialog = false }) {
                    Text("Close", color = MutedBrown)
                }
            }
        )
    }
}

/**
 * Compact inline banner offering one-tap recovery of a locally backed-up product draft.
 */
@Composable
fun DraftBackupBanner(
    draftTitle: String,
    onRestore: () -> Unit,
    onDiscard: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("draft_backup_banner"),
        shape = RoundedCornerShape(14.dp),
        color = SandBeige.copy(alpha = 0.85f),
        border = BorderStroke(1.dp, AntiqueGold)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.Restore,
                contentDescription = null,
                tint = DeepMaroon,
                modifier = Modifier.size(20.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Saved draft available",
                    style = MaterialTheme.typography.labelLarge,
                    color = DarkBrown
                )
                Text(
                    text = draftTitle.ifBlank { "Untitled craft draft" },
                    style = MaterialTheme.typography.bodySmall,
                    color = MutedBrown
                )
            }
            TextButton(onClick = onDiscard) {
                Text("Discard", color = MutedBrown)
            }
            TextButton(
                onClick = onRestore,
                modifier = Modifier.testTag("draft_backup_restore_button")
            ) {
                Text(
                    text = "Restore",
                    color = DeepMaroon,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}
