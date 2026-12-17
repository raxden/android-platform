package com.raxdenstudios.platform.featureflag.domain.model

/**
 * An A/B test of the app, driven by Firebase A/B Testing: each group gets a different text in one
 * Remote Config parameter, so a test is stopped, or its winner rolled out, from the Firebase console
 * without a release.
 *
 * Unlike [FeatureFlag] and [RemoteParam] it has no default value, on purpose: an in-app default would
 * look like a group. A user without a group is [ExperimentAssignment.NotAssigned].
 *
 * Apps implement it with one object per test, and its groups with an enum:
 *
 * ```kotlin
 * enum class ButtonColorVariant(
 *     override val value: String,
 * ) : ExperimentVariant {
 *
 *     CONTROL(value = "control"),
 *     GREEN(value = "green"),
 * }
 *
 * data object ButtonColorExperiment : Experiment<ButtonColorVariant> {
 *     override val key: String = "exp_button_color"
 *     override val variants: List<ButtonColorVariant> = ButtonColorVariant.entries
 * }
 * ```
 *
 * Read it through [com.raxdenstudios.platform.featureflag.domain.GetExperimentVariantUseCase].
 *
 * @property key The Remote Config parameter name. It must match the key set in the Firebase console
 * and be unique across every flag, param and experiment.
 * @property variants Every group of the test, the control one included.
 */
interface Experiment<V : ExperimentVariant> {

    val key: String

    val variants: List<V>
}

/**
 * One group of an [Experiment].
 *
 * @property value The exact text the Firebase console gives to this group (case sensitive). It must
 * not be blank, and must be unique inside its experiment.
 */
interface ExperimentVariant {

    val value: String
}
