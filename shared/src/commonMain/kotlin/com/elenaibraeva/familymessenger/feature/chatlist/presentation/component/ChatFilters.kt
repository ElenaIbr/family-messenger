package com.elenaibraeva.familymessenger.feature.chatlist.presentation.component

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.elenaibraeva.familymessenger.core.designsystem.component.FMText
import com.elenaibraeva.familymessenger.core.designsystem.theme.FamilyMessengerTheme
import com.elenaibraeva.familymessenger.feature.chatlist.presentation.model.ChatFilter

@Composable
fun ChatFilters(
    selectedFilter: ChatFilter,
    onFilterSelected: (ChatFilter) -> Unit,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier) {
        Row(
            modifier = Modifier
                .clip(CircleShape)
                .background(
                    MaterialTheme.colorScheme.surfaceContainerHigh
                )
                .padding(4.dp)
                .selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ChatFilter.entries.forEach { filter ->
                ChatFilterItem(
                    filter = filter,
                    selected = selectedFilter == filter,
                    onClick = { onFilterSelected(filter) }
                )
            }
        }
    }
}

@Composable
private fun ChatFilterItem(
    filter: ChatFilter,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val containerColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.primary
        } else {
            Color.Transparent
        },
        animationSpec = tween(200),
        label = "Filter container color"
    )

    val contentColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.onPrimary
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = tween(200),
        label = "Filter content color"
    )

    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(containerColor)
            .selectable(
                selected = selected,
                onClick = onClick,
                role = Role.Tab
            )
            .heightIn(min = 40.dp)
            .padding(horizontal = 20.dp),
        contentAlignment = Alignment.Center
    ) {
        FMText(
            text = when (filter) {
                ChatFilter.ALL -> "All"
                ChatFilter.UNREAD -> "Unread"
            },
            style = MaterialTheme.typography.labelLarge,
            color = contentColor,
            fontWeight = FontWeight.Medium,
            maxLines = 1
        )
    }
}

@Preview(
    name = "Chat Filters - Light",
    showBackground = true
)
@Composable
private fun ChatFiltersLightPreview() {
    FamilyMessengerTheme(darkTheme = false) {
        ChatFiltersPreviewContent()
    }
}

@Preview(
    name = "Chat Filters - Dark",
    showBackground = true
)
@Composable
private fun ChatFiltersDarkPreview() {
    FamilyMessengerTheme(darkTheme = true) {
        ChatFiltersPreviewContent()
    }
}

@Preview(
    name = "Chat Filters - Unread",
    showBackground = true
)
@Composable
private fun ChatFiltersUnreadPreview() {
    FamilyMessengerTheme {
        ChatFiltersPreviewContent(
            initialFilter = ChatFilter.UNREAD
        )
    }
}

@Composable
private fun ChatFiltersPreviewContent(
    initialFilter: ChatFilter = ChatFilter.ALL
) {
    var selectedFilter by remember {
        mutableStateOf(initialFilter)
    }

    ChatFilters(
        selectedFilter = selectedFilter,
        onFilterSelected = { selectedFilter = it },
        modifier = Modifier.padding(16.dp)
    )
}
