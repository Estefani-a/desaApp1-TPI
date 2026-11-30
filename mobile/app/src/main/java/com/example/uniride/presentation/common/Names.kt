package com.example.uniride.presentation.common

/**
 * First name of "Nicolás Benítez" or of "Martina G.", for greetings and dialogs; `null` if there
 * is no name. The only place that cuts a name: the screens do not repeat it.
 */
fun firstNameOf(fullName: String?): String? = fullName?.trim()?.substringBefore(' ')?.takeIf { it.isNotEmpty() }
