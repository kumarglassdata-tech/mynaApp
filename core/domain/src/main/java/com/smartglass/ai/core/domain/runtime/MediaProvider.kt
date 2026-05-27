package com.smartglass.ai.core.domain.runtime

import androidx.lifecycle.LifecycleOwner
import com.smartglass.ai.core.domain.media.MediaInput
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow

interface MediaProvider : RuntimeEngine {
    val frames: SharedFlow<MediaFrame>
    val mediaStream: SharedFlow<MediaInput>
    val metrics: StateFlow<MediaMetrics>
    
    fun bindToLifecycle(owner: LifecycleOwner)
}
