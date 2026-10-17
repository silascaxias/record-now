package com.silas.screenrecorder.ui.onboarding

import android.os.Build
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.silas.screenrecorder.R
import com.silas.screenrecorder.data.AppSettings
import com.silas.screenrecorder.ui.components.AppCard
import com.silas.screenrecorder.ui.components.SectionHeader
import com.silas.screenrecorder.ui.home.AudioOptions
import com.silas.screenrecorder.ui.home.QualityOptions
import com.silas.screenrecorder.ui.home.availableAudioModes
import com.silas.screenrecorder.ui.settings.AppearanceSection
import com.silas.screenrecorder.ui.settings.AutoStopSection
import com.silas.screenrecorder.ui.settings.CountdownSection
import com.silas.screenrecorder.ui.settings.StorageLocationSection
import kotlinx.coroutines.launch

private sealed interface OnboardingPage {
    /** A step that explains the app. */
    class Explanation(
        @StringRes val title: Int,
        @StringRes val body: Int,
        @DrawableRes val icon: Int?,
    ) : OnboardingPage

    /** A step where the user picks some of the settings. */
    class Choices(
        @StringRes val title: Int,
        val topic: ChoiceTopic,
    ) : OnboardingPage
}

private enum class ChoiceTopic { Storage, Quality, Audio, Countdown, AutoStop, Appearance }

private val PAGES =
    listOf(
        OnboardingPage.Explanation(R.string.onboarding_tap_title, R.string.onboarding_tap_body, R.drawable.ic_videocam),
        OnboardingPage.Explanation(
            R.string.onboarding_options_title,
            R.string.onboarding_options_body,
            R.drawable.ic_settings,
        ),
        OnboardingPage.Explanation(R.string.onboarding_close_title, R.string.onboarding_close_body, icon = null),
        OnboardingPage.Choices(R.string.onboarding_storage_title, ChoiceTopic.Storage),
        OnboardingPage.Choices(R.string.onboarding_quality_title, ChoiceTopic.Quality),
        OnboardingPage.Choices(R.string.onboarding_audio_title, ChoiceTopic.Audio),
        OnboardingPage.Choices(R.string.onboarding_countdown_title, ChoiceTopic.Countdown),
        OnboardingPage.Choices(R.string.onboarding_autostop_title, ChoiceTopic.AutoStop),
        OnboardingPage.Choices(R.string.onboarding_appearance_title, ChoiceTopic.Appearance),
    )

/**
 * Explains the floating bubble and lets the user choose the settings. Every choice is stored as soon as it is
 * made through [onSettingsChange]; skipping leaves whatever was not chosen at its default.
 */
@Composable
fun OnboardingScreen(
    settings: AppSettings,
    onSettingsChange: ((AppSettings) -> AppSettings) -> Unit,
    onFinish: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val pagerState = rememberPagerState(pageCount = { PAGES.size })
    val scope = rememberCoroutineScope()
    val isLast = pagerState.currentPage == PAGES.lastIndex

    Scaffold(modifier = modifier, containerColor = MaterialTheme.colorScheme.background) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).padding(horizontal = 24.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onFinish) { Text(stringResource(R.string.onboarding_skip)) }
            }
            HorizontalPager(state = pagerState, modifier = Modifier.weight(1f)) { index ->
                when (val page = PAGES[index]) {
                    is OnboardingPage.Explanation -> ExplanationPage(page)
                    is OnboardingPage.Choices -> ChoicesPage(page, settings, onSettingsChange)
                }
            }
            PageDots(pagerState)
            Spacer(Modifier.size(16.dp))
            Button(
                onClick = {
                    if (isLast) {
                        onFinish()
                    } else {
                        scope.launch {
                            pagerState.animateScrollToPage(
                                pagerState.currentPage + 1,
                            )
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
            ) {
                Text(
                    text = stringResource(if (isLast) R.string.onboarding_start else R.string.onboarding_next),
                    style = MaterialTheme.typography.titleMedium,
                )
            }
        }
    }
}

@Composable
private fun ChoicesPage(
    page: OnboardingPage.Choices,
    settings: AppSettings,
    onSettingsChange: ((AppSettings) -> AppSettings) -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = stringResource(page.title),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
        )
        Text(
            text = stringResource(R.string.onboarding_choices_hint),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        when (page.topic) {
            ChoiceTopic.Storage ->
                StorageLocationSection(
                    selected = settings.storageLocation,
                    publicAvailable = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q,
                    onChange = { location -> onSettingsChange { it.copy(storageLocation = location) } },
                    confirmChange = false,
                )
            ChoiceTopic.Quality ->
                ChoiceCard(R.drawable.ic_monitor, R.string.home_quality, R.string.home_quality_subtitle) {
                    QualityOptions(
                        selected = settings.quality,
                        onSelect = { quality -> onSettingsChange { it.copy(quality = quality) } },
                    )
                }
            ChoiceTopic.Audio ->
                ChoiceCard(R.drawable.ic_mic, R.string.home_audio, R.string.home_audio_subtitle) {
                    AudioOptions(
                        modes = availableAudioModes(Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q),
                        selected = settings.audioMode,
                        onSelect = { mode -> onSettingsChange { it.copy(audioMode = mode) } },
                    )
                }
            ChoiceTopic.Countdown ->
                CountdownSection(
                    selected = settings.countdownSeconds,
                    onChange = { seconds -> onSettingsChange { it.copy(countdownSeconds = seconds) } },
                )
            ChoiceTopic.AutoStop ->
                AutoStopSection(
                    minutes = settings.autoStopMinutes,
                    stopOnLowStorage = settings.stopOnLowStorage,
                    onMinutesChange = { minutes -> onSettingsChange { it.copy(autoStopMinutes = minutes) } },
                    onStopOnLowStorageChange = { value -> onSettingsChange { it.copy(stopOnLowStorage = value) } },
                )
            ChoiceTopic.Appearance ->
                AppearanceSection(
                    selected = settings.themeMode,
                    onThemeModeChange = { mode -> onSettingsChange { it.copy(themeMode = mode) } },
                )
        }
    }
}

/** A card like the ones in the settings, for the choices that live on the Home screen. */
@Composable
private fun ChoiceCard(
    @DrawableRes icon: Int,
    @StringRes title: Int,
    @StringRes subtitle: Int,
    content: @Composable () -> Unit,
) {
    AppCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SectionHeader(iconRes = icon, title = stringResource(title), subtitle = stringResource(subtitle))
            content()
        }
    }
}

@Composable
private fun ExplanationPage(page: OnboardingPage.Explanation) {
    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        if (page.icon != null) {
            Box(
                modifier =
                    Modifier
                        .size(112.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = painterResource(page.icon),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(56.dp),
                )
            }
        } else {
            DragToCloseIllustration(modifier = Modifier.size(width = 150.dp, height = 220.dp))
        }
        Spacer(Modifier.size(24.dp))
        Text(
            text = stringResource(page.title),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.size(12.dp))
        Text(
            text = stringResource(page.body),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun PageDots(pagerState: PagerState) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        repeat(pagerState.pageCount) { index ->
            val color =
                if (index == pagerState.currentPage) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.outlineVariant
                }
            Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(color))
        }
    }
}

@Composable
private fun DragToCloseIllustration(modifier: Modifier = Modifier) {
    val progress = rememberDragProgress()
    val outline = MaterialTheme.colorScheme.outline
    val zone = MaterialTheme.colorScheme.tertiary
    val bubble = MaterialTheme.colorScheme.primary
    Canvas(modifier = modifier) {
        drawPhone(outline = outline, zone = zone)
        drawBubble(progress = progress.value, normal = bubble, closing = zone)
    }
}
