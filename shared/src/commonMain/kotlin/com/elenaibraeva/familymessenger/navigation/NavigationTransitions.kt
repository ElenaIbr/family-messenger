package com.elenaibraeva.familymessenger.navigation

import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith

private const val TRANSITION_DURATION = 280

internal object NavigationTransitions {

    fun forward(): ContentTransform {
        return slideInHorizontally(
            initialOffsetX = { it },
            animationSpec = tween(
                durationMillis = TRANSITION_DURATION,
                easing = FastOutSlowInEasing
            )
        ) togetherWith slideOutHorizontally(
            targetOffsetX = { -it / 3 },
            animationSpec = tween(
                durationMillis = TRANSITION_DURATION,
                easing = FastOutSlowInEasing
            )
        )
    }

    fun backward(): ContentTransform {
        return slideInHorizontally(
            initialOffsetX = { -it / 3 },
            animationSpec = tween(
                durationMillis = TRANSITION_DURATION,
                easing = FastOutSlowInEasing
            )
        ) togetherWith slideOutHorizontally(
            targetOffsetX = { it },
            animationSpec = tween(
                durationMillis = TRANSITION_DURATION,
                easing = FastOutSlowInEasing
            )
        )
    }
}
