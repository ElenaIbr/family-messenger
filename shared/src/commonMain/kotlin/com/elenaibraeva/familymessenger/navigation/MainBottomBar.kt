package com.elenaibraeva.familymessenger.navigation

import androidx.compose.foundation.layout.size
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.elenaibraeva.familymessenger.core.designsystem.component.FMText
import com.elenaibraeva.familymessenger.core.designsystem.theme.FamilyMessengerTheme
import com.elenaibraeva.familymessenger.generated.resources.Res
import com.elenaibraeva.familymessenger.generated.resources.ic_nav_chats
import com.elenaibraeva.familymessenger.generated.resources.ic_nav_profile
import org.jetbrains.compose.resources.painterResource

@Composable
fun MainBottomBar(
    selectedTab: MainTab,
    unreadCount: Int = 0,
    onTabSelected: (MainTab) -> Unit,
) {
    NavigationBar(
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        NavigationBarItem(
            selected = selectedTab == MainTab.CHATS,
            onClick = { onTabSelected(MainTab.CHATS) },
            icon = {
                BadgedBox(
                    badge = {
                        if (unreadCount > 0) {
                            Badge(
                                containerColor = MaterialTheme.colorScheme.error,
                                contentColor = MaterialTheme.colorScheme.onError,
                            ) {
                                FMText(
                                    text = if (unreadCount > 99) {
                                        "99+"
                                    } else {
                                        unreadCount.toString()
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onError,
                                )
                            }
                        }
                    },
                ) {
                    Icon(
                        painter = painterResource(
                            Res.drawable.ic_nav_chats
                        ),
                        contentDescription = "Chats",
                        modifier = Modifier.size(28.dp),
                        tint = Color.Unspecified,
                    )
                }
            },
            label = {
                FMText(
                    text = "Chats",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            },
        )

        NavigationBarItem(
            selected = selectedTab == MainTab.PROFILE,
            onClick = { onTabSelected(MainTab.PROFILE) },
            icon = {
                Icon(
                    painter = painterResource(
                        Res.drawable.ic_nav_profile
                    ),
                    contentDescription = "Profile",
                    modifier = Modifier.size(28.dp),
                    tint = Color.Unspecified,
                )
            },
            label = {
                FMText(
                    text = "Profile",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            },
        )
    }
}

@Preview(
    name = "Main Bottom Bar - Light",
    showBackground = true,
)
@Composable
private fun MainBottomBarLightPreview() {
    FamilyMessengerTheme(darkTheme = false) {
        MainBottomBar(
            selectedTab = MainTab.CHATS,
            onTabSelected = {},
        )
    }
}

@Preview(
    name = "Main Bottom Bar - Dark",
    showBackground = true,
)
@Composable
private fun MainBottomBarDarkPreview() {
    FamilyMessengerTheme(darkTheme = true) {
        MainBottomBar(
            selectedTab = MainTab.PROFILE,
            onTabSelected = {},
        )
    }
}

@Preview(
    name = "Main Bottom Bar - Unread",
    showBackground = true,
)
@Composable
private fun MainBottomBarUnreadPreview() {
    FamilyMessengerTheme(darkTheme = false) {
        MainBottomBar(
            selectedTab = MainTab.CHATS,
            unreadCount = 12,
            onTabSelected = {},
        )
    }
}

@Preview(
    name = "Main Bottom Bar - 99+",
    showBackground = true,
)
@Composable
private fun MainBottomBarMaxUnreadPreview() {
    FamilyMessengerTheme(darkTheme = false) {
        MainBottomBar(
            selectedTab = MainTab.PROFILE,
            unreadCount = 125,
            onTabSelected = {},
        )
    }
}
