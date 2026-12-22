package com.example.ui.screens.seller

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.Compare
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.model.ImageEnhancementPreset
import com.example.domain.model.ProductDraft
import com.example.ui.components.GlassIconBadge
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.theme.CardSurface
import com.example.ui.theme.DarkBrown
import com.example.ui.theme.DeepMaroon
import com.example.ui.theme.DeepMaroonSoft
import com.example.ui.theme.FrostedCardSurface
import com.example.ui.theme.FrostedHairline
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.MutedBrown
import com.example.ui.theme.SandBeige
import com.example.ui.theme.WarmIvory

/**
 * Reusable photo enhancement preset selector with active-look summary,
 * live processing state, and Before/After comparison toggle.
 */
@Composable
fun ImageEnhancementPanel(
    draft: ProductDraft,
    showOriginalPreview: Boolean,
    onToggleShowOriginal: () -> Unit,
    onPresetSelected: (ImageEnhancementPreset) -> Unit,
    modifier: Modifier = Modifier
) {
    val s = LocalAppStrings.current
    val hasEnhancement = draft.enhancementPreset != ImageEnhancementPreset.ORIGINAL

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = FrostedCardSurface,
        border = BorderStroke(1.dp, FrostedHairline),
        shadowElevation = 2.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        ColumnWithSpacing {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    GlassIconBadge(
                        icon = Icons.Rounded.Tune,
                        contentDescription = null,
                        size = 30.dp,
                        iconSize = 15.dp,
                        tint = DeepMaroon,
                        containerColor = WarmIvory.copy(alpha = 0.92f),
                        borderColor = FrostedHairline,
                        shape = RoundedCornerShape(9.dp)
                    )
                    Text(
                        text = s.imageEnhancementTitle,
                        style = MaterialTheme.typography.titleMedium,
                        color = DarkBrown
                    )
                }

                if (draft.isEnhancingImage) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.testTag("enhancement_loading_indicator")
                    ) {
                        CircularProgressIndicator(
                            color = DeepMaroon,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "Enhancing…",
                            style = MaterialTheme.typography.labelSmall,
                            color = DeepMaroon
                        )
                    }
                } else if (hasEnhancement) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (showOriginalPreview) SandBeige else DeepMaroonSoft,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clickable(onClick = onToggleShowOriginal)
                            .testTag("enhancement_compare_toggle")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Compare,
                                contentDescription = if (showOriginalPreview) {
                                    "Show enhanced photo"
                                } else {
                                    "Compare with original photo"
                                },
                                tint = if (showOriginalPreview) DarkBrown else DeepMaroon,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = if (showOriginalPreview) "Showing Original" else "Compare",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = if (showOriginalPreview) DarkBrown else DeepMaroon
                            )
                        }
                    }
                }
            }

            Text(
                text = if (hasEnhancement) {
                    "${s.enhancementLabel(draft.enhancementPreset)} — ${draft.enhancementPreset.subtitle}"
                } else {
                    s.imageEnhancementBody
                },
                style = MaterialTheme.typography.bodySmall,
                color = if (hasEnhancement) DarkBrown else MutedBrown
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ImageEnhancementPreset.entries.forEach { preset ->
                    val selected = draft.enhancementPreset == preset
                    FilterChip(
                        selected = selected,
                        onClick = { onPresetSelected(preset) },
                        label = {
                            Text(
                                text = s.enhancementLabel(preset),
                                style = MaterialTheme.typography.labelMedium
                            )
                        },
                        leadingIcon = if (selected && preset != ImageEnhancementPreset.ORIGINAL) {
                            {
                                Icon(
                                    imageVector = Icons.Outlined.AutoFixHigh,
                                    contentDescription = null,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                        } else null,
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = DeepMaroonSoft,
                            selectedLabelColor = DeepMaroon,
                            selectedLeadingIconColor = DeepMaroon
                        ),
                        modifier = Modifier.testTag("enhancement_preset_${preset.name.lowercase()}")
                    )
                }
            }
        }
    }
}

@Composable
private fun ColumnWithSpacing(content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    androidx.compose.foundation.layout.Column(
        modifier = Modifier.padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        content = content
    )
}

/**
 * Compact preview overlay badge showing whether the seller is viewing Original or Enhanced,
 * with tap-to-toggle comparison directly over the photo canvas.
 */
@Composable
fun EnhancementPreviewOverlayBadge(
    draft: ProductDraft,
    showOriginalPreview: Boolean,
    onToggleShowOriginal: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (draft.enhancementPreset == ImageEnhancementPreset.ORIGINAL && !draft.isEnhancingImage) return

    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (showOriginalPreview) DarkBrown.copy(alpha = 0.80f) else DeepMaroon.copy(alpha = 0.88f),
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clickable(enabled = !draft.isEnhancingImage, onClick = onToggleShowOriginal)
            .semantics {
                contentDescription = if (draft.isEnhancingImage) {
                    "Enhancing image"
                } else if (showOriginalPreview) {
                    "Showing original image. Tap to view enhanced image."
                } else {
                    "Showing enhanced image. Tap to compare with original."
                }
            }
            .testTag("enhancement_overlay_badge")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            if (draft.isEnhancingImage) {
                CircularProgressIndicator(
                    color = Color.White,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(12.dp)
                )
                Text(
                    text = "Enhancing…",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White
                )
            } else {
                Icon(
                    imageVector = Icons.Outlined.Compare,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(13.dp)
                )
                Text(
                    text = if (showOriginalPreview) "Original" else "Enhanced",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = Color.White
                )
            }
        }
    }
}
