package org.fossify.gallery.immich

import android.content.Context
import com.bumptech.glide.Priority
import com.bumptech.glide.load.DataSource
import com.bumptech.glide.load.Options
import com.bumptech.glide.load.data.DataFetcher
import com.bumptech.glide.load.model.ModelLoader
import com.bumptech.glide.load.model.ModelLoaderFactory
import com.bumptech.glide.load.model.MultiModelLoaderFactory
import com.bumptech.glide.signature.ObjectKey
import com.bumptech.glide.util.ContentLengthInputStream
import okhttp3.Call
import okhttp3.Callback
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody
import java.io.IOException
import java.io.InputStream

class ImmichGlideLoader(
    private val repository: ImmichRepository,
) : ModelLoader<ImmichImageRequest, InputStream> {
    constructor(context: Context) : this(ImmichRepository.getInstance(context.applicationContext))

    override fun handles(model: ImmichImageRequest): Boolean = model.assetId.isNotBlank()

    override fun buildLoadData(
        model: ImmichImageRequest,
        width: Int,
        height: Int,
        options: Options,
    ): ModelLoader.LoadData<InputStream> {
        val cacheKey = ObjectKey("immich:${model.assetId}:${model.size.name}:${model.cacheSignature}")
        return ModelLoader.LoadData(cacheKey, ImmichDataFetcher(repository, model))
    }

    class Factory(context: Context) : ModelLoaderFactory<ImmichImageRequest, InputStream> {
        private val appContext: Context = context.applicationContext

        override fun build(
            multiFactory: MultiModelLoaderFactory,
        ): ModelLoader<ImmichImageRequest, InputStream> =
            ImmichGlideLoader(ImmichRepository.getInstance(appContext))

        override fun teardown() = Unit
    }
}

private class ImmichDataFetcher(
    private val repository: ImmichRepository,
    private val model: ImmichImageRequest,
) : DataFetcher<InputStream> {
    @Volatile
    private var call: Call? = null

    @Volatile
    private var cancelled: Boolean = false

    @Volatile
    private var stream: InputStream? = null

    @Volatile
    private var responseBody: ResponseBody? = null

    override fun loadData(priority: Priority, callback: DataFetcher.DataCallback<in InputStream>) {
        if (cancelled) return

        val url = repository.imageUrl(model)
        if (url == null) {
            callback.onLoadFailed(IllegalStateException("Immich not connected"))
            return
        }

        val request = try {
            Request.Builder()
                .url(url)
                .get()
                .build()
        } catch (exception: IllegalArgumentException) {
            callback.onLoadFailed(exception)
            return
        }

        val newCall = repository.authenticatedHttpClient.newCall(request)
        call = newCall
        if (cancelled) {
            newCall.cancel()
            return
        }

        newCall.enqueue(
            object : Callback {
                override fun onFailure(call: Call, e: IOException) {
                    callback.onLoadFailed(e)
                }

                override fun onResponse(call: Call, response: Response) {
                    val body = response.body
                    if (cancelled) {
                        body.close()
                        callback.onLoadFailed(IOException("Request cancelled"))
                        return
                    }
                    if (!response.isSuccessful) {
                        body.close()
                        callback.onLoadFailed(IOException("HTTP ${response.code}"))
                        return
                    }

                    responseBody = body
                    val contentLength = body.contentLength()
                    val dataStream = if (contentLength >= 0L) {
                        ContentLengthInputStream.obtain(body.byteStream(), contentLength)
                    } else {
                        body.byteStream()
                    }
                    stream = dataStream
                    callback.onDataReady(dataStream)
                }
            },
        )
    }

    override fun cleanup() {
        try {
            stream?.close()
        } catch (_: IOException) {
            // Ignore stream close errors during Glide cleanup.
        }
        stream = null
        responseBody?.close()
        responseBody = null
    }

    override fun cancel() {
        cancelled = true
        call?.cancel()
    }

    override fun getDataClass(): Class<InputStream> = InputStream::class.java

    override fun getDataSource(): DataSource = DataSource.REMOTE
}
