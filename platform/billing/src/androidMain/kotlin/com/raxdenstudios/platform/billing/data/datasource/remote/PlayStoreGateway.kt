package com.raxdenstudios.platform.billing.data.datasource.remote

import android.content.Context
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClient.BillingResponseCode
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.PurchasesUpdatedListener
import com.android.billingclient.api.acknowledgePurchase
import com.android.billingclient.api.queryProductDetails
import com.android.billingclient.api.queryPurchasesAsync
import com.raxdenstudios.commons.core.Answer
import com.raxdenstudios.commons.core.ext.flatMap
import com.raxdenstudios.commons.core.ext.onFailure
import com.raxdenstudios.commons.coroutines.DispatcherProvider
import com.raxdenstudios.commons.coroutines.ext.coFlatMap
import com.raxdenstudios.platform.billing.activity.BillingActivityProvider
import com.raxdenstudios.platform.billing.data.datasource.remote.mapper.BillingFailureMapper
import com.raxdenstudios.platform.billing.data.datasource.remote.mapper.PremiumOfferDataMapper
import com.raxdenstudios.platform.billing.data.datasource.remote.mapper.StorePurchaseDataMapper
import com.raxdenstudios.platform.billing.data.security.PurchaseSignatureVerifier
import com.raxdenstudios.platform.billing.domain.model.BillingFailure
import com.raxdenstudios.platform.billing.domain.model.PremiumOffer
import com.raxdenstudios.platform.billing.domain.model.ProductId
import com.raxdenstudios.platform.billing.domain.model.PurchaseToken
import com.raxdenstudios.platform.billing.store.PremiumStoreGateway
import com.raxdenstudios.platform.billing.store.StorePurchase
import com.raxdenstudios.platform.core.domain.ext.toUnknownError
import com.raxdenstudios.platform.core.domain.model.Failure
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import timber.log.Timber
import kotlin.coroutines.resume

/**
 * [PremiumStoreGateway] over the Play Billing Library, for the one-time products (`INAPP`) of the app. Every call
 * connects first when the client is not ready. The client is built with `enableAutoServiceReconnection()`, so the
 * library opens a dropped connection again on the next call. Pending purchases are enabled for one-time products.
 *
 * The store is available until Play answers `BILLING_UNAVAILABLE`, and again after a successful connection. A response
 * code other than `OK` is a [BillingFailure]; any exception of the SDK is a [Failure.Unknown], except a
 * [CancellationException], which is always rethrown.
 *
 * Bind it as a single instance: it owns the one [BillingClient] of the process, its connection and the purchase flow in
 * progress. The purchase listener and the purchase flow run on the main thread ([DispatcherProvider.main]), so the
 * flow in progress needs no synchronisation; the connection is opened under a [Mutex].
 */
internal class PlayStoreGateway(
    context: Context,
    private val activityProvider: BillingActivityProvider,
    private val paramsFactory: BillingParamsFactory,
    private val signatureVerifier: PurchaseSignatureVerifier,
    private val purchaseDataMapper: StorePurchaseDataMapper,
    private val offerDataMapper: PremiumOfferDataMapper,
    private val failureMapper: BillingFailureMapper,
    private val dispatcherProvider: DispatcherProvider,
) : PremiumStoreGateway,
    PurchasesUpdatedListener {

    private val appContext = context.applicationContext
    private val billingClient: BillingClient by lazy { paramsFactory.createBillingClient(appContext, this) }
    private val connectionMutex = Mutex()
    private val availability = MutableStateFlow(true)
    private val purchaseUpdates = MutableSharedFlow<Answer<Unit, Failure>>(
        extraBufferCapacity = PURCHASE_UPDATES_BUFFER,
    )
    private var purchaseFlowInProgress: CompletableDeferred<BillingResult>? = null

    override fun observeAvailability(): Flow<Answer<Boolean, Failure>> =
        availability.map { isAvailable -> Answer.Success(isAvailable) }

    override fun observePurchaseUpdates(): Flow<Answer<Unit, Failure>> = purchaseUpdates.asSharedFlow()

    override suspend fun queryOffers(): Answer<List<PremiumOffer>, Failure> =
        queryProductDetails().flatMap { productDetailsList -> toPremiumOffers(productDetailsList) }

    override suspend fun launchPurchase(
        productId: ProductId,
    ): Answer<Unit, Failure> {
        // Nobody can pay into a state where the purchase would never be verified, and so would never grant Premium.
        val reason = signatureVerifier.unavailableReason
        if (reason != null) {
            Timber.e("A Premium purchase was refused: $reason")
            return Answer.Failure(BillingFailure.SignatureCheckUnavailable("Purchases cannot be verified: $reason"))
        }
        return queryProductDetails()
            .flatMap { productDetailsList -> findProduct(productDetailsList, productId) }
            .coFlatMap { productDetails -> launchPurchaseFlow(productDetails) }
    }

    override suspend fun queryPurchases(): Answer<List<StorePurchase>, Failure> = withConnection(QUERY_PURCHASES) {
        val result = billingClient.queryPurchasesAsync(paramsFactory.createPurchasesQuery())
        result.billingResult.toAnswer(QUERY_PURCHASES) { purchaseDataMapper.toStorePurchases(result.purchasesList) }
    }

    override suspend fun acknowledgePurchase(
        token: PurchaseToken,
    ): Answer<Unit, Failure> = withConnection(ACKNOWLEDGE_PURCHASE) {
        billingClient.acknowledgePurchase(paramsFactory.createAcknowledgeParams(token))
            .toAnswer(ACKNOWLEDGE_PURCHASE) { }
    }.onFailure { failure -> Timber.w("The Premium purchase could not be acknowledged: ${failure.message}") }

    /**
     * Play's answer to a purchase flow, or an update outside one. Called on the main thread. The purchases are not read
     * here: whoever is told asks for all of them again, so they are judged in one place.
     */
    override fun onPurchasesUpdated(
        billingResult: BillingResult,
        purchases: List<Purchase>?,
    ) {
        val isFlowAnswer = purchaseFlowInProgress?.complete(billingResult) ?: false
        if (!isFlowAnswer) purchaseUpdates.tryEmit(billingResult.toAnswer(PURCHASE_UPDATE) { })
    }

    private suspend fun queryProductDetails(): Answer<List<ProductDetails>, Failure> = withConnection(QUERY_PRODUCTS) {
        val result = billingClient.queryProductDetails(paramsFactory.createProductsQuery())
        result.billingResult.toAnswer(QUERY_PRODUCTS) { result.productDetailsList.orEmpty() }
    }

    /** One flow at a time; the activity is read on the main thread, where Play Billing must be launched. */
    private suspend fun launchPurchaseFlow(
        productDetails: ProductDetails,
    ): Answer<Unit, Failure> = withContext(dispatcherProvider.main) {
        val activity = activityProvider.foregroundActivity()
        when {
            activity == null -> Answer.Failure(Failure.ResourceNotFound(NO_FOREGROUND_ACTIVITY))

            purchaseFlowInProgress != null -> Answer.Failure(Failure.Unknown(PURCHASE_ALREADY_IN_PROGRESS))

            else -> awaitPurchaseFlow {
                billingClient.launchBillingFlow(activity, paramsFactory.createFlowParams(productDetails))
            }
        }
    }

    /**
     * Registers the flow in progress before launching it, so [onPurchasesUpdated] hands its result here and not to
     * [observePurchaseUpdates]. When the caller is cancelled while the sheet is open, the flow is released and the
     * result goes to [observePurchaseUpdates].
     */
    private suspend fun awaitPurchaseFlow(
        launch: () -> BillingResult,
    ): Answer<Unit, Failure> {
        val purchaseFlow = CompletableDeferred<BillingResult>().also { purchaseFlowInProgress = it }
        try {
            return runPlayCall(LAUNCH_PURCHASE) { launch() }
                .flatMap { launchResult -> launchResult.toAnswer(LAUNCH_PURCHASE) { } }
                .coFlatMap { purchaseFlow.await().toAnswer(PURCHASE_UPDATE) { } }
        } finally {
            purchaseFlowInProgress = null
        }
    }

    /** Opens the connection when the client is not ready, then runs [block]; an exception of the SDK is a failure. */
    private suspend fun <T> withConnection(
        operation: String,
        block: suspend () -> Answer<T, Failure>,
    ): Answer<T, Failure> = connect().coFlatMap {
        runPlayCall(operation) { block() }.flatMap { answer -> answer }
    }

    private suspend fun connect(): Answer<Unit, Failure> = connectionMutex.withLock {
        if (billingClient.isReady) {
            Answer.Success(Unit)
        } else {
            runPlayCall(CONNECT) { startConnection() }
                .flatMap { setupResult -> setupResult.toAnswer(CONNECT) { availability.value = true } }
        }
    }

    /**
     * Runs a Play Billing call. A [CancellationException] (the caller was cancelled) is always rethrown, so it cancels
     * the caller and is never turned into a [Failure]; any other exception of the SDK is a [Failure.Unknown].
     */
    @Suppress("TooGenericExceptionCaught") // The SDK documents no exception types; any of them is a failed call.
    private suspend fun <T> runPlayCall(
        operation: String,
        call: suspend () -> T,
    ): Answer<T, Failure> = try {
        Answer.Success(call())
    } catch (error: CancellationException) {
        throw error
    } catch (error: Exception) {
        Answer.Failure(error.toUnknownError("$operation failed"))
    }

    private suspend fun startConnection(): BillingResult = suspendCancellableCoroutine { continuation ->
        billingClient.startConnection(
            object : BillingClientStateListener {
                override fun onBillingSetupFinished(
                    billingResult: BillingResult,
                ) {
                    if (continuation.isActive) continuation.resume(billingResult)
                }

                // The library reconnects by itself (enableAutoServiceReconnection) on the next call.
                override fun onBillingServiceDisconnected() = Unit
            },
        )
    }

    private fun findProduct(
        productDetailsList: List<ProductDetails>,
        productId: ProductId,
    ): Answer<ProductDetails, Failure> =
        productDetailsList.firstOrNull { productDetails -> productDetails.productId == productId.value }
            ?.let { productDetails -> Answer.Success(productDetails) }
            ?: Answer.Failure(BillingFailure.Unavailable("Play has no product '${productId.value}' for this app"))

    private fun toPremiumOffers(
        productDetailsList: List<ProductDetails>,
    ): Answer<List<PremiumOffer>, Failure> {
        val offers = productDetailsList.mapNotNull { productDetails -> offerDataMapper.toPremiumOffer(productDetails) }
        return if (offers.isEmpty()) {
            Answer.Failure(BillingFailure.Unavailable(NO_PREMIUM_OFFER))
        } else {
            Answer.Success(offers)
        }
    }

    /** `OK` runs [onOk]; any other code is a [BillingFailure], and `BILLING_UNAVAILABLE` marks billing unavailable. */
    private fun <T> BillingResult.toAnswer(
        operation: String,
        onOk: () -> T,
    ): Answer<T, Failure> = if (responseCode == BillingResponseCode.OK) {
        Answer.Success(onOk())
    } else {
        if (responseCode == BillingResponseCode.BILLING_UNAVAILABLE) availability.value = false
        Answer.Failure(failureMapper.toFailure(responseCode, debugMessage, operation))
    }

    private companion object {
        const val PURCHASE_UPDATES_BUFFER = 8
        const val CONNECT = "Billing connection"
        const val QUERY_PRODUCTS = "Premium products query"
        const val QUERY_PURCHASES = "Purchases query"
        const val ACKNOWLEDGE_PURCHASE = "Purchase acknowledgement"
        const val LAUNCH_PURCHASE = "Premium purchase flow"
        const val PURCHASE_UPDATE = "Purchase update"
        const val NO_FOREGROUND_ACTIVITY = "No activity on screen to open the Play purchase sheet"
        const val PURCHASE_ALREADY_IN_PROGRESS = "A Premium purchase is already in progress"
        const val NO_PREMIUM_OFFER = "Play has no Premium product with a one-time offer"
    }
}
