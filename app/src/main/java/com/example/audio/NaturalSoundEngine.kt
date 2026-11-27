package com.example.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.MediaPlayer
import com.example.model.NaturalSound
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * Real-time procedural natural soundscape synthesizer built on Android AudioTrack.
 * Generates 8 organic Weather & Animal acoustic scenes with dynamic weather-responsive
 * volume ramping and exact auto-stop duration (10 seconds default).
 */
class NaturalSoundEngine {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var playJob: Job? = null

    @Volatile
    private var activeTrack: AudioTrack? = null

    @Volatile
    private var activeMediaPlayer: MediaPlayer? = null

    fun play(
        sound: NaturalSound,
        durationSeconds: Int,
        isAlarmStream: Boolean,
        volumeAtSecond: (elapsedSec: Float) -> Float,
        onTick: (elapsedSec: Float, currentGain: Float) -> Unit = { _, _ -> },
        onComplete: () -> Unit = {}
    ) {
        stop()
        playJob = scope.launch {
            val sampleRate = 24_000
            val chunkSamples = 1024
            val minBufBytes = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(chunkSamples * 4)

            val attributes = AudioAttributes.Builder()
                .setUsage(
                    if (isAlarmStream) AudioAttributes.USAGE_ALARM
                    else AudioAttributes.USAGE_MEDIA
                )
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()

            val format = AudioFormat.Builder()
                .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                .setSampleRate(sampleRate)
                .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                .build()

            val track = try {
                AudioTrack.Builder()
                    .setAudioAttributes(attributes)
                    .setAudioFormat(format)
                    .setBufferSizeInBytes(minBufBytes)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()
            } catch (_: Throwable) {
                onComplete()
                return@launch
            }

            activeTrack = track
            val pcm = ShortArray(chunkSamples)
            val state = SynthState(sampleRate)

            try {
                track.play()
                val totalSamples = durationSeconds.coerceAtLeast(1) * sampleRate
                var renderedSamples = 0
                var lastTickReportedSec = -1f

                while (isActive && renderedSamples < totalSamples) {
                    val elapsedSec = renderedSamples.toFloat() / sampleRate.toFloat()
                    val gain = volumeAtSecond(elapsedSec).coerceIn(0f, 1f)

                    if (elapsedSec - lastTickReportedSec >= 0.15f || lastTickReportedSec < 0f) {
                        lastTickReportedSec = elapsedSec
                        onTick(elapsedSec, gain)
                    }

                    val samplesToRender = minOf(chunkSamples, totalSamples - renderedSamples)
                    for (i in 0 until samplesToRender) {
                        val t = (renderedSamples + i).toDouble() / sampleRate.toDouble()
                        val raw = renderSample(sound, t, state)
                        // Soft clip & apply smooth gain envelope
                        val shaped = kotlin.math.tanh(raw * 1.15) * gain
                        val sample16 = (shaped * Short.MAX_VALUE * 0.88).toInt()
                            .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                        pcm[i] = sample16.toShort()
                    }
                    track.write(pcm, 0, samplesToRender)
                    renderedSamples += samplesToRender
                }
            } catch (_: Throwable) {
                // Gracefully exit on track stop/release
            } finally {
                try {
                    track.stop()
                } catch (_: Throwable) {
                }
                try {
                    track.release()
                } catch (_: Throwable) {
                }
                if (activeTrack === track) {
                    activeTrack = null
                }
                if (isActive) {
                    onComplete()
                }
            }
        }
    }

    /**
     * Plays a user-imported custom music file with the same weather-responsive smooth volume
     * ramp and exact custom duration auto-silence. Falls back to Dawn Songbirds if missing.
     */
    fun playCustomAudio(
        filePath: String,
        durationSeconds: Int,
        isAlarmStream: Boolean,
        volumeAtSecond: (elapsedSec: Float) -> Float,
        onTick: (elapsedSec: Float, currentGain: Float) -> Unit = { _, _ -> },
        onComplete: () -> Unit = {}
    ) {
        val audioFile = File(filePath)
        if (!audioFile.exists() || !audioFile.canRead()) {
            play(
                sound = NaturalSound.DAWN_SONGBIRDS,
                durationSeconds = durationSeconds,
                isAlarmStream = isAlarmStream,
                volumeAtSecond = volumeAtSecond,
                onTick = onTick,
                onComplete = onComplete
            )
            return
        }

        stop()
        playJob = scope.launch {
            val attributes = AudioAttributes.Builder()
                .setUsage(
                    if (isAlarmStream) AudioAttributes.USAGE_ALARM
                    else AudioAttributes.USAGE_MEDIA
                )
                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                .build()

            val player = MediaPlayer()
            var started = false
            try {
                player.setAudioAttributes(attributes)
                player.setDataSource(audioFile.absolutePath)
                player.isLooping = true
                player.prepare()
                val initialGain = volumeAtSecond(0f).coerceIn(0f, 1f)
                player.setVolume(initialGain, initialGain)
                activeMediaPlayer = player
                player.start()
                started = true

                val totalMs = durationSeconds.coerceAtLeast(1) * 1_000L
                val startTime = System.currentTimeMillis()
                var lastTickReportedSec = -1f

                while (isActive) {
                    val elapsedMs = System.currentTimeMillis() - startTime
                    if (elapsedMs >= totalMs) break
                    val elapsedSec = elapsedMs / 1_000f
                    val gain = volumeAtSecond(elapsedSec).coerceIn(0f, 1f)
                    runCatching { player.setVolume(gain, gain) }

                    if (elapsedSec - lastTickReportedSec >= 0.15f || lastTickReportedSec < 0f) {
                        lastTickReportedSec = elapsedSec
                        onTick(elapsedSec, gain)
                    }
                    delay(60L)
                }
            } catch (_: Throwable) {
                if (!started && isActive) {
                    // Fallback to synthesized sound if codec/file fails
                    play(
                        sound = NaturalSound.DAWN_SONGBIRDS,
                        durationSeconds = durationSeconds,
                        isAlarmStream = isAlarmStream,
                        volumeAtSecond = volumeAtSecond,
                        onTick = onTick,
                        onComplete = onComplete
                    )
                    return@launch
                }
            } finally {
                runCatching { if (player.isPlaying) player.stop() }
                runCatching { player.release() }
                if (activeMediaPlayer === player) {
                    activeMediaPlayer = null
                }
                if (isActive && started) {
                    onComplete()
                }
            }
        }
    }

    fun stop() {
        playJob?.cancel()
        playJob = null
        activeTrack?.let { track ->
            try {
                track.pause()
                track.flush()
                track.stop()
            } catch (_: Throwable) {
            }
            try {
                track.release()
            } catch (_: Throwable) {
            }
        }
        activeTrack = null

        activeMediaPlayer?.let { player ->
            runCatching { if (player.isPlaying) player.stop() }
            runCatching { player.release() }
        }
        activeMediaPlayer = null
    }

    private class SynthState(val sampleRate: Int) {
        val rng = Random(System.nanoTime())
        // Pink noise filter registers
        var b0 = 0.0
        var b1 = 0.0
        var b2 = 0.0
        var b3 = 0.0
        var b4 = 0.0
        var b5 = 0.0
        var b6 = 0.0
        // Simple low-pass & bandpass state variables
        var lp1 = 0.0
        var lp2 = 0.0
        var bp1 = 0.0
        var bp2 = 0.0
        var brown = 0.0
        // Droplet / bird / owl timers
        var dropPhase = 0.0
        var dropFreq = 1200.0
        var dropAmp = 0.0
        var birdPhase = 0.0
        var nextBirdTime = 0.35
        var birdStart = 0.35
        var birdDuration = 0.45
        var birdBaseFreq = 2400.0
        var birdPattern = 0

        fun nextWhite(): Double = rng.nextDouble() * 2.0 - 1.0

        fun nextPink(): Double {
            val white = nextWhite()
            b0 = 0.99886 * b0 + white * 0.0555179
            b1 = 0.99332 * b1 + white * 0.0750759
            b2 = 0.96900 * b2 + white * 0.1538520
            b3 = 0.86650 * b3 + white * 0.3104856
            b4 = 0.55000 * b4 + white * 0.5329522
            b5 = -0.7616 * b5 - white * 0.0168980
            val pink = (b0 + b1 + b2 + b3 + b4 + b5 + b6 + white * 0.5362) * 0.11
            b6 = white * 0.115926
            return pink
        }

        fun nextBrown(): Double {
            brown = (brown + nextWhite() * 0.04).coerceIn(-1.0, 1.0)
            return brown * 0.85
        }
    }

    private fun renderSample(sound: NaturalSound, t: Double, s: SynthState): Double {
        return when (sound) {
            NaturalSound.GENTLE_RAIN -> {
                val pink = s.nextPink()
                s.lp1 += 0.22 * (pink - s.lp1)
                val highRain = (pink - s.lp1) * 0.38
                val rainBed = s.lp1 * 0.65 + highRain

                // Occasional gentle raindrop plinks
                if (s.dropAmp < 0.002 && s.rng.nextDouble() < 0.00022) {
                    s.dropAmp = 0.22 + s.rng.nextDouble() * 0.16
                    s.dropFreq = 900.0 + s.rng.nextDouble() * 900.0
                    s.dropPhase = 0.0
                }
                var drop = 0.0
                if (s.dropAmp > 0.001) {
                    s.dropPhase += 2.0 * PI * s.dropFreq / s.sampleRate
                    drop = sin(s.dropPhase) * s.dropAmp
                    s.dropAmp *= 0.9982
                    s.dropFreq *= 1.00018
                }
                (rainBed + drop) * 0.85
            }

            NaturalSound.DISTANT_THUNDER -> {
                val rain = s.nextPink() * 0.45
                val brown = s.nextBrown()
                s.lp1 += 0.018 * (brown - s.lp1)
                // Periodic rolling thunder swell every ~4.5 seconds
                val swellCycle = (t % 4.6) / 4.6
                val thunderEnv = exp(-((swellCycle - 0.35) * (swellCycle - 0.35)) / 0.045)
                val rumble = s.lp1 * (0.35 + 1.35 * thunderEnv) * (0.75 + 0.25 * sin(2.0 * PI * 3.2 * t))
                (rain + rumble) * 0.9
            }

            NaturalSound.OCEAN_SURF -> {
                val pink = s.nextPink()
                // Breathing surf wave cycle (~6.5s per wave)
                val waveEnv = 0.28 + 0.72 * (0.5 - 0.5 * cos(2.0 * PI * t / 6.5))
                val cutoff = 0.06 + 0.22 * waveEnv
                s.lp1 += cutoff * (pink - s.lp1)
                val surfFoam = (pink - s.lp1) * waveEnv * 0.32
                (s.lp1 * waveEnv * 1.15 + surfFoam) * 0.85
            }

            NaturalSound.ALPINE_WIND -> {
                val white = s.nextWhite()
                // Two sweeping resonant filters simulating pine wind
                val gust1 = 0.5 + 0.5 * sin(2.0 * PI * 0.18 * t)
                val gust2 = 0.5 + 0.5 * sin(2.0 * PI * 0.11 * t + 1.4)
                val f1 = 220.0 + 340.0 * gust1
                val f2 = 420.0 + 380.0 * gust2
                val w1 = 2.0 * PI * f1 / s.sampleRate
                val w2 = 2.0 * PI * f2 / s.sampleRate
                s.bp1 += w1 * (white * 0.25 - s.bp1 * 0.18 - s.lp1)
                s.lp1 += w1 * s.bp1
                s.bp2 += w2 * (white * 0.18 - s.bp2 * 0.22 - s.lp2)
                s.lp2 += w2 * s.bp2
                (s.bp1 * (0.45 + 0.55 * gust1) + s.bp2 * (0.3 + 0.5 * gust2)) * 0.72
            }

            NaturalSound.DAWN_SONGBIRDS -> {
                // Soft morning breeze bed
                val breeze = s.nextPink() * 0.14
                s.lp1 += 0.08 * (breeze - s.lp1)

                // Schedule natural melodic bird phrases
                if (t >= s.nextBirdTime) {
                    s.birdStart = t
                    s.birdDuration = 0.32 + s.rng.nextDouble() * 0.42
                    s.birdBaseFreq = 2200.0 + s.rng.nextDouble() * 1400.0
                    s.birdPattern = s.rng.nextInt(3)
                    s.nextBirdTime = t + s.birdDuration + 0.22 + s.rng.nextDouble() * 0.65
                }

                val dt = t - s.birdStart
                var bird = 0.0
                if (dt in 0.0..s.birdDuration) {
                    val u = dt / s.birdDuration
                    val env = sin(PI * u) * sin(PI * u)
                    val freq = when (s.birdPattern) {
                        0 -> s.birdBaseFreq * (1.0 + 0.28 * sin(PI * u) + 0.06 * sin(2.0 * PI * 22.0 * dt))
                        1 -> s.birdBaseFreq * (1.15 - 0.32 * u) + 180.0 * sin(2.0 * PI * 16.0 * dt)
                        else -> {
                            // Two-note cheerful robin call
                            val note = if (u < 0.45) 1.0 else 1.24
                            s.birdBaseFreq * note + 110.0 * sin(2.0 * PI * 12.0 * dt)
                        }
                    }
                    s.birdPhase += 2.0 * PI * freq / s.sampleRate
                    val harmonic = 0.75 * sin(s.birdPhase) + 0.20 * sin(2.0 * s.birdPhase)
                    bird = harmonic * env * 0.46
                }
                s.lp1 + bird
            }

            NaturalSound.BROOK_CRICKETS -> {
                // Bubbling brook
                val pink = s.nextPink()
                val bubbleMod = 0.65 + 0.35 * sin(2.0 * PI * 2.4 * t) * cos(2.0 * PI * 1.1 * t)
                s.lp1 += (0.14 + 0.10 * bubbleMod) * (pink - s.lp1)
                val brook = s.lp1 * 0.55

                // Gentle rhythmic meadow cricket pulses
                val chirpCycle = t % 1.35
                val cricket = if (chirpCycle < 0.48) {
                    val pulse = 0.5 + 0.5 * sin(2.0 * PI * 26.0 * chirpCycle)
                    val env = sin(PI * (chirpCycle / 0.48))
                    val carrier = 0.65 * sin(2.0 * PI * 3950.0 * t) + 0.35 * sin(2.0 * PI * 4220.0 * t)
                    carrier * pulse * env * 0.20
                } else {
                    0.0
                }
                brook + cricket
            }

            NaturalSound.MEADOW_DOVES -> {
                val meadowBreeze = s.nextPink() * 0.16
                s.lp1 += 0.06 * (meadowBreeze - s.lp1)

                // Soft morning dove 3-coo motif every ~3.2 seconds
                val cycle = t % 3.2
                var coo = 0.0
                val segments = arrayOf(
                    Triple(0.25, 0.75, 455.0),
                    Triple(0.88, 1.32, 515.0),
                    Triple(1.42, 2.05, 435.0)
                )
                for ((start, end, baseF) in segments) {
                    if (cycle in start..end) {
                        val u = (cycle - start) / (end - start)
                        val env = sin(PI * u)
                        val glide = baseF * (1.0 + 0.045 * sin(PI * u) - 0.03 * u)
                        s.birdPhase += 2.0 * PI * glide / s.sampleRate
                        coo = (0.82 * sin(s.birdPhase) + 0.14 * sin(2.0 * s.birdPhase)) * env * 0.42
                    }
                }
                s.lp1 + coo
            }

            NaturalSound.WOODLAND_OWL -> {
                val leaves = s.nextPink() * 0.15
                s.lp1 += 0.09 * (leaves - s.lp1)

                // Gentle predawn woodland owl hoot pair every ~3.6 seconds
                val cycle = t % 3.6
                var hoot = 0.0
                if (cycle in 0.40..0.95) {
                    val u = (cycle - 0.40) / 0.55
                    val env = sin(PI * u)
                    val freq = 378.0 - 22.0 * u
                    s.birdPhase += 2.0 * PI * freq / s.sampleRate
                    hoot = (0.88 * sin(s.birdPhase) + 0.12 * sin(2.0 * s.birdPhase)) * env * 0.46
                } else if (cycle in 1.25..2.05) {
                    val u = (cycle - 1.25) / 0.80
                    val env = sin(PI * u)
                    val freq = 345.0 - 30.0 * u
                    s.birdPhase += 2.0 * PI * freq / s.sampleRate
                    hoot = (0.88 * sin(s.birdPhase) + 0.12 * sin(2.0 * s.birdPhase)) * env * 0.44
                }
                s.lp1 + hoot
            }

            // --- Farm & Pasture Animals ---
            NaturalSound.PASTURE_COWS -> {
                val pastureBreeze = s.nextPink() * 0.14
                s.lp1 += 0.06 * (pastureBreeze - s.lp1)
                // Warm low resonant "Moooo" every ~3.4s with nasal harmonic formants
                val cycle = t % 3.4
                var moo = 0.0
                if (cycle in 0.25..2.15) {
                    val u = (cycle - 0.25) / 1.90
                    val env = sin(PI * u) * (0.85 + 0.15 * sin(2.0 * PI * 4.5 * cycle))
                    val f0 = 132.0 + 24.0 * sin(PI * u) - 28.0 * u * u
                    s.birdPhase += 2.0 * PI * f0 / s.sampleRate
                    val rawVoice = 0.50 * sin(s.birdPhase) +
                        0.32 * sin(2.0 * s.birdPhase) +
                        0.22 * sin(3.0 * s.birdPhase) +
                        0.12 * sin(4.0 * s.birdPhase)
                    s.lp2 += 0.14 * (rawVoice - s.lp2)
                    moo = s.lp2 * env * 0.62
                }
                s.lp1 + moo
            }

            NaturalSound.MEADOW_SHEEP -> {
                val meadowWind = s.nextPink() * 0.13
                s.lp1 += 0.07 * (meadowWind - s.lp1)
                // Classic gentle sheep "Baa-aa-a" with rapid ~24 Hz bleat vibrato
                val cycle = t % 2.9
                var bleat = 0.0
                if (cycle in 0.20..1.35) {
                    val u = (cycle - 0.20) / 1.15
                    val env = sin(PI * u)
                    val bleatTremolo = 0.55 + 0.45 * sin(2.0 * PI * 24.0 * cycle)
                    val f0 = 335.0 + 45.0 * sin(PI * u) - 40.0 * u + 14.0 * sin(2.0 * PI * 24.0 * cycle)
                    s.birdPhase += 2.0 * PI * f0 / s.sampleRate
                    val nasal = 0.48 * sin(s.birdPhase) +
                        0.30 * sin(2.0 * s.birdPhase) +
                        0.18 * sin(3.0 * s.birdPhase)
                    bleat = nasal * env * bleatTremolo * 0.48
                }
                s.lp1 + bleat
            }

            NaturalSound.MORNING_ROOSTER -> {
                val farmDawn = s.nextPink() * 0.12
                s.lp1 += 0.07 * (farmDawn - s.lp1)
                // Iconic 4-syllable sunrise rooster crow every ~4.2s
                val cycle = t % 4.2
                var crow = 0.0
                val freqAndEnv: Pair<Double, Double>? = when {
                    cycle in 0.25..0.52 -> {
                        val u = (cycle - 0.25) / 0.27
                        (740.0 + 180.0 * u) to sin(PI * u)
                    }
                    cycle in 0.58..0.85 -> {
                        val u = (cycle - 0.58) / 0.27
                        (1020.0 + 160.0 * sin(PI * u)) to sin(PI * u)
                    }
                    cycle in 0.90..1.18 -> {
                        val u = (cycle - 0.90) / 0.28
                        (880.0 + 120.0 * u) to sin(PI * u)
                    }
                    cycle in 1.24..2.35 -> {
                        val u = (cycle - 1.24) / 1.11
                        (1380.0 - 380.0 * u + 28.0 * sin(2.0 * PI * 18.0 * cycle)) to sin(PI * u)
                    }
                    else -> null
                }
                if (freqAndEnv != null) {
                    val (f0, env) = freqAndEnv
                    s.birdPhase += 2.0 * PI * f0 / s.sampleRate
                    val bright = 0.55 * sin(s.birdPhase) + 0.30 * sin(2.0 * s.birdPhase) + 0.15 * sin(3.0 * s.birdPhase)
                    crow = bright * env * 0.44
                }
                s.lp1 + crow
            }

            NaturalSound.BARNYARD_GOATS -> {
                val hillBreeze = s.nextPink() * 0.14
                s.lp1 += 0.08 * (hillBreeze - s.lp1)
                // Playful higher-pitched goat bleats with lively ~31 Hz flutter
                val cycle = t % 2.6
                var bleat = 0.0
                if (cycle in 0.20..1.05 || cycle in 1.35..1.85) {
                    val isFirst = cycle < 1.2
                    val u = if (isFirst) (cycle - 0.20) / 0.85 else (cycle - 1.35) / 0.50
                    val env = sin(PI * u)
                    val flutter = 0.50 + 0.50 * sin(2.0 * PI * 31.0 * cycle)
                    val f0 = (if (isFirst) 450.0 else 510.0) - 55.0 * u + 18.0 * sin(2.0 * PI * 31.0 * cycle)
                    s.birdPhase += 2.0 * PI * f0 / s.sampleRate
                    val voice = 0.50 * sin(s.birdPhase) + 0.32 * sin(2.0 * s.birdPhase) + 0.16 * sin(3.0 * s.birdPhase)
                    bleat = voice * env * flutter * 0.44
                }
                s.lp1 + bleat
            }

            NaturalSound.FARM_DUCKS -> {
                val pondRipples = s.nextPink() * 0.24
                s.lp1 += 0.14 * (pondRipples - s.lp1)
                // Cheerful 3-quack mallard phrase every ~2.6s
                val cycle = t % 2.6
                var quack = 0.0
                val starts = doubleArrayOf(0.25, 0.58, 0.92)
                for (st in starts) {
                    if (cycle in st..(st + 0.22)) {
                        val u = (cycle - st) / 0.22
                        val env = sin(PI * u) * exp(-u * 1.1)
                        val f0 = 640.0 + 180.0 * sin(PI * u) - 120.0 * u
                        s.birdPhase += 2.0 * PI * f0 / s.sampleRate
                        val raspy = 0.45 * sin(s.birdPhase) + 0.35 * sin(2.0 * s.birdPhase) + 0.20 * sin(3.0 * s.birdPhase)
                        quack = raspy * env * 0.52
                    }
                }
                s.lp1 * 0.6 + quack
            }

            NaturalSound.COUNTRY_HORSE -> {
                val breeze = s.nextPink() * 0.14
                s.lp1 += 0.06 * (breeze - s.lp1)
                // Melodic descending whinny every ~3.8s
                val cycle = t % 3.8
                var neigh = 0.0
                if (cycle in 0.30..1.75) {
                    val u = (cycle - 0.30) / 1.45
                    val env = sin(PI * u)
                    val flutter = 0.65 + 0.35 * sin(2.0 * PI * 19.0 * cycle)
                    val f0 = 1040.0 * (1.0 - 0.58 * u) + 55.0 * sin(2.0 * PI * 19.0 * cycle)
                    s.birdPhase += 2.0 * PI * f0 / s.sampleRate
                    val tone = 0.58 * sin(s.birdPhase) + 0.28 * sin(2.0 * s.birdPhase) + 0.14 * sin(3.0 * s.birdPhase)
                    neigh = tone * env * flutter * 0.44
                }
                s.lp1 + neigh
            }

            NaturalSound.FARM_PIGS -> {
                val strawRustle = s.nextPink() * 0.16
                s.lp1 += 0.12 * (strawRustle - s.lp1)
                // Friendly pair of warm low oinks every ~2.2s
                val cycle = t % 2.2
                var oink = 0.0
                val starts = doubleArrayOf(0.25, 0.72)
                for (st in starts) {
                    if (cycle in st..(st + 0.26)) {
                        val u = (cycle - st) / 0.26
                        val env = sin(PI * u)
                        val f0 = 185.0 + 110.0 * u - 40.0 * u * u
                        s.birdPhase += 2.0 * PI * f0 / s.sampleRate
                        val grunty = (0.55 * sin(s.birdPhase) + 0.30 * sin(2.0 * s.birdPhase) + 0.15 * s.nextPink())
                        oink = grunty * env * 0.56
                    }
                }
                s.lp1 * 0.7 + oink
            }

            NaturalSound.CLUCKING_CHICKENS -> {
                val coopBed = s.nextPink() * 0.12
                s.lp1 += 0.09 * (coopBed - s.lp1)
                // Gentle staccato clucking phrases every ~2.1s
                val cycle = t % 2.1
                var cluck = 0.0
                val clucks = doubleArrayOf(0.18, 0.42, 0.66, 1.02)
                for ((idx, st) in clucks.withIndex()) {
                    val dur = if (idx == 3) 0.22 else 0.13
                    if (cycle in st..(st + dur)) {
                        val u = (cycle - st) / dur
                        val env = sin(PI * u)
                        val f0 = (if (idx == 3) 560.0 else 430.0) + 140.0 * sin(PI * u)
                        s.birdPhase += 2.0 * PI * f0 / s.sampleRate
                        cluck = (0.65 * sin(s.birdPhase) + 0.25 * sin(2.0 * s.birdPhase)) * env * 0.44
                    }
                }
                s.lp1 + cluck
            }

            NaturalSound.FRIENDLY_DOG -> {
                val yardAir = s.nextPink() * 0.13
                s.lp1 += 0.07 * (yardAir - s.lp1)
                // Warm muffled double "woof-woof" every ~3.2s
                val cycle = t % 3.2
                var bark = 0.0
                val starts = doubleArrayOf(0.35, 0.85)
                for (st in starts) {
                    if (cycle in st..(st + 0.24)) {
                        val u = (cycle - st) / 0.24
                        val env = sin(PI * u) * exp(-u * 1.4)
                        val f0 = 360.0 - 135.0 * u
                        s.birdPhase += 2.0 * PI * f0 / s.sampleRate
                        val raw = 0.55 * sin(s.birdPhase) + 0.30 * sin(2.0 * s.birdPhase) + 0.15 * s.nextPink()
                        s.lp2 += 0.18 * (raw - s.lp2)
                        bark = s.lp2 * env * 0.65
                    }
                }
                s.lp1 + bark
            }

            NaturalSound.PURRING_CAT -> {
                // Continuous soothing 26 Hz purr + soft melodic meow every ~4.0s
                val purrBreath = 0.65 + 0.35 * sin(2.0 * PI * 0.42 * t)
                val purrPulse = 0.5 + 0.5 * sin(2.0 * PI * 26.0 * t)
                val purrNoise = s.nextBrown() * 0.35 + sin(2.0 * PI * 52.0 * t) * 0.25
                s.lp1 += 0.09 * (purrNoise - s.lp1)
                val purr = s.lp1 * purrPulse * purrBreath * 0.55

                val cycle = t % 4.0
                var meow = 0.0
                if (cycle in 1.20..2.10) {
                    val u = (cycle - 1.20) / 0.90
                    val env = sin(PI * u)
                    val f0 = 510.0 + 230.0 * sin(PI * u) - 90.0 * u
                    s.birdPhase += 2.0 * PI * f0 / s.sampleRate
                    meow = (0.72 * sin(s.birdPhase) + 0.22 * sin(2.0 * s.birdPhase)) * env * 0.34
                }
                purr + meow
            }

            // --- Additional Birds ---
            NaturalSound.COASTAL_SEAGULLS -> {
                val pink = s.nextPink()
                val waveEnv = 0.25 + 0.55 * (0.5 - 0.5 * cos(2.0 * PI * t / 6.0))
                s.lp1 += (0.08 + 0.14 * waveEnv) * (pink - s.lp1)
                val surf = s.lp1 * waveEnv * 0.55

                val cycle = t % 3.1
                var gull = 0.0
                if (cycle in 0.35..1.15) {
                    val u = (cycle - 0.35) / 0.80
                    val env = sin(PI * u)
                    val f0 = 1520.0 + 480.0 * sin(PI * u) - 520.0 * u
                    s.birdPhase += 2.0 * PI * f0 / s.sampleRate
                    gull = (0.68 * sin(s.birdPhase) + 0.24 * sin(2.0 * s.birdPhase)) * env * 0.36
                }
                surf + gull
            }

            NaturalSound.FOREST_WOODPECKER -> {
                val canopy = s.nextPink() * 0.16
                s.lp1 += 0.08 * (canopy - s.lp1)
                // Crisp rhythmic cedar drumming burst (14 taps/sec for 0.65s every 2.8s)
                val cycle = t % 2.8
                var tap = 0.0
                if (cycle in 0.30..0.95) {
                    val beat = (cycle - 0.30) % 0.072
                    val env = exp(-beat * 58.0)
                    val wood = sin(2.0 * PI * 680.0 * beat) * 0.7 + sin(2.0 * PI * 1340.0 * beat) * 0.3
                    tap = wood * env * 0.55
                }
                s.lp1 + tap
            }

            NaturalSound.LAKE_LOON -> {
                val lakeAir = s.nextPink() * 0.16
                s.lp1 += 0.06 * (lakeAir - s.lp1)
                // Pure haunting loon wail every ~4.5s
                val cycle = t % 4.5
                var wail = 0.0
                if (cycle in 0.50..2.30) {
                    val u = (cycle - 0.50) / 1.80
                    val env = sin(PI * u)
                    val f0 = when {
                        u < 0.35 -> 670.0 + 280.0 * (u / 0.35)
                        u < 0.68 -> 950.0 - 140.0 * ((u - 0.35) / 0.33)
                        else -> 810.0 - 110.0 * ((u - 0.68) / 0.32)
                    }
                    s.birdPhase += 2.0 * PI * f0 / s.sampleRate
                    wail = (0.88 * sin(s.birdPhase) + 0.10 * sin(2.0 * s.birdPhase)) * env * 0.42
                }
                s.lp1 + wail
            }

            // --- Wild, Forest & Jungle Animals ---
            NaturalSound.JUNGLE_MONKEYS -> {
                val jungleRainLeaves = s.nextPink() * 0.22
                s.lp1 += 0.14 * (jungleRainLeaves - s.lp1)
                // Playful rhythmic monkey "ooh-ooh-aah-aah!" calls in banana trees every ~2.4s
                val cycle = t % 2.4
                var call = 0.0
                val notes = arrayOf(
                    Triple(0.15, 0.36, 620.0),
                    Triple(0.42, 0.64, 780.0),
                    Triple(0.72, 1.02, 1080.0),
                    Triple(1.10, 1.42, 920.0)
                )
                for ((st, en, baseF) in notes) {
                    if (cycle in st..en) {
                        val u = (cycle - st) / (en - st)
                        val env = sin(PI * u)
                        val f0 = baseF * (1.0 + 0.28 * sin(PI * u))
                        s.birdPhase += 2.0 * PI * f0 / s.sampleRate
                        call = (0.62 * sin(s.birdPhase) + 0.26 * sin(2.0 * s.birdPhase) + 0.12 * sin(3.0 * s.birdPhase)) * env * 0.44
                    }
                }
                s.lp1 * 0.65 + call
            }

            NaturalSound.TIMBER_WOLVES -> {
                val nightWind = s.nextPink() * 0.18
                s.lp1 += 0.05 * (nightWind - s.lp1)
                // Long sweeping alpine wolf howl every ~4.8s
                val cycle = t % 4.8
                var howl = 0.0
                if (cycle in 0.40..3.10) {
                    val u = (cycle - 0.40) / 2.70
                    val env = sin(PI * u)
                    val f0 = 330.0 + 210.0 * sin(PI * u * 0.85) + 12.0 * sin(2.0 * PI * 5.0 * cycle)
                    s.birdPhase += 2.0 * PI * f0 / s.sampleRate
                    howl = (0.78 * sin(s.birdPhase) + 0.18 * sin(2.0 * s.birdPhase)) * env * 0.44
                }
                s.lp1 + howl
            }

            NaturalSound.SAVANNAH_ELEPHANTS -> {
                val plainsWind = s.nextPink() * 0.15
                s.lp1 += 0.06 * (plainsWind - s.lp1)
                // Warm brassy distant elephant trumpet every ~4.2s
                val cycle = t % 4.2
                var trumpet = 0.0
                if (cycle in 0.40..1.85) {
                    val u = (cycle - 0.40) / 1.45
                    val env = sin(PI * u)
                    val f0 = 370.0 + 440.0 * sin(PI * u * 0.9) - 160.0 * u * u
                    s.birdPhase += 2.0 * PI * f0 / s.sampleRate
                    val brass = 0.44 * sin(s.birdPhase) +
                        0.30 * sin(2.0 * s.birdPhase) +
                        0.18 * sin(3.0 * s.birdPhase) +
                        0.10 * sin(4.0 * s.birdPhase)
                    trumpet = brass * env * 0.46
                }
                s.lp1 + trumpet
            }

            NaturalSound.SAVANNAH_LIONS -> {
                val dawnAir = s.nextPink() * 0.14
                s.lp1 += 0.05 * (dawnAir - s.lp1)
                // Deep velvety savannah lion rumble every ~4.0s
                val cycle = t % 4.0
                var roar = 0.0
                if (cycle in 0.30..2.30) {
                    val u = (cycle - 0.30) / 2.0
                    val env = sin(PI * u)
                    val f0 = 112.0 + 26.0 * sin(PI * u) - 34.0 * u
                    s.birdPhase += 2.0 * PI * f0 / s.sampleRate
                    val gravel = (0.55 * sin(s.birdPhase) + 0.30 * sin(2.0 * s.birdPhase) + 0.25 * s.nextBrown())
                    s.lp2 += 0.10 * (gravel - s.lp2)
                    roar = s.lp2 * env * 0.72
                }
                s.lp1 + roar
            }

            NaturalSound.JUNGLE_PARROTS -> {
                val canopyMist = s.nextPink() * 0.18
                s.lp1 += 0.11 * (canopyMist - s.lp1)
                // Cheerful bright macaw pairs every ~2.5s
                val cycle = t % 2.5
                var squawk = 0.0
                val starts = doubleArrayOf(0.25, 0.78)
                for ((idx, st) in starts.withIndex()) {
                    if (cycle in st..(st + 0.32)) {
                        val u = (cycle - st) / 0.32
                        val env = sin(PI * u)
                        val f0 = (if (idx == 0) 1180.0 else 1360.0) - 240.0 * u + 45.0 * sin(2.0 * PI * 35.0 * cycle)
                        s.birdPhase += 2.0 * PI * f0 / s.sampleRate
                        squawk = (0.52 * sin(s.birdPhase) + 0.30 * sin(2.0 * s.birdPhase) + 0.18 * sin(3.0 * s.birdPhase)) * env * 0.38
                    }
                }
                s.lp1 * 0.7 + squawk
            }

            // --- Water, Pond & Meadow Insects ---
            NaturalSound.POND_FROGS -> {
                val pondWater = s.nextPink() * 0.18
                s.lp1 += 0.10 * (pondWater - s.lp1)
                // Deep rhythmic bullfrog croak + gentle spring peeper chirp
                val cycle = t % 2.6
                var frog = 0.0
                if (cycle in 0.20..0.75) {
                    val u = (cycle - 0.20) / 0.55
                    val env = sin(PI * u)
                    val pulse = 0.55 + 0.45 * sin(2.0 * PI * 36.0 * cycle)
                    val f0 = 135.0 + 35.0 * sin(PI * u)
                    s.birdPhase += 2.0 * PI * f0 / s.sampleRate
                    frog = (0.65 * sin(s.birdPhase) + 0.35 * sin(2.0 * s.birdPhase)) * env * pulse * 0.52
                } else if (cycle in 1.25..1.45 || cycle in 1.65..1.85) {
                    val st = if (cycle < 1.55) 1.25 else 1.65
                    val u = (cycle - st) / 0.20
                    val env = sin(PI * u)
                    val f0 = 2450.0 + 380.0 * u
                    s.birdPhase += 2.0 * PI * f0 / s.sampleRate
                    frog = sin(s.birdPhase) * env * 0.26
                }
                s.lp1 * 0.65 + frog
            }

            NaturalSound.OCEAN_WHALES -> {
                val deepSea = s.nextBrown() * 0.28
                s.lp1 += 0.03 * (deepSea - s.lp1)
                // Ethereal gliding humpback whale song every ~5.0s
                val cycle = t % 5.0
                var song = 0.0
                if (cycle in 0.30..4.20) {
                    val u = (cycle - 0.30) / 3.90
                    val env = sin(PI * u)
                    val f0 = 180.0 + 220.0 * sin(PI * u) * sin(PI * u * 0.7)
                    s.birdPhase += 2.0 * PI * f0 / s.sampleRate
                    song = (0.80 * sin(s.birdPhase) + 0.16 * sin(2.0 * s.birdPhase)) * env * 0.46
                }
                s.lp1 + song
            }

            NaturalSound.PLAYFUL_DOLPHINS -> {
                val seaWash = s.nextPink() * 0.18
                s.lp1 += 0.09 * (seaWash - s.lp1)
                // Joyful rising/swooping dolphin whistles every ~2.2s
                val cycle = t % 2.2
                var whistle = 0.0
                if (cycle in 0.25..0.95) {
                    val u = (cycle - 0.25) / 0.70
                    val env = sin(PI * u)
                    val f0 = 2600.0 + 1450.0 * sin(PI * u) + 320.0 * sin(2.0 * PI * 7.0 * cycle)
                    s.birdPhase += 2.0 * PI * f0 / s.sampleRate
                    whistle = sin(s.birdPhase) * env * 0.30
                }
                s.lp1 * 0.65 + whistle
            }

            NaturalSound.SUMMER_CICADAS -> {
                val warmAir = s.nextPink() * 0.12
                s.lp1 += 0.06 * (warmAir - s.lp1)
                // Sun-warmed breathing cicada chorus wave (~3.4s rise & fall)
                val swell = 0.28 + 0.72 * (0.5 - 0.5 * cos(2.0 * PI * t / 3.4))
                val shimmer = 0.65 + 0.35 * sin(2.0 * PI * 28.0 * t)
                val carrier = 0.55 * sin(2.0 * PI * 3850.0 * t) + 0.45 * sin(2.0 * PI * 4280.0 * t)
                s.lp1 + carrier * swell * shimmer * 0.22
            }

            NaturalSound.WILD_BEES -> {
                val meadowBreeze = s.nextPink() * 0.14
                s.lp1 += 0.06 * (meadowBreeze - s.lp1)
                // Gentle drifting honeybee hum in clover
                val drift = 0.45 + 0.55 * (0.5 + 0.5 * sin(2.0 * PI * 0.35 * t))
                val f0 = 205.0 + 18.0 * sin(2.0 * PI * 0.55 * t)
                s.birdPhase += 2.0 * PI * f0 / s.sampleRate
                val buzz = (0.45 * sin(s.birdPhase) + 0.30 * sin(2.0 * s.birdPhase) + 0.15 * sin(3.0 * s.birdPhase)) * drift * 0.28
                s.lp1 + buzz
            }
        }
    }
}
