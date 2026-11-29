package com.example.uniride.presentation.feed.components

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import com.example.uniride.R
import com.example.uniride.domain.model.Campus
import com.example.uniride.domain.model.CampusCode
import com.example.uniride.domain.model.Direction
import com.example.uniride.domain.model.Shift
import com.example.uniride.domain.model.TripFilters
import com.example.uniride.presentation.common.FilterDropdownChip
import com.example.uniride.presentation.common.FiltersButton
import com.example.uniride.presentation.common.SegmentedControl
import com.example.uniride.presentation.common.SpanishArgentina
import com.example.uniride.presentation.common.dateLabel
import com.example.uniride.presentation.common.labelRes
import com.example.uniride.presentation.theme.Dimens
import com.example.uniride.presentation.theme.UniRideTheme
import java.time.LocalDate

/**
 * Filters of B1 (RF03) as in the guide: the direction as a two-option pill ("Vuelta a casa" /
 * "Ida a la sede", always one chosen) and a row with the sliders button (opens B2, [onOpenSheet])
 * and chips for campus, shift and date, each with a menu that starts with "any". Every change
 * goes out at once ([onChange]): the list reacts without a "Buscar" button.
 */
@Composable
fun FeedFilters(
    filters: TripFilters,
    campuses: List<Campus>,
    dateOptions: List<LocalDate>,
    today: LocalDate,
    onChange: (TripFilters) -> Unit,
    onOpenSheet: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(Dimens.SpaceM)) {
        DirectionToggle(
            selected = filters.direction ?: Direction.VUELTA,
            onSelect = { onChange(filters.copy(direction = it)) },
            modifier = Modifier.padding(horizontal = Dimens.ScreenPadding),
        )
        FilterChipsRow(filters, campuses, dateOptions, today, onChange, onOpenSheet)
    }
}

@Composable
private fun DirectionToggle(
    selected: Direction,
    onSelect: (Direction) -> Unit,
    modifier: Modifier = Modifier,
) {
    SegmentedControl(
        options = listOf(Direction.VUELTA, Direction.IDA),
        selected = selected,
        onSelect = onSelect,
        optionLabel = { direction ->
            stringResource(if (direction == Direction.VUELTA) R.string.feed_direction_vuelta else R.string.feed_direction_ida)
        },
        description = stringResource(R.string.feed_direction_description),
        modifier = modifier,
    )
}

@Composable
private fun FilterChipsRow(
    filters: TripFilters,
    campuses: List<Campus>,
    dateOptions: List<LocalDate>,
    today: LocalDate,
    onChange: (TripFilters) -> Unit,
    onOpenSheet: () -> Unit,
) {
    val campusNames = campuses.associate { it.code to it.name }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = Dimens.ScreenPadding),
        horizontalArrangement = Arrangement.spacedBy(Dimens.SpaceS),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FiltersButton(contentDescription = stringResource(R.string.feed_filters_open), onClick = onOpenSheet)
        DropdownChip(
            label = filters.campus?.let { campusNames[it] ?: it.value }
                ?: stringResource(R.string.feed_filter_campus),
            selected = filters.campus != null,
            anyLabel = stringResource(R.string.feed_filter_any_campus),
            options = campuses.map { it.code },
            optionLabel = { code: CampusCode -> campusNames[code] ?: code.value },
            onSelected = { onChange(filters.copy(campus = it)) },
        )
        DropdownChip(
            label = filters.shift?.let {
                stringResource(R.string.feed_filter_shift_selected, stringResource(it.labelRes).lowercase(SpanishArgentina))
            } ?: stringResource(R.string.feed_filter_shift),
            selected = filters.shift != null,
            anyLabel = stringResource(R.string.feed_filter_any_shift),
            options = Shift.entries,
            optionLabel = { stringResource(it.labelRes) },
            onSelected = { onChange(filters.copy(shift = it)) },
        )
        DropdownChip(
            label = filters.date?.let { dateLabel(it, today) } ?: stringResource(R.string.feed_filter_date),
            selected = filters.date != null,
            anyLabel = stringResource(R.string.feed_filter_any_date),
            options = dateOptions,
            optionLabel = { dateLabel(it, today) },
            onSelected = { onChange(filters.copy(date = it)) },
        )
    }
}

/** Chip that opens a menu: the first option ([anyLabel]) clears the filter. */
@Composable
private fun <T> DropdownChip(
    label: String,
    selected: Boolean,
    anyLabel: String,
    options: List<T>,
    optionLabel: @Composable (T) -> String,
    onSelected: (T?) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        FilterDropdownChip(
            label = label,
            selected = selected,
            expanded = expanded,
            onClick = { expanded = true },
            selectedDescription = stringResource(R.string.feed_filter_active),
        )
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(
                text = { Text(anyLabel) },
                onClick = {
                    onSelected(null)
                    expanded = false
                },
            )
            options.forEach { option ->
                DropdownMenuItem(
                    text = { Text(optionLabel(option)) },
                    onClick = {
                        onSelected(option)
                        expanded = false
                    },
                )
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun FeedFiltersPreview() {
    UniRideTheme {
        FeedFilters(
            filters = TripFilters(campus = CampusCode("MONSERRAT"), direction = Direction.VUELTA, shift = Shift.NOCHE),
            campuses = listOf(Campus(CampusCode("MONSERRAT"), "Sede Monserrat", emptyList())),
            dateOptions = listOf(LocalDate.now()),
            today = LocalDate.now(),
            onChange = {},
            onOpenSheet = {},
        )
    }
}
