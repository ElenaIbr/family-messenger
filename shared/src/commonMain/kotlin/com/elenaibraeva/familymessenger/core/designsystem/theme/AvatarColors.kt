package com.elenaibraeva.familymessenger.core.designsystem.theme

import androidx.compose.ui.graphics.Color

internal data class AvatarColors(
    val containerColor: Color,
    val contentColor: Color
)

private val avatarPalette = listOf(
    AvatarColors(Color(0xFFDCEBE5), Color(0xFF386A54)),
    AvatarColors(Color(0xFFE0E7F7), Color(0xFF435F9A)),
    AvatarColors(Color(0xFFF6E1DF), Color(0xFF944B45)),
    AvatarColors(Color(0xFFE9E0F7), Color(0xFF65479A)),
    AvatarColors(Color(0xFFF5E7CD), Color(0xFF80591F)),
    AvatarColors(Color(0xFFD9EDEF), Color(0xFF286570)),
    AvatarColors(Color(0xFFF1DDEC), Color(0xFF924B80)),
    AvatarColors(Color(0xFFE7EBCF), Color(0xFF626D30))
)

internal fun avatarColorsFor(seed: String): AvatarColors {
    val index = (seed.hashCode() and Int.MAX_VALUE) % avatarPalette.size
    return avatarPalette[index]
}
