package app.reelmonster

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.LocalDate

enum class Stage(val title: String, val color: Int, val line: String) {
    BABY("Happy baby monster", 0xFFAA83F6.toInt(), "Feed me another reel!"),
    HUNGRY("Hungry monster", 0xFFE78CBF.toInt(), "Your homework is getting jealous."),
    GROWING("Growing monster", 0xFF8F9CFB.toInt(), "Productivity has left the chat."),
    GIANT("Giant monster", 0xFFC187EF.toInt(), "Yum! Your evening tastes great."),
    OVERFED("Overfed monster", 0xFFFF9FA2.toInt(), "Even I think you should take a break.");

    companion object {
        fun forCount(count: Int) = when {
            count <= 10 -> BABY
            count <= 25 -> HUNGRY
            count <= 50 -> GROWING
            count <= 100 -> GIANT
            else -> OVERFED
        }

        fun milestone(count: Int): String? = when (count) {
            1, 11, 26, 51, 101 -> forCount(count).line
            75 -> "That was a snack? I thought it was dinner."
            120 -> "Burp! That was an entire hour’s worth of 30-second reels."
            else -> null
        }
    }
}

data class Preferences(
    val limit: Int = 40,
    val seconds: Int = 30,
    val messages: Boolean = true,
    val bubble: BubbleSize = BubbleSize.MEDIUM,
    val vibration: Boolean = true,
    val theme: ThemeMode = ThemeMode.SYSTEM
)

enum class BubbleSize(val label: String, val dp: Int) {
    SMALL("Small", 60), MEDIUM("Medium", 72), LARGE("Large", 86)
}

enum class ThemeMode(val label: String) {
    SYSTEM("System"), LIGHT("Light"), DARK("Dark")
}

data class Day(val date: LocalDate, val count: Int)

data class Snapshot(
    val date: LocalDate,
    val counts: Map<LocalDate, Int>,
    val preferences: Preferences
) {
    val today get() = counts[date] ?: 0
    val week get() = (6L downTo 0L).map {
        val day = date.minusDays(it)
        Day(day, counts[day] ?: 0)
    }
    val total get() = counts.values.sumOf(Int::toLong)
    val record get() = counts.values.maxOrNull() ?: 0
    val weeklyTotal get() = week.sumOf { it.count.toLong() }
    val mostActive get() = week.asReversed().maxByOrNull(Day::count)?.takeIf { it.count > 0 }
    fun estimate(count: Long) = count * preferences.seconds
}

fun duration(seconds: Long): String {
    val hours = seconds / 3600
    val minutes = seconds / 60 % 60
    val remainder = seconds % 60
    return when {
        hours > 0 -> if (minutes > 0) "${hours}h ${minutes}m" else "${hours}h"
        minutes > 0 -> if (remainder > 0) "${minutes}m ${remainder}s" else "${minutes}m"
        else -> "${remainder}s"
    }
}

class ReelStore private constructor(context: Context) {
    private val disk = context.getSharedPreferences("reelmonster", Context.MODE_PRIVATE)
    private val state = MutableStateFlow(read())
    val snapshots = state.asStateFlow()

    private fun read(): Snapshot {
        val counts = disk.all.mapNotNull { (key, value) ->
            if (!key.startsWith(DAY_PREFIX) || value !is Int) return@mapNotNull null
            runCatching { LocalDate.parse(key.removePrefix(DAY_PREFIX)) to value }.getOrNull()
        }.toMap()
        return Snapshot(LocalDate.now(), counts, Preferences(
            limit = disk.getInt("limit", 40),
            seconds = disk.getInt("seconds", 30),
            messages = disk.getBoolean("messages", true),
            bubble = enumValues<BubbleSize>().firstOrNull { it.name == disk.getString("bubble", null) }
                ?: BubbleSize.MEDIUM,
            vibration = disk.getBoolean("vibration", true),
            theme = enumValues<ThemeMode>().firstOrNull { it.name == disk.getString("theme", null) }
                ?: ThemeMode.SYSTEM
        ))
    }

    @Synchronized
    fun refresh() {
        if (state.value.date != LocalDate.now()) state.value = read()
    }

    @Synchronized
    fun add(): Int {
        val date = LocalDate.now()
        val key = DAY_PREFIX + date
        val previous = disk.getInt(key, 0)
        val next = if (previous < Int.MAX_VALUE) previous + 1 else previous
        disk.edit { putInt(key, next) }
        state.value = read()
        return next
    }

    @Synchronized
    fun resetToday() {
        disk.edit { remove(DAY_PREFIX + LocalDate.now()) }
        state.value = read()
    }

    @Synchronized
    fun clearCounts() {
        disk.edit {
            disk.all.keys.filter { it.startsWith(DAY_PREFIX) }.forEach { remove(it) }
        }
        state.value = read()
    }

    @Synchronized
    fun update(change: (Preferences) -> Preferences) {
        val p = change(state.value.preferences)
        disk.edit {
            putInt("limit", p.limit)
            putInt("seconds", p.seconds)
            putBoolean("messages", p.messages)
            putString("bubble", p.bubble.name)
            putBoolean("vibration", p.vibration)
            putString("theme", p.theme.name)
        }
        state.value = read()
    }

    fun position() = disk.getFloat("x", 0.94f) to disk.getFloat("y", 0.46f)

    fun savePosition(x: Float, y: Float) {
        disk.edit {
            putFloat("x", x)
            putFloat("y", y)
        }
    }

    companion object {
        private const val DAY_PREFIX = "day:"
        @Volatile private var instance: ReelStore? = null

        fun get(context: Context): ReelStore = instance ?: synchronized(this) {
            instance ?: ReelStore(context.applicationContext).also { instance = it }
        }
    }
}

fun vibrate(context: Context) {
    val vibrator = if (Build.VERSION.SDK_INT >= 31) {
        context.getSystemService(VibratorManager::class.java).defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        context.getSystemService(Vibrator::class.java)
    }
    if (vibrator.hasVibrator()) {
        vibrator.vibrate(VibrationEffect.createOneShot(28, VibrationEffect.DEFAULT_AMPLITUDE))
    }
}
