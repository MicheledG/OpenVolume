// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.micheledg.openvolume.tile

import android.content.Context
import android.os.Build
import android.os.SystemClock
import io.github.micheledg.openvolume.audio.AudioStream
import io.github.micheledg.openvolume.audio.RingerMode
import io.github.micheledg.openvolume.audio.VolumeBackend
import java.time.LocalTime
import java.time.temporal.ChronoUnit

/**
 * How long the last taps on the tile took and which call to Android took it. Some phones answer
 * a volume change seconds late and an emulator does not, so the times are kept on the phone and
 * a touch and hold on the version in the settings copies them. Nothing is sent anywhere.
 */
internal object TapLog {
    private const val LINES = 60
    private const val KEY = "lines"
    private val lines = ArrayDeque<String>()

    @Synchronized
    fun add(line: String) {
        lines += "${LocalTime.now().truncatedTo(ChronoUnit.MILLIS)} $line"
        while (lines.size > LINES) lines.removeFirst()
    }

    /** Runs [call] and notes it when it took more than [quiet] ms. */
    inline fun <T> timed(name: String, quiet: Long = 30, call: () -> T): T {
        val start = SystemClock.elapsedRealtime()
        return call().also {
            val took = SystemClock.elapsedRealtime() - start
            if (took > quiet) add("  $name $took ms")
        }
    }

    /** Keeps the lines past the end of the process. */
    fun save(context: Context) {
        prefs(context).edit().putString(KEY, text()).apply()
    }

    fun read(context: Context): String {
        val now = text().ifEmpty { prefs(context).getString(KEY, null).orEmpty() }
        return "${Build.MODEL}, Android ${Build.VERSION.RELEASE}\n$now"
    }

    @Synchronized
    private fun text() = lines.joinToString("\n")

    private fun prefs(context: Context) = context.getSharedPreferences("taps", Context.MODE_PRIVATE)
}

/** [backend], with the slow calls noted in [TapLog]. */
internal class TimedBackend(private val backend: VolumeBackend) : VolumeBackend by backend {
    override fun volume(stream: AudioStream) = TapLog.timed("read ${stream.name}") { backend.volume(stream) }

    override fun setVolume(stream: AudioStream, index: Int) = TapLog.timed("set ${stream.name} $index") { backend.setVolume(stream, index) }

    override fun ringerMode() = TapLog.timed("read ringer") { backend.ringerMode() }

    override fun setRingerMode(mode: RingerMode) = TapLog.timed("set ringer $mode") { backend.setRingerMode(mode) }

    override fun isDndBlocking(stream: AudioStream) = TapLog.timed("read DND") { backend.isDndBlocking(stream) }

    override fun output() = TapLog.timed("read output") { backend.output() }
}
