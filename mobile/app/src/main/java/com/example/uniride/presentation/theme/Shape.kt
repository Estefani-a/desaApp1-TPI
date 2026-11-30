package com.example.uniride.presentation.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

/**
 * Corners of the guide: small labels `small`, cards `medium`, dialogs and sheets `large`. Buttons
 * and fields have their own corners ([ButtonShape], [FieldShape]); chips and selectors are pills
 * ([PillShape]).
 */
val Shapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

/** Primary and secondary buttons of the guide: a rectangle with soft corners, not a pill. */
val ButtonShape: Shape = RoundedCornerShape(14.dp)

/** Text fields and the segmented control of the guide. */
val FieldShape: Shape = RoundedCornerShape(12.dp)

/** Chips, status badges and the mode selector. */
val PillShape: Shape = RoundedCornerShape(percent = 50)
