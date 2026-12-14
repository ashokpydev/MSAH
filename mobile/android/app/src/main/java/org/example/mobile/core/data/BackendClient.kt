package org.example.mobile.core.data

import com.google.gson.GsonBuilder
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

object BackendClient {
    private const val DEFAULT_BASE_URL = "http://127.0.0.1:8000"

    fun create(baseUrl: String = DEFAULT_BASE_URL): BackendApi {
        val okHttp = OkHttpClient.Builder()
            .callTimeout(15, TimeUnit.SECONDS)
            .connectTimeout(3, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .build()
        return retrofit(baseUrl, okHttp).create(BackendApi::class.java)
    }

    /** A 20 MB upload plus server-side scanning can take far longer than a normal call. */
    fun createUploads(baseUrl: String = DEFAULT_BASE_URL): UploadApi {
        val okHttp = OkHttpClient.Builder()
            .callTimeout(120, TimeUnit.SECONDS)
            .connectTimeout(5, TimeUnit.SECONDS)
            .writeTimeout(60, TimeUnit.SECONDS)
            .readTimeout(90, TimeUnit.SECONDS)
            .build()
        return retrofit(baseUrl, okHttp).create(UploadApi::class.java)
    }

    private fun retrofit(baseUrl: String, client: OkHttpClient): Retrofit {
        val gson = GsonBuilder()
            .setFieldNamingPolicy(com.google.gson.FieldNamingPolicy.LOWER_CASE_WITH_UNDERSCORES)
            .create()
        return Retrofit.Builder()
            .baseUrl(baseUrl.ensureTrailingSlash())
            .client(client)
            .addConverterFactory(GsonConverterFactory.create(gson))
            .build()
    }

    private fun String.ensureTrailingSlash(): String =
        if (endsWith("/")) this else "$this/"
}
