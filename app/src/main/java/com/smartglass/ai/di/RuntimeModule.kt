package com.smartglass.ai.di

import android.content.Context
import com.smartglass.ai.core.common.runtime.AppCoroutineScopes
import com.smartglass.ai.core.common.runtime.DefaultDispatcherProvider
import com.smartglass.ai.core.domain.logging.RuntimeLogger
import com.smartglass.ai.core.domain.runtime.*
import com.smartglass.ai.engine.ai.GeminiAIEngine
import com.smartglass.ai.engine.ai.OnnxAIEngine
import com.smartglass.ai.engine.glasses.BleGlassesEngine
import com.smartglass.ai.engine.media.CameraMediaEngine
import com.smartglass.ai.engine.media.CameraPreviewRegistry
import com.smartglass.ai.engine.media.StreamingMediaEngine
import com.smartglass.ai.engine.realtime.EngineCoordinator
import com.smartglass.ai.engine.realtime.LiveKitRealtimeEngine
import com.smartglass.ai.engine.realtime.SessionRuntime
import com.smartglass.ai.engine.realtime.SessionStateAggregator
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object RuntimeModule {

    @Provides
    @Singleton
    fun provideCoordinator(logger: RuntimeLogger): EngineCoordinator {
        return EngineCoordinator(logger)
    }

    @Provides
    @Singleton
    fun provideAggregator(): SessionStateAggregator {
        return SessionStateAggregator()
    }

    @Provides
    @Singleton
    fun provideGeminiAiEngine(
        mediaEngine: MediaProvider,
        scopes: AppCoroutineScopes,
        logger: RuntimeLogger
    ): GeminiAIEngine {
        return GeminiAIEngine(mediaEngine, scopes, logger)
    }
    
    @Provides
    @Singleton
    fun provideAiProvider(engine: GeminiAIEngine): AIProvider = engine

    @Provides
    @Singleton
    fun provideStreamingMediaEngine(
        @ApplicationContext context: Context,
        previewRegistry: CameraPreviewRegistry,
        logger: RuntimeLogger
    ): StreamingMediaEngine {
        return StreamingMediaEngine(context, previewRegistry, logger)
    }
    
    @Provides
    @Singleton
    fun provideMediaProvider(engine: StreamingMediaEngine): MediaProvider = engine

    @Provides
    @Singleton
    fun provideGlassesEngine(
        @ApplicationContext context: Context,
        wifiScanner: com.smartglass.ai.engine.glasses.WifiNearbyScanner,
        logger: RuntimeLogger
    ): BleGlassesEngine {
        return BleGlassesEngine(context, wifiScanner, logger)
    }
    
    @Provides
    @Singleton
    fun provideGlassesProvider(engine: BleGlassesEngine): GlassesProvider = engine

    @Provides
    @Singleton
    fun provideRealtimeEngine(
        @ApplicationContext context: Context,
        logger: RuntimeLogger
    ): LiveKitRealtimeEngine {
        return LiveKitRealtimeEngine(context, logger)
    }

    @Provides
    @Singleton
    fun provideRealtimeProvider(engine: LiveKitRealtimeEngine): RealtimeProvider = engine

    @Provides
    @Singleton
    fun provideDispatcherProvider(): DefaultDispatcherProvider {
        return DefaultDispatcherProvider()
    }

    @Provides
    @Singleton
    fun provideScopes(
        dispatchers: DefaultDispatcherProvider
    ): AppCoroutineScopes {
        return AppCoroutineScopes(dispatchers)
    }

    @Provides
    @Singleton
    fun provideSessionRuntime(
        scopes: AppCoroutineScopes,
        aiEngine: AIProvider,
        mediaEngine: MediaProvider,
        glassesEngine: GlassesProvider,
        realtimeEngine: RealtimeProvider,
        coordinator: EngineCoordinator,
        aggregator: SessionStateAggregator,
        logger: RuntimeLogger
    ): SessionRuntime {
        return SessionRuntime(
            scopes = scopes,
            aiEngine = aiEngine,
            mediaEngine = mediaEngine,
            glassesEngine = glassesEngine,
            realtimeEngine = realtimeEngine,
            coordinator = coordinator,
            aggregator = aggregator,
            logger = logger
        )
    }
}
