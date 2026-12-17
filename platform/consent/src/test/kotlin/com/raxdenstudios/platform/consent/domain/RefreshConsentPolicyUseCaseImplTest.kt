package com.raxdenstudios.platform.consent.domain

import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.platform.consent.data.repository.ConsentRepository
import com.raxdenstudios.platform.consent.domain.model.ConsentMode
import com.raxdenstudios.platform.consent.domain.model.ConsentOptions
import com.raxdenstudios.platform.consent.domain.model.ConsentPolicy
import com.raxdenstudios.platform.consent.domain.model.ConsentRemoteParams
import com.raxdenstudios.platform.consent.test.testFailure
import com.raxdenstudios.platform.core.domain.model.Failure
import com.raxdenstudios.platform.featureflag.domain.GetRemoteParamUseCase
import io.mockk.clearMocks
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

internal class RefreshConsentPolicyUseCaseImplTest {

    private val getRemoteParamUseCase: GetRemoteParamUseCase = mockk()
    private val repository: ConsentRepository = mockk()

    private val useCase = RefreshConsentPolicyUseCaseImpl(
        getRemoteParamUseCase = getRemoteParamUseCase,
        repository = repository,
    )

    @Before
    fun setUp() {
        givenMode(Answer.Success("region"))
        givenExtraCountries(Answer.Success(""))
        givenVersion(Answer.Success(1L))
        givenShowOnLaunch(Answer.Success(1L))
        givenScreenEnabled(Answer.Success("true"))
        givenChooseSeparately(Answer.Success("true"))
        givenAnalyticsDefault(Answer.Success("true"))
        givenCrashReportsDefault(Answer.Success("true"))
        coEvery { repository.savePolicy(any()) } returns Answer.Success(Unit)
    }

    private fun givenMode(
        answer: Answer<String, Failure>,
    ) {
        coEvery { getRemoteParamUseCase(GetRemoteParamUseCase.Params(ConsentRemoteParams.Mode)) } returns answer
    }

    private fun givenExtraCountries(
        answer: Answer<String, Failure>,
    ) {
        coEvery {
            getRemoteParamUseCase(GetRemoteParamUseCase.Params(ConsentRemoteParams.ExtraCountries))
        } returns answer
    }

    private fun givenVersion(
        answer: Answer<Long, Failure>,
    ) {
        coEvery { getRemoteParamUseCase(GetRemoteParamUseCase.Params(ConsentRemoteParams.Version)) } returns answer
    }

    private fun givenShowOnLaunch(
        answer: Answer<Long, Failure>,
    ) {
        coEvery { getRemoteParamUseCase(GetRemoteParamUseCase.Params(ConsentRemoteParams.ShowOnLaunch)) } returns answer
    }

    private fun givenScreenEnabled(
        answer: Answer<String, Failure>,
    ) {
        coEvery { getRemoteParamUseCase(GetRemoteParamUseCase.Params(ConsentRemoteParams.ScreenEnabled)) } returns
            answer
    }

    private fun givenChooseSeparately(
        answer: Answer<String, Failure>,
    ) {
        coEvery { getRemoteParamUseCase(GetRemoteParamUseCase.Params(ConsentRemoteParams.ChooseSeparately)) } returns
            answer
    }

    private fun givenAnalyticsDefault(
        answer: Answer<String, Failure>,
    ) {
        coEvery { getRemoteParamUseCase(GetRemoteParamUseCase.Params(ConsentRemoteParams.AnalyticsDefault)) } returns
            answer
    }

    private fun givenCrashReportsDefault(
        answer: Answer<String, Failure>,
    ) {
        coEvery {
            getRemoteParamUseCase(GetRemoteParamUseCase.Params(ConsentRemoteParams.CrashReportsDefault))
        } returns answer
    }

    @Test
    fun `Given the eight values When invoked Then the policy of them is saved`() = runTest {
        givenMode(Answer.Success("everyone"))
        givenExtraCountries(Answer.Success("BR,CA"))
        givenVersion(Answer.Success(3L))
        givenShowOnLaunch(Answer.Success(4L))
        givenChooseSeparately(Answer.Success("false"))
        givenAnalyticsDefault(Answer.Success("false"))
        givenCrashReportsDefault(Answer.Success(" FALSE "))

        val result = useCase(RefreshConsentPolicyUseCase.Params)

        assertEquals(Answer.Success(Unit), result)
        coVerify(exactly = 1) {
            repository.savePolicy(
                ConsentPolicy(
                    ConsentMode.EVERYONE,
                    setOf("BR", "CA"),
                    version = 3,
                    showOnLaunch = 4,
                    options = ConsentOptions(
                        canChooseSeparately = false,
                        isAnalyticsOn = false,
                        isCrashReportsOn = false,
                    ),
                ),
            )
        }
    }

    @Test
    fun `Given values with capitals, spaces and a bad version When invoked Then the cleaned policy is saved`() =
        runTest {
            givenMode(Answer.Success(" OFF "))
            givenExtraCountries(Answer.Success(" br, CA ,,xx"))
            givenVersion(Answer.Success(0L))
            givenShowOnLaunch(Answer.Success(-2L))

            useCase(RefreshConsentPolicyUseCase.Params)

            coVerify(exactly = 1) {
                repository.savePolicy(ConsentPolicy(ConsentMode.OFF, setOf("BR", "CA"), version = 1))
            }
        }

    @Test
    fun `Given the defaults of Remote Config When invoked Then the default policy is saved`() = runTest {
        givenScreenEnabled(Answer.Success(ConsentRemoteParams.ScreenEnabled.defaultValue))

        useCase(RefreshConsentPolicyUseCase.Params)

        coVerify(exactly = 1) { repository.savePolicy(ConsentPolicy()) }
    }

    @Test
    fun `Given the screen is disabled and mode region When invoked Then the saved mode is OFF and the rest is kept`() =
        runTest {
            listOf("false", " FALSE ").forEach { text ->
                givenScreenEnabled(Answer.Success(text))
                givenMode(Answer.Success("region"))
                givenExtraCountries(Answer.Success("BR"))
                givenVersion(Answer.Success(3L))
                givenShowOnLaunch(Answer.Success(4L))
                givenAnalyticsDefault(Answer.Success("false"))

                useCase(RefreshConsentPolicyUseCase.Params)

                coVerify(exactly = 1) {
                    repository.savePolicy(
                        ConsentPolicy(
                            mode = ConsentMode.OFF,
                            extraCountries = setOf("BR"),
                            version = 3,
                            showOnLaunch = 4,
                            options = ConsentOptions(isAnalyticsOn = false),
                        ),
                    )
                }
                clearMocks(repository, answers = false)
                coEvery { repository.savePolicy(any()) } returns Answer.Success(Unit)
            }
        }

    @Test
    fun `Given the screen is disabled and mode everyone When invoked Then the saved mode is OFF`() = runTest {
        givenScreenEnabled(Answer.Success("false"))
        givenMode(Answer.Success("everyone"))

        useCase(RefreshConsentPolicyUseCase.Params)

        coVerify(exactly = 1) { repository.savePolicy(ConsentPolicy(mode = ConsentMode.OFF)) }
    }

    @Test
    fun `Given the screen is enabled When invoked Then the mode is kept`() = runTest {
        listOf("true", " TRUE ").forEach { text ->
            givenScreenEnabled(Answer.Success(text))
            givenMode(Answer.Success("everyone"))

            useCase(RefreshConsentPolicyUseCase.Params)

            coVerify(exactly = 1) { repository.savePolicy(ConsentPolicy(mode = ConsentMode.EVERYONE)) }
            clearMocks(repository, answers = false)
        }
    }

    @Test
    fun `Given the screen text is empty or unknown When invoked Then the saved mode is OFF`() = runTest {
        listOf("", "  ", "maybe", "1").forEach { text ->
            givenScreenEnabled(Answer.Success(text))
            givenMode(Answer.Success("everyone"))

            useCase(RefreshConsentPolicyUseCase.Params)

            coVerify(exactly = 1) { repository.savePolicy(ConsentPolicy(mode = ConsentMode.OFF)) }
            clearMocks(repository, answers = false)
        }
    }

    @Test
    fun `Given the screen switch cannot be read When invoked Then nothing is saved`() = runTest {
        givenScreenEnabled(Answer.Failure(testFailure))

        val result = useCase(RefreshConsentPolicyUseCase.Params)

        assertEquals(Answer.Failure(testFailure), result)
        coVerify(exactly = 0) { repository.savePolicy(any()) }
    }

    @Test
    fun `Given the mode cannot be read When invoked Then nothing is saved and the failure is returned`() = runTest {
        givenMode(Answer.Failure(testFailure))

        val result = useCase(RefreshConsentPolicyUseCase.Params)

        assertEquals(Answer.Failure(testFailure), result)
        coVerify(exactly = 0) { repository.savePolicy(any()) }
    }

    @Test
    fun `Given the extra countries cannot be read When invoked Then nothing is saved`() = runTest {
        givenExtraCountries(Answer.Failure(testFailure))

        val result = useCase(RefreshConsentPolicyUseCase.Params)

        assertEquals(Answer.Failure(testFailure), result)
        coVerify(exactly = 0) { repository.savePolicy(any()) }
    }

    @Test
    fun `Given the version cannot be read When invoked Then nothing is saved`() = runTest {
        givenVersion(Answer.Failure(testFailure))

        val result = useCase(RefreshConsentPolicyUseCase.Params)

        assertEquals(Answer.Failure(testFailure), result)
        coVerify(exactly = 0) { repository.savePolicy(any()) }
    }

    @Test
    fun `Given the launch cannot be read When invoked Then nothing is saved`() = runTest {
        givenShowOnLaunch(Answer.Failure(testFailure))

        val result = useCase(RefreshConsentPolicyUseCase.Params)

        assertEquals(Answer.Failure(testFailure), result)
        coVerify(exactly = 0) { repository.savePolicy(any()) }
    }

    @Test
    fun `Given the choose separately option cannot be read When invoked Then nothing is saved`() = runTest {
        givenChooseSeparately(Answer.Failure(testFailure))

        val result = useCase(RefreshConsentPolicyUseCase.Params)

        assertEquals(Answer.Failure(testFailure), result)
        coVerify(exactly = 0) { repository.savePolicy(any()) }
    }

    @Test
    fun `Given the analytics default cannot be read When invoked Then nothing is saved`() = runTest {
        givenAnalyticsDefault(Answer.Failure(testFailure))

        val result = useCase(RefreshConsentPolicyUseCase.Params)

        assertEquals(Answer.Failure(testFailure), result)
        coVerify(exactly = 0) { repository.savePolicy(any()) }
    }

    @Test
    fun `Given the crash reports default cannot be read When invoked Then nothing is saved`() = runTest {
        givenCrashReportsDefault(Answer.Failure(testFailure))

        val result = useCase(RefreshConsentPolicyUseCase.Params)

        assertEquals(Answer.Failure(testFailure), result)
        coVerify(exactly = 0) { repository.savePolicy(any()) }
    }

    @Test
    fun `Given the policy cannot be saved When invoked Then the failure is returned`() = runTest {
        coEvery { repository.savePolicy(any()) } returns Answer.Failure(testFailure)

        assertEquals(Answer.Failure(testFailure), useCase(RefreshConsentPolicyUseCase.Params))
    }
}
