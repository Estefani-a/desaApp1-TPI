package com.example.uniride.presentation.common

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.uniride.R
import com.example.uniride.presentation.theme.UniRideTheme

/**
 * Logo/Horizontal of the guide (Figma 3093:3791): the isotipo and the name of the app in
 * Brand/Wordmark. The isotipo is the vector `logo_isotipo` and the name is text with the font of
 * the app, so it scales with the system font size.
 *
 * @param wordmarkColor white over the ink header of the login, ink over a light background
 */
@Composable
fun UniRideLogo(
    modifier: Modifier = Modifier,
    wordmarkColor: Color = MaterialTheme.colorScheme.onBackground,
) {
    Row(
        modifier = modifier.semantics(mergeDescendants = true) { heading() },
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // The name next to it says it all: the isotipo is decorative
        Image(
            painter = painterResource(R.drawable.logo_isotipo),
            contentDescription = null,
            modifier = Modifier.size(40.dp),
        )
        Text(
            text = stringResource(R.string.app_name),
            style = MaterialTheme.typography.headlineMedium,
            color = wordmarkColor,
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun UniRideLogoPreview() {
    UniRideTheme {
        UniRideLogo()
    }
}
