@file:Suppress("TooManyFunctions")

package org.fossify.gallery.immich

import android.content.Context
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import java.io.File
import java.util.concurrent.atomic.AtomicLong

private const val FIRST_PAGE = 1

data class ImmichFeedState(
    val items: List<ImmichAsset> = emptyList(),
    val totalCount: Int? = null,
    val isInitialLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val isLoadingMore: Boolean = false,
    val hasMore: Boolean = true,
    val errorMessage: String? = null,
    val isSessionExpired: Boolean = false,
    val activeQuery: String = "",
)

class ImmichRepository internal constructor(
    private val apiClient: ImmichApiClient,
    val connectionState: StateFlow<ImmichConnectionState>,
    private val onSaveAccount: (ImmichAccount) -> Unit,
    private val onClearAccount: () -> Unit,
) {
    constructor(
        credentialsStore: ImmichCredentialsStore,
        apiClient: ImmichApiClient = ImmichApiClient(
            accountProvider = { credentialsStore.currentAccount() },
        ),
    ) : this(
        apiClient = apiClient,
        connectionState = credentialsStore.state,
        onSaveAccount = credentialsStore::saveAccount,
        onClearAccount = credentialsStore::clear,
    )

    private val stateMutex = Mutex()
    private val requestGeneration = AtomicLong(0L)
    private var nextPageToLoad: Int? = FIRST_PAGE
    private var hasLoadedOnce: Boolean = false

    private val _feedState = MutableStateFlow(ImmichFeedState())
    val feedState: StateFlow<ImmichFeedState> = _feedState.asStateFlow()

    val authenticatedHttpClient: OkHttpClient
        get() = apiClient.authenticatedHttpClient

    suspend fun login(
        serverUrl: String,
        email: String,
        password: String,
    ): Result<ImmichAccount> {
        val result = apiClient.login(serverUrl, email, password)
        result.onSuccess { account ->
            stateMutex.withLock {
                requestGeneration.incrementAndGet()
                nextPageToLoad = FIRST_PAGE
                hasLoadedOnce = false
                _feedState.value = ImmichFeedState()
                onSaveAccount(account)
            }
        }
        return result
    }

    suspend fun logout() {
        val previousAccount = currentAccount()
        stateMutex.withLock {
            requestGeneration.incrementAndGet()
            nextPageToLoad = FIRST_PAGE
            hasLoadedOnce = false
            _feedState.value = ImmichFeedState()
            onClearAccount()
        }
        if (previousAccount != null) {
            apiClient.logout(previousAccount)
        }
    }

    suspend fun ensureLoaded() {
        loadFirstPage(
            query = _feedState.value.activeQuery,
            asRefresh = false,
            onlyIfNotLoaded = true,
        )
    }

    suspend fun refresh() {
        loadFirstPage(
            query = _feedState.value.activeQuery,
            asRefresh = true,
            onlyIfNotLoaded = false,
        )
    }

    suspend fun setSearchQuery(query: String) {
        val normalizedQuery = query.trim()
        val shouldSkip = stateMutex.withLock {
            if (currentAccount() == null) {
                _feedState.value = _feedState.value.copy(activeQuery = normalizedQuery)
                return@withLock true
            }
            val current = _feedState.value
            val isSameActiveQuery = normalizedQuery == current.activeQuery
            val isAlreadyHealthy = (hasLoadedOnce || current.isInitialLoading) &&
                current.errorMessage == null &&
                !current.isSessionExpired
            isSameActiveQuery && isAlreadyHealthy
        }
        if (!shouldSkip) {
            loadFirstPage(
                query = normalizedQuery,
                asRefresh = false,
                onlyIfNotLoaded = false,
            )
        }
    }

    suspend fun loadNextPage() {
        val requestSpec = stateMutex.withLock {
            if (currentAccount() == null) return@withLock null
            val current = _feedState.value
            val pageToLoad = nextPageToLoad ?: return@withLock null
            val isBusy = current.isInitialLoading || current.isRefreshing || current.isLoadingMore
            if (!current.hasMore || isBusy || current.isSessionExpired) {
                return@withLock null
            }

            _feedState.value = current.copy(isLoadingMore = true, errorMessage = null)
            PageRequestSpec(
                generation = requestGeneration.get(),
                page = pageToLoad,
                query = current.activeQuery,
            )
        } ?: return

        val result = fetchWithCancellationCleanup(requestSpec.generation) {
            apiClient.fetchAssetsPage(page = requestSpec.page, query = requestSpec.query)
        }

        stateMutex.withLock {
            if (requestGeneration.get() != requestSpec.generation) return@withLock
            result.fold(
                onSuccess = { pageResult ->
                    val validNextPage = pageResult.nextPage?.takeIf { it > requestSpec.page }
                    nextPageToLoad = validNextPage
                    val current = _feedState.value
                    _feedState.value = current.copy(
                        items = mergeAssetsWithoutDuplicates(current.items, pageResult.items),
                        totalCount = pageResult.total ?: current.totalCount,
                        isLoadingMore = false,
                        hasMore = validNextPage != null,
                        errorMessage = null,
                        isSessionExpired = false,
                    )
                },
                onFailure = { error ->
                    val isUnauthorized = (error as? ImmichApiException)?.isUnauthorized == true
                    _feedState.value = _feedState.value.copy(
                        isLoadingMore = false,
                        errorMessage = error.message ?: "Failed to load more Immich items.",
                        isSessionExpired = isUnauthorized,
                    )
                },
            )
        }
    }

    fun findAsset(assetId: String): ImmichAsset? =
        feedState.value.items.firstOrNull { it.id == assetId }

    fun assetIndex(assetId: String): Int =
        feedState.value.items.indexOfFirst { it.id == assetId }

    fun currentAccount(): ImmichAccount? =
        (connectionState.value as? ImmichConnectionState.Connected)?.account

    fun imageUrl(request: ImmichImageRequest): String? =
        currentAccount()?.let { apiClient.imageUrl(it, request) }

    fun videoPlaybackUrl(assetId: String): String? =
        currentAccount()?.let { apiClient.videoPlaybackUrl(it, assetId) }

    suspend fun downloadOriginalToFile(assetId: String, targetFile: File): Result<File> =
        apiClient.downloadOriginalToFile(assetId, targetFile)

    private suspend fun loadFirstPage(
        query: String,
        asRefresh: Boolean,
        onlyIfNotLoaded: Boolean,
    ) {
        val generation = stateMutex.withLock {
            if (currentAccount() == null) {
                requestGeneration.incrementAndGet()
                nextPageToLoad = FIRST_PAGE
                hasLoadedOnce = false
                _feedState.value = ImmichFeedState(activeQuery = query)
                return@withLock null
            }

            val current = _feedState.value
            if (onlyIfNotLoaded && (hasLoadedOnce || current.isInitialLoading || current.isRefreshing)) {
                return@withLock null
            }

            val newGeneration = requestGeneration.incrementAndGet()
            nextPageToLoad = FIRST_PAGE
            hasLoadedOnce = false
            _feedState.value = if (asRefresh && current.activeQuery == query) {
                current.copy(
                    isRefreshing = true,
                    isInitialLoading = false,
                    isLoadingMore = false,
                    errorMessage = null,
                    isSessionExpired = false,
                )
            } else {
                ImmichFeedState(
                    activeQuery = query,
                    isInitialLoading = true,
                    hasMore = true,
                )
            }
            newGeneration
        } ?: return

        val result = fetchWithCancellationCleanup(generation) {
            apiClient.fetchAssetsPage(page = FIRST_PAGE, query = query)
        }

        stateMutex.withLock {
            if (requestGeneration.get() != generation) return@withLock
            result.fold(
                onSuccess = { pageResult ->
                    val validNextPage = pageResult.nextPage?.takeIf { it > FIRST_PAGE }
                    nextPageToLoad = validNextPage
                    hasLoadedOnce = true
                    _feedState.value = _feedState.value.copy(
                        items = pageResult.items,
                        totalCount = pageResult.total,
                        isInitialLoading = false,
                        isRefreshing = false,
                        isLoadingMore = false,
                        hasMore = validNextPage != null,
                        errorMessage = null,
                        isSessionExpired = false,
                        activeQuery = query,
                    )
                },
                onFailure = { error ->
                    val isUnauthorized = (error as? ImmichApiException)?.isUnauthorized == true
                    _feedState.value = _feedState.value.copy(
                        isInitialLoading = false,
                        isRefreshing = false,
                        isLoadingMore = false,
                        errorMessage = error.message ?: "Failed to load Immich library.",
                        isSessionExpired = isUnauthorized,
                    )
                },
            )
        }
    }

    private suspend fun <T> fetchWithCancellationCleanup(
        generation: Long,
        block: suspend () -> T,
    ): T = try {
        block()
    } catch (cancellation: CancellationException) {
        withContext(NonCancellable) {
            stateMutex.withLock {
                if (requestGeneration.get() == generation) {
                    _feedState.value = _feedState.value.copy(
                        isInitialLoading = false,
                        isRefreshing = false,
                        isLoadingMore = false,
                    )
                }
            }
        }
        throw cancellation
    }

    private data class PageRequestSpec(
        val generation: Long,
        val page: Int,
        val query: String,
    )

    companion object {
        @Volatile
        private var instance: ImmichRepository? = null

        fun getInstance(context: Context): ImmichRepository =
            instance ?: synchronized(this) {
                instance ?: ImmichRepository(
                    credentialsStore = ImmichCredentialsStore.getInstance(context.applicationContext),
                ).also { instance = it }
            }
    }
}

private fun mergeAssetsWithoutDuplicates(
    existing: List<ImmichAsset>,
    incoming: List<ImmichAsset>,
): List<ImmichAsset> {
    if (incoming.isEmpty()) return existing
    val livePhotoVideoIds = HashSet<String>()
    existing.forEach { asset -> asset.livePhotoVideoId?.let(livePhotoVideoIds::add) }
    incoming.forEach { asset -> asset.livePhotoVideoId?.let(livePhotoVideoIds::add) }

    val seenIds = HashSet<String>(existing.size + incoming.size)
    val merged = ArrayList<ImmichAsset>(existing.size + incoming.size)
    existing.forEach { asset ->
        if (!(asset.isVideo && asset.id in livePhotoVideoIds) && seenIds.add(asset.id)) {
            merged.add(asset)
        }
    }
    incoming.forEach { asset ->
        if (!(asset.isVideo && asset.id in livePhotoVideoIds) && seenIds.add(asset.id)) {
            merged.add(asset)
        }
    }
    return merged
}
