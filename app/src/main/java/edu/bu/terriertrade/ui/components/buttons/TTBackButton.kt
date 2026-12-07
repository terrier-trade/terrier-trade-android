package edu.bu.terriertrade.ui.components.buttons

import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import edu.bu.terriertrade.ui.preview.TTPreviewColumn
import edu.bu.terriertrade.ui.theme.TTTheme

/**
 * OnRed: sits on a red header. Outlined: sits on the plain background.
 * OnPhoto: a filled circle with a shadow, so it stays readable on any photo.
 */
enum class TTBackButtonStyle { OnRed, Outlined, OnPhoto }

/** Round back arrow, 48dp touch target. */
@Composable
fun TTBackButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    style: TTBackButtonStyle = TTBackButtonStyle.Outlined,
    contentDescription: String = "Back",
) {
    val colors = MaterialTheme.colorScheme
    val buttonModifier = when (style) {
        TTBackButtonStyle.OnRed -> modifier
        TTBackButtonStyle.Outlined -> modifier.border(1.dp, colors.outline, CircleShape)
        TTBackButtonStyle.OnPhoto -> modifier.onPhotoCircle(colors.surface)
    }
    IconButton(
        onClick = onClick,
        modifier = buttonModifier,
        colors = IconButtonDefaults.iconButtonColors(
            containerColor = if (style == TTBackButtonStyle.OnRed) TTTheme.colors.onHeader.copy(alpha = 0.15f) else Color.Transparent,
            contentColor = when (style) {
                TTBackButtonStyle.OnRed -> TTTheme.colors.onHeader
                TTBackButtonStyle.Outlined -> colors.onBackground
                TTBackButtonStyle.OnPhoto -> colors.onSurface
            },
        ),
    ) {
        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = contentDescription)
    }
}

@PreviewLightDark
@Composable
private fun TTBackButtonPreview() {
    TTPreviewColumn {
        TTBackButton(onClick = {})
        TTBackButton(onClick = {}, style = TTBackButtonStyle.OnPhoto)
    }
}