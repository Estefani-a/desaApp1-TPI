package com.example.uniride.presentation.feed.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import com.example.uniride.R
import com.example.uniride.domain.model.Campus
import com.example.uniride.domain.model.CampusCode
import com.example.uniride.domain.model.Shift
import com.example.uniride.domain.model.TripFilters
import com.example.uniride.presentation.common.PrimaryButton
import com.example.uniride.presentation.common.SelectorField
import com.example.uniride.presentation.common.dateLabel
import com.example.uniride.presentation.common.labelRes
import com.example.uniride.presentation.theme.Dimens
import com.example.uniride.presentation.theme.UniRideTheme
import java.time.LocalDate

/**
 * B2 Filtros, the bottom sheet of the sliders button: campus, shift (chips) and date, "Limpiar"
 * and "Ver N viajes". The filters apply as they change ([onChange]), so N is always the size of
 * the list behind the sheet and "Ver N viajes" only closes it.
 *
 * "Barrio de destino" of the mockup is not here: `GET /trips` (docs/API.md §5.1) has no such
 * filter, so the app does not offer it.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FeedFiltersSheet(
    filters: TripFilters,
    campuses: List<Campus>,
    dateOptions: List<LocalDate>,
    today: LocalDate,
    resultCount: Int,
    onChange: (TripFilters) -> Unit,
    onClear: () -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
    ) {
        FeedFiltersSheetContent(filters, campuses, dateOptions, today, resultCount, onChange, onClear, onDismiss)
    }
}

@Composable
private fun FeedFiltersSheetContent(
    filters: TripFilters,
    campuses: List<Campus>,
    dateOptions: List<LocalDate>,
    today: LocalDate,
    resultCount: Int,
    onChange: (TripFilters) -> Unit,
    onClear: () -> Unit,
    onDismiss: () -> Unit,
) {
    val campusNames = campuses.associate { it.code to it.name }
    Column(
        modifier = Modifier
            .verticalScroll(rememberScrollState())
            .padding(horizontal = Dimens.ScreenPadding)
            .padding(bottom = Dimens.SpaceXl),
        verticalArrangement = Arrangement.spacedBy(Dimens.SpaceL),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.filters_sheet_title),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.semantics { heading() },
            )
            TextButton(onClick = onClear, modifier = Modifier.heightIn(min = Dimens.MinTouchTarget)) {
                Text(stringResource(R.string.filters_sheet_clear))
            }
        }
        SelectorField(
            label = stringResource(R.string.filters_sheet_campus),
            options = campuses.map { it.code },
            selected = filters.campus,
            onSelected = { onChange(filters.copy(campus = it)) },
            optionLabel = { code: CampusCode -> campusNames[code] ?: code.value },
            anyLabel = stringResource(R.string.feed_filter_any_campus),
        )
        Column(verticalArrangement = Arrangement.spacedBy(Dimens.SpaceS)) {
            Text(
                text = stringResource(R.string.filters_sheet_shift),
                style = MaterialTheme.typography.labelLarge,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(Dimens.SpaceS)) {
                Shift.entries.forEach { shift ->
                    FilterChip(
                        selected = filters.shift == shift,
                        // Touching the chosen shift again means "any"
                        onClick = { onChange(filters.copy(shift = if (filters.shift == shift) null else shift)) },
                        label = { Text(stringResource(shift.labelRes)) },
                    )
                }
            }
        }
        SelectorField(
            label = stringResource(R.string.filters_sheet_date),
            options = dateOptions,
            selected = filters.date,
            onSelected = { onChange(filters.copy(date = it)) },
            optionLabel = { dateLabel(it, today) },
            anyLabel = stringResource(R.string.feed_filter_any_date),
        )
        PrimaryButton(
            text = pluralStringResource(R.plurals.filters_sheet_show, resultCount, resultCount),
            onClick = onDismiss,
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun FeedFiltersSheetContentPreview() {
    UniRideTheme {
        FeedFiltersSheetContent(
            filters = TripFilters(campus = CampusCode("MONSERRAT"), shift = Shift.NOCHE),
            campuses = listOf(Campus(CampusCode("MONSERRAT"), "Sede Monserrat", emptyList())),
            dateOptions = listOf(LocalDate.now()),
            today = LocalDate.now(),
            resultCount = 3,
            onChange = {},
            onClear = {},
            onDismiss = {},
        )
    }
}
