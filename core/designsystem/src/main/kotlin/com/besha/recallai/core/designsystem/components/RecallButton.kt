package com.besha.recallai.core.designsystem.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.besha.recallai.core.designsystem.theme.PillShape
import com.besha.recallai.core.designsystem.theme.RecallIcons
import com.besha.recallai.core.designsystem.theme.RecallTheme

/** [Danger] is the design's `.btnd` (error-tonal, e.g. Delete). */
enum class RecallButtonStyle { Filled, Tonal, Outlined, Danger }

/** Pill button from the design (`.btn`, `.btnt`, `.btno`). Full width by default. */
@Composable
fun RecallButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    style: RecallButtonStyle = RecallButtonStyle.Filled,
    enabled: Boolean = true,
    isLoading: Boolean = false,
    leadingIcon: ImageVector? = null,
    height: Dp = 52.dp,
) {
    val buttonModifier = modifier
        .fillMaxWidth()
        .height(height)
    val clickable = enabled && !isLoading
    val content: @Composable () -> Unit = {
        ButtonContent(text = text, isLoading = isLoading, leadingIcon = leadingIcon)
    }
    when (style) {
        RecallButtonStyle.Filled -> Button(
            onClick = onClick,
            modifier = buttonModifier,
            enabled = clickable,
            shape = PillShape,
        ) { content() }

        RecallButtonStyle.Tonal -> FilledTonalButton(
            onClick = onClick,
            modifier = buttonModifier,
            enabled = clickable,
            shape = PillShape,
        ) { content() }

        RecallButtonStyle.Outlined -> OutlinedButton(
            onClick = onClick,
            modifier = buttonModifier,
            enabled = clickable,
            shape = PillShape,
            border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outlineVariant),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onSurface),
        ) { content() }

        RecallButtonStyle.Danger -> FilledTonalButton(
            onClick = onClick,
            modifier = buttonModifier,
            enabled = clickable,
            shape = PillShape,
            colors = ButtonDefaults.filledTonalButtonColors(
                containerColor = MaterialTheme.colorScheme.errorContainer,
                contentColor = MaterialTheme.colorScheme.error,
            ),
        ) { content() }
    }
}

@Composable
private fun ButtonContent(text: String, isLoading: Boolean, leadingIcon: ImageVector?) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (isLoading) {
            CircularProgressIndicator(
                modifier = Modifier.size(20.dp),
                strokeWidth = 2.dp,
                color = LocalContentColor.current,
            )
        } else {
            if (leadingIcon != null) {
                Icon(imageVector = leadingIcon, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
            }
            Text(text = text, style = MaterialTheme.typography.labelLarge)
        }
    }
}

@PreviewLightDark
@Composable
private fun RecallButtonPreview() {
    RecallTheme {
        androidx.compose.foundation.layout.Column(
            Modifier
                .padding(16.dp)
        ) {
            RecallButton(text = "Sign in", onClick = {})
            Spacer(Modifier.height(8.dp))
            RecallButton(text = "Loading", onClick = {}, isLoading = true)
            Spacer(Modifier.height(8.dp))
            RecallButton(text = "Keep browsing", onClick = {}, style = RecallButtonStyle.Tonal)
            Spacer(Modifier.height(8.dp))
            RecallButton(
                text = "Sign out",
                onClick = {},
                style = RecallButtonStyle.Outlined,
                leadingIcon = RecallIcons.Logout,
            )
        }
    }
}
