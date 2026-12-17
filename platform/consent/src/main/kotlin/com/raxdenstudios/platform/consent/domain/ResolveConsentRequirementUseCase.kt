package com.raxdenstudios.platform.consent.domain

import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.commons.core.ext.getValueOrDefault
import com.raxdenstudios.commons.core.ext.getValueOrNull
import com.raxdenstudios.platform.consent.data.repository.ConsentRepository
import com.raxdenstudios.platform.consent.domain.model.Consent
import com.raxdenstudios.platform.consent.domain.model.ConsentMode
import com.raxdenstudios.platform.consent.domain.model.ConsentPolicy
import com.raxdenstudios.platform.consent.domain.model.ConsentState
import com.raxdenstudios.platform.consent.domain.model.DeviceCountry
import com.raxdenstudios.platform.core.domain.SuspendUseCase
import com.raxdenstudios.platform.core.domain.model.Failure
import java.util.Locale

/**
 * The state of a user without a valid answer, from the mode of the policy and the country of the device.
 *
 * | Mode | In the region of the law | Outside |
 * | :-- | :-- | :-- |
 * | [ConsentMode.REGION] | Asked, collection off | Not asked, collection on |
 * | [ConsentMode.EVERYONE] | Asked, collection off | Asked, collection off |
 * | [ConsentMode.OFF] | Not asked, collection off (*) | Not asked, collection on |
 *
 * (*) On when the app sets `collectsWhenNotAsked` in [com.raxdenstudios.platform.consent.di.ConsentDILibrary].
 *
 * The mobile network and the SIM decide the country alone. Without them the language is a weak hint (a phone in
 * Spain set to English of the United States), so a time zone of the region, or one without a country such as UTC, is
 * enough too. A device whose country is not known counts as in the region.
 */
internal interface ResolveConsentRequirementUseCase :
    SuspendUseCase<ResolveConsentRequirementUseCase.Params, ConsentState> {

    data object Params
}

internal class ResolveConsentRequirementUseCaseImpl(
    private val repository: ConsentRepository,
    private val collectsWhenNotAsked: Boolean,
) : ResolveConsentRequirementUseCase {

    override suspend fun invoke(
        params: ResolveConsentRequirementUseCase.Params,
    ): Answer<ConsentState, Failure> {
        val savedPolicy = repository.getPolicy()
        val policy = savedPolicy.getValueOrDefault(ConsentPolicy())
        return Answer.Success(
            toState(
                mode = policy.mode,
                isInRegion = isInRegion(policy),
                // A policy that cannot be read is an error, not a question that was turned off.
                collectsInRegion = collectsWhenNotAsked && savedPolicy is Answer.Success,
            ),
        )
    }

    private fun toState(
        mode: ConsentMode,
        isInRegion: Boolean,
        collectsInRegion: Boolean,
    ): ConsentState {
        val isPending = when (mode) {
            ConsentMode.REGION -> isInRegion
            ConsentMode.EVERYONE -> true
            ConsentMode.OFF -> false
        }
        val isAllowed = !isPending && (!isInRegion || collectsInRegion)
        return ConsentState(
            consent = if (isAllowed) Consent.granted else Consent.denied,
            isPending = isPending,
        )
    }

    private suspend fun isInRegion(
        policy: ConsentPolicy,
    ): Boolean {
        val country = repository.getDeviceCountry().getValueOrNull() ?: DeviceCountry.fallback
        return when (country.source) {
            DeviceCountry.Source.NETWORK,
            DeviceCountry.Source.SIM,
            -> policy.isInRegion(country.countryCode)

            DeviceCountry.Source.LOCALE -> policy.isInRegion(country.countryCode) || isTimeZoneInRegion(policy)

            DeviceCountry.Source.FALLBACK -> true
        }
    }

    private suspend fun isTimeZoneInRegion(
        policy: ConsentPolicy,
    ): Boolean = repository.getTimeZoneCountryCode()
        .getValueOrNull()
        ?.let { countryCode -> policy.isInRegion(countryCode) || countryCode !in isoCountries }
        ?: true

    private companion object {
        val isoCountries: Set<String> = Locale.getISOCountries().toSet()
    }
}
