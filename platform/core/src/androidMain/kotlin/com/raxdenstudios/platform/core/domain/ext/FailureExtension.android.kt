package com.raxdenstudios.platform.core.domain.ext

// An anonymous class has an empty simple name, so its full name is used.
internal actual fun Throwable.classDisplayName(): String = javaClass.simpleName.ifEmpty { javaClass.name }
