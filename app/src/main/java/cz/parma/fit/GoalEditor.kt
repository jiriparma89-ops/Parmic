package cz.parma.fit

internal fun MainActivity.editDailyGoal(
    @Suppress("UNUSED_PARAMETER") settings: android.content.SharedPreferences,
    refresh: () -> Unit
) = editProfile(refresh)
