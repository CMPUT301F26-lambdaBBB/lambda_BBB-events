package com.example.lambda_bbb_events.view.ui.user_screens.create

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Image
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.example.lambda_bbb_events.model.services.decodePhoto
import com.example.lambda_bbb_events.view.ui.components.campsite.TagEditor
import com.example.lambda_bbb_events.view.ui.components.common.FormTextFieldWithTitle
import com.example.lambda_bbb_events.view.ui.components.common.PhotoFocusDialog

/*
 * The first step of creating a campsite: its name, description, occupancy, photos and tags.
 *
 * Outstanding issues: None known.
 */

/** Most digits the max occupancy can have, so the value always fits in an Int. */
internal const val MAX_OCCUPANCY_DIGITS = 4

/** Edits the campsite's basic listing information and validates the form before advancing. */
@Composable
internal fun CreateBasicInfoStep(
    form: CreateCampsiteFormState,
    onNext: () -> Unit
) {
    var showOccupancyError by remember { mutableStateOf(false) }
    var newTagText by remember { mutableStateOf("") }
    var isAddingTag by remember { mutableStateOf(false) }

    // The photo whose focus point is being chosen, and that photo loaded for the dialog
    val context = LocalContext.current
    var focusingUri by remember { mutableStateOf<Uri?>(null) }
    var focusingPhoto by remember { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(focusingUri) {
        val uri = focusingUri
        focusingPhoto = null
        if (uri != null) {
            try {
                focusingPhoto = decodePhoto(context, uri, maxSize = 1080)
            } catch (e: Exception) {
                // The photo could not be read, so there is nothing to choose a focus on
                focusingUri = null
            }
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 5)
    ) { uris ->
        val remaining = (5 - form.selectedImageUris.size).coerceAtLeast(0)
        form.selectedImageUris.addAll(uris.take(remaining))
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        FormTextFieldWithTitle(
            title = "Campsite Name *",
            value = form.campsiteName,
            onValueChange = { form.campsiteName = it },
            placeholder = "Enter campsite name",
            modifier = Modifier.testTag("create_name")
        )

        Spacer(modifier = Modifier.height(12.dp))

        Text(
            text = "Description *",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurface
        )
        OutlinedTextField(
            value = form.description,
            onValueChange = { form.description = it },
            placeholder = {
                Text(
                    "Enter campsite description",
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min=120.dp)
                .animateContentSize()
                .testTag("create_description"),
            minLines = 5,
            maxLines = 10,
            shape = RoundedCornerShape(16.dp),
            singleLine = false
        )

        Spacer(modifier = Modifier.height(12.dp))

        Text(
            text = "Max Occupancy *",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurface
        )
        OutlinedTextField(
            value = form.maxOccupancy,
            onValueChange = { input ->
                form.maxOccupancy = input.filter { it.isDigit() }.take(MAX_OCCUPANCY_DIGITS)
                showOccupancyError = false
            },
            placeholder = { Text("e.g. 4", color = MaterialTheme.colorScheme.onSurfaceVariant) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            isError = showOccupancyError,
            supportingText = if (showOccupancyError) {
                { Text("Enter a max occupancy of at least 1.") }
            } else {
                null
            },
            modifier = Modifier
                .fillMaxWidth(0.5f)
                .testTag("create_max_occupancy"),
            shape = RoundedCornerShape(16.dp)
        )

        Spacer(modifier = Modifier.height(12.dp))

        Text(
            text = "Tags",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurface
        )

        TagEditor(
            tags = form.tags,
            onAddTag = { tag ->
                form.tags.add(tag)
            },
            onRemoveTag = { tag ->
                form.tags.remove(tag)
            }
        )

        if (isAddingTag) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FormTextFieldWithTitle(
                    title = "New Tag",
                    value = newTagText,
                    onValueChange = { newTagText = it },
                    placeholder = "New tag name",
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = {
                        if (newTagText.isNotBlank()) {
                            form.tags.add(newTagText.trim())
                            newTagText = ""
                            isAddingTag = false
                        }
                    },
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Add")
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        Text(
            text = "Add Photo",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurface
        )
        if (form.selectedImageUris.isNotEmpty()) {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                itemsIndexed(form.selectedImageUris) { index, uri ->
                    val isThumbnail = index == 0
                    Box {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            border = if (isThumbnail) {
                                BorderStroke(2.dp, MaterialTheme.colorScheme.primary)
                            } else {
                                null
                            },
                            modifier = Modifier
                                .size(80.dp)
                                .testTag("create_photo_$index")
                                // Tapping a photo moves it to the front, making it the thumbnail
                                .clickable {
                                    form.selectedImageUris.remove(uri)
                                    form.selectedImageUris.add(0, uri)
                                }
                        ) {
                            Box {
                                AsyncImage(
                                    model = uri,
                                    contentDescription = if (isThumbnail) "Thumbnail photo" else "Selected photo",
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = ContentScale.Crop
                                )
                                if (isThumbnail) {
                                    Text(
                                        text = "Thumbnail",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onPrimary,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier
                                            .align(Alignment.BottomCenter)
                                            .fillMaxWidth()
                                            .background(MaterialTheme.colorScheme.primary)
                                            .padding(vertical = 2.dp)
                                    )
                                }
                            }
                        }
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Remove Photo",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier
                                .size(20.dp)
                                .align(Alignment.TopEnd)
                                .clickable { form.selectedImageUris.remove(uri) }
                        )
                        Icon(
                            imageVector = Icons.Default.CenterFocusStrong,
                            contentDescription = "Choose what stays in view",
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(2.dp)
                                .size(22.dp)
                                .clickable { focusingUri = uri }
                                .background(MaterialTheme.colorScheme.primary, CircleShape)
                                .padding(3.dp)
                                .testTag("create_photo_focus_$index")
                        )
                    }
                }
            }
            Text(
                text = "Tap the target button on a photo to choose what stays in view when it is cropped.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (form.selectedImageUris.size > 1) {
                Text(
                    text = "The thumbnail is shown on campsite cards. Tap another photo to make it the thumbnail.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp)
                .clickable {
                    photoPickerLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                },
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.primaryContainer,
            border = BorderStroke(
                1.dp,
                MaterialTheme.colorScheme.outlineVariant
            )
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    if (form.selectedImageUris.isEmpty()) "+ Add Photo" else "+ Add More Photos (${form.selectedImageUris.size} selected)",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
                Icon(
                    Icons.Default.Image,
                    contentDescription = "Add Photo",
                    modifier = Modifier.size(32.dp),
                    tint = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        Button(
            onClick = {
                val occupancy = form.maxOccupancy.toIntOrNull()
                if (occupancy == null || occupancy < 1) {
                    showOccupancyError = true
                } else {
                    onNext()
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            )
        ) {
            Text("Add Locations →", style = MaterialTheme.typography.labelLarge)
        }
        Spacer(modifier = Modifier.height(24.dp))
    }

    val uri = focusingUri
    val photo = focusingPhoto
    if (uri != null && photo != null) {
        val focus = form.photoFocus[uri] ?: Offset(0.5f, 0.5f)
        PhotoFocusDialog(
            photo = photo,
            initialFocusX = focus.x,
            initialFocusY = focus.y,
            onDismiss = { focusingUri = null },
            onSave = { x, y ->
                form.photoFocus[uri] = Offset(x, y)
                focusingUri = null
            }
        )
    }
}