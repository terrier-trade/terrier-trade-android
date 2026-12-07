package edu.bu.terriertrade.ui.components.buttons

import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * A filled circle with a soft shadow behind a round button, so it stays readable on any photo,
 * dark or light. The back arrow and the heart on the listing photo both use it, so they match.
 */
internal fun Modifier.onPhotoCircle(color: Color): Modifier = this
    .shadow(elevation = 4.dp, shape = CircleShape)
    .background(color, CircleShape)