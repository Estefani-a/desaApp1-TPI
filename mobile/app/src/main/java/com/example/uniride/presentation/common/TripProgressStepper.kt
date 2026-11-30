package com.example.uniride.presentation.common

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.uniride.R
import com.example.uniride.presentation.theme.Dimens
import com.example.uniride.presentation.theme.UniRideTheme

/** Stages of a trip for the passenger, in order (B4, B5, B6). */
enum class TripProgressStep(@param:StringRes val labelRes: Int) {
    REQUESTED(R.string.progress_requested),
    CONFIRMED(R.string.progress_confirmed),
    IN_TRIP(R.string.progress_in_trip),
    FINISHED(R.string.progress_finished),
}

/**
 * Stepper of the status cards (B4, B5) and of "Mi viaje" (B6): a bar per stage, filled in violet
 * up to [current], and the stage names under it, the current one in bold. TalkBack reads one
 * sentence ("Etapa 2 de 4: Confirmado") instead of the four labels.
 */
@Composable
fun TripProgressStepper(current: TripProgressStep, modifier: Modifier = Modifier) {
    val steps = TripProgressStep.entries
    val description = stringResource(
        R.string.progress_description,
        current.ordinal + 1,
        steps.size,
        stringResource(current.labelRes),
    )
    Column(
        modifier = modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) { contentDescription = description },
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(Dimens.SpaceXs), modifier = Modifier.fillMaxWidth()) {
            steps.forEach { step ->
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(4.dp)
                        .background(
                            color = if (step.ordinal <= current.ordinal) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.outlineVariant
                            },
                            shape = RoundedCornerShape(2.dp),
                        ),
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(Dimens.SpaceXs), modifier = Modifier.fillMaxWidth().clearAndSetSemantics {}) {
            steps.forEach { step ->
                val isCurrent = step == current
                Text(
                    text = stringResource(step.labelRes),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal,
                    color = if (step.ordinal <= current.ordinal) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    maxLines = 1,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun TripProgressStepperPreview() {
    UniRideTheme {
        Column(Modifier.padding(Dimens.SpaceL), verticalArrangement = Arrangement.spacedBy(Dimens.SpaceL)) {
            TripProgressStep.entries.forEach { TripProgressStepper(it) }
        }
    }
}
