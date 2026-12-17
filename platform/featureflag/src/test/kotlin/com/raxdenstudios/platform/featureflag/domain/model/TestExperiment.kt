package com.raxdenstudios.platform.featureflag.domain.model

internal enum class TestExperimentVariant(
    override val value: String,
) : ExperimentVariant {

    CONTROL(value = "control"),
    GREEN(value = "green"),
}

internal object TestExperiment : Experiment<TestExperimentVariant> {

    override val key: String = "exp_button_color"

    override val variants: List<TestExperimentVariant> = TestExperimentVariant.entries
}
