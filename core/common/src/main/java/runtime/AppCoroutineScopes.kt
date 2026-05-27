

package com.smartglass.ai.core.common.runtime

import com.smartglass.ai.core.domain.runtime.DispatcherProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob

class AppCoroutineScopes(
    dispatcherProvider: DispatcherProvider
) {

    val applicationScope =
        CoroutineScope(
            SupervisorJob() +
                    dispatcherProvider.default
        )
}