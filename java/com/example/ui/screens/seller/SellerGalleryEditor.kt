package com.example.ui.screens.seller

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Crop
import androidx.compose.material.icons.outlined.Rotate90DegreesCcw
import androidx.compose.material.icons.outlined.Rotate90DegreesCw
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.repository.CloudUrlPolicy
import com.example.ui.components.ProductImageView
import com.example.ui.theme.CardSurface
import com.example.ui.theme.DarkBrown
import com.example.ui.theme.DeepMaroon
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.MutedBrown
import com.example.ui.theme.SandBeige

/**
 * Horizontal multi-photo gallery strip letting sellers attach up to 4 additional
 * craft detail shots using the zero-permission Android Photo Picker, with
 * EXIF auto-orientation and per-thumbnail 90° CW/CCW rotation controls.
 */
@Composable
fun SellerGalleryEditor(
    additionalImageUris: List<String>,
    additionalImageRotations: Map<String, Int> = emptyMap(),
    onAddImage: (Uri) -> Unit,
    onRemoveImage: (String) -> Unit,
    onRotateImage: (String, Int) -> Unit = { _, _ -> },
    onEditImage: (String) -> Unit = {},
    modifier: Modifier = Modifier,
    maxExtraPhotos: Int = 4
) {
    val picker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) onAddImage(uri)
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Additional Photos",
                style = MaterialTheme.typography.labelLarge,
                color = DarkBrown
            )
            Text(
                text = "${additionalImageUris.size} / $maxExtraPhotos",
                style = MaterialTheme.typography.labelSmall,
                color = MutedBrown
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.Top
        ) {
            if (additionalImageUris.size < maxExtraPhotos) {
                Surface(
                    modifier = Modifier
                        .size(88.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable {
                            picker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        }
                        .testTag("add_gallery_photo_button"),
                    shape = RoundedCornerShape(14.dp),
                    color = SandBeige,
                    border = BorderStroke(1.dp, DeepMaroon.copy(alpha = 0.35f))
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier.padding(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.AddPhotoAlternate,
                            contentDescription = "Add detail photo",
                            tint = DeepMaroon,
                            modifier = Modifier.size(24.dp)
                        )
                        Text(
                            text = "Add",
                            style = MaterialTheme.typography.labelSmall,
                            color = DeepMaroon
                        )
                    }
                }
            }

            additionalImageUris.forEachIndexed { idx, uri ->
                val rotationDeg = additionalImageRotations[uri] ?: 0
                val isRemoteUnbaked = CloudUrlPolicy.isPermanentCloudUrl(uri) && rotationDeg != 0
                Column(
                    modifier = Modifier.width(144.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Box(modifier = Modifier.size(width = 144.dp, height = 92.dp)) {
                        ProductImageView(
                            imageResId = null,
                            imageUri = uri,
                            contentDescription = "Extra photo ${idx + 1}",
                            modifier = Modifier
                                .size(width = 144.dp, height = 92.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { onEditImage(uri) }
                                .graphicsLayer {
                                    if (isRemoteUnbaked) {
                                        rotationZ = rotationDeg.toFloat()
                                    }
                                }
                        )
                        if (rotationDeg != 0) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = DarkBrown.copy(alpha = 0.78f),
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .padding(6.dp)
                            ) {
                                Text(
                                    text = "${rotationDeg}°",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                )
                            }
                        }
                        IconButton(
                            onClick = { onRemoveImage(uri) },
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .testTag("remove_gallery_photo_$idx")
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = DarkBrown.copy(alpha = 0.8f)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Close,
                                    contentDescription = "Remove photo ${idx + 1}",
                                    tint = Color.White,
                                    modifier = Modifier
                                        .padding(3.dp)
                                        .size(14.dp)
                                )
                            }
                        }
                    }

                    // Per-thumbnail 90° CCW / CW controls with 48dp minimum touch targets.
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = CardSurface,
                        border = BorderStroke(1.dp, HairlineBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = { onEditImage(uri) },
                                modifier = Modifier.testTag("crop_gallery_photo_$idx")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Crop,
                                    contentDescription = "Adjust extra photo ${idx + 1}",
                                    tint = DeepMaroon,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            IconButton(
                                onClick = { onRotateImage(uri, -90) },
                                modifier = Modifier.testTag("rotate_gallery_ccw_$idx")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Rotate90DegreesCcw,
                                    contentDescription = "Rotate extra photo ${idx + 1} 90 degrees counter-clockwise",
                                    tint = DeepMaroon,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            IconButton(
                                onClick = { onRotateImage(uri, 90) },
                                modifier = Modifier.testTag("rotate_gallery_cw_$idx")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Rotate90DegreesCw,
                                    contentDescription = "Rotate extra photo ${idx + 1} 90 degrees clockwise",
                                    tint = DeepMaroon,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
