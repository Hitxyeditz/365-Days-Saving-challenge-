package com.example.util

object ChallengeConstants {
    const val TOTAL_DAYS = 365
    const val MIN_AMOUNT = 1
    const val MAX_AMOUNT = 365

    // Sum of 1 + 2 + ... + 365 = 365 * 366 / 2 = 66,795
    const val TOTAL_TARGET_AMOUNT = (TOTAL_DAYS * (TOTAL_DAYS + 1)) / 2

    const val NOTIFICATION_CHANNEL_ID = "daily_saving_reminder"
    const val REMINDER_NOTIFICATION_ID = 36501
    const val TEST_NOTIFICATION_ID = 36502
    const val REMINDER_REQUEST_CODE = 36510

    const val DEFAULT_REMINDER_HOUR = 20
    const val DEFAULT_REMINDER_MINUTE = 0

    const val RESET_CONFIRM_WORD = "RESET"
}
