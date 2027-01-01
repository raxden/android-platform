package com.raxdenstudios.platform.cloudsync.data.datasource.local

import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.platform.core.domain.model.Failure

/** The version name of the installed app (`1.22.0`), written in the document and sent in `X-App-Version`. */
internal interface AppVersionLocalDataSource {

    suspend fun getAppVersion(): Answer<String, Failure>
}
