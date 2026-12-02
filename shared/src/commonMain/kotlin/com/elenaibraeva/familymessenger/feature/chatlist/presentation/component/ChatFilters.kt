package com.elenaibraeva.familymessenger.feature.chatlist.presentation.component

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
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
    Row(
        modifier = modifier
            .horizontalScroll(rememberScrollState())
            .selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ChatFilter.entries.forEach { filter ->
            ChatFilterPill(
                text = when (filter) {
                    ChatFilter.ALL -> "All"
                    ChatFilter.UNREAD -> "Unread"
                },
                selected = selectedFilter == filter,
                onClick = { onFilterSelected(filter) }
            )
        }
    }
}

@Composable
private fun ChatFilterPill(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val containerColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
        animationSpec = tween(200),
        label = "Pill container color"
    )

    val contentColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.onPrimary
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = tween(200),
        label = "Pill content color"
    )

    Box(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(CircleShape)
            .selectable(
                selected = selected,
                onClick = onClick,
                role = Role.Tab
            )
            .padding(vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .clip(CircleShape)
                .background(containerColor)
                .heightIn(min = 36.dp)
                .padding(horizontal = 20.dp),
            contentAlignment = Alignment.Center
        ) {
            FMText(
                text = text,
                style = MaterialTheme.typography.labelLarge,
                color = contentColor,
                fontWeight = FontWeight.Medium,
                maxLines = 1
            )
        }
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
    FamilyMessengerTheme(darkTheme = false) {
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
