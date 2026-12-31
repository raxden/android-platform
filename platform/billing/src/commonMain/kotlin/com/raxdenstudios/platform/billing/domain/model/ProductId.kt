package com.raxdenstudios.platform.billing.domain.model

import kotlin.jvm.JvmInline

/** The id of a product in the store, as written in Play Console (`premium`). */
@JvmInline
value class ProductId(
    val value: String,
)
