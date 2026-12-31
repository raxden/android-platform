package com.raxdenstudios.platform.core.domain.ext

// An anonymous class has no simple name, and Kotlin/Native gives no other name for it.
internal actual fun Throwable.classDisplayName(): String = this::class.simpleName ?: "Throwable"
