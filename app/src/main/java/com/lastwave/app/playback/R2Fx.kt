package com.lastwave.app.playback

import android.content.Context
import android.content.SharedPreferences
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tanh
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** R2 Music spatial motion depth: slow gentle (3D), orbiting (8D), fast multi-direction (16D). */
enum class R2SpatialMode(val label: String) {
    OFF("Off"),
    D3("3D"),
    D8("8D"),
    D16("16D"),
}

/** Character of the spatial motion and of the room the spatial reverb plays in. */
enum class R2MotionEffect(val label: String) {
    ORBIT("Orbit"),
    WAVE("Wave"),
    PING_PONG("Ping-Pong"),
    CATHEDRAL("Cathedral"),
    CONCERT_HALL("Concert Hall"),
    CAR("Car Mode"),
    RAIN_ROOM("Rain Room"),
    UNDERWATER("Underwater"),
}

/**
 * R2 Music mixer + spatial settings. Ranges: [vocals]/[width]/[speed]/[intensity]/
 * [spatialReverb] 0..1 with 0.5 neutral for vocals and width, [bass]/[treble] -1..1,
 * [reverb]/[echo] 0..1. Speed/intensity/motion only matter while a spatial mode is on.
 */
data class R2FxState(
    val vocals: Float = 0.5f,
    val bass: Float = 0f,
    val treble: Float = 0f,
    val reverb: Float = 0f,
    val echo: Float = 0f,
    val width: Float = 0.5f,
    val spatialMode: R2SpatialMode = R2SpatialMode.OFF,
    val motionEffect: R2MotionEffect = R2MotionEffect.ORBIT,
    val speed: Float = 0.35f,
    val intensity: Float = 0.7f,
    val spatialReverb: Float = 0.3f,
    val preset: String = "Flat",
) {
    /** True when anything is audibly non-neutral; the DSP stage bypasses otherwise. */
    val isActive: Boolean
        get() = spatialMode != R2SpatialMode.OFF ||
            abs(vocals - 0.5f) > EPSILON ||
            abs(bass) > EPSILON ||
            abs(treble) > EPSILON ||
            reverb > EPSILON ||
            echo > EPSILON ||
            abs(width - 0.5f) > EPSILON

    private companion object {
        const val EPSILON = 0.001f
    }
}

/**
 * Single source of truth for [R2FxState]: the UI writes through [update]/[applyPreset],
 * [R2FxStage] reads [state] on the renderer thread. Persisted to SharedPreferences
 * "r2_fx" once [init] has run; updates made before that are kept and written on init
 * instead of being overwritten by the stored values.
 */
object R2FxSettings {
    private val _state = MutableStateFlow(R2FxState())
    val state: StateFlow<R2FxState> = _state

    private val lock = Any()
    private var prefs: SharedPreferences? = null
    private var dirtyBeforeInit = false
    // Slider drags fire update() dozens of times a second; writing prefs on
    // every tick janks the sheet. Coalesce to one write per 300 ms, with a
    // trailing write so the final value always lands.
    private val persistHandler = Handler(Looper.getMainLooper())
    private var lastPersistMs = 0L
    private var persistPending = false

    /** Loads the stored settings. Safe to call from anywhere, any number of times. */
    fun init(context: Context) {
        synchronized(lock) {
            if (prefs == null) {
                val loaded = context.applicationContext
                    .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                prefs = loaded
                if (dirtyBeforeInit) {
                    persistLocked(_state.value)
                } else {
                    _state.value = load(loaded)
                }
            }
        }
    }

    fun update(transform: (R2FxState) -> R2FxState) {
        synchronized(lock) {
            val next = sanitize(transform(_state.value))
            _state.value = next
            if (prefs == null) {
                dirtyBeforeInit = true
            } else {
                val now = SystemClock.uptimeMillis()
                if (now - lastPersistMs >= 300L) {
                    lastPersistMs = now
                    persistLocked(next)
                } else if (!persistPending) {
                    persistPending = true
                    persistHandler.postDelayed({
                        synchronized(lock) {
                            persistPending = false
                            lastPersistMs = SystemClock.uptimeMillis()
                            persistLocked(_state.value)
                        }
                    }, 320L)
                }
            }
        }
    }

    /**
     * Mixer presets: Flat / Bass Boost / Vocal / Concert / Night / Party.
     * Spatial mode, motion, speed, intensity and spatial reverb are kept as they are.
     * Unknown names are ignored.
     */
    fun applyPreset(name: String) {
        val preset = when (name) {
            "Flat" -> R2FxState()
            "Bass Boost" -> R2FxState(bass = 1f, treble = 0.2f, reverb = 0.08f, width = 0.65f)
            "Vocal" -> R2FxState(vocals = 1f, bass = -0.15f, treble = 0.4f, reverb = 0.1f, width = 0.35f)
            "Concert" -> R2FxState(vocals = 0.55f, bass = 0.25f, treble = 0.15f, reverb = 0.9f, echo = 0.3f, width = 0.95f)
            "Night" -> R2FxState(vocals = 0.6f, bass = -0.35f, treble = -0.3f, reverb = 0.15f, echo = 0.05f, width = 0.45f)
            "Party" -> R2FxState(vocals = 0.45f, bass = 1f, treble = 0.65f, reverb = 0.4f, echo = 0.35f, width = 1f)
            else -> return
        }
        update {
            it.copy(
                vocals = preset.vocals,
                bass = preset.bass,
                treble = preset.treble,
                reverb = preset.reverb,
                echo = preset.echo,
                width = preset.width,
                preset = name,
            )
        }
    }

    private fun load(prefs: SharedPreferences): R2FxState = sanitize(
        R2FxState(
            vocals = prefs.getFloat(KEY_VOCALS, 0.5f),
            bass = prefs.getFloat(KEY_BASS, 0f),
            treble = prefs.getFloat(KEY_TREBLE, 0f),
            reverb = prefs.getFloat(KEY_REVERB, 0f),
            echo = prefs.getFloat(KEY_ECHO, 0f),
            width = prefs.getFloat(KEY_WIDTH, 0.5f),
            spatialMode = enumOr(prefs.getString(KEY_SPATIAL_MODE, null), R2SpatialMode.OFF),
            motionEffect = enumOr(prefs.getString(KEY_MOTION_EFFECT, null), R2MotionEffect.ORBIT),
            speed = prefs.getFloat(KEY_SPEED, 0.35f),
            intensity = prefs.getFloat(KEY_INTENSITY, 0.7f),
            spatialReverb = prefs.getFloat(KEY_SPATIAL_REVERB, 0.3f),
            preset = prefs.getString(KEY_PRESET, "Flat") ?: "Flat",
        ),
    )

    private fun persistLocked(state: R2FxState) {
        val editor = prefs?.edit() ?: return
        editor.putFloat(KEY_VOCALS, state.vocals)
        editor.putFloat(KEY_BASS, state.bass)
        editor.putFloat(KEY_TREBLE, state.treble)
        editor.putFloat(KEY_REVERB, state.reverb)
        editor.putFloat(KEY_ECHO, state.echo)
        editor.putFloat(KEY_WIDTH, state.width)
        editor.putString(KEY_SPATIAL_MODE, state.spatialMode.name)
        editor.putString(KEY_MOTION_EFFECT, state.motionEffect.name)
        editor.putFloat(KEY_SPEED, state.speed)
        editor.putFloat(KEY_INTENSITY, state.intensity)
        editor.putFloat(KEY_SPATIAL_REVERB, state.spatialReverb)
        editor.putString(KEY_PRESET, state.preset)
        editor.apply()
    }

    private fun sanitize(state: R2FxState): R2FxState = state.copy(
        vocals = state.vocals.finiteOr(0.5f).coerceIn(0f, 1f),
        bass = state.bass.finiteOr(0f).coerceIn(-1f, 1f),
        treble = state.treble.finiteOr(0f).coerceIn(-1f, 1f),
        reverb = state.reverb.finiteOr(0f).coerceIn(0f, 1f),
        echo = state.echo.finiteOr(0f).coerceIn(0f, 1f),
        width = state.width.finiteOr(0.5f).coerceIn(0f, 1f),
        speed = state.speed.finiteOr(0.35f).coerceIn(0f, 1f),
        intensity = state.intensity.finiteOr(0.7f).coerceIn(0f, 1f),
        spatialReverb = state.spatialReverb.finiteOr(0.3f).coerceIn(0f, 1f),
    )

    private fun Float.finiteOr(default: Float): Float = if (isFinite()) this else default

    private inline fun <reified T : Enum<T>> enumOr(name: String?, default: T): T =
        enumValues<T>().firstOrNull { it.name == name } ?: default

    private const val PREFS_NAME = "r2_fx"
    private const val KEY_VOCALS = "vocals"
    private const val KEY_BASS = "bass"
    private const val KEY_TREBLE = "treble"
    private const val KEY_REVERB = "reverb"
    private const val KEY_ECHO = "echo"
    private const val KEY_WIDTH = "width"
    private const val KEY_SPATIAL_MODE = "spatial_mode"
    private const val KEY_MOTION_EFFECT = "motion_effect"
    private const val KEY_SPEED = "speed"
    private const val KEY_INTENSITY = "intensity"
    private const val KEY_SPATIAL_REVERB = "spatial_reverb"
    private const val KEY_PRESET = "preset"
}

/**
 * R2 Music FX on the native Float32 output, in place, like [LoudnessStage] and
 * SpatialStage. Chain per frame: mid/side vocals + width, bass/treble shelves,
 * spatial motion pan (with the motion effect's low-pass where it has one),
 * stereo feedback echo, Schroeder reverb, soft clip.
 *
 * Vocals below centre is honest phase-cancellation karaoke, not source separation:
 * the centre (mid) above ~150 Hz is pulled down and the side pushed up, so a centred
 * lead vocal sinks while bass/kick in the middle stay. Above centre the mid is boosted.
 *
 * Every parameter is one-pole smoothed (wet mixes fall slowly so echo/reverb tails
 * ring out after switch-off), spatial amount fades over ~0.25 s, and the stage keeps
 * processing for 2 s after the settings go neutral so tails decay instead of cutting.
 * Fully neutral with no tail left, [process] returns without touching the buffer.
 *
 * Renderer thread only; [R2FxSettings.state] is only read. No per-buffer allocation
 * beyond the FloatBuffer view the sibling stages also make.
 */
class R2FxStage {
    private var sampleRate = 0
    private var tailFrames = 0
    private var wasBypassed = true

    // Smoothed parameters, starting neutral so enabling glides in instead of stepping.
    private var vocals = 0.5f
    private var bass = 0f
    private var treble = 0f
    private var width = 0.5f
    private var speed = 0.35f
    private var intensity = 0.7f
    private var echoMix = 0f
    private var reverbMix = 0f
    private var echoSend = 0f
    private var reverbSend = 0f
    private var spatialAmt = 0f
    private var makeup = 1f
    private var panDepthSmooth = 0f
    /** Mode kept while the spatial amount fades out, so switching off glides
     *  back to centre instead of snapping there in one buffer. */
    private var lastSpatialMode = R2SpatialMode.OFF

    /** Motion LFO phase in cycles. Wrapped at 10000 so the fractional-ratio
     *  components (0.37 / 0.5 / 1.3 / 2.7 cycles per cycle) wrap without a jump. */
    private var phase = 0.0

    private val bassFilterL = R2Biquad()
    private val bassFilterR = R2Biquad()
    private val trebleFilterL = R2Biquad()
    private val trebleFilterR = R2Biquad()
    private val bassCoeffs = FloatArray(5)
    private val trebleCoeffs = FloatArray(5)
    private var coeffSampleRate = 0
    private var coeffBass = Float.NaN
    private var coeffTreble = Float.NaN

    private var lowMid = 0f
    private var lowMidCoeff = 0f
    private var lpL = 0f
    private var lpR = 0f
    private var lpCoeff = 1f

    private var echoBuf = FloatArray(0)
    /** Reused bulk-transfer buffer: per-sample FloatBuffer get/put in the
     *  hot loop costs bounds checks on every sample of every buffer. */
    private var scratch = FloatArray(0)
    private var echoDelayFrames = 0
    private var echoIndex = 0

    private var combL: Array<FloatArray> = emptyArray()
    private var combR: Array<FloatArray> = emptyArray()
    private var apL: Array<FloatArray> = emptyArray()
    private var apR: Array<FloatArray> = emptyArray()
    private val combIdxL = IntArray(COMB_COUNT)
    private val combIdxR = IntArray(COMB_COUNT)
    private val combLpL = FloatArray(COMB_COUNT)
    private val combLpR = FloatArray(COMB_COUNT)
    private val apIdxL = IntArray(AP_COUNT)
    private val apIdxR = IntArray(AP_COUNT)
    private var reverbFeedback = 0.84f
    private var reverbDamp = 0.4f

    /** Drops delay/reverb/filter state (seek, route change); settings and phase stay. */
    fun flush() {
        echoBuf.fill(0f)
        combL.forEach { it.fill(0f) }
        combR.forEach { it.fill(0f) }
        apL.forEach { it.fill(0f) }
        apR.forEach { it.fill(0f) }
        combLpL.fill(0f)
        combLpR.fill(0f)
        bassFilterL.reset()
        bassFilterR.reset()
        trebleFilterL.reset()
        trebleFilterR.reset()
        lowMid = 0f
        lpL = 0f
        lpR = 0f
        tailFrames = 0
    }

    /** Processes [output] (interleaved native-order Float32, mono or stereo) in place. */
    fun process(output: ByteBuffer, channelCount: Int, sampleRate: Int) {
        if (channelCount !in 1..2 || sampleRate !in MIN_RATE..MAX_RATE) return
        val target = R2FxSettings.state.value
        val active = target.isActive
        if (active) {
            tailFrames = TAIL_SECONDS * sampleRate
        } else if (tailFrames <= 0) {
            if (!wasBypassed) snapToNeutral()
            wasBypassed = true
            return
        }
        if (sampleRate != this.sampleRate) configureRate(sampleRate)
        if (wasBypassed) {
            // Filter states are stale from before the bypass; restart them clean
            // so the first frames do not thump. Parameters glide from neutral.
            lowMid = 0f
            lpL = 0f
            lpR = 0f
            wasBypassed = false
        }

        val samples = output.duplicate().order(ByteOrder.nativeOrder()).asFloatBuffer()
        val base = samples.position()
        val frames = samples.remaining() / channelCount
        if (frames == 0) return
        val total = frames * channelCount
        if (scratch.size < total) scratch = FloatArray(total)
        samples.get(scratch, 0, total)
        if (!active) tailFrames -= frames

        val spatialOn = active && target.spatialMode != R2SpatialMode.OFF
        if (spatialOn) lastSpatialMode = target.spatialMode
        val motionMode = if (spatialOn) target.spatialMode else lastSpatialMode
        val effect = target.motionEffect
        // Dry parameters fall back to neutral during the tail; only the wet
        // mixes (smoothed down slowly below) keep the tail audible.
        val tVocals = if (active) target.vocals else 0.5f
        val tBass = if (active) target.bass else 0f
        val tTreble = if (active) target.treble else 0f
        val tWidth = if (active) target.width else 0.5f
        val tEcho = if (active) target.echo else 0f
        val tReverb = if (!active) {
            0f
        } else {
            maxOf(
                target.reverb,
                if (spatialOn) target.spatialReverb * effectReverbScale(effect) else 0f,
            ).coerceIn(0f, 1f)
        }

        val aFast = onePole(sampleRate, PARAM_TAU_SEC)
        val aWetDown = onePole(sampleRate, WET_DOWN_TAU_SEC)
        val aSpatial = onePole(sampleRate, SPATIAL_TAU_SEC)
        val aSend = onePole(sampleRate, SEND_TAU_SEC)
        val bufferAlpha = (1.0 - exp(-frames.toDouble() / (sampleRate * CHARACTER_TAU_SEC))).toFloat()

        updateShelfCoeffs(sampleRate)

        // Room character and effect low-pass glide per buffer; stepping a comb
        // feedback or a pole coefficient that slowly cannot click.
        var feedbackTarget = 0.89f
        var dampTarget = 0.4f
        if (spatialOn) {
            when (effect) {
                R2MotionEffect.ORBIT, R2MotionEffect.WAVE, R2MotionEffect.PING_PONG -> {
                    feedbackTarget = 0.87f; dampTarget = 0.4f
                }
                R2MotionEffect.CATHEDRAL -> { feedbackTarget = 0.95f; dampTarget = 0.3f }
                R2MotionEffect.CONCERT_HALL -> { feedbackTarget = 0.91f; dampTarget = 0.4f }
                R2MotionEffect.CAR -> { feedbackTarget = 0.62f; dampTarget = 0.68f }
                R2MotionEffect.RAIN_ROOM -> { feedbackTarget = 0.9f; dampTarget = 0.14f }
                R2MotionEffect.UNDERWATER -> { feedbackTarget = 0.92f; dampTarget = 0.78f }
            }
        }
        reverbFeedback += (feedbackTarget - reverbFeedback) * bufferAlpha
        reverbDamp += (dampTarget - reverbDamp) * bufferAlpha
        val lpTarget = when {
            spatialOn && effect == R2MotionEffect.CAR -> poleCoeff(CAR_LP_HZ, sampleRate)
            spatialOn && effect == R2MotionEffect.UNDERWATER -> poleCoeff(UNDERWATER_LP_HZ, sampleRate)
            else -> 1f
        }
        lpCoeff += (lpTarget - lpCoeff) * bufferAlpha

        // Speed 0..1 maps exponentially to ~0.03..0.5 Hz before mode/effect rates.
        val baseHz = MIN_LFO_HZ * (MAX_LFO_HZ / MIN_LFO_HZ).pow(speed.toDouble())
        val phaseInc = baseHz * modeRate(motionMode) * effectRate(effect) / sampleRate
        val tPanDepth = if (spatialOn) (0.35f + 0.65f * intensity) * modeDepth(motionMode) else 0f
        val effectSide = effectSideScale(effect)
        val underwater = effect == R2MotionEffect.UNDERWATER

        for (frame in 0 until frames) {
            vocals += (tVocals - vocals) * aFast
            bass += (tBass - bass) * aFast
            treble += (tTreble - treble) * aFast
            width += (tWidth - width) * aFast
            speed += (target.speed - speed) * aFast
            intensity += (target.intensity - intensity) * aFast
            echoMix += (tEcho - echoMix) * (if (tEcho > echoMix) aFast else aWetDown)
            reverbMix += (tReverb - reverbMix) * (if (tReverb > reverbMix) aFast else aWetDown)
            echoSend += ((if (tEcho > 0.001f) 1f else 0f) - echoSend) * aSend
            reverbSend += ((if (tReverb > 0.001f) 1f else 0f) - reverbSend) * aSend
            spatialAmt += ((if (spatialOn) 1f else 0f) - spatialAmt) * aSpatial
            // Makeup gain while any effect is on, so the effect reads clearly
            // instead of just colouring at the same loudness; the soft limiter
            // below keeps heavy settings clean. Neutral = bypassed, untouched.
            makeup += ((if (active) MAKEUP_GAIN else 1f) - makeup) * aFast
            panDepthSmooth += (tPanDepth - panDepthSmooth) * aSpatial

            // --- Spatial motion: pan position, depth (behind = quieter, wetter) ---
            var pan = 0f
            var gainMod = 1f
            var wetMod = 1f
            var wobble = 0.5f
            if (spatialOn || spatialAmt > 0.0005f) {
                phase += phaseInc
                if (phase >= PHASE_WRAP) phase -= PHASE_WRAP
                val s = sin(TWO_PI * phase).toFloat()
                val c = cos(TWO_PI * phase).toFloat()
                pan = when (effect) {
                    R2MotionEffect.ORBIT -> s
                    R2MotionEffect.WAVE -> {
                        // Pan plus a slow volume swell on both ears.
                        gainMod = 1f + spatialAmt * (-0.3f + 0.55f * (0.5f + 0.5f * c))
                        s
                    }
                    R2MotionEffect.PING_PONG -> {
                        // Triangle, sharpened so it dwells near each ear.
                        val tri = 2f * abs(2f * (phase - kotlin.math.floor(phase + 0.5)).toFloat()) - 1f
                        // Sharpened triangle (dwells near each ear) without a
                        // per-frame pow() in the hot loop.
                        tri * (1.45f - 0.45f * abs(tri))
                    }
                    R2MotionEffect.CATHEDRAL -> s
                    R2MotionEffect.CONCERT_HALL -> s
                    R2MotionEffect.CAR -> s * 0.35f
                    // Two incommensurate sines: a slow drift that never quite repeats.
                    R2MotionEffect.RAIN_ROOM ->
                        0.6f * s + 0.4f * sin(TWO_PI * 0.37 * phase + 1.7).toFloat()
                    R2MotionEffect.UNDERWATER -> {
                        wobble = 0.5f + 0.5f * sin(PI * phase).toFloat()
                        s
                    }
                }
                if (motionMode == R2SpatialMode.D16) {
                    // Second, faster direction on top of the effect's own pattern.
                    pan = 0.65f * pan + 0.35f * sin(TWO_PI * 2.7 * phase + 0.9).toFloat()
                }
                val behind = when (motionMode) {
                    R2SpatialMode.D3 -> (0.5f - 0.5f * c) * 0.5f
                    R2SpatialMode.D8 -> 0.5f - 0.5f * c
                    R2SpatialMode.D16 -> 0.5f - 0.5f * sin(TWO_PI * 1.3 * phase + 0.4).toFloat()
                    R2SpatialMode.OFF -> 0f
                }
                gainMod *= 1f - 0.38f * intensity * spatialAmt * behind
                wetMod = 1f + 1.3f * intensity * spatialAmt * behind
            }
            // Equal-power pan, scaled so centre sits a touch under unity and a
            // hard pan does not blast one ear; faded in by the spatial amount.
            val angle = ((pan * panDepthSmooth).coerceIn(-1f, 1f) + 1f) * (PI / 4.0)
            val gainL = 1f + ((cos(angle) * PAN_SCALE).toFloat() - 1f) * spatialAmt
            val gainR = 1f + ((sin(angle) * PAN_SCALE).toFloat() - 1f) * spatialAmt

            val index = frame * channelCount
            var inL = scratch[index]
            var inR = if (channelCount == 2) scratch[index + 1] else inL
            if (!inL.isFinite()) inL = 0f
            if (!inR.isFinite()) inR = 0f

            // --- Vocals + width in mid/side ---
            var mid = (inL + inR) * 0.5f
            var side = (inL - inR) * 0.5f
            lowMid += lowMidCoeff * (mid - lowMid)
            val vocalMidGain: Float
            val vocalSideGain: Float
            if (vocals < 0.5f) {
                val t = (0.5f - vocals) * 2f
                vocalMidGain = 1f - 0.97f * t
                vocalSideGain = 1f + 0.95f * t
            } else {
                val t = (vocals - 0.5f) * 2f
                vocalMidGain = 1f + 1.15f * t
                vocalSideGain = 1f - 0.5f * t
            }
            // The low middle (bass, kick) is exempt from the vocal move.
            mid = lowMid + (mid - lowMid) * vocalMidGain
            // Width: 0 = mono, 0.5 = original, 1 = extra-wide (2.6x side).
            val widthGain = if (width < 0.5f) width * 2f else 1f + (width - 0.5f) * 3.2f
            side *= vocalSideGain * widthGain * (1f + (effectSide - 1f) * spatialAmt)
            var l = mid + side
            var r = mid - side

            // --- Bass / treble shelves ---
            l = trebleFilterL.process(bassFilterL.process(l))
            r = trebleFilterR.process(bassFilterR.process(r))

            // --- Effect low-pass (Car / Underwater); coefficient 1 is a true bypass,
            // and the state tracks the input there so engaging it cannot click. ---
            val effLp = if (underwater && spatialAmt > 0.0005f) {
                (lpCoeff * (0.6f + 0.8f * wobble)).coerceIn(0.001f, 1f)
            } else {
                lpCoeff
            }
            lpL += effLp * (l - lpL)
            lpR += effLp * (r - lpR)
            l = lpL
            r = lpR

            // --- Motion pan ---
            l *= gainL * gainMod
            r *= gainR * gainMod

            // --- Stereo feedback echo (~280 ms, slight cross-feed for width).
            // The ring always runs while the stage does, so its content decays
            // instead of freezing and popping back when echo is re-enabled. ---
            val echoAt = echoIndex * 2
            val delayedL = echoBuf[echoAt]
            val delayedR = echoBuf[echoAt + 1]
            echoBuf[echoAt] = l * echoSend + ECHO_FEEDBACK * (delayedL * 0.8f + delayedR * 0.2f)
            echoBuf[echoAt + 1] = r * echoSend + ECHO_FEEDBACK * (delayedR * 0.8f + delayedL * 0.2f)
            echoIndex = if (echoIndex + 1 >= echoDelayFrames) 0 else echoIndex + 1
            val echoWet = echoMix * 0.9f
            l += delayedL * echoWet
            r += delayedR * echoWet

            // --- Schroeder reverb: 4 damped combs into 2 allpasses per channel.
            // Fed from the post-echo signal so repeats also get a room. Sends stop
            // at switch-off while the wet mix falls slowly: the tail rings out. ---
            var wetL = 0f
            var wetR = 0f
            val sendL = l * reverbSend
            val sendR = r * reverbSend
            for (i in 0 until COMB_COUNT) {
                val bufL = combL[i]
                val atL = combIdxL[i]
                val yL = bufL[atL]
                combLpL[i] = yL * (1f - reverbDamp) + combLpL[i] * reverbDamp
                bufL[atL] = sendL * 0.38f + combLpL[i] * reverbFeedback
                combIdxL[i] = if (atL + 1 == bufL.size) 0 else atL + 1
                wetL += yL

                val bufR = combR[i]
                val atR = combIdxR[i]
                val yR = bufR[atR]
                combLpR[i] = yR * (1f - reverbDamp) + combLpR[i] * reverbDamp
                bufR[atR] = sendR * 0.38f + combLpR[i] * reverbFeedback
                combIdxR[i] = if (atR + 1 == bufR.size) 0 else atR + 1
                wetR += yR
            }
            wetL *= 0.25f
            wetR *= 0.25f
            for (i in 0 until AP_COUNT) {
                val bufL = apL[i]
                val atL = apIdxL[i]
                val yL = bufL[atL]
                val storedL = wetL + AP_GAIN * yL
                bufL[atL] = storedL
                wetL = yL - AP_GAIN * storedL
                apIdxL[i] = if (atL + 1 == bufL.size) 0 else atL + 1

                val bufR = apR[i]
                val atR = apIdxR[i]
                val yR = bufR[atR]
                val storedR = wetR + AP_GAIN * yR
                bufR[atR] = storedR
                wetR = yR - AP_GAIN * storedR
                apIdxR[i] = if (atR + 1 == bufR.size) 0 else atR + 1
            }
            val reverbWet = reverbMix * 1.7f * wetMod
            l += wetL * reverbWet
            r += wetR * reverbWet

            if (channelCount == 2) {
                scratch[index] = softClip(l * makeup)
                scratch[index + 1] = softClip(r * makeup)
            } else {
                // Mono was duplicated through the stereo chain; fold back down.
                // Pan becomes a gentle swell, everything else applies as usual.
                scratch[index] = softClip((l + r) * 0.5f * makeup)
            }
        }
        samples.position(base)
        samples.put(scratch, 0, total)
    }

    private fun snapToNeutral() {
        vocals = 0.5f
        bass = 0f
        treble = 0f
        width = 0.5f
        echoMix = 0f
        reverbMix = 0f
        echoSend = 0f
        reverbSend = 0f
        spatialAmt = 0f
        makeup = 1f
        panDepthSmooth = 0f
        lpCoeff = 1f
    }

    private fun configureRate(rate: Int) {
        sampleRate = rate
        lowMidCoeff = poleCoeff(LOW_MID_HZ, rate)
        echoDelayFrames = (ECHO_MS * rate / 1000f).toInt().coerceAtLeast(1)
        echoBuf = FloatArray(echoDelayFrames * 2)
        echoIndex = 0
        combL = Array(COMB_COUNT) { FloatArray(msToFrames(COMB_MS[it], rate)) }
        combR = Array(COMB_COUNT) { FloatArray(msToFrames(COMB_MS[it] + STEREO_SPREAD_MS, rate)) }
        apL = Array(AP_COUNT) { FloatArray(msToFrames(AP_MS[it], rate)) }
        apR = Array(AP_COUNT) { FloatArray(msToFrames(AP_MS[it] + STEREO_SPREAD_MS, rate)) }
        combIdxL.fill(0)
        combIdxR.fill(0)
        apIdxL.fill(0)
        apIdxR.fill(0)
        combLpL.fill(0f)
        combLpR.fill(0f)
        bassFilterL.reset()
        bassFilterR.reset()
        trebleFilterL.reset()
        trebleFilterR.reset()
        coeffSampleRate = 0
        lowMid = 0f
        lpL = 0f
        lpR = 0f
    }

    private fun msToFrames(ms: Float, rate: Int): Int =
        (ms * rate / 1000f).toInt().coerceAtLeast(1)

    /** RBJ shelf coefficients from the smoothed bass/treble, refreshed only on change. */
    private fun updateShelfCoeffs(rate: Int) {
        if (rate == coeffSampleRate &&
            abs(bass - coeffBass) < 0.002f &&
            abs(treble - coeffTreble) < 0.002f
        ) {
            return
        }
        coeffSampleRate = rate
        coeffBass = bass
        coeffTreble = treble
        // Signed-power curve: mid-slider already gives most of the boost,
        // so the effect is obvious without pushing the slider to the end.
        shelfCoeffs(low = true, db = shelfDb(bass), freqHz = BASS_HZ, rate = rate, out = bassCoeffs)
        shelfCoeffs(low = false, db = shelfDb(treble), freqHz = TREBLE_HZ, rate = rate, out = trebleCoeffs)
        bassFilterL.setCoeffs(bassCoeffs)
        bassFilterR.setCoeffs(bassCoeffs)
        trebleFilterL.setCoeffs(trebleCoeffs)
        trebleFilterR.setCoeffs(trebleCoeffs)
    }

    private fun shelfDb(x: Float): Float =
        (if (x < 0f) -1f else 1f) * abs(x).pow(0.65f) * MAX_SHELF_DB

    private fun shelfCoeffs(low: Boolean, db: Float, freqHz: Float, rate: Int, out: FloatArray) {
        val a = 10.0.pow(db / 40.0)
        val w = TWO_PI * freqHz.coerceAtMost(rate * 0.45f) / rate
        val cosW = cos(w)
        val alpha = sin(w) / 2.0 * sqrt((a + 1.0 / a) * (1.0 / SHELF_SLOPE - 1.0) + 2.0)
        val sqrtA = sqrt(a)
        val b0: Double
        val b1: Double
        val b2: Double
        val a0: Double
        val a1: Double
        val a2: Double
        if (low) {
            b0 = a * ((a + 1) - (a - 1) * cosW + 2 * sqrtA * alpha)
            b1 = 2 * a * ((a - 1) - (a + 1) * cosW)
            b2 = a * ((a + 1) - (a - 1) * cosW - 2 * sqrtA * alpha)
            a0 = (a + 1) + (a - 1) * cosW + 2 * sqrtA * alpha
            a1 = -2 * ((a - 1) + (a + 1) * cosW)
            a2 = (a + 1) + (a - 1) * cosW - 2 * sqrtA * alpha
        } else {
            b0 = a * ((a + 1) + (a - 1) * cosW + 2 * sqrtA * alpha)
            b1 = -2 * a * ((a - 1) + (a + 1) * cosW)
            b2 = a * ((a + 1) + (a - 1) * cosW - 2 * sqrtA * alpha)
            a0 = (a + 1) - (a - 1) * cosW + 2 * sqrtA * alpha
            a1 = 2 * ((a - 1) - (a + 1) * cosW)
            a2 = (a + 1) - (a - 1) * cosW - 2 * sqrtA * alpha
        }
        out[0] = (b0 / a0).toFloat()
        out[1] = (b1 / a0).toFloat()
        out[2] = (b2 / a0).toFloat()
        out[3] = (a1 / a0).toFloat()
        out[4] = (a2 / a0).toFloat()
    }

    private fun onePole(rate: Int, tauSec: Float): Float =
        (1.0 - exp(-1.0 / (rate * tauSec))).toFloat()

    private fun poleCoeff(freqHz: Float, rate: Int): Float =
        (1.0 - exp(-TWO_PI * freqHz / rate)).toFloat()

    /** Rounds peaks above the knee instead of cutting them, which would crackle. */
    private fun softClip(value: Float): Float {
        val size = abs(value)
        if (size <= KNEE) return value
        val rounded = KNEE + (1f - KNEE) * tanh((size - KNEE) / (1f - KNEE))
        return if (value < 0f) -rounded else rounded
    }

    private fun modeRate(mode: R2SpatialMode): Double = when (mode) {
        R2SpatialMode.OFF -> 1.0
        R2SpatialMode.D3 -> 0.5
        R2SpatialMode.D8 -> 1.0
        R2SpatialMode.D16 -> 1.7
    }

    private fun modeDepth(mode: R2SpatialMode): Float = when (mode) {
        R2SpatialMode.OFF -> 0f
        R2SpatialMode.D3 -> 0.85f
        R2SpatialMode.D8 -> 1f
        R2SpatialMode.D16 -> 1f
    }

    private fun effectRate(effect: R2MotionEffect): Double = when (effect) {
        R2MotionEffect.ORBIT -> 1.0
        R2MotionEffect.WAVE -> 0.8
        R2MotionEffect.PING_PONG -> 1.15
        R2MotionEffect.CATHEDRAL -> 0.45
        R2MotionEffect.CONCERT_HALL -> 0.65
        R2MotionEffect.CAR -> 0.6
        R2MotionEffect.RAIN_ROOM -> 0.4
        R2MotionEffect.UNDERWATER -> 0.5
    }

    private fun effectSideScale(effect: R2MotionEffect): Float = when (effect) {
        R2MotionEffect.ORBIT, R2MotionEffect.WAVE, R2MotionEffect.PING_PONG -> 1f
        R2MotionEffect.CATHEDRAL -> 1.15f
        R2MotionEffect.CONCERT_HALL -> 1.1f
        R2MotionEffect.CAR -> 0.55f
        R2MotionEffect.RAIN_ROOM -> 1.05f
        R2MotionEffect.UNDERWATER -> 0.8f
    }

    private fun effectReverbScale(effect: R2MotionEffect): Float = when (effect) {
        R2MotionEffect.ORBIT, R2MotionEffect.WAVE -> 0.75f
        R2MotionEffect.PING_PONG -> 0.7f
        R2MotionEffect.CATHEDRAL -> 1.35f
        R2MotionEffect.CONCERT_HALL -> 1.1f
        R2MotionEffect.CAR -> 0.4f
        R2MotionEffect.RAIN_ROOM -> 0.95f
        R2MotionEffect.UNDERWATER -> 0.85f
    }

    private companion object {
        const val TWO_PI = 2.0 * PI
        const val MIN_RATE = 8_000
        const val MAX_RATE = 768_000
        const val TAIL_SECONDS = 4
        const val PHASE_WRAP = 10_000.0
        const val MIN_LFO_HZ = 0.03
        const val MAX_LFO_HZ = 0.85
        const val PARAM_TAU_SEC = 0.04f
        const val WET_DOWN_TAU_SEC = 0.8f
        const val SPATIAL_TAU_SEC = 0.25f
        const val SEND_TAU_SEC = 0.03f
        const val CHARACTER_TAU_SEC = 0.15f
        const val BASS_HZ = 100f
        const val TREBLE_HZ = 5_000f
        const val MAX_SHELF_DB = 16f
        const val SHELF_SLOPE = 0.9
        const val LOW_MID_HZ = 120f
        const val CAR_LP_HZ = 3_800f
        const val UNDERWATER_LP_HZ = 950f
        const val ECHO_MS = 280f
        const val ECHO_FEEDBACK = 0.58f
        const val PAN_SCALE = 1.4142 // sqrt(2): centre unity, hard pan full travel
        const val KNEE = 0.72f
        const val MAKEUP_GAIN = 1.18f
        const val COMB_COUNT = 4
        const val AP_COUNT = 2
        const val AP_GAIN = 0.5f
        const val STEREO_SPREAD_MS = 0.52f
        // Classic Schroeder/Freeverb spacings; the right side is offset so the
        // two rooms decorrelate instead of summing to one audible echo.
        val COMB_MS = floatArrayOf(35.31f, 36.67f, 33.81f, 32.24f)
        val AP_MS = floatArrayOf(5.10f, 12.61f)
    }
}

/** Direct-form-II-transposed biquad; coefficients shared, state per channel. */
private class R2Biquad {
    private var b0 = 1f
    private var b1 = 0f
    private var b2 = 0f
    private var a1 = 0f
    private var a2 = 0f
    private var z1 = 0f
    private var z2 = 0f

    fun setCoeffs(coeffs: FloatArray) {
        b0 = coeffs[0]
        b1 = coeffs[1]
        b2 = coeffs[2]
        a1 = coeffs[3]
        a2 = coeffs[4]
    }

    fun reset() {
        z1 = 0f
        z2 = 0f
    }

    fun process(x: Float): Float {
        val y = b0 * x + z1
        z1 = b1 * x - a1 * y + z2
        z2 = b2 * x - a2 * y
        return y
    }
}
