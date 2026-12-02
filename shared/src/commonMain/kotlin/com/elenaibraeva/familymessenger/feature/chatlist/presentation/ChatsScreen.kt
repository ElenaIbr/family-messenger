package com.elenaibraeva.familymessenger.feature.chatlist.presentation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.elenaibraeva.familymessenger.core.designsystem.component.FMText
import com.elenaibraeva.familymessenger.core.designsystem.theme.FamilyMessengerTheme
import com.elenaibraeva.familymessenger.feature.chatlist.presentation.component.ChatFilters
import com.elenaibraeva.familymessenger.feature.chatlist.presentation.component.ChatRow
import com.elenaibraeva.familymessenger.feature.chatlist.presentation.component.ChatSearchBar
import com.elenaibraeva.familymessenger.feature.chatlist.presentation.component.ChatsTopBar
import com.elenaibraeva.familymessenger.feature.chatlist.presentation.component.CreateChatFab
import com.elenaibraeva.familymessenger.feature.chatlist.presentation.model.ChatFilter
import com.elenaibraeva.familymessenger.feature.chatlist.presentation.model.ChatRowUiModel

@Composable
fun ChatsScreen(
    chats: List<ChatRowUiModel>,
    onChatClick: (String) -> Unit,
    onCreateChatClick: () -> Unit,
    onDeleteChat: (String) -> Unit,
    onProfileClick: () -> Unit,
    modifier: Modifier = Modifier,
    profileId: String? = null,
    profileAvatarUrl: String? = null,
    profileInitials: String? = null
) {
    var searchQuery by rememberSaveable {
        mutableStateOf("")
    }

    var selectedFilter by rememberSaveable {
        mutableStateOf(ChatFilter.ALL)
    }

    val filteredChats = remember(
        chats,
        searchQuery,
        selectedFilter
    ) {
        chats.filter { chat ->
            val matchesSearch = chat.title.contains(
                searchQuery.trim(),
                ignoreCase = true
            )

            val matchesFilter = when (selectedFilter) {
                ChatFilter.ALL -> true
                ChatFilter.UNREAD -> chat.unreadCount > 0
            }

            matchesSearch && matchesFilter
        }
    }

    Scaffold(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.surface,
        topBar = {
            ChatsTopBar(
                avatarUrl = profileAvatarUrl,
                avatarInitials = profileInitials,
                profileId = profileId,
                onProfileClick = onProfileClick
            )
        },
        floatingActionButton = {
            CreateChatFab(
                onClick = onCreateChatClick
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            ChatSearchBar(
                query = searchQuery,
                onQueryChange = { searchQuery = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        horizontal = 16.dp,
                        vertical = 8.dp
                    )
            )

            ChatFilters(
                selectedFilter = selectedFilter,
                onFilterSelected = { selectedFilter = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
            )

            if (filteredChats.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(
                            start = 24.dp,
                            end = 24.dp,
                            bottom = 88.dp
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    FMText(
                        text = when {
                            searchQuery.isNotBlank() ->
                                "No matching chats"

                            selectedFilter == ChatFilter.UNREAD ->
                                "No unread chats"

                            else -> "No chats yet"
                        },
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        top = 8.dp,
                        bottom = 88.dp
                    )
                ) {
                    items(
                        items = filteredChats,
                        key = { it.id }
                    ) { chat ->
                        ChatRow(
                            chat = chat,
                            onClick = {
                                onChatClick(chat.id)
                            },
                            onDelete = {
                                onDeleteChat(chat.id)
                            }
                        )
                    }
                }
            }
        }
    }
}

@Preview(
    name = "Chats Screen - Light",
    showBackground = true
)
@Composable
private fun ChatsScreenLightPreview() {
    FamilyMessengerTheme(darkTheme = false) {
        ChatsScreen(
            chats = previewChats,
            profileId = "preview-profile",
            profileAvatarUrl = null,
            profileInitials = "EL",
            onChatClick = {},
            onCreateChatClick = {},
            onDeleteChat = {},
            onProfileClick = {}
        )
    }
}

@Preview(
    name = "Chats Screen - Dark",
    showBackground = true
)
@Composable
private fun ChatsScreenDarkPreview() {
    FamilyMessengerTheme(darkTheme = true) {
        ChatsScreen(
            chats = previewChats,
            profileId = "preview-profile",
            profileAvatarUrl = null,
            profileInitials = "EL",
            onChatClick = {},
            onCreateChatClick = {},
            onDeleteChat = {},
            onProfileClick = {}
        )
    }
}

@Preview(
    name = "Chats Screen - Empty",
    showBackground = true
)
@Composable
private fun ChatsScreenEmptyPreview() {
    FamilyMessengerTheme(darkTheme = false) {
        ChatsScreen(
            chats = emptyList(),
            profileId = "preview-profile",
            profileAvatarUrl = null,
            profileInitials = "EL",
            onChatClick = {},
            onCreateChatClick = {},
            onDeleteChat = {},
            onProfileClick = {}
        )
    }
}

private val previewChats = listOf(
    ChatRowUiModel(
        id = "preview-bob",
        title = "Bob",
        avatarUrl = null,
        avatarInitials = "B",
        lastMessage = "Hello from Family Messenger!",
        formattedTime = "14:47",
        unreadCount = 2
    ),
    ChatRowUiModel(
        id = "preview-family",
        title = "Family group",
        avatarUrl = null,
        avatarInitials = "FG",
        lastMessage = "No messages yet",
        formattedTime = "",
        unreadCount = 0
    ),
    ChatRowUiModel(
        id = "preview-mom",
        title = "Mom",
        avatarUrl = null,
        avatarInitials = "M",
        lastMessage = "See you on Sunday ❤️",
        formattedTime = "12:30",
        unreadCount = 1
    ),
    ChatRowUiModel(
        id = "preview-alex",
        title = "Alex",
        avatarUrl = null,
        avatarInitials = "A",
        lastMessage = "Thanks! Talk to you later.",
        formattedTime = "Yesterday",
        unreadCount = 0
    )
)
