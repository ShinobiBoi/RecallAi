package com.besha.recallai.feature.auth.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import com.besha.recallai.feature.auth.R
import com.besha.recallai.feature.auth.domain.PasswordPolicy
import com.besha.recallai.core.designsystem.theme.RecallTheme

/** Three-segment strength meter with a hint line (design SignUp). [strength] is 0..[segments]. */
@Composable
internal fun PasswordStrengthBar(
    strength: Int,
    modifier: Modifier = Modifier,
    segments: Int = PasswordPolicy.MAX_STRENGTH,
) {
    val filledColor = when {
        strength <= 1 -> MaterialTheme.colorScheme.error
        else -> RecallTheme.extendedColors.ready
    }
    val hint = when (strength) {
        0 -> R.string.password_strength_too_short
        1 -> R.string.password_strength_weak
        2 -> R.string.password_strength_good
        else -> R.string.password_strength_strong
    }
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            repeat(segments) { index ->
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(4.dp)
                        .background(
                            color = if (index < strength) filledColor else MaterialTheme.colorScheme.surfaceContainerHighest,
                            shape = RoundedCornerShape(2.dp),
                        )
                )
            }
        }
        Text(
            text = stringResource(hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.outline,
        )
    }
}

@PreviewLightDark
@Composable
private fun PasswordStrengthBarPreview() {
    RecallTheme {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            (0..3).forEach { PasswordStrengthBar(strength = it) }
        }
    }
}
