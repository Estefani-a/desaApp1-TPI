package com.example.uniride.presentation.publish.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.uniride.R
import com.example.uniride.domain.model.Campus
import com.example.uniride.domain.model.Direction
import com.example.uniride.domain.validation.TripDraftRule
import com.example.uniride.presentation.common.BusinessZone
import com.example.uniride.presentation.common.FieldFrame
import com.example.uniride.presentation.common.FieldLabel
import com.example.uniride.presentation.common.FieldSupportingLine
import com.example.uniride.presentation.common.LabeledTextField
import com.example.uniride.presentation.common.QuantityStepper
import com.example.uniride.presentation.common.SegmentedControl
import com.example.uniride.presentation.common.SelectorField
import com.example.uniride.presentation.common.dateLabel
import com.example.uniride.presentation.common.formatTime
import com.example.uniride.presentation.publish.PublishField
import com.example.uniride.presentation.publish.PublishTripAction
import com.example.uniride.presentation.publish.PublishTripUiState
import com.example.uniride.presentation.theme.Dimens
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset

/** A campus together with one of its meeting points: the single option of "Sede y salida". */
private data class CampusPoint(val campus: Campus, val meetingPoint: String)

/**
 * The fields of C2 as in the Figma, in the order the driver thinks about the trip. It is only
 * drawing: what is valid and what is shown as an error comes in [state]. While
 * [PublishTripUiState.isSubmitting] the fields are locked. When the screen asks for it
 * ([PublishTripUiState.scrollToErrorRequest]), the first field with an error comes into view.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PublishTripForm(
    state: PublishTripUiState,
    campuses: List<Campus>,
    onAction: (PublishTripAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    val form = state.form
    val enabled = !state.isSubmitting
    val requesters = remember { PublishField.entries.associateWith { BringIntoViewRequester() } }

    LaunchedEffect(state.scrollToErrorRequest) {
        if (state.scrollToErrorRequest > 0) {
            // Same order as on screen; the campus and the meeting point are one selector
            val first = FIELD_ORDER.firstOrNull {
                it in state.errors || (it == PublishField.CAMPUS && PublishField.MEETING_POINT in state.errors)
            }
            first?.let { requesters.getValue(it).bringIntoView() }
        }
    }

    @Composable
    fun errorOf(field: PublishField): String? = state.errors[field]?.let { stringResource(it) }

    val campusPoints = campuses.flatMap { campus -> campus.meetingPoints.map { CampusPoint(campus, it) } }
    val selectedPoint = campusPoints.firstOrNull { it.campus.code == form.campus && it.meetingPoint == form.meetingPoint }
    // On the way to campus the campus is the destination and the neighborhood the origin.
    val toCampus = form.direction == Direction.IDA

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(Dimens.SpaceL)) {
        Column {
            FieldLabel(stringResource(R.string.publish_direction))
            SegmentedControl(
                options = listOf(Direction.VUELTA, Direction.IDA),
                selected = form.direction,
                onSelect = { onAction(PublishTripAction.SelectDirection(it)) },
                optionLabel = { direction ->
                    stringResource(
                        if (direction == Direction.IDA) R.string.publish_direction_ida else R.string.publish_direction_vuelta,
                    )
                },
                description = stringResource(R.string.publish_direction),
            )
        }

        SelectorField(
            label = stringResource(if (toCampus) R.string.publish_campus_ida else R.string.publish_campus),
            options = campusPoints,
            selected = selectedPoint,
            onSelected = { option ->
                option?.let {
                    onAction(PublishTripAction.SelectCampus(it.campus.code))
                    onAction(PublishTripAction.SelectMeetingPoint(it.meetingPoint))
                }
            },
            optionLabel = { stringResource(R.string.publish_campus_option, it.campus.name, it.meetingPoint) },
            placeholder = stringResource(
                if (toCampus) R.string.publish_campus_placeholder_ida else R.string.publish_campus_placeholder,
            ),
            error = errorOf(PublishField.CAMPUS) ?: errorOf(PublishField.MEETING_POINT),
            enabled = enabled,
            leadingIconRes = R.drawable.ic_map_pin,
            modifier = Modifier.bringIntoViewRequester(requesters.getValue(PublishField.CAMPUS)),
        )

        LabeledTextField(
            value = form.neighborhood,
            onValueChange = { onAction(PublishTripAction.ChangeNeighborhood(it)) },
            label = stringResource(if (toCampus) R.string.publish_neighborhood_ida else R.string.publish_neighborhood),
            placeholder = stringResource(R.string.publish_neighborhood_placeholder),
            error = errorOf(PublishField.NEIGHBORHOOD),
            enabled = enabled,
            modifier = Modifier
                .bringIntoViewRequester(requesters.getValue(PublishField.NEIGHBORHOOD))
                .onFieldLeft { onAction(PublishTripAction.FieldLeft(PublishField.NEIGHBORHOOD)) },
        )

        LabeledTextField(
            value = form.reference,
            onValueChange = { onAction(PublishTripAction.ChangeReference(it)) },
            label = stringResource(if (toCampus) R.string.publish_reference_ida else R.string.publish_reference),
            placeholder = stringResource(R.string.publish_reference_placeholder),
            enabled = enabled,
        )

        DepartureFields(
            date = form.departureDate,
            today = state.today,
            time = form.departureTime,
            error = errorOf(PublishField.DEPARTURE),
            enabled = enabled,
            onDateChange = { onAction(PublishTripAction.ChangeDepartureDate(it)) },
            onTimeChange = { onAction(PublishTripAction.ChangeDepartureTime(it)) },
            onLeft = { onAction(PublishTripAction.FieldLeft(PublishField.DEPARTURE)) },
            modifier = Modifier.bringIntoViewRequester(requesters.getValue(PublishField.DEPARTURE)),
        )

        Row(horizontalArrangement = Arrangement.spacedBy(Dimens.SpaceM), verticalAlignment = Alignment.Top) {
            ArrivalField(
                time = form.arrivalTime,
                error = errorOf(PublishField.ARRIVAL),
                enabled = enabled,
                onChange = { onAction(PublishTripAction.ChangeArrivalTime(it)) },
                onLeft = { onAction(PublishTripAction.FieldLeft(PublishField.ARRIVAL)) },
                modifier = Modifier
                    .weight(1f)
                    .bringIntoViewRequester(requesters.getValue(PublishField.ARRIVAL)),
            )
            QuantityStepper(
                label = stringResource(R.string.publish_seats),
                value = form.seats,
                min = TripDraftRule.MIN_SEATS,
                max = TripDraftRule.MAX_SEATS,
                onValueChange = { onAction(PublishTripAction.ChangeSeats(it)) },
                decreaseDescription = stringResource(R.string.publish_seats_decrease),
                increaseDescription = stringResource(R.string.publish_seats_increase),
                enabled = enabled,
                error = errorOf(PublishField.SEATS),
                modifier = Modifier
                    .weight(1f)
                    .bringIntoViewRequester(requesters.getValue(PublishField.SEATS)),
            )
        }

        LabeledTextField(
            value = form.contribution,
            onValueChange = { onAction(PublishTripAction.ChangeContribution(it)) },
            label = stringResource(R.string.publish_contribution),
            placeholder = stringResource(R.string.publish_contribution_placeholder),
            error = errorOf(PublishField.CONTRIBUTION),
            enabled = enabled,
            leadingIconRes = R.drawable.ic_wallet,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            visualTransformation = MoneyTransformation,
            modifier = Modifier
                .bringIntoViewRequester(requesters.getValue(PublishField.CONTRIBUTION))
                .onFieldLeft { onAction(PublishTripAction.FieldLeft(PublishField.CONTRIBUTION)) },
        )
    }
}

private val FIELD_ORDER = listOf(
    PublishField.CAMPUS,
    PublishField.NEIGHBORHOOD,
    PublishField.DEPARTURE,
    PublishField.ARRIVAL,
    PublishField.SEATS,
    PublishField.CONTRIBUTION,
)

/** Calls [onLeft] when a field that had the focus loses it: the moment its error is shown. */
@Composable
private fun Modifier.onFieldLeft(onLeft: () -> Unit): Modifier {
    var hadFocus by remember { mutableStateOf(false) }
    return onFocusChanged { focus ->
        if (hadFocus && !focus.isFocused) onLeft()
        hadFocus = focus.isFocused
    }
}

/** Shows the digits as "$ 2.600" (dots every three digits); the text that is kept is only digits. */
private object MoneyTransformation : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val digits = text.text
        if (digits.isEmpty()) return TransformedText(text, OffsetMapping.Identity)
        val shown = StringBuilder("$ ")
        // offsets[i] is where the cursor goes in the shown text when it is after i digits
        val offsets = IntArray(digits.length + 1)
        offsets[0] = shown.length
        digits.forEachIndexed { index, digit ->
            if (index > 0 && (digits.length - index) % 3 == 0) shown.append('.')
            shown.append(digit)
            offsets[index + 1] = shown.length
        }
        val mapping = object : OffsetMapping {
            override fun originalToTransformed(offset: Int): Int = offsets[offset.coerceIn(0, digits.length)]

            override fun transformedToOriginal(offset: Int): Int =
                offsets.indexOfLast { it <= offset }.coerceAtLeast(0)
        }
        return TransformedText(AnnotatedString(shown.toString()), mapping)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DepartureFields(
    date: LocalDate?,
    today: LocalDate,
    time: LocalTime?,
    error: String?,
    enabled: Boolean,
    onDateChange: (LocalDate) -> Unit,
    onTimeChange: (LocalTime) -> Unit,
    onLeft: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }

    Column(modifier = modifier) {
        Row(horizontalArrangement = Arrangement.spacedBy(Dimens.SpaceM)) {
            PickerField(
                value = date?.let { dateLabel(it, today) }.orEmpty(),
                label = stringResource(R.string.publish_departure_date),
                placeholder = stringResource(R.string.publish_date_placeholder),
                iconRes = R.drawable.ic_calendar,
                onClick = { showDatePicker = true },
                // The date is wrong only when missing; a past departure is the time's
                isError = error != null && date == null,
                enabled = enabled,
                modifier = Modifier.weight(1f),
            )
            PickerField(
                value = time?.let(::formatTime).orEmpty(),
                label = stringResource(R.string.publish_departure_time),
                placeholder = stringResource(R.string.publish_time_placeholder),
                iconRes = R.drawable.ic_schedule,
                onClick = { showTimePicker = true },
                isError = error != null && (time == null || date != null),
                enabled = enabled,
                modifier = Modifier.weight(1f),
            )
        }
        FieldSupportingLine(error = error, validMessage = null, supportingText = null)
    }

    if (showDatePicker) {
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = (date ?: today).toUtcMillis(),
            selectableDates = object : SelectableDates {
                // Days are compared in UTC, the zone the picker works in
                override fun isSelectableDate(utcTimeMillis: Long): Boolean =
                    !Instant.ofEpochMilli(utcTimeMillis).atZone(ZoneOffset.UTC).toLocalDate().isBefore(today)
            },
        )
        DatePickerDialog(
            onDismissRequest = {
                showDatePicker = false
                onLeft()
            },
            confirmButton = {
                TextButton(onClick = {
                    pickerState.selectedDateMillis?.let { onDateChange(it.toUtcDate()) }
                    showDatePicker = false
                    onLeft()
                }) { Text(stringResource(R.string.publish_picker_confirm)) }
            },
            dismissButton = {
                TextButton(onClick = {
                    showDatePicker = false
                    onLeft()
                }) { Text(stringResource(R.string.publish_picker_dismiss)) }
            },
        ) {
            DatePicker(state = pickerState)
        }
    }

    if (showTimePicker) {
        TimePickerDialog(
            initial = time ?: DEFAULT_PICKER_TIME,
            onConfirm = {
                onTimeChange(it)
                showTimePicker = false
                onLeft()
            },
            onDismiss = {
                showTimePicker = false
                onLeft()
            },
        )
    }
}

/** "Llegada estimada" (optional): a time picker; once it has a value, a button clears it. */
@Composable
private fun ArrivalField(
    time: LocalTime?,
    error: String?,
    enabled: Boolean,
    onChange: (LocalTime?) -> Unit,
    onLeft: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var showPicker by remember { mutableStateOf(false) }

    Column(modifier = modifier) {
        PickerField(
            value = time?.let(::formatTime).orEmpty(),
            label = stringResource(R.string.publish_arrival_time),
            placeholder = stringResource(R.string.publish_arrival_placeholder),
            iconRes = R.drawable.ic_schedule,
            onClick = { showPicker = true },
            enabled = enabled,
            isError = error != null,
            clearDescription = if (time != null) stringResource(R.string.publish_arrival_clear) else null,
            onClear = { onChange(null) },
        )
        FieldSupportingLine(error = error, validMessage = null, supportingText = null)
    }

    if (showPicker) {
        TimePickerDialog(
            initial = time ?: DEFAULT_PICKER_TIME,
            onConfirm = {
                onChange(it)
                showPicker = false
                onLeft()
            },
            onDismiss = {
                showPicker = false
                onLeft()
            },
        )
    }
}

/**
 * Field that opens a picker when touched: label above, the value (or the [placeholder]) and the
 * [iconRes] on the right. The whole field is a button for TalkBack. With [clearDescription] the
 * icon becomes a 48 dp button that calls [onClear].
 */
@Composable
private fun PickerField(
    value: String,
    label: String,
    placeholder: String,
    @DrawableRes iconRes: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isError: Boolean = false,
    enabled: Boolean = true,
    clearDescription: String? = null,
    onClear: () -> Unit = {},
) {
    Column(modifier = modifier) {
        FieldLabel(label)
        FieldFrame(
            isFocused = false,
            isError = isError,
            enabled = enabled,
            trailing = {
                if (clearDescription != null) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(Dimens.MinTouchTarget)
                            .clickable(
                                enabled = enabled,
                                role = Role.Button,
                                onClickLabel = clearDescription,
                                onClick = onClear,
                            ),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_close),
                            contentDescription = clearDescription,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                } else {
                    Icon(
                        painter = painterResource(iconRes),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .padding(end = Dimens.SpaceM)
                            .size(20.dp),
                    )
                }
            },
            modifier = Modifier.clickable(
                enabled = enabled,
                onClickLabel = label,
                role = Role.Button,
                onClick = onClick,
            ),
        ) {
            Text(
                text = value.ifEmpty { placeholder },
                style = MaterialTheme.typography.bodyLarge,
                color = when {
                    value.isEmpty() -> MaterialTheme.colorScheme.outline
                    enabled -> MaterialTheme.colorScheme.onSurface
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                },
                maxLines = 1,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimePickerDialog(
    initial: LocalTime,
    onConfirm: (LocalTime) -> Unit,
    onDismiss: () -> Unit,
) {
    val state = rememberTimePickerState(initialHour = initial.hour, initialMinute = initial.minute, is24Hour = true)
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = { onConfirm(LocalTime.of(state.hour, state.minute)) }) {
                Text(stringResource(R.string.publish_picker_confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.publish_picker_dismiss)) }
        },
        text = { TimePicker(state = state) },
    )
}

private val DEFAULT_PICKER_TIME: LocalTime = LocalTime.of(18, 0)

private fun LocalDate.toUtcMillis(): Long = atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

private fun Long.toUtcDate(): LocalDate = Instant.ofEpochMilli(this).atZone(ZoneOffset.UTC).toLocalDate()
