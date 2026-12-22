package com.callora.app.ui.history

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import com.callora.app.R
import com.callora.app.ui.components.CalloraPlaceholderScreen
import com.callora.app.ui.components.PlannedFeatureItem
import com.callora.app.ui.theme.CalloraTheme

/**
 * Placeholder screen for the Call History tab.
 * Real call history tracking will be added in a future milestone.
 */
@Composable
fun HistoryScreen(modifier: Modifier = Modifier) {
    CalloraPlaceholderScreen(
        iconRes = R.drawable.ic_history,
        iconContentDescription = stringResource(R.string.cd_history_placeholder),
        title = stringResource(R.string.history_title),
        badgeText = stringResource(R.string.history_badge),
        description = stringResource(R.string.history_description),
        plannedItems = listOf(
            PlannedFeatureItem(
                iconRes = R.drawable.ic_callora_badge,
                title = stringResource(R.string.history_item_one_title),
                description = stringResource(R.string.history_item_one_body),
            ),
            PlannedFeatureItem(
                iconRes = R.drawable.ic_mic,
                title = stringResource(R.string.history_item_two_title),
                description = stringResource(R.string.history_item_two_body),
            ),
        ),
        modifier = modifier,
    )
}

@Preview(showBackground = true, showSystemUi = true, name = "History - Light")
@Composable
private fun HistoryScreenLightPreview() {
    CalloraTheme(darkTheme = false) {
        HistoryScreen()
    }
}

@Preview(showBackground = true, showSystemUi = true, name = "History - Dark")
@Composable
private fun HistoryScreenDarkPreview() {
    CalloraTheme(darkTheme = true) {
        HistoryScreen()
    }
}
