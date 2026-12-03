package io.github.respawnedguy.familyapp

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.media.ExifInterface
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import android.os.CancellationSignal
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import io.github.respawnedguy.familyapp.domain.ExtraLimits
import io.github.respawnedguy.familyapp.domain.VoiceClip
import io.github.respawnedguy.familyapp.presentation.LocationResult
import io.github.respawnedguy.familyapp.presentation.RecordingListener
import io.github.respawnedguy.familyapp.presentation.VoicePlayer
import io.github.respawnedguy.familyapp.presentation.VoiceRecorder
import java.io.File
import java.io.IOException
import java.util.UUID
import kotlin.math.roundToInt

/**
 * Task photos (threat model ZU-1, ZU-2): decoded with a size check first (no decompression bomb),
 * turned upright from the EXIF orientation, scaled to [ExtraLimits] and written as a new JPEG, so
 * no metadata of the original (camera, time, GPS position) leaves the phone with sync or backup.
 * The original file is deleted. Returns the new path or null if the picture is unreadable.
 */
object TaskPhotoShrinker {
    fun shrink(source: File, photoDir: File): String? = try {
        encode(source, photoDir)
    } finally {
        source.delete()
    }

    private fun encode(source: File, photoDir: File): String? {
        val upright = decodeUpright(source) ?: return null
        val target = ExtraLimits.photoTarget(upright.width, upright.height)
        val scaled = when {
            target == null -> null
            upright.width == target.first && upright.height == target.second -> upright
            else -> Bitmap.createScaledBitmap(upright, target.first, target.second, true)
        }
        val file = File(photoDir.apply { mkdirs() }, "${UUID.randomUUID()}.jpg")
        return try {
            val ok = scaled != null && file.outputStream().use {
                scaled.compress(Bitmap.CompressFormat.JPEG, ExtraLimits.PHOTO_JPEG_QUALITY, it)
            }
            if (!ok) file.delete()
            file.absolutePath.takeIf { ok }
        } catch (_: IOException) {
            file.delete()
            null
        } finally {
            if (scaled != null && scaled !== upright) scaled.recycle()
            upright.recycle()
        }
    }

    /** Decoded about as large as needed (power-of-two sampling) and turned upright; null if unreadable. */
    private fun decodeUpright(source: File): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(source.absolutePath, bounds)
        val rotation = rotationOf(source)
        val sideways = rotation == QUARTER || rotation == THREE_QUARTERS
        // Width and height as seen after turning upright.
        val (w, h) = if (sideways) bounds.outHeight to bounds.outWidth else bounds.outWidth to bounds.outHeight
        val target = ExtraLimits.photoTarget(w, h)
        val decoded = target?.let {
            val sample = sampleSize(maxOf(w, h), maxOf(it.first, it.second))
            BitmapFactory.decodeFile(source.absolutePath, BitmapFactory.Options().apply { inSampleSize = sample })
        }
        if (decoded == null || rotation == 0) return decoded
        return rotate(decoded, rotation).also { if (it !== decoded) decoded.recycle() }
    }

    private fun rotationOf(file: File): Int = runCatching {
        val exif = ExifInterface(file.absolutePath)
        when (exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
            ExifInterface.ORIENTATION_ROTATE_90 -> QUARTER
            ExifInterface.ORIENTATION_ROTATE_180 -> HALF
            ExifInterface.ORIENTATION_ROTATE_270 -> THREE_QUARTERS
            else -> 0
        }
    }.getOrDefault(0)

    private fun rotate(bitmap: Bitmap, degrees: Int): Bitmap {
        val turn = Matrix().apply { postRotate(degrees.toFloat()) }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, turn, true)
    }

    /** Largest power of two that keeps the decoded picture at least as large as the target. */
    private fun sampleSize(sourceLong: Int, targetLong: Int): Int {
        var sample = 1
        while (sourceLong / (sample * 2) >= targetLong) sample *= 2
        return sample
    }

    private const val QUARTER = 90
    private const val HALF = 180
    private const val THREE_QUARTERS = 270
}

/**
 * Voice recordings for tasks: AAC mono in an .m4a file in the private photo folder, so sync, backup
 * and cleanup treat it like a photo. Stops by itself after [ExtraLimits.MAX_VOICE_MS]. The
 * microphone is asked for like for speech capture, on the first tap, never at install.
 */
class AndroidVoiceRecorder(
    private val context: Context,
    private val photoDir: () -> File,
    private val activity: () -> MainActivity?,
) : VoiceRecorder {
    private var recorder: MediaRecorder? = null
    private var file: File? = null
    private var startedAt = 0L
    private var listener: RecordingListener? = null

    override fun start(listener: RecordingListener) {
        cancel()
        this.listener = listener
        if (context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
            begin(listener)
            return
        }
        val a = activity() ?: return listener.onProblem(MIC_DENIED)
        a.requestPermission(Manifest.permission.RECORD_AUDIO) { granted ->
            if (this.listener !== listener) return@requestPermission
            if (granted) begin(listener) else finishWithProblem(listener, MIC_DENIED)
        }
    }

    @Suppress("DEPRECATION") // MediaRecorder() without context is the only constructor before Android 12
    private fun begin(listener: RecordingListener) {
        val target = File(photoDir().apply { mkdirs() }, "${UUID.randomUUID()}.m4a")
        val r = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) MediaRecorder(context) else MediaRecorder()
        val problem = try {
            configure(r, target, listener)
            r.prepare()
            r.start()
            null
        } catch (e: IOException) {
            e
        } catch (e: IllegalStateException) {
            e
        } catch (e: SecurityException) {
            e
        }
        if (problem != null) {
            fail(r, target, listener, problem)
        } else {
            recorder = r
            file = target
            startedAt = SystemClock.elapsedRealtime()
            listener.onStarted()
        }
    }

    private fun configure(r: MediaRecorder, target: File, listener: RecordingListener) {
        r.setAudioSource(MediaRecorder.AudioSource.MIC)
        r.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
        r.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
        r.setAudioChannels(1)
        r.setAudioSamplingRate(ExtraLimits.VOICE_SAMPLE_RATE)
        r.setAudioEncodingBitRate(ExtraLimits.VOICE_BITRATE)
        r.setMaxDuration(ExtraLimits.MAX_VOICE_MS.toInt())
        r.setOutputFile(target.absolutePath)
        r.setOnInfoListener { _, what, _ ->
            if (what == MediaRecorder.MEDIA_RECORDER_INFO_MAX_DURATION_REACHED && this.listener === listener) {
                listener.onFinished(stop())
            }
        }
    }

    private fun fail(r: MediaRecorder, target: File, listener: RecordingListener, e: Exception) {
        runCatching { r.release() }
        target.delete()
        val why = e.message?.take(MAX_REASON_CHARS) ?: e.javaClass.simpleName
        finishWithProblem(listener, "Aufnahme ging nicht ($why). Mikrofon gerade belegt?")
    }

    private fun finishWithProblem(listener: RecordingListener, message: String) {
        this.listener = null
        listener.onProblem(message)
    }

    override fun stop(): VoiceClip? {
        // First, so a microphone prompt still open (dialog closed meanwhile) cannot start recording later.
        listener = null
        val r = recorder ?: return null
        val f = file
        val duration = SystemClock.elapsedRealtime() - startedAt
        recorder = null
        file = null
        // stop() throws when nothing was recorded yet (tapped "Stopp" right away): no clip then.
        val ok = runCatching { r.stop() }.isSuccess
        runCatching { r.release() }
        val usable = f?.takeIf { ok && it.length() > 0L && duration >= ExtraLimits.MIN_VOICE_MS }
        if (usable == null) f?.delete()
        return usable?.let { VoiceClip(it.absolutePath, duration.coerceAtMost(ExtraLimits.MAX_VOICE_MS)) }
    }

    override fun cancel() {
        val r = recorder
        val f = file
        recorder = null
        file = null
        listener = null
        if (r != null) {
            runCatching { r.stop() }
            runCatching { r.release() }
        }
        f?.delete()
    }

    private companion object {
        const val MAX_REASON_CHARS = 60
        const val MIC_DENIED = "Ohne Mikrofon-Erlaubnis gibt es keine Sprachnotiz. " +
            "Erlauben kannst du sie in den Android-Einstellungen unter Apps, FamilyApp, Berechtigungen."
    }
}

/** Plays one recording at a time through the media speaker (or headphones). */
class AndroidVoicePlayer : VoicePlayer {
    private var player: MediaPlayer? = null

    override fun play(path: String, onEnd: () -> Unit): Boolean {
        stop()
        if (!File(path).isFile) return false
        val p = MediaPlayer()
        return try {
            p.setDataSource(path)
            p.setOnCompletionListener {
                stop()
                onEnd()
            }
            p.prepare()
            p.start()
            player = p
            true
        } catch (_: IOException) {
            p.release()
            false
        } catch (_: IllegalStateException) {
            p.release()
            false
        }
    }

    override fun stop() {
        val p = player ?: return
        player = null
        runCatching { p.stop() }
        p.release()
    }
}

/**
 * One position on the person's tap (threat model ZU-4): no tracking, no background location, no
 * Google Play services. Asks for the location permission on this tap only; Android 12+ lets the
 * person choose "ungefähr", which is enough for "Ort der Aufgabe". A recent last position (under
 * two minutes) is used at once, otherwise the phone is asked for a fresh one for up to 20 seconds.
 */
class AndroidLocator(private val context: Context, private val activity: () -> MainActivity?) {
    private val main = Handler(Looper.getMainLooper())

    fun locate(onResult: (LocationResult) -> Unit) {
        if (granted()) return find(onResult)
        val a = activity() ?: return onResult(LocationResult.Problem(DENIED))
        a.requestPermission(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION) {
            if (granted()) find(onResult) else onResult(LocationResult.Problem(DENIED))
        }
    }

    private fun granted(): Boolean =
        context.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
            context.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED

    @SuppressLint("MissingPermission") // checked in granted() right before
    private fun find(onResult: (LocationResult) -> Unit) {
        val lm = context.getSystemService(LocationManager::class.java)
        val providers = lm?.let { m ->
            listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)
                .filter { runCatching { m.isProviderEnabled(it) }.getOrDefault(false) }
        }.orEmpty()
        val recent = lm?.let { m ->
            providers.mapNotNull { runCatching { m.getLastKnownLocation(it) }.getOrNull() }
                .filter { SystemClock.elapsedRealtimeNanos() - it.elapsedRealtimeNanos < RECENT_NANOS }
                .minByOrNull { it.accuracy }
        }
        when {
            lm == null || providers.isEmpty() -> onResult(LocationResult.Problem(OFF))
            recent != null -> onResult(found(recent))
            else -> fresh(lm, providers, onResult)
        }
    }

    /** Asks every switched-on provider for a fresh position; the first answer wins, 20 s at most. */
    @SuppressLint("MissingPermission") // checked in granted() before find()
    private fun fresh(lm: LocationManager, providers: List<String>, onResult: (LocationResult) -> Unit) {
        var done = false
        val listeners = mutableListOf<LocationListener>()
        val cancel = CancellationSignal()
        fun finish(result: LocationResult) {
            if (done) return
            done = true
            cancel.cancel()
            listeners.forEach { runCatching { lm.removeUpdates(it) } }
            onResult(result)
        }
        main.postDelayed({ finish(LocationResult.Problem(NO_FIX)) }, TIMEOUT_MS)
        providers.forEach { provider ->
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                lm.getCurrentLocation(provider, cancel, context.mainExecutor) { location ->
                    if (location != null) main.post { finish(found(location)) }
                }
            } else {
                val listener = LocationListener { location -> main.post { finish(found(location)) } }
                listeners += listener
                @Suppress("DEPRECATION")
                lm.requestSingleUpdate(provider, listener, Looper.getMainLooper())
            }
        }
    }

    private fun found(location: Location) = LocationResult.Found(
        lat = location.latitude,
        lon = location.longitude,
        accuracyM = location.takeIf { it.hasAccuracy() }?.accuracy?.roundToInt(),
    )

    private companion object {
        const val TIMEOUT_MS = 20_000L
        const val RECENT_NANOS = 2 * 60 * 1_000_000_000L
        const val DENIED = "Ohne Standort-Erlaubnis geht nur die Adresse. " +
            "Erlauben kannst du sie in den Android-Einstellungen unter Apps, FamilyApp, Berechtigungen."
        const val OFF = "Der Standort ist am Handy ausgeschaltet. Die Adresse kannst du eintippen."
        const val NO_FIX = "Kein Standort gefunden (drinnen oft schwierig). Die Adresse kannst du eintippen."
    }
}
