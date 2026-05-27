package com.smartglass.ai.engine.realtime

import android.content.Context
import com.smartglass.ai.core.domain.realtime.*
import dagger.hilt.android.qualifiers.ApplicationContext
import io.livekit.android.LiveKit
import io.livekit.android.room.Room
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import javax.inject.Inject

class LiveKitRealtimeEngine
@Inject
constructor(

    @ApplicationContext
    private val context: Context

) : RealtimeProvider {

    private var room: Room? = null

    private val _state =
        MutableStateFlow<
                RealtimeConnectionState
                >(
            RealtimeConnectionState
                .Disconnected
        )

    override val connectionState:
            StateFlow<
                    RealtimeConnectionState
                    >
            =
        _state

    override suspend fun connect() {

        try {

            _state.value =
                RealtimeConnectionState
                    .Connecting

            room =
                LiveKit.create(
                    appContext = context
                )

            /*
             DEMO MODE

             leave fake success
             until credentials exist
            */

            _state.value =
                RealtimeConnectionState
                    .Connected

        } catch (e: Exception) {

            _state.value =
                RealtimeConnectionState
                    .Failed(
                        e.message
                            ?: "unknown"
                    )
        }
    }

    override suspend fun disconnect() {

        room?.disconnect()

        room = null

        _state.value =
            RealtimeConnectionState
                .Disconnected
    }
}