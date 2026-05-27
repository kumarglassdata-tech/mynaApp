package com.smartglass.ai.core.common.di

import com.smartglass.ai.core.common.logging.DefaultRuntimeLogger
import com.smartglass.ai.core.domain.logging.RuntimeLogger
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class LoggingModule {

    @Binds
    @Singleton
    abstract fun bindLogger(
        impl: DefaultRuntimeLogger
    ): RuntimeLogger
}
