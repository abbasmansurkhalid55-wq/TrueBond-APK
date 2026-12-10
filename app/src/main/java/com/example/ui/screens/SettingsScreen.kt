package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayCircleOutline
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.ViewAgenda
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.i18n.LocalAppStrings
import com.example.i18n.WorldLanguage
import com.example.i18n.WorldLanguageManager
import com.example.ui.TrueBondViewModel
import com.example.ui.components.AudienceSelectorRow
import com.example.ui.components.TrueBondTopBar
import com.example.ui.components.UserAvatar
import com.example.ui.theme.DividerSubtle
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SurfaceGray
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TrueBondRed
import com.example.ui.theme.TrueBondRedBorder
import com.example.ui.theme.TrueBondRedDark
import com.example.ui.theme.TrueBondRedSoft
import com.example.ui.theme.TrueBondRedTint
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import java.util.Locale

@Composable
fun SettingsScreen(
    viewModel: TrueBondViewModel,
    onBack: () -> Unit,
    onSignOutClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val profile by viewModel.currentUserProfile.collectAsStateWithLifecycle()
    val settings by viewModel.appSettings.collectAsStateWithLifecycle()
    val isTranslatingLanguage by viewModel.isTranslatingLanguage.collectAsStateWithLifecycle()
    val authUser = Firebase.auth.currentUser
    var showEditDialog by remember { mutableStateOf(false) }
    var showLanguageDialog by remember { mutableStateOf(false) }

    val displayName = profile?.displayName?.ifBlank { authUser?.displayName ?: "TrueBond Member" }
        ?: (authUser?.displayName ?: "TrueBond Member")
    val handle = profile?.handle?.ifBlank { "@member" } ?: "@member"
    val bio = profile?.bio?.ifBlank { "Alaka Ta Gaskiya · Building real connections on TrueBond" }
        ?: "Alaka Ta Gaskiya · Building real connections on TrueBond"
    val photoUrl = profile?.photoUrl?.ifBlank { authUser?.photoUrl?.toString().orEmpty() }
        ?: authUser?.photoUrl?.toString().orEmpty()
    val email = authUser?.email.orEmpty()
    val isDiscoverable = profile?.discoverable ?: true

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        TrueBondTopBar(
            title = strings.settingsTitle,
            subtitle = "${stringResource(R.string.app_name)} · ${stringResource(R.string.app_tagline)}",
            showBackButton = true,
            onBackClick = onBack
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .widthIn(max = 620.dp)
                    .fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // 1. Account & Data Protection
                item(key = "settings_account") {
                    SettingsSectionTitle(stringResource(R.string.settings_account_section))
                    Spacer(modifier = Modifier.height(8.dp))
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, TrueBondRedBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                UserAvatar(
                                    displayName = displayName,
                                    photoUrl = photoUrl,
                                    size = 56.dp,
                                    borderColor = TrueBondRed
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = displayName,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Icon(
                                            imageVector = Icons.Filled.Verified,
                                            contentDescription = null,
                                            tint = TrueBondRed,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                    Text(
                                        text = handle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TrueBondRed
                                    )
                                    if (email.isNotBlank()) {
                                        Text(
                                            text = email,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                OutlinedButton(
                                    onClick = { showEditDialog = true },
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.primary),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .heightIn(min = 44.dp)
                                        .testTag("settings_edit_profile_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Edit,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Edit")
                                }
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            SettingsInfoRow(
                                icon = Icons.Filled.Lock,
                                title = "Data Protection Active",
                                subtitle = "Your account, private chats, and Friends/Friends-of-Friends posts are encrypted and access-controlled."
                            )
                        }
                    }
                }

                // 2. Default Post Audience
                item(key = "settings_default_audience") {
                    SettingsSectionTitle(stringResource(R.string.settings_audience_section))
                    Spacer(modifier = Modifier.height(8.dp))
                    SettingsCard {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(
                                text = "Choose who sees your new posts by default",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "You can still override this per post (Public, Friends, or Friends of Friends).",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            AudienceSelectorRow(
                                selectedVisibility = settings.defaultPostAudience,
                                onSelectVisibility = { viewModel.setDefaultPostAudience(it) }
                            )
                        }
                    }
                }

                // 3. Language & Translation (Any Language in the World)
                item(key = "settings_language") {
                    SettingsSectionTitle(stringResource(R.string.settings_language_section))
                    Spacer(modifier = Modifier.height(8.dp))
                    SettingsCard {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { showLanguageDialog = true }
                                .padding(horizontal = 14.dp, vertical = 14.dp)
                                .testTag("settings_language_picker_row"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Language,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "App Language (Any World Language)",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Active: ${settings.languageName} (${settings.languageCode.uppercase()})",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            if (isTranslatingLanguage) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    color = TrueBondRed,
                                    strokeWidth = 2.dp
                                )
                            } else {
                                OutlinedButton(
                                    onClick = { showLanguageDialog = true },
                                    border = BorderStroke(1.dp, TrueBondRedBorder),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = TrueBondRed),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.heightIn(min = 40.dp)
                                ) {
                                    Text("Change")
                                }
                            }
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        SettingsSwitchRow(
                            icon = Icons.Filled.Translate,
                            title = "Translate Posts to My Language",
                            subtitle = "Show a Translate button on feed & profile posts",
                            checked = settings.showTranslateOnPosts,
                            onCheckedChange = { viewModel.setShowTranslateOnPosts(it) },
                            testTag = "switch_translate_posts"
                        )
                    }
                }

                // 4. Privacy & Discovery
                item(key = "settings_privacy") {
                    SettingsSectionTitle(stringResource(R.string.settings_privacy_section))
                    Spacer(modifier = Modifier.height(8.dp))
                    SettingsCard {
                        SettingsSwitchRow(
                            icon = Icons.Filled.Visibility,
                            title = "Discoverable Profile",
                            subtitle = "Allow TrueBond members to find you in Search, Friends, and Chat",
                            checked = isDiscoverable,
                            onCheckedChange = { viewModel.updateDiscoverable(it) },
                            testTag = "switch_discoverable"
                        )
                    }
                }

                // 5. Appearance & Feed Preferences
                item(key = "settings_feed_appearance") {
                    SettingsSectionTitle(stringResource(R.string.settings_feed_section))
                    Spacer(modifier = Modifier.height(8.dp))
                    SettingsCard {
                        SettingsSwitchRow(
                            icon = Icons.Filled.DarkMode,
                            title = "Dark Theme",
                            subtitle = "Switch surfaces between crisp White and Dark mode",
                            checked = settings.darkTheme,
                            onCheckedChange = { viewModel.setDarkTheme(it) },
                            testTag = "switch_dark_theme"
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        SettingsSwitchRow(
                            icon = Icons.Filled.AutoAwesome,
                            title = "Show 24h Stories Strip",
                            subtitle = "Display the Stories row at the top of your Home Feed",
                            checked = settings.showStoriesStrip,
                            onCheckedChange = { viewModel.setShowStoriesStrip(it) },
                            testTag = "switch_show_stories"
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        SettingsSwitchRow(
                            icon = Icons.Filled.ViewAgenda,
                            title = "Compact Feed Cards",
                            subtitle = "See more posts at once with tighter spacing",
                            checked = settings.compactPostCards,
                            onCheckedChange = { viewModel.setCompactPostCards(it) },
                            testTag = "switch_compact_posts"
                        )
                    }
                }

                // 6. Shots Playback
                item(key = "settings_playback_display") {
                    SettingsSectionTitle(stringResource(R.string.settings_playback_section))
                    Spacer(modifier = Modifier.height(8.dp))
                    SettingsCard {
                        SettingsSwitchRow(
                            icon = Icons.Filled.PlayCircleOutline,
                            title = "Auto-play Shots Videos",
                            subtitle = "Automatically play vertical Shots when scrolling",
                            checked = settings.autoPlayShots,
                            onCheckedChange = { viewModel.setAutoPlayShots(it) },
                            testTag = "switch_autoplay_shots"
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        SettingsSwitchRow(
                            icon = Icons.AutoMirrored.Filled.VolumeOff,
                            title = "Mute Shots by Default",
                            subtitle = "Start Shots videos muted until you tap sound",
                            checked = settings.muteShotsByDefault,
                            onCheckedChange = { viewModel.setMuteShotsByDefault(it) },
                            testTag = "switch_mute_shots"
                        )
                    }
                }

                // 7. Activity Alerts
                item(key = "settings_notifications") {
                    SettingsSectionTitle(stringResource(R.string.settings_notifications_section))
                    Spacer(modifier = Modifier.height(8.dp))
                    SettingsCard {
                        SettingsSwitchRow(
                            icon = Icons.Filled.FavoriteBorder,
                            title = "Likes & Comments",
                            subtitle = "Updates when friends react or reply to your posts",
                            checked = settings.notifyLikesComments,
                            onCheckedChange = { viewModel.setNotifyLikesComments(it) },
                            testTag = "switch_notify_likes"
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        SettingsSwitchRow(
                            icon = Icons.Filled.GroupAdd,
                            title = "Friend Requests",
                            subtitle = "Alerts for new friend requests and confirmations",
                            checked = settings.notifyFriendRequests,
                            onCheckedChange = { viewModel.setNotifyFriendRequests(it) },
                            testTag = "switch_notify_friends"
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        SettingsSwitchRow(
                            icon = Icons.Filled.ChatBubbleOutline,
                            title = "Chat Messages",
                            subtitle = "Real-time message alerts for DMs and TrueBond Lounge",
                            checked = settings.notifyChatMessages,
                            onCheckedChange = { viewModel.setNotifyChatMessages(it) },
                            testTag = "switch_notify_chat"
                        )
                    }
                }

                // 8. Lawful Safety & Content Protection
                item(key = "settings_safety_policy") {
                    SettingsSectionTitle(stringResource(R.string.settings_safety_section))
                    Spacer(modifier = Modifier.height(8.dp))
                    SettingsCard {
                        SettingsInfoRow(
                            icon = Icons.Filled.Shield,
                            title = "Zero-Tolerance Media Screening",
                            subtitle = "Every photo, video Shot, Story, and post is inspected before publishing. Pornography, nudity, weapons, and graphic violence are strictly blocked."
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        SettingsInfoRow(
                            icon = Icons.Filled.Gavel,
                            title = "Lawful & Respectful Standards",
                            subtitle = "TrueBond requires active internet connectivity, verified Google identity, and lawful community conduct across all regions."
                        )
                    }
                }

                // 9. About
                item(key = "settings_about") {
                    SettingsSectionTitle(stringResource(R.string.settings_about_section))
                    Spacer(modifier = Modifier.height(8.dp))
                    SettingsCard {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = TrueBondRedSoft,
                                modifier = Modifier.size(44.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Filled.Info,
                                        contentDescription = null,
                                        tint = TrueBondRed
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "TrueBond · Alaka Ta Gaskiya",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Authentic Social Connections · Online-Verified",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                // 10. Sign Out
                item(key = "settings_sign_out") {
                    Button(
                        onClick = onSignOutClick,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = TrueBondRed,
                            contentColor = PureWhite
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .testTag("settings_sign_out_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Logout,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.action_sign_out),
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                }
            }
        }
    }

    if (showEditDialog) {
        SettingsEditProfileDialog(
            initialName = displayName,
            initialHandle = handle,
            initialBio = bio,
            onDismiss = { showEditDialog = false },
            onSave = { newName, newHandle, newBio ->
                viewModel.updateProfile(newName, newHandle, newBio) {
                    showEditDialog = false
                }
            }
        )
    }

    if (showLanguageDialog) {
        WorldLanguagePickerDialog(
            selectedCode = settings.languageCode,
            selectedName = settings.languageName,
            onSelectLanguage = { code, name ->
                viewModel.setLanguage(code, name)
                showLanguageDialog = false
            },
            onDismiss = { showLanguageDialog = false }
        )
    }
}

@Composable
private fun SettingsSectionTitle(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
        color = MaterialTheme.colorScheme.primary
    )
}

@Composable
private fun SettingsCard(content: @Composable () -> Unit) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            content()
        }
    }
}

@Composable
private fun SettingsInfoRow(
    icon: ImageVector,
    title: String,
    subtitle: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.Top
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier
                .padding(top = 2.dp)
                .size(22.dp)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun SettingsSwitchRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = PureWhite,
                checkedTrackColor = TrueBondRed,
                uncheckedThumbColor = PureWhite,
                uncheckedTrackColor = TextMuted.copy(alpha = 0.45f)
            ),
            modifier = Modifier.testTag(testTag)
        )
    }
}

@Composable
private fun WorldLanguagePickerDialog(
    selectedCode: String,
    selectedName: String,
    onSelectLanguage: (code: String, name: String) -> Unit,
    onDismiss: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    var customLanguage by remember { mutableStateOf("") }
    val allLanguages = remember { WorldLanguageManager.allWorldLanguages }
    val filtered = remember(query, allLanguages) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) allLanguages
        else allLanguages.filter {
            it.englishName.lowercase().contains(q) ||
                it.nativeName.lowercase().contains(q) ||
                it.code.lowercase().contains(q)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Text(
                text = "Select Any World Language",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Search 180+ languages…", color = MaterialTheme.colorScheme.onSurfaceVariant) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Filled.Search,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = TrueBondRed,
                        cursorColor = TrueBondRed
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("language_search_input")
                )

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 260.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(filtered, key = { it.code }) { lang: WorldLanguage ->
                        val isSelected = lang.code.equals(selectedCode, ignoreCase = true) ||
                            lang.englishName.equals(selectedName, ignoreCase = true)
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (isSelected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            border = BorderStroke(1.dp, if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onSelectLanguage(lang.code, lang.englishName) }
                                .testTag("language_option_${lang.code}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = lang.englishName,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${lang.nativeName} · ${lang.code.uppercase(Locale.ROOT)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1
                                    )
                                }
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Filled.CheckCircle,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                Text(
                    text = "Or enter any language / dialect name:",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = customLanguage,
                        onValueChange = { if (it.length <= 40) customLanguage = it },
                        placeholder = { Text("e.g. Kanuri, Shuwa, Quechua", color = MaterialTheme.colorScheme.onSurfaceVariant) },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = TrueBondRed,
                            cursorColor = TrueBondRed
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("custom_language_input")
                    )
                    Button(
                        onClick = {
                            val clean = customLanguage.trim()
                            if (clean.isNotEmpty()) {
                                val code = clean.lowercase().take(4).replace(Regex("[^a-z]"), "")
                                    .ifBlank { "und" }
                                onSelectLanguage(code, clean)
                            }
                        },
                        enabled = customLanguage.isNotBlank(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = TrueBondRed,
                            contentColor = PureWhite
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text("Use")
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel), color = MaterialTheme.colorScheme.primary)
            }
        }
    )
}

@Composable
private fun SettingsEditProfileDialog(
    initialName: String,
    initialHandle: String,
    initialBio: String,
    onDismiss: () -> Unit,
    onSave: (String, String, String) -> Unit
) {
    var name by remember { mutableStateOf(initialName) }
    var handle by remember { mutableStateOf(initialHandle) }
    var bio by remember { mutableStateOf(initialBio) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Text(
                text = stringResource(R.string.action_edit_profile),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { if (it.length <= 60) name = it },
                    label = { Text("Display Name") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = TrueBondRed,
                        focusedLabelColor = TrueBondRed,
                        cursorColor = TrueBondRed
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = handle,
                    onValueChange = { if (it.length <= 30) handle = it },
                    label = { Text("Handle") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = TrueBondRed,
                        focusedLabelColor = TrueBondRed,
                        cursorColor = TrueBondRed
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = bio,
                    onValueChange = { if (it.length <= 200) bio = it },
                    label = { Text("Bio") },
                    minLines = 2,
                    maxLines = 4,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = TrueBondRed,
                        focusedLabelColor = TrueBondRed,
                        cursorColor = TrueBondRed
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(name, handle, bio) },
                enabled = name.isNotBlank(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = TrueBondRed,
                    contentColor = PureWhite
                )
            ) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    )
}
