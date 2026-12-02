package com.elenaibraeva.familymessenger.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.SubcomposeAsyncImage
import coil3.compose.SubcomposeAsyncImageContent
import com.elenaibraeva.familymessenger.core.designsystem.theme.AvatarColors
import com.elenaibraeva.familymessenger.core.designsystem.theme.FamilyMessengerTheme
import com.elenaibraeva.familymessenger.core.designsystem.theme.avatarColorsFor
import com.elenaibraeva.familymessenger.generated.resources.Res
import com.elenaibraeva.familymessenger.generated.resources.ic_person
import org.jetbrains.compose.resources.painterResource

@Composable
fun FMAvatar(
    imageUrl: String?,
    initials: String?,
    modifier: Modifier = Modifier,
    size: Dp = 48.dp,
    colorSeed: String? = null
) {
    val seed = colorSeed?.takeIf { it.isNotBlank() }
        ?: initials?.takeIf { it.isNotBlank() }

    val generatedColors = remember(seed) {
        seed?.let { avatarColorsFor(it) }
    }

    val colors = generatedColors ?: AvatarColors(
        containerColor = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
    )

    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(colors.containerColor),
        contentAlignment = Alignment.Center
    ) {
        if (imageUrl.isNullOrBlank()) {
            FMAvatarPlaceholder(
                initials = initials,
                contentColor = colors.contentColor,
                size = size
            )
        } else {
            SubcomposeAsyncImage(
                model = imageUrl,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
                loading = {
                    FMAvatarPlaceholder(
                        initials = initials,
                        contentColor = colors.contentColor,
                        size = size
                    )
                },
                error = {
                    FMAvatarPlaceholder(
                        initials = initials,
                        contentColor = colors.contentColor,
                        size = size
                    )
                },
                success = {
                    SubcomposeAsyncImageContent()
                }
            )
        }
    }
}

@Composable
private fun FMAvatarPlaceholder(
    initials: String?,
    contentColor: Color,
    size: Dp
) {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        if (!initials.isNullOrBlank()) {
            FMText(
                text = initials.take(2).uppercase(),
                style = MaterialTheme.typography.titleMedium,
                color = contentColor
            )
        } else {
            Icon(
                painter = painterResource(Res.drawable.ic_person),
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(size / 2)
            )
        }
    }
}

@Preview(name = "Avatar - Light")
@Composable
private fun FMAvatarLightPreview() {
    FamilyMessengerTheme(darkTheme = false) {
        FMAvatarPreviewContent()
    }
}

@Preview(name = "Avatar - Dark")
@Composable
private fun FMAvatarDarkPreview() {
    FamilyMessengerTheme(darkTheme = true) {
        FMAvatarPreviewContent()
    }
}

@Composable
private fun FMAvatarPreviewContent() {
    Surface(
        color = MaterialTheme.colorScheme.background
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FMAvatar(
                imageUrl = null,
                initials = "EL",
                size = 56.dp
            )

            FMAvatar(
                imageUrl = null,
                initials = "M",
                size = 48.dp
            )

            FMAvatar(
                imageUrl = null,
                initials = "B",
                size = 48.dp
            )

            FMAvatar(
                imageUrl = null,
                initials = "FG",
                size = 48.dp
            )

            FMAvatar(
                imageUrl = null,
                initials = null,
                size = 40.dp
            )
        }
    }
}
