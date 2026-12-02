package com.elenaibraeva.familymessenger.feature.chatlist.presentation.component

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.elenaibraeva.familymessenger.core.designsystem.component.FMText
import com.elenaibraeva.familymessenger.core.designsystem.theme.FamilyMessengerTheme
import com.elenaibraeva.familymessenger.generated.resources.Res
import com.elenaibraeva.familymessenger.generated.resources.ic_create_chat
import org.jetbrains.compose.resources.painterResource

@Composable
fun CreateChatFab(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    visible: Boolean = true
) {
    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter = fadeIn() + scaleIn(),
        exit = fadeOut() + scaleOut()
    ) {
        ExtendedFloatingActionButton(
            onClick = onClick,
            icon = {
                Icon(
                    painter = painterResource(
                        Res.drawable.ic_create_chat
                    ),
                    contentDescription = null,
                    modifier = Modifier.size(22.dp)
                )
            },
            text = {
                FMText(
                    text = "New chat",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onPrimary
                )
            },
            shape = RoundedCornerShape(16.dp),
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            elevation = FloatingActionButtonDefaults.elevation(
                defaultElevation = 2.dp,
                pressedElevation = 4.dp,
                focusedElevation = 2.dp,
                hoveredElevation = 4.dp
            )
        )
    }
}

@Preview(
    name = "Create Chat FAB - Light",
    showBackground = true
)
@Composable
private fun CreateChatFabLightPreview() {
    FamilyMessengerTheme(darkTheme = false) {
        Box(modifier = Modifier.padding(24.dp)) {
            CreateChatFab(onClick = {})
        }
    }
}

@Preview(
    name = "Create Chat FAB - Dark",
    showBackground = true
)
@Composable
private fun CreateChatFabDarkPreview() {
    FamilyMessengerTheme(darkTheme = true) {
        Box(modifier = Modifier.padding(24.dp)) {
            CreateChatFab(onClick = {})
        }
    }
}

@Preview(name = "Create Chat FAB - Interactive")
@Composable
private fun CreateChatFabInteractivePreview() {
    var visible by remember {
        mutableStateOf(true)
    }

    FamilyMessengerTheme {
        Column(
            modifier = Modifier.padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            CreateChatFab(
                onClick = {},
                visible = visible
            )

            Button(
                onClick = { visible = !visible }
            ) {
                FMText(
                    text = if (visible) "Hide FAB" else "Show FAB"
                )
            }
        }
    }
}
