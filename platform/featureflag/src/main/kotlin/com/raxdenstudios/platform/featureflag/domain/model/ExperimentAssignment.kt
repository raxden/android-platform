package com.raxdenstudios.platform.featureflag.domain.model

/** Whether this installation is in one of the groups of an [Experiment]. */
sealed interface ExperimentAssignment<out V : ExperimentVariant> {

    /**
     * The Firebase console gave this installation the group [variant]. The app shows it and sends its
     * own exposure event.
     */
    data class Assigned<out V : ExperimentVariant>(
        val variant: V,
    ) : ExperimentAssignment<V>

    /**
     * There is no usable remote value: not fetched in time, offline, no such parameter for this user,
     * or a blank or unknown text. The app shows its control and leaves the user out of the test, so it
     * must not send the exposure event.
     */
    data object NotAssigned : ExperimentAssignment<Nothing>
}
