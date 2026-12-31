package com.raxdenstudios.platform.billing.domain.model

/** Why a purchase listed by the store could not be judged: neither accepted nor proven false. */
enum class PurchaseNotJudgedReason {

    /** The licence key of the app is blank, so its signature cannot be checked. */
    MissingLicenseKey,

    /** The licence key of the app is not an RSA public key the device can use, so its signature cannot be checked. */
    InvalidLicenseKey,

    /** The purchase is genuine, but its state is not one the library knows (`UNSPECIFIED_STATE` in Google Play). */
    UnknownState,
}
