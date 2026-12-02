package com.elenaibraeva.familymessenger.navigation

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.ui.NavDisplay
import androidx.savedstate.serialization.SavedStateConfiguration
import com.elenaibraeva.familymessenger.feature.chat.domain.model.MessageContent
import com.elenaibraeva.familymessenger.feature.chat.presentation.conversation.ConversationScreen
import com.elenaibraeva.familymessenger.feature.chat.presentation.model.MessageDirection
import com.elenaibraeva.familymessenger.feature.chat.presentation.model.MessageUiModel
import com.elenaibraeva.familymessenger.feature.chatlist.presentation.ChatsScreen
import com.elenaibraeva.familymessenger.feature.chatlist.presentation.model.ChatRowUiModel
import kotlinx.serialization.modules.SerializersModule
import kotlinx.serialization.modules.polymorphic
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme

internal val navigationSavedStateConfiguration = SavedStateConfiguration {
    serializersModule = SerializersModule {
        polymorphic(NavKey::class) {
            subclass(
                Destination.Auth.EmailEntry::class,
                Destination.Auth.EmailEntry.serializer()
            )
            subclass(
                Destination.Auth.OtpVerification::class,
                Destination.Auth.OtpVerification.serializer()
            )
            subclass(
                Destination.Auth.ProfileSetup::class,
                Destination.Auth.ProfileSetup.serializer()
            )
            subclass(
                Destination.Main.Chats::class,
                Destination.Main.Chats.serializer()
            )
            subclass(
                Destination.Main.Conversation::class,
                Destination.Main.Conversation.serializer()
            )
            subclass(
                Destination.Main.NewChat::class,
                Destination.Main.NewChat.serializer()
            )
            subclass(
                Destination.Main.Profile::class,
                Destination.Main.Profile.serializer()
            )
        }
    }
}

private const val DEV_CHAT_ID =
    "33333333-3333-3333-3333-333333333333"

private val previewChats = listOf(
    ChatRowUiModel(
        id = DEV_CHAT_ID,
        title = "Bob",
        avatarUrl = null,
        avatarInitials = "B",
        lastMessage = "Hello from Family Messenger!",
        formattedTime = "14:47",
        unreadCount = 0
    )
)

private val previewMessages = listOf(
    MessageUiModel(
        id = "3",
        content = MessageContent.Text("Hello from Family Messenger!"),
        direction = MessageDirection.OUTGOING,
        formattedTime = "14:47"
    ),
    MessageUiModel(
        id = "2",
        content = MessageContent.Text("Hi Alice!"),
        direction = MessageDirection.INCOMING,
        formattedTime = "14:45"
    ),
    MessageUiModel(
        id = "1",
        content = MessageContent.Text("Hello Bob!"),
        direction = MessageDirection.OUTGOING,
        formattedTime = "14:44"
    )
)

@Composable
fun MainNavHost() {
    val backStack = rememberNavBackStack(
        configuration = navigationSavedStateConfiguration,
        Destination.Main.Chats
    )

    val currentDestination = backStack.lastOrNull()

    val showBottomBar = when (currentDestination) {
        Destination.Main.Chats,
        Destination.Main.Profile -> true

        else -> false
    }

    val selectedTab = when (currentDestination) {
        Destination.Main.Profile -> MainTab.PROFILE
        else -> MainTab.CHATS
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.surface,
        bottomBar = {
            if (showBottomBar) {
                MainBottomBar(
                    selectedTab = selectedTab,
                    unreadCount = 0,
                    onTabSelected = { tab ->
                        val destination = when (tab) {
                            MainTab.CHATS -> Destination.Main.Chats
                            MainTab.PROFILE -> Destination.Main.Profile
                        }

                        if (backStack.lastOrNull() != destination) {
                            backStack.clear()
                            backStack.add(destination)
                        }
                    }
                )
            }
        }
    ) { paddingValues ->
        NavDisplay(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .consumeWindowInsets(paddingValues),
            backStack = backStack,
            transitionSpec = {
                NavigationTransitions.forward()
            },
            popTransitionSpec = {
                NavigationTransitions.backward()
            },
            predictivePopTransitionSpec = {
                NavigationTransitions.backward()
            },
            entryProvider = entryProvider {

                entry<Destination.Main.Chats> {
                    ChatsScreen(
                        chats = previewChats,
                        onChatClick = { chatId ->
                            backStack.add(
                                Destination.Main.Conversation(chatId)
                            )
                        },
                        onCreateChatClick = {
                            backStack.add(
                                Destination.Main.NewChat
                            )
                        },
                        onDeleteChat = {
                            // TODO: Implement chat deletion.
                        },
                        onProfileClick = {
                            backStack.add(
                                Destination.Main.Profile
                            )
                        }
                    )
                }

                entry<Destination.Main.Conversation> {
                    ConversationScreen(
                        title = "Bob",
                        messages = previewMessages,
                        isLoading = false,
                        isSending = false,
                        onBackClick = {
                            if (backStack.size > 1) {
                                backStack.removeAt(
                                    backStack.lastIndex
                                )
                            }
                        },
                        onSendMessage = {
                            // TODO: Connect to MessageApi.
                        }
                    )
                }

                entry<Destination.Main.NewChat> {
                    Text("New chat")
                }

                entry<Destination.Main.Profile> {
                    Text("Profile")
                }
            }
        )
    }
}
