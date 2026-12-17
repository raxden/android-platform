package com.raxdenstudios.platform.consent.domain

import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.commons.core.ext.getValueOrDefault
import com.raxdenstudios.commons.core.ext.getValueOrNull
import com.raxdenstudios.commons.core.ext.then
import com.raxdenstudios.commons.coroutines.ext.coFlatMap
import com.raxdenstudios.platform.consent.data.repository.ConsentRepository
import com.raxdenstudios.platform.consent.domain.model.Consent
import com.raxdenstudios.platform.consent.domain.model.ConsentMode
import com.raxdenstudios.platform.consent.domain.model.ConsentPolicy
import com.raxdenstudios.platform.consent.domain.model.ConsentState
import com.raxdenstudios.platform.consent.domain.model.SavedConsent
import com.raxdenstudios.platform.core.domain.FlowUseCase
import com.raxdenstudios.platform.core.domain.model.Failure
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * What the app may collect and whether the user still has to be asked, live: it changes with each answer.
 *
 * A saved answer always wins over the remote mode, unless `consent_version` went up after it: then the user is asked
 * again and nothing is collected until the new answer. With the mode `off` nobody is asked, so an old answer can
 * only turn collection off, never on where the law asks for consent. Only with `collectsWhenNotAsked` an old yes keeps
 * it on there too.
 *
 * Before the launch set in `consent_show_on_launch` nobody is asked: [ConsentState.isPending] is false, and collection
 * stays off for whoever will be asked.
 *
 * An `Answer.Failure` means that the state cannot be read. Collection stays off, so the app can go on.
 *
 * ```kotlin
 * observeConsentStateUseCase(ObserveConsentStateUseCase.Params)
 *     .collect { answer -> answer.onSuccess { state -> show(state.consent.analytics) } }
 * ```
 */
interface ObserveConsentStateUseCase : FlowUseCase<ObserveConsentStateUseCase.Params, ConsentState> {

    data object Params
}

internal class ObserveConsentStateUseCaseImpl(
    private val repository: ConsentRepository,
    private val resolveConsentRequirementUseCase: ResolveConsentRequirementUseCase,
) : ObserveConsentStateUseCase {

    override fun invoke(
        params: ObserveConsentStateUseCase.Params,
    ): Flow<Answer<ConsentState, Failure>> = repository.observeConsent()
        .map { answer -> answer.coFlatMap { saved -> toState(saved) } }

    private suspend fun toState(
        saved: SavedConsent?,
    ): Answer<ConsentState, Failure> {
        val policy = repository.getPolicy().getValueOrDefault(ConsentPolicy())
        return when {
            saved == null -> resolveRequirement()
            saved.version >= policy.version -> Answer.Success(ConsentState(saved.toConsent(), isPending = false))
            policy.mode == ConsentMode.OFF -> resolveRequirement().then { state -> state.limitedBy(saved) }
            else -> Answer.Success(ConsentState(Consent.denied, isPending = true))
        }.coFlatMap { state -> Answer.Success(state.copy(isPending = state.isPending && isLaunchReached(policy))) }
    }

    // A launch number that cannot be read asks now: waiting could mean never asking.
    private suspend fun isLaunchReached(
        policy: ConsentPolicy,
    ): Boolean = repository.getLaunchNumber()
        .getValueOrNull()
        ?.let { number -> number >= policy.showOnLaunch }
        ?: true

    private suspend fun resolveRequirement(): Answer<ConsentState, Failure> =
        resolveConsentRequirementUseCase(ResolveConsentRequirementUseCase.Params)

    private fun ConsentState.limitedBy(
        saved: SavedConsent,
    ): ConsentState = copy(
        consent = Consent(
            analytics = consent.analytics && saved.analytics,
            crashReports = consent.crashReports && saved.crashReports,
        ),
    )
}
