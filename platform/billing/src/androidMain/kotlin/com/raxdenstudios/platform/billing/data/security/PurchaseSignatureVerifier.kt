package com.raxdenstudios.platform.billing.data.security

import android.util.Base64
import com.raxdenstudios.platform.billing.domain.model.PurchaseNotJudgedReason
import timber.log.Timber
import java.security.GeneralSecurityException
import java.security.KeyFactory
import java.security.PublicKey
import java.security.Signature
import java.security.SignatureException
import java.security.spec.X509EncodedKeySpec

/**
 * Checks on the device that a purchase was signed by Google Play, with the public licence key of the app (RSA, Base64).
 * It is a local check only: no server is asked.
 *
 * "The signature is wrong" and "the signature cannot be checked" are different answers on purpose. The first one proves
 * the purchase false; the second one proves nothing, so it must never take Premium away.
 */
internal interface PurchaseSignatureVerifier {

    /**
     * Why no signature can be checked: the key is blank (and unverified purchases are not allowed) or is not a usable
     * RSA key. `null` when purchases can be accepted.
     */
    val unavailableReason: PurchaseNotJudgedReason?

    /** Checks that [signature] (Base64) is the one of Google Play for [originalJson], the raw purchase data. */
    fun check(
        originalJson: String,
        signature: String,
    ): SignatureCheck
}

/** The answer of [PurchaseSignatureVerifier.check]. */
internal sealed interface SignatureCheck {

    /** Signed by Google Play, or accepted without a check because the app allows it while it has no key. */
    data object Valid : SignatureCheck

    /** Really checked, and wrong. */
    data object Invalid : SignatureCheck

    /** Not checked because of [reason]. */
    data class Unavailable(
        val reason: PurchaseNotJudgedReason,
    ) : SignatureCheck
}

/** Bind it as a single instance: it keeps the decoded key and logs a problem with the key once per process. */
internal class PurchaseSignatureVerifierImpl(
    private val licenseKey: String,
    private val allowUnverifiedPurchases: Boolean,
) : PurchaseSignatureVerifier {

    private val publicKey: PublicKey? by lazy { decodePublicKey() }

    override val unavailableReason: PurchaseNotJudgedReason? by lazy {
        when {
            licenseKey.isBlank() -> onMissingKey()
            publicKey == null -> PurchaseNotJudgedReason.InvalidLicenseKey
            else -> null
        }
    }

    override fun check(
        originalJson: String,
        signature: String,
    ): SignatureCheck {
        val reason = unavailableReason
        val key = publicKey
        return when {
            reason != null -> SignatureCheck.Unavailable(reason)
            key == null -> SignatureCheck.Valid
            else -> verify(key, originalJson, signature)
        }
    }

    private fun verify(
        key: PublicKey,
        originalJson: String,
        signature: String,
    ): SignatureCheck = try {
        val verifier = Signature.getInstance(SIGNATURE_ALGORITHM).apply {
            initVerify(key)
            update(originalJson.toByteArray(Charsets.UTF_8))
        }
        if (verifier.isSignedWith(signature)) SignatureCheck.Valid else SignatureCheck.Invalid
    } catch (error: GeneralSecurityException) {
        Timber.e(error, "The device could not check a purchase signature with the Play licence key")
        SignatureCheck.Unavailable(PurchaseNotJudgedReason.InvalidLicenseKey)
    }

    /** A signature that is not Base64, or that has not the size of the key, is a wrong signature. */
    private fun Signature.isSignedWith(
        signature: String,
    ): Boolean = try {
        verify(Base64.decode(signature, Base64.DEFAULT))
    } catch (error: IllegalArgumentException) {
        Timber.w(error, "The purchase signature is not Base64")
        false
    } catch (error: SignatureException) {
        Timber.w(error, "The purchase signature is malformed")
        false
    }

    private fun decodePublicKey(): PublicKey? = when {
        licenseKey.isBlank() -> null

        else -> try {
            val encodedKey = Base64.decode(licenseKey, Base64.DEFAULT)
            KeyFactory.getInstance(KEY_ALGORITHM).generatePublic(X509EncodedKeySpec(encodedKey))
        } catch (error: IllegalArgumentException) {
            onInvalidKey(error)
        } catch (error: GeneralSecurityException) {
            onInvalidKey(error)
        }
    }

    private fun onMissingKey(): PurchaseNotJudgedReason? = if (allowUnverifiedPurchases) {
        Timber.w("The Play licence key is blank: purchases are accepted without checking their signature")
        null
    } else {
        Timber.e("The Play licence key is blank: nobody can buy, and the stored Premium is kept as it is")
        PurchaseNotJudgedReason.MissingLicenseKey
    }

    private fun onInvalidKey(
        error: Exception,
    ): PublicKey? {
        Timber.e(error, "The Play licence key is not a valid RSA key: nobody can buy, and the stored Premium is kept")
        return null
    }

    private companion object {
        const val KEY_ALGORITHM = "RSA"
        const val SIGNATURE_ALGORITHM = "SHA1withRSA"
    }
}
