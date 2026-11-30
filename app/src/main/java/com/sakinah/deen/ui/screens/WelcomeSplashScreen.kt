package com.sakinah.deen.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sakinah.deen.R
import kotlinx.coroutines.delay

private const val WELCOME_SPLASH_DURATION_MS = 2_900L

/**
 * Startup-only welcome animation. Shown on every fresh app launch after onboarding is
 * complete, so returning users see the same animated logo that first-run users see in the
 * onboarding welcome step.
 */
@Composable
fun WelcomeSplashScreen(
    onFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    var greetingVisible by remember { mutableStateOf(false) }

    BackHandler(enabled = true) { onFinished() }

    LaunchedEffect(Unit) {
        delay(WELCOME_SPLASH_DURATION_MS)
        onFinished()
    }

    Surface(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("welcome_splash"),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically)
        ) {
            SakinahAnimatedLogo(onAssembled = { greetingVisible = true })
            Text(
                text = stringResource(R.string.app_name),
                fontFamily = FontFamily.Serif,
                fontSize = 30.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            AnimatedVisibility(visible = greetingVisible, enter = fadeIn(tween(600))) {
                Text(
                    text = stringResource(R.string.onboarding_welcome_salam),
                    fontFamily = FontFamily.Serif,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }
        }
    }
}
