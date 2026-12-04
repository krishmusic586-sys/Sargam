package com.sargam.player.domain.util

import com.sargam.player.R

enum class TimeOfDayGreeting(val stringResId: Int, val namedStringResId: Int) {
    MORNING(R.string.greeting_morning, R.string.greeting_morning_named),
    AFTERNOON(R.string.greeting_afternoon, R.string.greeting_afternoon_named),
    EVENING(R.string.greeting_evening, R.string.greeting_evening_named),
    NIGHT(R.string.greeting_night, R.string.greeting_night_named)
}

object HomeGreetingUtil {
    fun getGreetingForHour(hourOfDay: Int): TimeOfDayGreeting {
        return when (hourOfDay) {
            in 5..11 -> TimeOfDayGreeting.MORNING
            in 12..16 -> TimeOfDayGreeting.AFTERNOON
            in 17..21 -> TimeOfDayGreeting.EVENING
            else -> TimeOfDayGreeting.NIGHT // 22..23 and 0..4
        }
    }
}
