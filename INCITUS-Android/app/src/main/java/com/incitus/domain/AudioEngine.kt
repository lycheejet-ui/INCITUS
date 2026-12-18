package com.incitus.domain

import android.content.Context
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import kotlin.random.Random

/**
 * 单条音轨抽象。抽成接口后 [AudioEngine] 可在 JVM 单测中用假实现验证播放事件表。
 */
interface AudioTrack {
    fun play(assetName: String)
    fun stop()
    fun release()
    fun isActive(): Boolean = false
}

/**
 * Media3 ExoPlayer 实现。资源走 `asset:///audio/<name>.ogg`。
 */
class ExoAudioTrack(context: Context) : AudioTrack {

    private val appContext = context.applicationContext
    private var player: ExoPlayer? = null

    private fun ensurePlayer(): ExoPlayer {
        player?.let { return it }
        val attributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_SPEECH)
            .build()
        val created = ExoPlayer.Builder(appContext).build().apply {
            // 双轨并行播放,不参与音频焦点抢占
            setAudioAttributes(attributes, false)
            volume = 1f
        }
        player = created
        return created
    }

    override fun play(assetName: String) {
        val p = ensurePlayer()
        runCatching {
            p.stop()
            p.clearMediaItems()
            p.setMediaItem(MediaItem.fromUri("asset:///audio/$assetName.ogg"))
            p.prepare()
            p.play()
        }
    }

    override fun stop() {
        runCatching { player?.stop() }
    }

    override fun release() {
        runCatching { player?.release() }
        player = null
    }

    override fun isActive(): Boolean {
        val p = player ?: return false
        return p.isPlaying ||
            p.playbackState == Player.STATE_BUFFERING ||
            (p.playbackState == Player.STATE_READY && p.playWhenReady)
    }
}

/**
 * 双轨音频引擎(§9.2)。
 *
 *  Track A:动作名 V01-V17 + C 组系统提示(休息 / 倒计时 / 开始 / 结束)
 *  Track B:动作要点 V18-V34 + 鼓励语 cheer + 半程提示(延迟 2s 入场,避免与动作名重叠)
 *
 * tick 事件表见文档 §9.2。所有播放在 [enabled] 为 false 时静默。
 */
class AudioEngine(
    private val trackA: AudioTrack,
    private val trackB: AudioTrack,
    private val random: Random = Random.Default,
    private val halfwaySec: Int = HALFWAY_SEC
) {

    companion object {
        /** 785s 的半程点(§9.2:第 390-394s 区间)。 */
        const val HALFWAY_SEC = 392
        const val TIP_DELAY_SEC = 2
    }

    var enabled: Boolean = true
        set(value) {
            if (field == value) return
            field = value
            if (!value) stop()
        }

    private var lastKey: String? = null
    private var halfwayPlayed = false

    /** 记录已播放的音频名,便于单测断言。 */
    val playedA: MutableList<String> = mutableListOf()
    val playedB: MutableList<String> = mutableListOf()

    fun reset() {
        lastKey = null
        halfwayPlayed = false
        playedA.clear()
        playedB.clear()
    }

    fun onTick(state: WorkoutState) {
        if (!enabled) return
        if (state.phase == WorkoutPhase.IDLE) return
        if (state.isPaused) return

        // 半程提示独立于阶段,只播一次;训练结束时不再补播
        if (!halfwayPlayed && halfwaySec > 0 && state.phase != WorkoutPhase.FINISHED &&
            state.totalElapsed >= halfwaySec
        ) {
            halfwayPlayed = true
            playB("workout_halfway")
        }

        val key = when (state.phase) {
            WorkoutPhase.PRE_START -> "pre:${state.elapsedInPhase}"
            WorkoutPhase.EXERCISE -> "ex:${state.currentExerciseIndex}:${state.elapsedInPhase}"
            WorkoutPhase.REST -> "rest:${state.currentExerciseIndex}:${state.elapsedInPhase}"
            WorkoutPhase.FINISHED -> "fin:${state.totalElapsed}"
            WorkoutPhase.IDLE -> return
        }
        if (key == lastKey) return
        lastKey = key

        when (state.phase) {
            WorkoutPhase.PRE_START -> {
                if (state.elapsedInPhase == 0) playA("workout_start")
            }

            WorkoutPhase.EXERCISE -> {
                val prefix = state.currentExercise.audioPrefix
                when (state.elapsedInPhase) {
                    0 -> playA("name_$prefix")
                    TIP_DELAY_SEC -> playB("tip_$prefix")
                }
            }

            WorkoutPhase.REST -> {
                // 15s 动作间休息时,剩余 15/14/13s 即相位第 0/1/2s;
                // 30s Block 间休息同样在此区间播放,保证两种休息都有语音引导。
                when (state.elapsedInPhase) {
                    0 -> playA("rest_1")
                    1 -> playA("rest_2")
                    2 -> playA("rest_3")
                }
                val remaining = state.phaseDurationSec - state.elapsedInPhase
                if (remaining in 1..3) {
                    playA("countdown_$remaining")
                }
            }

            WorkoutPhase.FINISHED -> {
                playA("workout_end")
                playB("cheer_${random.nextInt(1, 6)}")
            }

            WorkoutPhase.IDLE -> Unit
        }
    }

    /** 用户点继续训练时播报。 */
    fun announceResume() {
        if (!enabled) return
        playA("workout_resume")
    }

    /** 任一音轨仍在加载或播报时返回 true。 */
    fun isActive(): Boolean =
        runCatching { trackA.isActive() }.getOrDefault(false) ||
            runCatching { trackB.isActive() }.getOrDefault(false)

    fun release() {
        runCatching { trackA.release() }
        runCatching { trackB.release() }
    }

    /** 暂停训练时立即掐断正在播报的语音。 */
    fun stop() {
        runCatching { trackA.stop() }
        runCatching { trackB.stop() }
    }

    private fun playA(name: String) {
        playedA += name
        runCatching { trackA.play(name) }
    }

    private fun playB(name: String) {
        playedB += name
        runCatching { trackB.play(name) }
    }
}
