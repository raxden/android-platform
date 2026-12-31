package com.raxdenstudios.platform.billing.data.security

import android.util.Base64
import com.google.common.truth.Truth.assertThat
import com.raxdenstudios.platform.billing.domain.model.PurchaseNotJudgedReason
import com.raxdenstudios.platform.billing.testing.PlaySignature
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.security.KeyPairGenerator

/** Runs on Robolectric because the verifier decodes the key and the signature with `android.util.Base64`. */
@RunWith(RobolectricTestRunner::class)
internal class PurchaseSignatureVerifierImplTest {

    private val play = PlaySignature()
    private val json = """{"productId":"premium","purchaseToken":"token"}"""

    private fun verifier(
        licenseKey: String,
        allowUnverifiedPurchases: Boolean = false,
    ) = PurchaseSignatureVerifierImpl(licenseKey, allowUnverifiedPurchases)

    @Test
    fun `Given a key When the signature is right Then it is valid`() {
        val verifier = verifier(play.licenseKey)

        assertThat(verifier.unavailableReason).isNull()
        assertThat(verifier.check(json, play.sign(json))).isEqualTo(SignatureCheck.Valid)
    }

    @Test
    fun `Given a key When the signature is wrong Then it is invalid although unverified purchases are allowed`() {
        listOf(false, true).forEach { allowUnverifiedPurchases ->
            val verifier = verifier(play.licenseKey, allowUnverifiedPurchases)

            assertThat(verifier.check(json, play.sign("""{"other":true}"""))).isEqualTo(SignatureCheck.Invalid)
            assertThat(verifier.check(json, PlaySignature().sign(json))).isEqualTo(SignatureCheck.Invalid)
            assertThat(verifier.check(json, "bm90IGEgc2lnbmF0dXJl")).isEqualTo(SignatureCheck.Invalid)
            assertThat(verifier.check(json, "not base64!")).isEqualTo(SignatureCheck.Invalid)
            assertThat(verifier.check(json, "")).isEqualTo(SignatureCheck.Invalid)
        }
    }

    @Test
    fun `Given a blank key When unverified purchases are not allowed Then nothing can be checked`() {
        listOf("", "  ").forEach { licenseKey ->
            val verifier = verifier(licenseKey)

            assertThat(verifier.unavailableReason).isEqualTo(PurchaseNotJudgedReason.MissingLicenseKey)
            assertThat(verifier.check(json, play.sign(json)))
                .isEqualTo(SignatureCheck.Unavailable(PurchaseNotJudgedReason.MissingLicenseKey))
        }
    }

    @Test
    fun `Given a blank key When unverified purchases are allowed Then every purchase is accepted`() {
        listOf("", "  ").forEach { licenseKey ->
            val verifier = verifier(licenseKey, allowUnverifiedPurchases = true)

            assertThat(verifier.unavailableReason).isNull()
            assertThat(verifier.check(json, "anything")).isEqualTo(SignatureCheck.Valid)
        }
    }

    @Test
    fun `Given a malformed key When checked Then nothing can be checked although unverified purchases are allowed`() {
        val ellipticKey = KeyPairGenerator.getInstance("EC").generateKeyPair().public.encoded
        val malformedKeys = listOf(
            "malformed-key",
            play.licenseKey.dropLast(20),
            Base64.encodeToString(ellipticKey, Base64.NO_WRAP),
        )

        malformedKeys.forEach { licenseKey ->
            listOf(false, true).forEach { allowUnverifiedPurchases ->
                val verifier = verifier(licenseKey, allowUnverifiedPurchases)

                assertThat(verifier.unavailableReason).isEqualTo(PurchaseNotJudgedReason.InvalidLicenseKey)
                assertThat(verifier.check(json, play.sign(json)))
                    .isEqualTo(SignatureCheck.Unavailable(PurchaseNotJudgedReason.InvalidLicenseKey))
            }
        }
    }
}
