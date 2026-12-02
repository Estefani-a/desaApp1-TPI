package com.example.uniride.presentation.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.uniride.presentation.common.InitialsAvatar
import com.example.uniride.presentation.theme.PillShape
import com.example.uniride.presentation.theme.UniRideTheme

/**
 * Bottom bar of the guide (BottomNav): Inicio · Mis viajes · Perfil, the same in both modes. The
 * active tab has a light violet pill behind the icon and its label in bold. Perfil shows the
 * initials of the user, filled in violet while it is active. Stateless: the shell decides the
 * selected tab.
 *
 * @param userName full name of the user, for the initials; `null` while the profile loads
 */
@Composable
fun UniRideBottomBar(
    selected: TopLevelDestination?,
    userName: String?,
    onTabClick: (TopLevelDestination) -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(modifier = modifier, color = MaterialTheme.colorScheme.surfaceContainerLowest) {
        Column(modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 64.dp)
                    .selectableGroup(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TopLevelDestination.entries.forEach { destination ->
                    BottomBarItem(
                        destination = destination,
                        isSelected = destination == selected,
                        userName = userName,
                        onClick = { onTabClick(destination) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun BottomBarItem(
    destination: TopLevelDestination,
    isSelected: Boolean,
    userName: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
        modifier = modifier
            .heightIn(min = 64.dp)
            .selectable(selected = isSelected, role = Role.Tab, onClick = onClick)
            .padding(vertical = 6.dp),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .width(56.dp)
                .height(32.dp)
                .clip(PillShape)
                .background(if (isSelected) colors.primaryContainer else colors.surfaceContainerLowest),
        ) {
            // The label names the tab: the icon and the initials are decorative
            val iconRes = destination.iconRes
            if (iconRes != null) {
                Icon(
                    painter = painterResource(iconRes),
                    contentDescription = null,
                    tint = if (isSelected) colors.primary else colors.onSurfaceVariant,
                    modifier = Modifier.size(22.dp),
                )
            } else {
                InitialsAvatar(displayName = userName.orEmpty(), size = 26.dp, filled = isSelected)
            }
        }
        Text(
            text = stringResource(destination.labelRes),
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
            ),
            color = if (isSelected) colors.onSurface else colors.onSurfaceVariant,
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun UniRideBottomBarHomePreview() {
    UniRideTheme {
        UniRideBottomBar(selected = TopLevelDestination.HOME, userName = "Nicolás Benitez", onTabClick = {})
    }
}

@Preview(showBackground = true)
@Composable
private fun UniRideBottomBarProfilePreview() {
    UniRideTheme {
        UniRideBottomBar(selected = TopLevelDestination.PROFILE, userName = "Nicolás Benitez", onTabClick = {})
    }
}
