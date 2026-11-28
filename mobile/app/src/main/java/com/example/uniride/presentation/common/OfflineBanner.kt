package com.example.uniride.presentation.common

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.uniride.R
import com.example.uniride.presentation.theme.Dimens
import com.example.uniride.presentation.theme.UniRideTheme
import com.example.uniride.presentation.theme.extendedColors
import java.time.LocalTime

/**
 * "Sin conexión" strip of every screen (12.1), as in B1c: full width under the top bar, amber,
 * with the icon and one sentence. It goes on top of the content, which keeps showing the data
 * saved in Room. [lastUpdatedAt] is the time of the last successful refresh, or `null` if it is
 * not known. [message] replaces the sentence when a screen has its own (B6a).
 */
@Composable
fun OfflineBanner(
    lastUpdatedAt: LocalTime?,
    modifier: Modifier = Modifier,
    message: String? = null,
) {
    val title = stringResource(R.string.common_offline_title)
    val text = if (message != null) {
        message
    } else if (lastUpdatedAt != null) {
        stringResource(R.string.common_offline_message_updated_at, formatTime(lastUpdatedAt))
    } else {
        stringResource(R.string.common_offline_message)
    }
    Surface(
        color = MaterialTheme.extendedColors.warningContainer,
        contentColor = MaterialTheme.extendedColors.onWarningContainer,
        modifier = modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
    ) {
        Row(
            modifier = Modifier.padding(horizontal = Dimens.ScreenPadding, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // The text says the same: the icon is decorative
            Icon(
                painter = painterResource(R.drawable.ic_cloud_off),
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = buildAnnotatedString {
                    withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(title) }
                    append(". ")
                    append(text)
                },
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun OfflineBannerPreview() {
    UniRideTheme { OfflineBanner(lastUpdatedAt = LocalTime.of(21, 40)) }
}

@Preview(showBackground = true)
@Composable
private fun OfflineBannerWithoutTimePreview() {
    UniRideTheme { OfflineBanner(lastUpdatedAt = null) }
}
