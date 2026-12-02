package com.example.uniride.presentation.common

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.uniride.R
import com.example.uniride.presentation.theme.Dimens
import com.example.uniride.presentation.theme.UniRideTheme

/**
 * Top bar of the inner screens, as in B3 of the guide: the back button (a white circle of 44 dp
 * with a border) on the left, the title centered in Title/M and, on the right, the [actions] or
 * a space of the same width so the title stays centered.
 *
 * @param navigationIconRes icon of the left button: the arrow, or the X of A9 (a flow that is closed)
 * @param windowInsets `WindowInsets(0)` inside the shell of the bottom bar, which already leaves
 * the space of the status bar
 */
@Composable
fun UniRideTopBar(
    title: String,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    @DrawableRes navigationIconRes: Int = R.drawable.ic_arrow_back,
    navigationDescription: String = stringResource(R.string.common_back),
    actions: @Composable RowScope.() -> Unit = {},
    windowInsets: WindowInsets = WindowInsets.statusBars,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(windowInsets)
            .heightIn(min = 64.dp)
            .padding(horizontal = Dimens.ScreenPadding, vertical = Dimens.SpaceS),
    ) {
        Box(modifier = Modifier.widthIn(min = Dimens.MinTouchTarget)) {
            if (onBack != null) {
                CircleIconButton(
                    iconRes = navigationIconRes,
                    contentDescription = navigationDescription,
                    onClick = onBack,
                )
            }
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = Dimens.SpaceS)
                .semantics { heading() },
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.widthIn(min = Dimens.MinTouchTarget),
        ) {
            actions()
        }
    }
}

/**
 * Round button of the top bars (back, bell): a white circle of 44 dp with a border. The touch
 * target is 48 dp. Without [onClick] it is only drawn, but it still has its [contentDescription]
 * (the bell, while the inbox is out of scope).
 */
@Composable
fun CircleIconButton(
    @DrawableRes iconRes: Int,
    contentDescription: String,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
) {
    val border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    val icon: @Composable () -> Unit = {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(Dimens.TopBarIconButton)) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = contentDescription,
                modifier = Modifier.size(20.dp),
            )
        }
    }
    if (onClick != null) {
        Surface(
            onClick = onClick,
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            contentColor = MaterialTheme.colorScheme.onSurface,
            border = border,
            modifier = modifier,
            content = icon,
        )
    } else {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            contentColor = MaterialTheme.colorScheme.onSurface,
            border = border,
            modifier = modifier,
            content = icon,
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun UniRideTopBarPreview() {
    UniRideTheme { UniRideTopBar(title = "Detalle del viaje", onBack = {}, windowInsets = WindowInsets(0)) }
}
