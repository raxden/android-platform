package com.raxdenstudios.platform.device.inapp

import com.raxdenstudios.platform.core.domain.model.Failure
import com.raxdenstudios.platform.device.domain.usecase.RequestPermissionWithRationaleUseCase

internal const val NO_RESUMED_ACTIVITY = "No resumed activity attached"

/**
 * The failure [InAppShare], [InAppReview] and [RequestPermissionWithRationaleUseCase] return when no
 * activity is attached or the attached one is not resumed. Kept as a single value so
 * [isNoResumedActivity] can recognise it.
 */
internal val noResumedActivityFailure: Failure = Failure.ResourceNotFound(NO_RESUMED_ACTIVITY)

/**
 * `true` when this failure means that [InAppShare], [InAppReview] or
 * [RequestPermissionWithRationaleUseCase] found no resumed activity to show their UI on, e.g. because
 * the app was in the background.
 *
 * That case is expected and usually worth retrying later, unlike the other failures (a flow
 * already in progress, or the system rejecting the request). Use this check instead of comparing
 * the failure type or message, which are not part of the contract.
 */
fun Failure.isNoResumedActivity(): Boolean = this == noResumedActivityFailure
