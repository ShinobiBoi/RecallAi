package com.besha.recallai.splash

import android.app.Activity
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.besha.recallai.R
import com.besha.recallai.core.designsystem.R as DesignSystemR
import com.besha.recallai.core.designsystem.theme.RecallIcons
import com.besha.recallai.core.designsystem.theme.RecallTheme
import com.besha.recallai.core.designsystem.theme.SplashColors

/**
 * Branded splash (design/screens/Splash.html), shown while the session and onboarding flag load.
 * The system splash before it is plain indigo, so the hand-off is seamless.
 */
@Composable
fun SplashScreen(modifier: Modifier = Modifier) {
    LightSystemBarIcons()
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(SplashColors.Background),
        contentAlignment = Alignment.Center,
    ) {
        // Three concentric rings centred at 44% of the height.
        Canvas(Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height * 0.44f)
            val stroke = Stroke(width = 1.dp.toPx())
            listOf(280.dp to 0.12f, 200.dp to 0.18f, 125.dp to 0.28f).forEach { (radius, alpha) ->
                drawCircle(
                    color = SplashColors.Content.copy(alpha = alpha),
                    radius = radius.toPx(),
                    center = center,
                    style = stroke,
                )
            }
        }

        Column(
            modifier = Modifier.offset(y = (-20).dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            val logoShape = RoundedCornerShape(28.dp)
            Box(
                modifier = Modifier
                    .size(88.dp)
                    .shadow(
                        elevation = 24.dp,
                        shape = logoShape,
                        ambientColor = SplashColors.LogoShadow,
                        spotColor = SplashColors.LogoShadow,
                    )
                    .background(SplashColors.Content, logoShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = RecallIcons.Spark,
                    contentDescription = null,
                    tint = SplashColors.Background,
                    modifier = Modifier.size(44.dp),
                )
            }
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = stringResource(R.string.app_name),
                    style = MaterialTheme.typography.displaySmall,
                    color = SplashColors.Content,
                )
                Text(
                    text = stringResource(R.string.splash_tagline),
                    style = MaterialTheme.typography.bodyLarge,
                    color = SplashColors.Subtitle,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.widthIn(max = 240.dp),
                )
            }
        }

        val loading = stringResource(DesignSystemR.string.cd_loading)
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 64.dp)
                .semantics { contentDescription = loading },
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            listOf(1f, 0.5f, 0.3f).forEach { alpha ->
                Box(
                    Modifier
                        .size(8.dp)
                        .background(SplashColors.Content.copy(alpha = alpha), CircleShape)
                )
            }
        }
    }
}

/** Indigo background needs light status/nav bar icons in both themes; restore on leave. */
@Composable
private fun LightSystemBarIcons() {
    if (LocalInspectionMode.current) return
    val view = LocalView.current
    DisposableEffect(view) {
        val window = (view.context as? Activity)?.window ?: return@DisposableEffect onDispose { }
        val controller = WindowCompat.getInsetsController(window, view)
        val previousStatus = controller.isAppearanceLightStatusBars
        val previousNav = controller.isAppearanceLightNavigationBars
        controller.isAppearanceLightStatusBars = false
        controller.isAppearanceLightNavigationBars = false
        onDispose {
            controller.isAppearanceLightStatusBars = previousStatus
            controller.isAppearanceLightNavigationBars = previousNav
        }
    }
}

@Preview(widthDp = 390, heightDp = 844)
@Composable
private fun SplashScreenPreview() {
    RecallTheme { SplashScreen() }
}
