package com.elenaibraeva.familymessenger.feature.chatlist.presentation.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.elenaibraeva.familymessenger.core.designsystem.component.FMAvatar
import com.elenaibraeva.familymessenger.core.designsystem.component.FMText
import com.elenaibraeva.familymessenger.core.designsystem.theme.FamilyMessengerTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatsTopBar(
    avatarUrl: String?,
    avatarInitials: String?,
    onProfileClick: () -> Unit,
    modifier: Modifier = Modifier,
    profileId: String? = null
) {
    TopAppBar(
        modifier = modifier,
        expandedHeight = 80.dp,
        title = {
            Column(
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                FMText(
                    text = "Chats",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )

                FMText(
                    text = "Family Messenger",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        actions = {
            IconButton(
                onClick = onProfileClick,
                modifier = Modifier
                    .padding(end = 12.dp)
                    .size(48.dp)
                    .semantics {
                        contentDescription = "Open profile"
                    }
            ) {
                FMAvatar(
                    imageUrl = avatarUrl,
                    initials = avatarInitials,
                    colorSeed = profileId,
                    size = 40.dp
                )
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.surface,
            scrolledContainerColor = MaterialTheme.colorScheme.surface
        )
    )
}

@Preview(name = "Chats Top Bar - Light", showBackground = true)
@Composable
private fun ChatsTopBarLightPreview() {
    FamilyMessengerTheme(darkTheme = false) {
        ChatsTopBar(
            avatarUrl = null,
            avatarInitials = "EL",
            profileId = "preview-profile",
            onProfileClick = {}
        )
    }
}

@Preview(name = "Chats Top Bar - Dark", showBackground = true)
@Composable
private fun ChatsTopBarDarkPreview() {
    FamilyMessengerTheme(darkTheme = true) {
        ChatsTopBar(
            avatarUrl = null,
            avatarInitials = "EL",
            profileId = "preview-profile",
            onProfileClick = {}
        )
    }
}

@Preview(name = "Chats Top Bar - No Avatar", showBackground = true)
@Composable
private fun ChatsTopBarNoAvatarPreview() {
    FamilyMessengerTheme {
        ChatsTopBar(
            avatarUrl = null,
            avatarInitials = null,
            onProfileClick = {}
        )
    }
}
