package com.raxdenstudios.platform.device.data.repository

import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.commons.permissions.PermissionsManager
import com.raxdenstudios.commons.permissions.ext.hasPermission
import com.raxdenstudios.commons.permissions.ext.requestPermission
import com.raxdenstudios.commons.permissions.ext.requestPermissionAfterRationale
import com.raxdenstudios.commons.permissions.model.Permission
import com.raxdenstudios.commons.permissions.model.PermissionResult
import com.raxdenstudios.platform.core.domain.model.Failure

interface PermissionRepository {
    suspend fun hasPermission(
        permission: Permission,
    ): Answer<Boolean, Failure>
    suspend fun requestPermission(
        permission: Permission,
    ): Answer<PermissionResult, Failure>

    /**
     * Like [requestPermission], but shows the system dialog even when a rationale should be shown, so it
     * never returns [PermissionResult.Rationale]. Call it once the user has seen the rationale.
     */
    suspend fun requestPermissionAfterRationale(
        permission: Permission,
    ): Answer<PermissionResult, Failure>
}

internal class PermissionRepositoryImpl(
    private val permissionsManager: PermissionsManager,
) : PermissionRepository {

    override suspend fun hasPermission(
        permission: Permission,
    ): Answer<Boolean, Failure> = Answer.Success(permissionsManager.hasPermission(permission))

    override suspend fun requestPermission(
        permission: Permission,
    ): Answer<PermissionResult, Failure> = Answer.Success(permissionsManager.requestPermission(permission))

    override suspend fun requestPermissionAfterRationale(
        permission: Permission,
    ): Answer<PermissionResult, Failure> =
        Answer.Success(permissionsManager.requestPermissionAfterRationale(permission))
}
