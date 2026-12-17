package com.raxdenstudios.platform.consent.domain.model

/**
 * What the app may collect right now and whether the user still has to decide it.
 *
 * @property consent what may be collected: the user's choice or, without a valid one, what the remote mode and the
 * country of the device allow.
 * @property isPending the user has to be asked now. False does not mean that there is an answer: the question can be
 * waiting for a later launch, with collection off.
 */
data class ConsentState(
    val consent: Consent,
    val isPending: Boolean,
)
