package com.raxdenstudios.platform.cloudsync.data.datasource.remote.mapper

import com.raxdenstudios.platform.cloudsync.data.network.model.AccountDto
import com.raxdenstudios.platform.cloudsync.data.network.model.AccountSaveDto
import com.raxdenstudios.platform.cloudsync.domain.model.CloudAccountInfo
import com.raxdenstudios.platform.cloudsync.domain.model.CloudSaveInfo
import com.raxdenstudios.platform.cloudsync.domain.model.CloudSaveVersion

/** `GET /v1/account` to [CloudAccountInfo]; missing fields take empty values. */
internal interface CloudAccountDtoDataMapper {

    fun toAccountInfo(
        dto: AccountDto,
    ): CloudAccountInfo
}

internal class CloudAccountDtoDataMapperImpl : CloudAccountDtoDataMapper {

    override fun toAccountInfo(
        dto: AccountDto,
    ): CloudAccountInfo = CloudAccountInfo(
        providers = dto.providers.orEmpty().toSet(),
        createdAtMillis = dto.createdAt ?: 0L,
        save = dto.save?.let(::toSaveInfo),
    )

    private fun toSaveInfo(
        dto: AccountSaveDto,
    ): CloudSaveInfo = CloudSaveInfo(
        version = dto.version?.let(::CloudSaveVersion),
        schemaVersion = dto.schemaVersion,
        sizeBytes = dto.sizeBytes,
        updatedAtMillis = dto.updatedAt,
        platform = dto.platform,
    )
}
