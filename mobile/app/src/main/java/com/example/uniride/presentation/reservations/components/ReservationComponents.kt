package com.example.uniride.presentation.reservations.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import com.example.uniride.domain.model.ReservationStatus
import com.example.uniride.presentation.common.PendingSyncChip
import com.example.uniride.presentation.common.StatusChip
import com.example.uniride.presentation.common.labelRes
import com.example.uniride.presentation.common.tone
import com.example.uniride.presentation.theme.Dimens
import com.example.uniride.presentation.theme.UniRideTheme

/** A label and its value, one under the other ("Salida" / "Hoy a las 22:15"). */
@Composable
fun DetailRow(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier.fillMaxWidth().semantics(mergeDescendants = true) {}) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(text = value, style = MaterialTheme.typography.bodyLarge)
    }
}

/** Status of a reservation, and "Pendiente de sincronizar" while it was not sent (12.1). */
@Composable
fun ReservationStatusRow(status: ReservationStatus, isPendingSync: Boolean, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(Dimens.SpaceS),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        StatusChip(text = stringResource(status.labelRes), tone = status.tone)
        if (isPendingSync) {
            PendingSyncChip()
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun ReservationComponentsPreview() {
    UniRideTheme {
        Column(Modifier.padding(Dimens.SpaceL), verticalArrangement = Arrangement.spacedBy(Dimens.SpaceM)) {
            ReservationStatusRow(ReservationStatus.ACEPTADA, isPendingSync = true)
            DetailRow(label = "Salida", value = "Hoy a las 22:15")
        }
    }
}
