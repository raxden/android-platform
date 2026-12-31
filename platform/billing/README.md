# platform-billing

This module sells Premium with one-time products of Google Play. It buys, restores and syncs the purchases, and keeps the Premium of the user on the device, so it also works offline.
Back to the [root README](../../README.md).

An app has one Premium. It can have several products (a regular price and a reduced one, for example), and all of them give the same Premium. There are no subscriptions, and no server checks the purchases.

**On iOS it only compiles. There is no App Store code yet, so billing does not work there.** See [iOS](#ios).

```kotlin
observeIsPremium(ObserveIsPremiumUseCase.Params)                          // true, false
purchasePremium(PurchasePremiumUseCase.Params(ProductId("premium")))      // opens the purchase sheet
syncPurchases(SyncPurchasesUseCase.Params)                                // asks Google Play again
```

## Set up

These steps are for Android.

**1. Add the dependency.** `platform-core`, `commons-core` and `activity-ktx` come with it. The `BILLING` permission comes from the Google Play library.

```kotlin
implementation(platform("com.raxdenstudios:platform-bom:<version>"))
implementation("com.raxdenstudios:platform-billing")
```

**2. Load the library**, after `CoreDILibrary`, which binds the `DispatcherProvider` it needs:

```kotlin
override fun provideLibs(): List<DILibrary> = listOf(
    CoreDILibrary(),
    BillingDILibrary(
        BillingConfig(
            productIds = setOf(ProductId("premium"), ProductId("premium_early")),
            licenseKey = BuildConfig.PLAY_LICENSE_KEY,
            allowUnverifiedPurchases = BuildConfig.DEBUG,
        ),
    ),
    // ...
)
```

| `BillingConfig` | What to pass |
|---|---|
| `productIds` | **Every product that was ever sold**, also the ones you do not sell now. A product that is missing here is ignored, so the users who bought it lose Premium. An empty set or a blank id fails at startup. |
| `licenseKey` | The public licence key of the app, from Play Console > Monetization setup > Licensing. It is not a secret. |
| `allowUnverifiedPurchases` | `BuildConfig.DEBUG` **of the app**. It accepts purchases without a check, but only while `licenseKey` is blank. The library is published compiled for release, so it cannot know if the app is a debug build. |

**3. Attach the activity on screen.** Google Play opens its sheet from an activity:

```kotlin
// Application.ActivityLifecycleCallbacks
override fun onActivityResumed(activity: Activity) {
    if (activity is ComponentActivity) billingActivityBinder.attach(activity)
}

override fun onActivityPaused(activity: Activity) {
    if (activity is ComponentActivity) billingActivityBinder.detach(activity)
}
```

**4. Sync the purchases.** The library does not start by itself. The app runs `SyncPurchasesUseCase`:

- when it starts and every time it comes back to the foreground;
- on every emission of `ObservePurchaseUpdatesUseCase`, also when it is a failure. Collect it for as long as the process lives.

The app connects to Google Play in the first call that needs it, not before.

**5. Listen to the issues.** Collect `ObserveBillingIssuesUseCase` from the start of the process, before the first sync, and send them to your analytics. They are not repeated for a late listener.

**6. Leave the Premium file out of the backup.** See [Backup](#backup).

## When Premium is given, kept or taken away

Each sync reads the purchases of the account and applies the first row that matches:

| Google Play answers | Stored Premium | `SyncPurchasesUseCase` returns |
|---|---|---|
| Nothing: no connection, or an error | Kept | The failure |
| A paid purchase, with a right signature | **Given** (`Owned`) | `Owned` |
| A purchase that cannot be judged (see the next rows) and a pending one, and the stored Premium is `Owned` | Kept | The failure of the purchase that cannot be judged |
| The purchase that gave the stored Premium (`Owned`), now with a wrong signature | Kept | `BillingFailure.SignatureCheckUnavailable` |
| A pending purchase, with a right signature | `Pending`. It gives nothing | `Pending` |
| A purchase, and `licenseKey` is blank | Kept | `BillingFailure.SignatureCheckUnavailable` |
| A purchase, and `licenseKey` is not a valid RSA key | Kept | `BillingFailure.SignatureCheckUnavailable` |
| A purchase with a right signature, in an unknown state | Kept | `BillingFailure.UnknownPurchaseState` |
| Only other purchases with a wrong signature | **Taken away** (`NotOwned`) | `NotOwned` |
| No purchase of the products (a refund, for example) | **Taken away** (`NotOwned`) | `NotOwned` |

- A user who has Premium never loses it because of a purchase that cannot be judged.
- "Kept" never gives Premium to somebody who did not have it.
- Only the products of `BillingConfig` count.
- With a blank `licenseKey` and `allowUnverifiedPurchases = true`, every signature is taken as right. With any other key the flag does nothing.
- A paid purchase is also acknowledged. If that fails, Premium is given anyway and the next sync tries again. Google Play refunds a purchase that is not acknowledged in 3 days. If an account has two paid purchases, only the first one of the list is acknowledged, so Google Play refunds the duplicate.
- With several paid purchases, the stored purchase stays the same while Google Play still lists it as paid, and `purchased_at` is the earliest time.
- **The library cannot detect a valid key that is not the one of your app before a purchase.** This includes a key with one wrong character that is still a valid key. Users who already have Premium on the device keep it. But **new purchases are charged and rejected**, and nobody can restore Premium on a new install. Test a real purchase before you publish a new key.
- Syncs never run at the same time. A second one waits.

Purchases that are not accepted, and purchases that cannot be acknowledged, are also sent to `ObserveBillingIssuesUseCase`:

| `BillingIssue` | Meaning |
|---|---|
| `AcknowledgeFailed(failure)` | Premium was given, but Google Play does not know it yet. |
| `PurchaseRejected(productId)` | The signature was checked and it is wrong. If many users send it, check `licenseKey`. |
| `PurchaseNotJudged(productId, reason)` | `MissingLicenseKey`, `InvalidLicenseKey` or `UnknownState`. Buyers cannot get Premium: solve it soon. |

## Buy

```kotlin
purchasePremium(PurchasePremiumUseCase.Params(ProductId("premium"))).fold(
    onSuccess = { result -> if (result.isRecovered) onRecovered() else onPremiumState(result.state) },
    onFailure = { failure ->
        when (failure) {
            is BillingFailure.UserCancelled -> Unit
            is PremiumNotStoredFailure -> showNotStoredYet(failure.step)
            else -> showPurchaseError(failure)
        }
    },
)
```

| Result | Meaning |
|---|---|
| Success, `isRecovered = false` | The sheet ended. `state` is what was stored: `Owned`, `Pending`, or `NotOwned` if Google Play does not list the purchase yet. |
| Success, `isRecovered = true` | The account already had Premium. It was restored and **nothing was charged**. |
| `PremiumNotStoredFailure(Sync, failure)` | The sheet ended with a purchase, but it could not be stored. **The user may have been charged**. The next sync fixes it. |
| `PremiumNotStoredFailure(Restore, failure)` | The account already had the product, but it could not be restored. Nothing was charged. |
| `BillingFailure.UserCancelled` | The user closed the sheet. Show nothing. |
| `BillingFailure.SignatureCheckUnavailable` | The licence key is blank or not valid. The sheet was not opened, because that purchase could never give Premium. |
| `BillingFailure.Unavailable` | Billing does not work on this device, or Google Play does not have the product. |
| `Failure.ResourceNotFound` | There is no activity attached. |

`ObservePremiumPurchaseInProgressUseCase` is `true` from before the sheet opens until the result is stored. It always goes back to `false`, also if the screen is closed.

## Public API

| Type | What it does |
|---|---|
| `BillingDILibrary(config)`, `BillingConfig` | Koin library and its configuration. |
| `SyncPurchasesUseCase`, `RestorePurchasesUseCase` | Ask Google Play again and store the result. Restore is the one for the button of the user. |
| `PurchasePremiumUseCase` | Buys one product. |
| `ObservePremiumUseCase` | `PremiumState`: `NotOwned`, `Pending`, `Owned` or `Unavailable`. |
| `ObserveIsPremiumUseCase` | `true` only with `Owned`. It never fails. |
| `ObservePremiumOwnershipUseCase` | If Premium is owned, and when it was bought (`null` if it is not known). |
| `ObservePremiumPurchaseInProgressUseCase` | If a purchase is running in this process. |
| `ObservePurchaseUpdatesUseCase` | Emits when Google Play reports a change by itself. It does not say what changed. |
| `ObserveBillingIssuesUseCase` | The issues of the table above. |
| `GetPremiumOffersUseCase` | One price per product. A product that Google Play does not have is left out. |
| `GetPremiumLastSyncUseCase` | When a sync last worked on this install, or `null`. With `null`, "not owned" only means "not asked yet". |
| `PremiumStoreGateway`, `StorePurchase` | The contract of a store. Apps do not call it. |
| `BillingActivityBinder` | Android only. `attach` and `detach` of the activity on screen. |
| `RedeemCodeIntentFactory` | Android only. The intent of the "Redeem code" page of Google Play. |
| `playStoreQualifier` | Android only. See [A fake store](#a-fake-store-for-debug-builds). |

The library binds only its own types in Koin.

## Stored data

The file is `shared_prefs/premium_entitlement.xml`. The name is fixed, and users already have it, so nothing here can change:

| Key | Type | Value |
|---|---|---|
| `state` | String | `NotOwned`, `Pending` or `Owned`. Missing or unknown means `NotOwned`. |
| `token` | String | The purchase token. The key is missing if there is no purchase. |
| `updated_at` | Long | When it was stored, in epoch milliseconds. |
| `purchased_at` | Long | When it was bought (the earliest paid purchase), in epoch milliseconds. `0` or missing means "not known". |

### Backup

The library cannot leave its file out of Auto Backup. The app must do it. Premium belongs to the Google Play account, not to the backup: on a new device the first sync finds the purchase. A file from a backup would give Premium to another account until the first sync, and `GetPremiumLastSyncUseCase` would say that this install already asked.

If your rules use `<include>`, do not list the file. If they do not, exclude it in **both** files:

```xml
<!-- res/xml/data_extraction_rules.xml, Android 12 and higher -->
<data-extraction-rules>
    <cloud-backup>
        <exclude domain="sharedpref" path="premium_entitlement.xml" />
    </cloud-backup>
    <device-transfer>
        <exclude domain="sharedpref" path="premium_entitlement.xml" />
    </device-transfer>
</data-extraction-rules>
```

```xml
<!-- res/xml/backup_rules.xml, Android 11 and lower -->
<full-backup-content>
    <exclude domain="sharedpref" path="premium_entitlement.xml" />
</full-backup-content>
```

## A fake store for debug builds

`PremiumStoreGateway` has no Android types, so an app can write its own store to test every case without Google Play. Put it in the `debug` source set, so a release build does not have it:

```kotlin
internal class DebugStoreGateway(
    private val play: PremiumStoreGateway,
    private val store: DebugStore,
) : PremiumStoreGateway {

    override suspend fun queryPurchases(): Answer<List<StorePurchase>, Failure> =
        if (store.isEnabled) Answer.Success(store.purchases()) else play.queryPurchases()

    // ...
}

val debugBillingModule = module {
    single<PremiumStoreGateway> { DebugStoreGateway(play = get(playStoreQualifier), store = get()) }
}
```

Load the module after `BillingDILibrary` and before anything asks for billing. `playStoreQualifier` always gives the real Google Play, so the fake store can be switched on and off. The rules, the stored file and the use cases are the real ones.

`queryPurchases` must say exactly what it knows, because an **empty list takes Premium away**:

| Case | Return |
|---|---|
| The store answered, and there is no purchase | `Answer.Success(emptyList())` |
| Paid or pending | `StorePurchase.Verified(purchase)`, with its `state` |
| The purchase is false | `StorePurchase.Rejected(productId, token)` |
| There is a purchase, but nothing can be said about it | `StorePurchase.NotJudged(productId, reason)` |
| The store could not be asked | `Answer.Failure(failure)` |

## iOS

The module has the targets `iosArm64` and `iosSimulatorArm64`.

| Code | Android | iOS |
|---|---|---|
| Models, `BillingConfig`, use case interfaces, `PremiumStoreGateway` | yes | yes |
| A store | Google Play | **no** |
| `BillingActivityBinder`, `RedeemCodeIntentFactory`, `playStoreQualifier` | yes | no |

There is no `PremiumStoreGateway` for the App Store. So on iOS **nobody can buy or restore Premium, and Koin fails when it creates a use case**. The iOS code is compiled, but it has never run.

A gateway with StoreKit must take care of this: StoreKit does not list pending purchases. The gateway has to remember them and return them as `Pending`. If it does not, a sync removes the pending state.

## Move an app that has its own `data/billing`

The file on the device is the same, so users keep their Premium. RadioSquare installs have no `purchased_at`: it is "not known" until the first sync.

1. Before you delete anything, check that `productIds` has every product of the old code.
2. Replace the module with `BillingDILibrary(BillingConfig(...))`. Pass the licence key and `BuildConfig.DEBUG` from the app.
3. Change the package `com.raxdenstudios.app.data.billing` to `com.raxdenstudios.platform.billing`.
4. Change the calls:

| Before | Now |
|---|---|
| `GetPremiumOfferUseCase` (SquareBits) | `GetPremiumOffersUseCase`. Look for the offer by `productId`. |
| `PremiumProduct` (RadioSquare) | `ProductId`. Keep the enum in the app and convert it: the price cache stores its names. |
| `PurchasePremiumUseCase` returns `PremiumState` | It returns `PremiumPurchaseResult(state, isRecovered)`, and needs a `productId`. |
| `BillingFailure.AlreadyOwned` after a restore (RadioSquare) | A success with `isRecovered = true`. |
| The failure of the sync after the sheet (RadioSquare) | It is inside a `PremiumNotStoredFailure`. Do not say "you were not charged" when `step` is `Sync`. |
| `ObservePurchaseUpdatesUseCase` returns a list | It returns `Unit`. Run a sync. |
| `GetPremiumLastSyncUseCase` returns `java.time.Instant` (RadioSquare) | It returns `kotlin.time.Instant`. |
| `BillingIssue.PurchaseRejected(reason)` (SquareBits) | `InvalidSignature` is `PurchaseRejected(productId)`. `UnknownState` is `PurchaseNotJudged(productId, reason)`. |
| `BillingClientDataSource` and the debug store (RadioSquare) | `PremiumStoreGateway` and `playStoreQualifier`. |
| `RequestPremiumPromptUseCase`, `DismissPremiumPromptUseCase` (SquareBits) | They are not in the library. Keep them in the app. |

5. Check the backup rules of the app.
6. Test with a real account before you publish: buy, install again, update an app that has Premium, open it without a connection, and refund.
