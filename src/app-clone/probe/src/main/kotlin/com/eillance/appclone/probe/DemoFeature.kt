package com.eillance.appclone.probe

import android.Manifest
import android.content.Context
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import android.os.Environment
import java.io.File
import java.util.zip.Deflater
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/** What [DemoActivity] offers: work that the user starts and that goes on when they leave, each with a foreground service of its type. */
enum class DemoFeature(val start: String, val running: String, val type: Int, val permission: String?) {
    MUSIC("Play music", "Playing music", ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK, null) {
        override fun run(context: Context, isActive: () -> Boolean, report: (String) -> Unit) = playMusic(isActive, report)
    },
    RECORDING("Record audio", "Recording audio", ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE, Manifest.permission.RECORD_AUDIO) {
        override fun run(context: Context, isActive: () -> Boolean, report: (String) -> Unit) = record(context, isActive, report)
    },
    EXPORT("Export files", "Exporting files", ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC, null) {
        override fun run(context: Context, isActive: () -> Boolean, report: (String) -> Unit) = export(context, isActive, report)
    };

    /** Works until it is done or [isActive] ends. Not for the main thread. */
    abstract fun run(context: Context, isActive: () -> Boolean, report: (String) -> Unit)
}

private const val RATE = 44_100

private fun clock(seconds: Int) = "%d:%02d".format(seconds / 60, seconds % 60)

/** A few plucked notes, over and over. */
private fun playMusic(isActive: () -> Boolean, report: (String) -> Unit) {
    val notes = doubleArrayOf(261.63, 329.63, 392.0, 523.25, 392.0, 329.63)
    val length = RATE / 3
    val format = AudioFormat.Builder().setSampleRate(RATE).setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build()
    val attributes = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build()
    val track = AudioTrack.Builder().setAudioFormat(format).setAudioAttributes(attributes).setBufferSizeInBytes(length * Short.SIZE_BYTES).build()
    try {
        track.play()
        var played = 0
        while (isActive()) {
            val note = notes[played % notes.size]
            val samples = ShortArray(length) { (sin(2 * PI * note * it / RATE) * exp(-4.0 * it / length) * 9_000).toInt().toShort() }
            track.write(samples, 0, samples.size)
            if (played++ % 3 == 0) report(clock(played / 3))
        }
    } finally {
        track.release()
    }
}

@Suppress("MissingPermission") // DemoActivity asks for it before it starts the service.
private fun record(context: Context, isActive: () -> Boolean, report: (String) -> Unit) {
    val size = maxOf(RATE / 2, AudioRecord.getMinBufferSize(RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT))
    val recorder = AudioRecord(MediaRecorder.AudioSource.MIC, RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, size)
    try {
        recorder.startRecording()
        val buffer = ByteArray(RATE / 2)
        var bytes = 0L
        File(context.filesDir, "recording.pcm").outputStream().use { file ->
            while (isActive()) {
                val read = recorder.read(buffer, 0, buffer.size)
                check(read >= 0) { "The microphone answered $read" }
                file.write(buffer, 0, read)
                bytes += read
                report(clock((bytes / (RATE * Short.SIZE_BYTES)).toInt()))
            }
        }
    } finally {
        recorder.release()
    }
}

/** Packs generated files into an archive in the app's external directory. Few different letters in no order take long to compress. */
private fun export(context: Context, isActive: () -> Boolean, report: (String) -> Unit) {
    val files = 100
    val content = Random(1).let { random -> ByteArray(4 shl 20) { ('a'.code + random.nextInt(4)).toByte() } }
    val archive = File(requireNotNull(context.getExternalFilesDir(Environment.DIRECTORY_DOCUMENTS)), "export.zip")
    ZipOutputStream(archive.outputStream().buffered()).use { zip ->
        zip.setLevel(Deflater.BEST_COMPRESSION)
        for (number in 1..files) {
            if (!isActive()) break
            zip.putNextEntry(ZipEntry("document-$number.bin"))
            zip.write(content)
            zip.closeEntry()
            report("$number of $files files")
        }
    }
}
