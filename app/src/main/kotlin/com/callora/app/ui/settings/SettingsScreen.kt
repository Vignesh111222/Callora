package com.callora.app.ui.settings

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import com.callora.app.R
import com.callora.app.ui.components.CalloraPlaceholderScreen
import com.callora.app.ui.components.PlannedFeatureItem
import com.callora.app.ui.theme.CalloraTheme

/**
 * Placeholder screen for the Settings tab.
 * Ringtone, TextToSpeech, and snooze preferences will be added in a future milestone.
 */
@Composable
fun SettingsScreen(modifier: Modifier = Modifier) {
    CalloraPlaceholderScreen(
        iconRes = R.drawable.ic_settings,
        iconContentDescription = stringResource(R.string.cd_settings_placeholder),
        title = stringResource(R.string.settings_title),
        badgeText = stringResource(R.string.settings_badge),
        description = stringResource(R.string.settings_description),
        plannedItems = listOf(
            PlannedFeatureItem(
                iconRes = R.drawable.ic_bell,
                title = stringResource(R.string.settings_item_one_title),
                description = stringResource(R.string.settings_item_one_body),
            ),
            PlannedFeatureItem(
                iconRes = R.drawable.ic_mic,
                title = stringResource(R.string.settings_item_two_title),
                description = stringResource(R.string.settings_item_two_body),
            ),
            PlannedFeatureItem(
                iconRes = R.drawable.ic_schedule,
                title = stringResource(R.string.settings_item_three_title),
                description = stringResource(R.string.settings_item_three_body),
            ),
        ),
        modifier = modifier,
    )
}

@Preview(showBackground = true, showSystemUi = true, name = "Settings - Light")
@Composable
private fun SettingsScreenLightPreview() {
    CalloraTheme(darkTheme = false) {
        SettingsScreen()
    }
}

@Preview(showBackground = true, showSystemUi = true, name = "Settings - Dark")
@Composable
private fun SettingsScreenDarkPreview() {
    CalloraTheme(darkTheme = true) {
        SettingsScreen()
    }
}
