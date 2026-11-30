package com.musicflow.app.player

import android.media.audiofx.Equalizer
import com.musicflow.app.domain.EqualizerBandInfo
import com.musicflow.app.domain.EqualizerState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

object AudioSessionBus {
    private val _audioSessionId = MutableStateFlow(0)
    val audioSessionId: StateFlow<Int> = _audioSessionId.asStateFlow()

    fun updateSessionId(sessionId: Int) {
        if (sessionId > 0) {
            _audioSessionId.value = sessionId
        }
    }
}

class EqualizerManager {
    private var equalizer: Equalizer? = null
    private var attachedSessionId: Int = 0

    private val _state = MutableStateFlow(EqualizerState())
    val state: StateFlow<EqualizerState> = _state.asStateFlow()

    fun attachToSession(sessionId: Int) {
        if (sessionId <= 0 || sessionId == attachedSessionId) return
        release()
        attachedSessionId = sessionId
        runCatching {
            val eq = Equalizer(0, sessionId)
            equalizer = eq
            publishState(eq)
        }.onFailure {
            _state.value = EqualizerState(isSupported = false)
        }
    }

    fun setEnabled(enabled: Boolean) {
        val eq = equalizer ?: return
        runCatching {
            eq.enabled = enabled
            publishState(eq)
        }
    }

    fun setBandLevel(bandIndex: Short, levelMillibels: Short) {
        val eq = equalizer ?: return
        runCatching {
            val range = eq.bandLevelRange
            val clamped = levelMillibels.coerceIn(range[0], range[1])
            eq.setBandLevel(bandIndex, clamped)
            publishState(eq, presetOverride = -1)
        }
    }

    fun usePreset(presetIndex: Int) {
        val eq = equalizer ?: return
        runCatching {
            if (presetIndex in 0 until eq.numberOfPresets.toInt()) {
                eq.usePreset(presetIndex.toShort())
                publishState(eq, presetOverride = presetIndex)
            }
        }
    }

    fun release() {
        runCatching { equalizer?.release() }
        equalizer = null
        attachedSessionId = 0
    }

    private fun publishState(eq: Equalizer, presetOverride: Int? = null) {
        val range = eq.bandLevelRange
        val numBands = eq.numberOfBands.toInt()
        val bands = (0 until numBands).map { i ->
            val idx = i.toShort()
            EqualizerBandInfo(
                index = idx,
                centerFreqHz = eq.getCenterFreq(idx) / 1000,
                levelMillibels = eq.getBandLevel(idx)
            )
        }
        val presets = (0 until eq.numberOfPresets.toInt()).map { i ->
            eq.getPresetName(i.toShort())
        }
        val activePreset = presetOverride ?: runCatching { eq.currentPreset.toInt() }.getOrDefault(-1)
        _state.value = EqualizerState(
            isSupported = true,
            isEnabled = eq.enabled,
            minLevelMillibels = range[0],
            maxLevelMillibels = range[1],
            bands = bands,
            presetNames = presets,
            currentPreset = activePreset
        )
    }
}
