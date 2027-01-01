# platform-cloudsync

This module keeps the data of an app the same on all the devices of a user. The data is one document per account, and it is stored by the API of the app. The module decides when to merge, when to ask the user and when to upload. The app decides what is in the document and how two documents are merged.
Back to the [root README](../../README.md).

The account is optional. The app works the same while nobody is signed in.

**On iOS it only compiles. There is no account and no network there yet, so the sync does not work.** See [iOS](#ios).

```kotlin
signInToCloud(SignInToCloudUseCase.Params)                              // Google picker and first sync
syncCloudSave(SyncCloudSaveUseCase.Params(CloudSyncTrigger.APP_OPEN))   // read, merge, upload
observeCloudAccount(ObserveCloudAccountUseCase.Params)                  // what to show in the settings
```

## Set up

These steps are for Android.

**1. Add the dependency.** `platform-core` comes with it. Add `platform-auth` too, because the app loads it.

```kotlin
implementation(platform("com.raxdenstudios:platform-bom:<version>"))
implementation("com.raxdenstudios:platform-cloudsync")
implementation("com.raxdenstudios:platform-auth")
```

**2. Set up the account.** Follow the [README of platform-auth](../auth/README.md).

**3. Load the library**, after `CoreDILibrary` and `AuthDILibrary`:

```kotlin
override fun provideLibs(): List<DILibrary> = listOfNotNull(
    CoreDILibrary(),
    googleServerClientId?.let(::AuthDILibrary),
    CloudSyncDILibrary(
        CloudSyncConfig(
            baseUrl = "https://api.example.com/",
            isAccountAvailable = googleServerClientId != null,
        ),
    ),
    // ...
)
```

| `CloudSyncConfig` | What to pass |
|---|---|
| `baseUrl` | The API of the app, ending in `/`. A blank url, or one without the last `/`, fails at startup. See [The server](#the-server). |
| `isAccountAvailable` | If this build can sign in with Google. It must be `true` only when `AuthDILibrary` is loaded. With `false`, nothing syncs and the account is `CloudAccount.Unavailable`. |
| `clock` | Optional, `Clock.System` by default. The time of the documents and of the last sync. Pass your own only if the app can change its time, for example in debug builds. It is not bound in Koin. |

**4. Bind the switch.** It turns the sync off without a new version, usually with a remote flag. If the switch fails, the sync is on. A change counts from the next call. `ObserveCloudAccountUseCase` reads the switch only when a collection starts.

```kotlin
internal class RemoteConfigCloudSyncSwitch(
    private val getRemoteConfig: GetRemoteConfigUseCase,
) : CloudSyncSwitch {

    override suspend fun isEnabled(): Answer<Boolean, Failure> =
        getRemoteConfig(GetRemoteConfigUseCase.Params).then { config -> config.isCloudSyncEnabled }
}

factoryOf(::RemoteConfigCloudSyncSwitch) bind CloudSyncSwitch::class
```

**5. Write the document and its store**, and bind the store as `CloudDocumentStore`. See [The document](#the-document).

**6. Let Koin start WorkManager.** The background upload needs it. `KoinDIApp` of `platform-core` installs the worker factory. The app removes the default initializer from its manifest:

```xml
<provider
    android:name="androidx.startup.InitializationProvider"
    android:authorities="${applicationId}.androidx-startup"
    android:exported="false"
    tools:node="merge">
    <meta-data
        android:name="androidx.work.WorkManagerInitializer"
        android:value="androidx.startup"
        tools:node="remove" />
</provider>
```

**7. Call the library at the right moments.** It does not start by itself:

| When | Call |
|---|---|
| The app opens or comes back to the foreground (at most every few minutes) | `SyncCloudSaveUseCase(APP_OPEN)` |
| The data on the device changes | `MarkCloudSaveDirtyUseCase`, and after a pause `SyncCloudSaveUseCase(LOCAL_CHANGE)` |
| The app goes to the background | `ScheduleCloudSaveUploadUseCase` |
| The user presses "Sync now" | `SyncCloudSaveUseCase(MANUAL)` |

`BACKGROUND`, `SIGN_IN` and `DECISION` are started by the library.

**8. Check the backup rules.** See [Backup](#backup).

A minified app needs no rules of its own: the library brings the one that its HTTP calls need.

## The document

The app writes four types. The library never looks inside the document.

```kotlin
data class NotesDocument(
    override val schemaVersion: Int,
    val writer: CloudDocumentStamp,
    val notes: List<Note>,
) : CloudDocument {

    override val isNewerThanSupported = schemaVersion > SCHEMA_VERSION

    override val summary = NotesSummary(count = notes.size)

    // The writer and the time do not count.
    override fun hasSameContentAs(other: CloudDocument) = notes == (other as NotesDocument).notes

    override fun mergeAnomaliesSince(before: CloudDocument) = emptySet<CloudSyncAnomaly>()
}

data class NotesSummary(val count: Int) : CloudSummary {
    override val hasContent = count > 0
    override fun toHeaderValue() = """{"notes":$count}"""
}
```

- `CloudDocumentStore` reads the data (`export`), merges a document into it (`merge`), replaces it (`replace`), and converts documents to bytes and back (`encode`, `decode`). The library does the gzip.
- **`merge` must read the data and write the result in one transaction.** The user can change the data while a sync runs. Merging the same document twice must change nothing.
- `exportOver` is optional. It is an `export` for the case when the user chose this device and there is a cloud save to replace. By default it calls `export`.
- `onSynced` is optional. The library calls it when the cloud holds a document: the server accepted the upload, or it already had the same content. Use it to keep the last document that the device and the cloud had in common, for example for a three-way merge. See [Keep the last synced document](#keep-the-last-synced-document).
- Return errors as `Answer.Failure`. If the store throws, the sync also ends with a failure, and the cloud stays as it was.
- `encode` and `decode` run on `DispatcherProvider.default`. The other functions run where the sync was started, so change the dispatcher to use the disk.
- `decode` must read every old format. A newer format is read as far as possible, with `isNewerThanSupported = true`.
- `hasContent` decides if the user is asked in the first sync. Do not count things that a new install also has.
- `CloudSummary` must be a data class. The app casts it to its own type to show it.
- `CloudDocumentStamp` has the id of this installation, the version of the app and the time. Use the id to keep one counter per device.

### Keep the last synced document

```kotlin
override suspend fun onSynced(
    document: CloudDocument,
): Answer<Unit, Failure> = lastSyncedNotesFile.write(document as NotesDocument)
```

- It gets the document that was uploaded. If nothing had to be uploaded, it gets the result of `merge` or `replace`.
- It is not called if the sync fails, if it stops to ask the user, or if the cloud has a newer format. If another device wrote first, only the try that ends well calls it.
- It runs after the server accepts the document and **before** the library records the sync. If it fails, the sync ends with `CloudSyncFailure.SyncedDocumentNotKept`, the changes stay pending, and a background sync calls it again. So writing the same document twice must change nothing.
- If it always fails, there is no endless loop. The background sync waits longer each time and stops after 8 retries. A new series starts only when the app starts another sync. If the content is the same, nothing is uploaded again.
- **The app must drop the document that it kept** when `DeleteCloudSaveUseCase` or `DeleteCloudAccountUseCase` ends well, and when `CloudSyncEvent.SaveDeletedElsewhere` arrives. The library does not call the store in these cases. An old document would make the next merge take missing data for deleted data.

**Dropping it is not enough: give each cloud save an id.** The kept document can belong to another save, and the library does not tell the app:

- The save was deleted and created again while this device did not sync. There is no event, because the device finds a save.
- The user moved to another account.

Then everything that the new save does not have looks deleted, and the merge would delete it from the device. An app that compares with the kept document must put a random id in its own document. The id is created with each new save and never changes after that. **If the id of the kept document and the id of the document from the cloud are not the same, ignore the kept document** and add the two sides.

The app does not need to know if the cloud is empty. These rules are enough:

| Function | Id of the document that it returns |
|---|---|
| `export` | A new random id, every time. It is uploaded only when there is no cloud save. |
| `exportOver` | The id of the document from the cloud, or a new random one if it has none. It is uploaded when the user chose `USE_DEVICE` and there is a cloud save. |
| `merge`, `replace` | The id of the document that came from the cloud, or a new random one if it has none |

`exportOver` is the reason why `USE_DEVICE` also changes the other devices. It is still the same save, so they compare with the document that they kept, and they also delete what this device does not have. By default `exportOver` is `export`: with ids, the app must override it.

`hasSameContentAs` must not compare the id. There is one exception: it must return `false` when the document from the cloud has no id, so the next sync uploads one. If the document from the cloud has no id, because an old version of the app wrote it, ignore the kept document too.

```kotlin
override suspend fun export(
    stamp: CloudDocumentStamp,
): Answer<CloudDocument, Failure> = exportAs(newSaveId(), stamp)

override suspend fun exportOver(
    cloud: CloudDocument,
    stamp: CloudDocumentStamp,
): Answer<CloudDocument, Failure> = exportAs((cloud as NotesDocument).saveId ?: newSaveId(), stamp)

override suspend fun merge(
    document: CloudDocument,
    stamp: CloudDocumentStamp,
): Answer<CloudDocument, Failure> {
    val cloud = document as NotesDocument
    return lastSyncedNotesFile.read().coFlatMap { kept ->
        val base = kept?.takeIf { cloud.saveId != null && it.saveId == cloud.saveId }
        notesRepository
            .updateInTransaction { local -> NotesMerger.merge(base?.notes, local, cloud.notes) }
            .then { merged -> cloud.copy(saveId = cloud.saveId ?: newSaveId(), writer = stamp, notes = merged) }
    }
}
```

## What a sync does

Only one sync runs at a time. It reads the cloud, reads the device, and applies the first row that matches:

| Data on the device belongs to | Device | Cloud | What happens |
|---|---|---|---|
| This account, synced since the last sign-in | any | deleted | Nothing is uploaded, and the device [signs out](#the-cloud-save-was-deleted-from-another-device) |
| This account | any | any | Merge |
| Another account | any | any | **Asks** (`OtherAccount`). Two accounts are never mixed. |
| Nobody yet | empty | any | Merge: the cloud is restored without a question |
| Nobody yet | with content | empty | Merge: the device is uploaded |
| Nobody yet | with content | with content | **Asks** (`FirstSync`) |

- The upload is conditional. If another device wrote first, everything is read and merged again, at most 3 times.
- If the cloud already has the same content, nothing is uploaded.
- Before the data of the device is replaced, it is saved in a [backup file](#stored-data). If the backup fails, nothing is replaced.
- A document of a newer format is merged, but **never overwritten**. The state is `UpdateRequired`.
- If the server refuses a write because it would lose data, the sync **asks** (`DataRegression`).
- If something fails and it is worth trying again, a background upload waits for a network and tries at most 8 times. It respects `Retry-After`, up to one hour.
- If the server rejects the account (`401` twice, the second time with a new token), the device signs out. The data on the device stays.

### The cloud save was deleted from another device

The user deletes the cloud save on phone A. Phone B had already synced with the same account, and now the server answers `404` with the code `save_not_found`. Phone B does not upload its data again. It does the same as `DeleteCloudSaveUseCase`:

- It signs out, forgets the version and the time of the last sync, and cancels the background upload. It does not try again.
- The data on the device and its owner stay. If the user signs in again with the same account, the data is uploaded as a new cloud save.
- The sync ends with `CloudSyncFailure.SaveDeletedElsewhere`, and `CloudSyncEvent.SaveDeletedElsewhere` is published. There is no `CloudSyncEvent.Failed`. Use the event to tell the user why the account is signed out.
- If the sign-out fails, the sync ends with that failure and with `CloudSyncEvent.Failed`. The device is still signed in, and the next sync tries again.

**Do not collect this event in a screen.** It can come from the background upload, when no screen is open, and it is not repeated for a late listener. Collect the events at application level from the start of the process, store the notice, and keep it until a screen shows it:

```kotlin
// In a class that the Application starts.
scopeProvider.default.launch {
    observeCloudSyncEvents(ObserveCloudSyncEventsUseCase.Params).collect { answer ->
        answer.onCoSuccess { event ->
            if (event == CloudSyncEvent.SaveDeletedElsewhere) saveDeletedNoticeRepository.setPending()
        }
    }
}
```

This never happens when the user chooses an account to sign in, with `SignInToCloudUseCase` or in the sheet of `RestoreReturningUserUseCase`. They forget the version that the device had, so if the cloud save is gone, the data is uploaded as a new one at the first try. It is the same if that first sync fails and a later one tries again, or if it asks the user a question first. If the cloud save still exists, it is merged as always, without an extra question. If the version cannot be forgotten (the disk is full, for example), the sign-in fails before the picker or the sheet opens. If the account was already signed in, `SignInToCloudUseCase` ends its first sync as failed.

`RestoreReturningUserUseCase` does not ask a user who is already signed in, so the rule of this section applies: if the cloud save was deleted, the device signs out, the event is published, and the last value is `NOTHING_RESTORED`, also when the device has data.

### Questions to the user

The state is `CloudSyncState.NeedsDecision(decision)`, and automatic syncs wait. Show `decision.choices` with `decision.defaultChoice` selected, and send the answer to `ResolveCloudSyncDecisionUseCase`. `USE_CLOUD` and `USE_DEVICE` throw data away, so ask the user to confirm them.

| Decision | Choices |
|---|---|
| `FirstSync` | `COMBINE` (default), `USE_CLOUD`, `USE_DEVICE` |
| `OtherAccount`, the cloud has content | `USE_CLOUD`, `CANCEL` (default, signs out) |
| `OtherAccount`, the cloud is empty | `USE_DEVICE`, `CANCEL` (default, signs out) |
| `DataRegression` | `USE_CLOUD`, `USE_DEVICE`, `CANCEL` (default, stops the automatic syncs) |

## Public API

| Type | What it does |
|---|---|
| `CloudSyncDILibrary(config)`, `CloudSyncConfig` | Koin library and its configuration. |
| `CloudSyncSwitch`, `CloudDocumentStore` | The app writes and binds them. |
| `CloudDocument`, `CloudSummary`, `CloudSyncAnomaly` | The app writes them. |
| `CloudDocumentStamp`, `CloudDeviceId` | Who writes a document, and when. |
| `SignInToCloudUseCase` | Opens the Google picker and runs the first sync. On success the account is signed in, even if the sync failed. |
| `RestoreReturningUserUseCase` | Offers a user who signed in before (reinstall, data cleared) to get their data back, for example on the first launch. A new user sees nothing. It emits `ReturningUserRestore`. |
| `SignOutOfCloudUseCase` | Signs out and cancels the upload. The data and its owner stay. |
| `SyncCloudSaveUseCase` | Runs a sync. |
| `ResolveCloudSyncDecisionUseCase` | Applies the answer of the user. |
| `MarkCloudSaveDirtyUseCase`, `ScheduleCloudSaveUploadUseCase` | Remember a change, and upload it in the background. |
| `ObserveCloudAccountUseCase` | `CloudAccount`: `Unavailable`, `SignedOut` or `SignedIn(email, sync)`. |
| `ObserveCloudSyncEventsUseCase` | `CloudSyncEvent`s for analytics and messages. They are not repeated for a late listener, so collect them at application level. |
| `IsCloudSaveEnabledUseCase` | If the switch is on and the build can sign in. |
| `GetCloudAccountInfoUseCase` | What the server has for the account. |
| `DeleteCloudSaveUseCase`, `DeleteCloudAccountUseCase` | Delete the document, or the whole account, on the server. The data on the device stays. After the document is deleted, the other devices sign out in their next sync. |
| `CloudSyncFailure` | The failures of the module. The failures of the sign-in come from `platform-auth`. |

**The names of the enums are not analytics values.** `CloudSyncTrigger`, `CloudSyncErrorReason`, `CloudSyncDirection`, `CloudSyncDecisionKind` and `CloudSyncChoice` can change their names in a new version. Write a mapper in the app with your own values, and do not send `name`.

The module has no texts, no screens and no analytics. The library binds only its own types in Koin.

### Update from 1.2

In 1.3, two sealed types have new members. A `when` that lists all the members, without `else`, needs a new branch to compile:

| Type | New branch | What to do |
|---|---|---|
| `CloudSyncEvent` | `CloudSyncEvent.SaveDeletedElsewhere ->` (an object, without `is`) | Tell the user that the cloud save was deleted from another device, and that the data on this one stays. Send your analytics event. |
| `CloudSyncFailure` | `is CloudSyncFailure.SaveDeletedElsewhere ->` | It is not an error to try again. The device is already signed out. |
| `CloudSyncFailure` | `is CloudSyncFailure.SyncedDocumentNotKept ->` | Only if the app writes `onSynced`. The library tries again by itself. |

`CloudDocumentStore.onSynced` does nothing by default, and `exportOver` calls `export`, so a store that exists needs no change.

## The server

Every call has `Authorization: Bearer <ID token>`. The body of a document is `application/octet-stream`: the bytes of the store with gzip, without `Content-Encoding`.

| Call | Answer |
|---|---|
| `GET /v1/save` | `200` with the document, `ETag` (the version, a number) and `X-Save-Schema-Version`. `X-Save-Updated-At` is optional. `404` with the code `save_not_found` if there is none: a device that had already synced then [signs out](#the-cloud-save-was-deleted-from-another-device). |
| `PUT /v1/save` | The new version, in the body (`{"version":2,"updatedAt":…}`) or in `ETag`. |
| `DELETE /v1/save` | Deletes the document. |
| `GET /v1/account` | `{"uid","providers","createdAt","save"}`. `save` is `null` or `{"version","schemaVersion","sizeBytes","updatedAt","platform"}`. |
| `DELETE /v1/account` | Deletes the account, its document and its user. |

`PUT` sends these headers:

| Header | Value |
|---|---|
| `If-Match: "<version>"` or `If-None-Match: *` | The version that was read, or `*` if there was none. |
| `X-Save-Schema-Version` | `CloudDocument.schemaVersion` |
| `X-Save-Summary` | `CloudSummary.toHeaderValue()` |
| `X-Save-Replace: confirmed` | Only when the user chose `USE_DEVICE`. |
| `X-App-Platform`, `X-App-Version` | `android`, and the version of the app. |

An error has the body `{"error","message"}`. The library only reads the status, except for the `404` of `GET /v1/save`:

| Status | Failure |
|---|---|
| `400` | `CloudSyncFailure.InvalidRequest` |
| `401` | `Failure.Unauthorized`, after one try with a new token |
| `404` of `GET /v1/save` | With the code `save_not_found`, the account has no document and it is not a failure. **With any other code, or without one, it is `Failure.Network.Server`**: nothing is uploaded and the device stays signed in. |
| `404` of the other calls | `Failure.ResourceNotFound` |
| `409` | `CloudSyncFailure.NewerSchema` |
| `412` | `CloudSyncFailure.VersionConflict`, and `ConflictRetriesExhausted` after 3 |
| `413` | `CloudSyncFailure.PayloadTooLarge` |
| `422` | `CloudSyncFailure.DataRegression`, which becomes a question |
| `428` | `CloudSyncFailure.PreconditionRequired` |
| `429`, `503` | `CloudSyncFailure.RateLimited`, `Unavailable`. They read `Retry-After` in seconds. |

## Stored data

Users already have these files, so no name, key or type can change. A test checks them with the literal names.

| Where | Key | Type | Value |
|---|---|---|---|
| `shared_prefs/cloud_save.xml` | `owner_uid` | String | The account that owns the data on the device |
| | `version` | Long | The last version read or written |
| | `last_synced_at` | Long | Epoch milliseconds |
| | `dirty` | Boolean | If there are changes to upload |
| `shared_prefs/cloud_save_device.xml` | `device_id` | String | A random UUID, one per install |
| `files/cloud_save_backup.json.gz` | | | The data before the last replace |
| `files/cloud_save_backup.1.json.gz` | | | The backup before that one |

The unique work of WorkManager is `cloud_save_upload`.

### Backup

The app writes the Auto Backup rules, in `data_extraction_rules.xml` and in `backup_rules.xml`:

- **Copy `cloud_save.xml` if you also copy the data of the app.** A new phone then knows the owner, and merges without a question. If you do not copy the data, do not copy this file.
- **Never copy `cloud_save_device.xml`.** Two devices would have the same id.
- Never copy the two `cloud_save_backup` files.

If your rules use `<include>`, only list `cloud_save.xml`. If they do not, exclude the other three:

```xml
<exclude domain="sharedpref" path="cloud_save_device.xml" />
<exclude domain="file" path="cloud_save_backup.json.gz" />
<exclude domain="file" path="cloud_save_backup.1.json.gz" />
```

## Move an app that already has this code

The stored names are the same, so there is nothing to migrate. Two things to know:

- **An upload that waits in WorkManager during the update** has the old class name of the worker, so it cannot run. While it waits (offline, for example), `ScheduleCloudSaveUploadUseCase` keeps that old work and does not add a new one. When there is a network it fails once, and after that new uploads work again. Until then there is no background upload. Nothing is lost: `dirty` is still `true`, and the next sync with the app open uploads the changes.
- **Analytics.** If the app sent the names of its own enums, map the enums of the library to the same values as before.

## iOS

| Part | iOS |
|---|---|
| Rules, models, use cases, `cloud_save` and `cloud_save_device` (in `NSUserDefaults`) | Compiled |
| Account, network, gzip, backup files, background upload, version of the app | Missing |

The missing parts are not bound, so Koin fails when it creates a use case. Do not load `CloudSyncDILibrary` on iOS yet.
