package com.raxdenstudios.platform.billing.testing

import android.util.Base64
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.Signature

/** Signs purchases as Google Play does, with a key pair made for the test. Needs Robolectric for `Base64`. */
internal class PlaySignature {

    private val keyPair: KeyPair = KeyPairGenerator.getInstance("RSA").apply { initialize(KEY_SIZE) }.generateKeyPair()

    /** The licence key as Play Console shows it. */
    val licenseKey: String = Base64.encodeToString(keyPair.public.encoded, Base64.NO_WRAP)

    fun sign(
        content: String,
    ): String {
        val bytes = Signature.getInstance("SHA1withRSA").run {
            initSign(keyPair.private)
            update(content.toByteArray(Charsets.UTF_8))
            sign()
        }
        return Base64.encodeToString(bytes, Base64.NO_WRAP)
    }

    private companion object {
        const val KEY_SIZE = 2048
    }
}
