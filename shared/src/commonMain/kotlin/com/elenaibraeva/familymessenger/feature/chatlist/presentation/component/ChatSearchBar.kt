package com.elenaibraeva.familymessenger.feature.chatlist.presentation.component

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.elenaibraeva.familymessenger.core.designsystem.component.FMText
import com.elenaibraeva.familymessenger.core.designsystem.theme.FamilyMessengerTheme
import com.elenaibraeva.familymessenger.generated.resources.Res
import com.elenaibraeva.familymessenger.generated.resources.ic_close
import com.elenaibraeva.familymessenger.generated.resources.ic_search
import org.jetbrains.compose.resources.painterResource

private val SearchBarShape = RoundedCornerShape(24.dp)

@Composable
fun ChatSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var isFocused by remember {
        mutableStateOf(false)
    }

    ChatSearchBarContent(
        query = query,
        onQueryChange = onQueryChange,
        isActive = isFocused,
        onFocusChanged = { isFocused = it },
        modifier = modifier
    )
}

@Composable
private fun ChatSearchBarContent(
    query: String,
    onQueryChange: (String) -> Unit,
    isActive: Boolean,
    onFocusChanged: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    val focusManager = LocalFocusManager.current

    val accentColor by animateColorAsState(
        targetValue = if (isActive) {
            colors.primary
        } else {
            colors.onSurfaceVariant
        },
        animationSpec = tween(200),
        label = "Search accent color"
    )

    val borderColor by animateColorAsState(
        targetValue = if (isActive) {
            colors.primary.copy(alpha = 0.6f)
        } else {
            Color.Transparent
        },
        animationSpec = tween(200),
        label = "Search border color"
    )

    BasicTextField(
        value = query,
        onValueChange = onQueryChange,
        singleLine = true,
        textStyle = MaterialTheme.typography.bodyLarge.copy(
            color = colors.onSurface
        ),
        cursorBrush = SolidColor(colors.primary),
        keyboardOptions = KeyboardOptions(
            imeAction = ImeAction.Search
        ),
        keyboardActions = KeyboardActions(
            onSearch = {
                focusManager.clearFocus()
            }
        ),
        modifier = modifier
            .fillMaxWidth()
            .onFocusChanged {
                onFocusChanged(it.isFocused)
            },
        decorationBox = { innerTextField ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
                    .clip(SearchBarShape)
                    .background(colors.surfaceContainerLow)
                    .border(
                        width = 1.dp,
                        color = borderColor,
                        shape = SearchBarShape
                    )
                    .padding(start = 16.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    painter = painterResource(
                        Res.drawable.ic_search
                    ),
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(20.dp)
                )

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .padding(vertical = 12.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    if (query.isEmpty()) {
                        FMText(
                            text = "Search chats",
                            style = MaterialTheme.typography.bodyLarge,
                            color = colors.onSurfaceVariant,
                            maxLines = 1
                        )
                    }

                    innerTextField()
                }

                if (query.isNotEmpty()) {
                    IconButton(
                        onClick = {
                            onQueryChange("")
                        },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            painter = painterResource(
                                Res.drawable.ic_close
                            ),
                            contentDescription = "Clear search",
                            tint = accentColor,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    )
}

@Preview(
    name = "Search - Inactive",
    showBackground = true
)
@Composable
private fun ChatSearchInactivePreview() {
    FamilyMessengerTheme(darkTheme = false) {
        ChatSearchBarContent(
            query = "",
            onQueryChange = {},
            isActive = false,
            onFocusChanged = {},
            modifier = Modifier.padding(16.dp)
        )
    }
}

@Preview(
    name = "Search - Active Empty",
    showBackground = true
)
@Composable
private fun ChatSearchActiveEmptyPreview() {
    FamilyMessengerTheme(darkTheme = false) {
        ChatSearchBarContent(
            query = "",
            onQueryChange = {},
            isActive = true,
            onFocusChanged = {},
            modifier = Modifier.padding(16.dp)
        )
    }
}

@Preview(
    name = "Search - Active With Query",
    showBackground = true
)
@Composable
private fun ChatSearchActiveWithQueryPreview() {
    FamilyMessengerTheme(darkTheme = false) {
        ChatSearchBarContent(
            query = "Anna",
            onQueryChange = {},
            isActive = true,
            onFocusChanged = {},
            modifier = Modifier.padding(16.dp)
        )
    }
}

@Preview(
    name = "Search - Dark",
    showBackground = true
)
@Composable
private fun ChatSearchDarkPreview() {
    FamilyMessengerTheme(darkTheme = true) {
        ChatSearchBarContent(
            query = "Anna",
            onQueryChange = {},
            isActive = true,
            onFocusChanged = {},
            modifier = Modifier.padding(16.dp)
        )
    }
}

@Preview(
    name = "Search - Interactive",
    showBackground = true
)
@Composable
private fun ChatSearchInteractivePreview() {
    var query by remember {
        mutableStateOf("")
    }

    FamilyMessengerTheme {
        ChatSearchBar(
            query = query,
            onQueryChange = { query = it },
            modifier = Modifier.padding(16.dp)
        )
    }
}
