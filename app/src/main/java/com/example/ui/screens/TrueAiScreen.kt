package com.example.ui.screens

import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.PostAdd
import androidx.compose.material.icons.filled.QuestionAnswer
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.TrueAiChatMessage
import com.example.data.TrueAiMode
import com.example.i18n.LocalAppStrings
import com.example.ui.TrueBondViewModel
import com.example.ui.components.TrueBondTopBar
import com.example.ui.theme.PureWhite
import com.example.ui.theme.TrueBondRed
import com.example.ui.theme.TrueBondRedBorder

@Composable
fun TrueAiScreen(
    viewModel: TrueBondViewModel,
    onNavigateToFeed: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val strings = LocalAppStrings.current
    val mode by viewModel.trueAiMode.collectAsStateWithLifecycle()
    val messages by viewModel.trueAiMessages.collectAsStateWithLifecycle()
    val pendingBitmap by viewModel.trueAiPendingBitmap.collectAsStateWithLifecycle()
    val isBusy by viewModel.isTrueAiBusy.collectAsStateWithLifecycle()
    val error by viewModel.trueAiError.collectAsStateWithLifecycle()

    var prompt by rememberSaveable { mutableStateOf("") }
    val listState = rememberLazyListState()

    val imagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.setTrueAiBitmapFromUri(context, uri)
        }
    }

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    val starterPrompts = remember(mode) {
        when (mode) {
            TrueAiMode.ASK -> listOf(
                "Write a warm greeting post in Hausa and English",
                "Give me 5 fun conversation starters for friends",
                "Explain how artificial intelligence works simply"
            )
            TrueAiMode.GENERATE_IMAGE -> listOf(
                "A vibrant modern African courtyard cafe at golden hour, warm cinematic lighting",
                "Minimalist 3D ruby-red glass heart sculpture on a crisp white studio pedestal",
                "Cozy futuristic library glowing with warm amber lanterns"
            )
            TrueAiMode.EDIT_IMAGE -> listOf(
                "Turn the background into a golden sunset beach",
                "Apply a crisp warm studio portrait look with soft bokeh",
                "Transform this photo into a colorful watercolor illustration"
            )
        }
    }

    val sendPrompt: () -> Unit = {
        val canSend = when (mode) {
            TrueAiMode.ASK -> prompt.isNotBlank() || pendingBitmap != null
            TrueAiMode.GENERATE_IMAGE -> prompt.isNotBlank()
            TrueAiMode.EDIT_IMAGE -> prompt.isNotBlank() && pendingBitmap != null
        }
        if (canSend && !isBusy) {
            viewModel.sendTrueAiPrompt(prompt)
            prompt = ""
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .imePadding()
    ) {
        TrueBondTopBar(
            title = strings.navTrueAi,
            subtitle = stringResource(R.string.true_ai_subtitle),
            trailingContent = {
                if (messages.isNotEmpty()) {
                    IconButton(
                        onClick = { viewModel.clearTrueAiConversation() },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("true_ai_clear_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.DeleteSweep,
                            contentDescription = "Clear chat",
                            tint = PureWhite
                        )
                    }
                }
            }
        )

        // Mode Switcher Bar
        Surface(
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxWidth()
        ) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    TrueAiModeChip(
                        selected = mode == TrueAiMode.ASK,
                        icon = Icons.Filled.QuestionAnswer,
                        label = strings.trueAiModeAsk,
                        onClick = { viewModel.selectTrueAiMode(TrueAiMode.ASK) },
                        testTag = "true_ai_mode_ask"
                    )
                }
                item {
                    TrueAiModeChip(
                        selected = mode == TrueAiMode.GENERATE_IMAGE,
                        icon = Icons.Filled.AutoAwesome,
                        label = strings.trueAiModeGenerate,
                        onClick = { viewModel.selectTrueAiMode(TrueAiMode.GENERATE_IMAGE) },
                        testTag = "true_ai_mode_generate"
                    )
                }
                item {
                    TrueAiModeChip(
                        selected = mode == TrueAiMode.EDIT_IMAGE,
                        icon = Icons.Filled.Brush,
                        label = strings.trueAiModeEdit,
                        onClick = { viewModel.selectTrueAiMode(TrueAiMode.EDIT_IMAGE) },
                        testTag = "true_ai_mode_edit"
                    )
                }
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        // Chat / Canvas History
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.background),
            contentAlignment = Alignment.TopCenter
        ) {
            if (messages.isEmpty()) {
                LazyColumn(
                    modifier = Modifier
                        .widthIn(max = 620.dp)
                        .fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        Card(
                            shape = RoundedCornerShape(20.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(20.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(60.dp)
                                        .clip(CircleShape)
                                        .background(TrueBondRed.copy(alpha = 0.14f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.AutoAwesome,
                                        contentDescription = null,
                                        tint = TrueBondRed,
                                        modifier = Modifier.size(32.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.height(12.dp))
                                Text(
                                    text = strings.navTrueAi,
                                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = when (mode) {
                                        TrueAiMode.ASK -> "Ask any question, brainstorm captions, translate ideas, or attach a photo for instant analysis."
                                        TrueAiMode.GENERATE_IMAGE -> "Describe any scene, artwork, or illustration and True AI will generate it for you."
                                        TrueAiMode.EDIT_IMAGE -> "Pick an image from your device (or tap Edit This on any AI image) and describe the changes you want."
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                                if (mode == TrueAiMode.EDIT_IMAGE && pendingBitmap == null) {
                                    Spacer(modifier = Modifier.height(14.dp))
                                    OutlinedButton(
                                        onClick = {
                                            imagePickerLauncher.launch(
                                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                            )
                                        },
                                        border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.primary),
                                        colors = ButtonDefaults.outlinedButtonColors(
                                            contentColor = MaterialTheme.colorScheme.primary
                                        ),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.heightIn(min = 48.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Image,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Pick Image to Edit")
                                    }
                                }
                            }
                        }
                    }

                    item {
                        Text(
                            text = "Try a Prompt",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    items(starterPrompts) { suggestion ->
                        SuggestionChip(
                            onClick = { prompt = suggestion },
                            label = {
                                Text(
                                    text = suggestion,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .widthIn(max = 620.dp)
                        .fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(messages, key = { it.id }) { msg ->
                        TrueAiMessageCard(
                            message = msg,
                            onEditBitmap = { bmp ->
                                viewModel.setTrueAiBitmap(bmp)
                                viewModel.selectTrueAiMode(TrueAiMode.EDIT_IMAGE)
                            },
                            onSaveBitmap = { bmp -> viewModel.saveTrueAiBitmap(context, bmp) },
                            onShareBitmap = { bmp -> viewModel.shareTrueAiBitmap(context, bmp) },
                            onPostBitmap = { bmp ->
                                viewModel.useTrueAiBitmapForPost(bmp, onNavigateToFeed)
                            }
                        )
                    }
                }
            }
        }

        // Error Banner
        if (!error.isNullOrBlank()) {
            Surface(
                color = MaterialTheme.colorScheme.errorContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = error!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = { viewModel.clearTrueAiError() },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Dismiss error",
                            tint = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }

        // Pending Attached Image Bar
        pendingBitmap?.let { bmp ->
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f))
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Image(
                    bitmap = remember(bmp) { bmp.asImageBitmap() },
                    contentDescription = "Selected image for True AI",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(10.dp))
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = if (mode == TrueAiMode.EDIT_IMAGE) "Image ready to edit" else "Photo attached to question",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = { viewModel.clearTrueAiBitmap() },
                    modifier = Modifier.size(40.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Remove image",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        // Bottom Prompt Composer
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (mode != TrueAiMode.GENERATE_IMAGE) {
                IconButton(
                    onClick = {
                        imagePickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    enabled = !isBusy,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("true_ai_pick_image_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.AddPhotoAlternate,
                        contentDescription = "Attach photo",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }

            OutlinedTextField(
                value = prompt,
                onValueChange = {
                    if (it.length <= 1500) {
                        prompt = it
                        if (!error.isNullOrBlank()) viewModel.clearTrueAiError()
                    }
                },
                placeholder = {
                    Text(
                        text = when (mode) {
                            TrueAiMode.ASK -> stringResource(R.string.true_ai_ask_placeholder)
                            TrueAiMode.GENERATE_IMAGE -> stringResource(R.string.true_ai_generate_placeholder)
                            TrueAiMode.EDIT_IMAGE -> stringResource(R.string.true_ai_edit_placeholder)
                        },
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                },
                maxLines = 4,
                enabled = !isBusy,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = { sendPrompt() }),
                shape = RoundedCornerShape(24.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                    cursorColor = MaterialTheme.colorScheme.primary
                ),
                modifier = Modifier
                    .weight(1f)
                    .testTag("true_ai_prompt_input")
            )

            Spacer(modifier = Modifier.width(8.dp))

            val readyToSend = when (mode) {
                TrueAiMode.ASK -> prompt.isNotBlank() || pendingBitmap != null
                TrueAiMode.GENERATE_IMAGE -> prompt.isNotBlank()
                TrueAiMode.EDIT_IMAGE -> prompt.isNotBlank() && pendingBitmap != null
            }

            Button(
                onClick = sendPrompt,
                enabled = readyToSend && !isBusy,
                colors = ButtonDefaults.buttonColors(
                    containerColor = TrueBondRed,
                    contentColor = PureWhite,
                    disabledContainerColor = TrueBondRed.copy(alpha = 0.45f),
                    disabledContentColor = PureWhite
                ),
                shape = CircleShape,
                contentPadding = PaddingValues(0.dp),
                modifier = Modifier
                    .size(48.dp)
                    .testTag("true_ai_send_button")
            ) {
                if (isBusy) {
                    CircularProgressIndicator(
                        color = PureWhite,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(20.dp)
                    )
                } else {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Send,
                        contentDescription = stringResource(R.string.action_send)
                    )
                }
            }
        }
    }
}

@Composable
private fun TrueAiModeChip(
    selected: Boolean,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit,
    testTag: String
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        leadingIcon = {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(16.dp)
            )
        },
        label = {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge
            )
        },
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = TrueBondRed,
            selectedLabelColor = PureWhite,
            selectedLeadingIconColor = PureWhite,
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
            labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
            iconColor = MaterialTheme.colorScheme.primary
        ),
        border = FilterChipDefaults.filterChipBorder(
            enabled = true,
            selected = selected,
            borderColor = MaterialTheme.colorScheme.outlineVariant,
            selectedBorderColor = TrueBondRedBorder
        ),
        modifier = Modifier.testTag(testTag)
    )
}

@Composable
private fun TrueAiMessageCard(
    message: TrueAiChatMessage,
    onEditBitmap: (Bitmap) -> Unit,
    onSaveBitmap: (Bitmap) -> Unit,
    onShareBitmap: (Bitmap) -> Unit,
    onPostBitmap: (Bitmap) -> Unit
) {
    val isUser = message.role == "user"

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
    ) {
        Surface(
            shape = RoundedCornerShape(
                topStart = 18.dp,
                topEnd = 18.dp,
                bottomStart = if (isUser) 18.dp else 4.dp,
                bottomEnd = if (isUser) 4.dp else 18.dp
            ),
            color = when {
                isUser -> TrueBondRed
                message.errorMessage != null -> MaterialTheme.colorScheme.errorContainer
                else -> MaterialTheme.colorScheme.surface
            },
            border = if (isUser) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.widthIn(max = 340.dp)
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                if (!isUser) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.AutoAwesome,
                            contentDescription = null,
                            tint = if (message.errorMessage != null) {
                                MaterialTheme.colorScheme.error
                            } else {
                                TrueBondRed
                            },
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "True AI · ${message.modeLabel}",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = if (message.errorMessage != null) {
                                MaterialTheme.colorScheme.onErrorContainer
                            } else {
                                MaterialTheme.colorScheme.primary
                            }
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                }

                message.attachedBitmap?.let { attached ->
                    Image(
                        bitmap = remember(attached) { attached.asImageBitmap() },
                        contentDescription = "Attached image",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(160.dp)
                            .clip(RoundedCornerShape(12.dp))
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                }

                if (message.text.isNotBlank()) {
                    Text(
                        text = message.text,
                        style = MaterialTheme.typography.bodyMedium,
                        color = when {
                            isUser -> PureWhite
                            message.errorMessage != null -> MaterialTheme.colorScheme.onErrorContainer
                            else -> MaterialTheme.colorScheme.onSurface
                        }
                    )
                }

                if (message.streaming) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(
                            color = TrueBondRed,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (message.modeLabel == "Q&A") "Thinking…" else "Rendering image…",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                message.generatedBitmap?.let { generated ->
                    Spacer(modifier = Modifier.height(10.dp))
                    Image(
                        bitmap = remember(generated) { generated.asImageBitmap() },
                        contentDescription = "True AI Generated Image",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 180.dp, max = 300.dp)
                            .clip(RoundedCornerShape(14.dp))
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        SmallImageActionButton(
                            icon = Icons.Filled.Brush,
                            label = stringResource(R.string.true_ai_edit_this_image),
                            onClick = { onEditBitmap(generated) },
                            modifier = Modifier.weight(1f)
                        )
                        SmallImageActionButton(
                            icon = Icons.Filled.PostAdd,
                            label = stringResource(R.string.true_ai_post_to_feed),
                            onClick = { onPostBitmap(generated) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        SmallImageActionButton(
                            icon = Icons.Filled.Download,
                            label = stringResource(R.string.true_ai_save_image),
                            onClick = { onSaveBitmap(generated) },
                            modifier = Modifier.weight(1f)
                        )
                        SmallImageActionButton(
                            icon = Icons.Filled.Share,
                            label = stringResource(R.string.action_share),
                            onClick = { onShareBitmap(generated) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SmallImageActionButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    OutlinedButton(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        colors = ButtonDefaults.outlinedButtonColors(
            contentColor = MaterialTheme.colorScheme.primary
        ),
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
        modifier = modifier.heightIn(min = 40.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(14.dp)
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            maxLines = 1
        )
    }
}
