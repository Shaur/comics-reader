package com.home.reader.api

import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.home.reader.api.dto.Credentials
import com.home.reader.api.dto.IssueDto
import com.home.reader.api.dto.ReadingProgressUpdate
import com.home.reader.api.dto.Result
import com.home.reader.api.dto.SeriesBatchDto
import com.home.reader.api.dto.SeriesDto
import com.home.reader.api.dto.Token
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import java.io.InputStreamReader
import java.lang.reflect.Type
import java.time.ZoneId
import java.time.ZonedDateTime

class ApiProcessor(private val host: String) {
    private val client = OkHttpClient()

    private companion object {
        val CONTENT_TYPE = "application/json".toMediaType()

        val ISSUES_RESULT_TYPE: Type = TypeToken.getParameterized(
            List::class.java,
            IssueDto::class.java
        ).type

        const val AUTH = "/customer/login"
        const val SERIES = "/series"

        const val CATALOGUE = "/catalogue"
        const val ISSUE = "/issue"
        const val ISSUES = "/issues"

        const val NEW = "/new"

        const val SUBSCRIBED = "/subscribed"
    }

    fun login(username: String, password: String): Result<Token> {
        val credentials = Credentials(username, password)
        val body = Gson().toJson(credentials).toRequestBody(CONTENT_TYPE)

        val request = Request.Builder()
            .post(body)
            .url("$host$AUTH")
            .build()

        return client.newCall(request).execute().toResult<Token>()
    }

    fun getAllSeries(token: String, limit: Int, next: String? = null): Result<SeriesBatchDto> {
        val request = Request.Builder()
            .get()
            .url("$host$SERIES$CATALOGUE?limit=$limit${next?.let { "&cursor=$it" } ?: ""}")
            .addAuthorizationHeader(token)
            .build()

        return client.newCall(request).execute().toResult(SeriesBatchDto::class.java)
    }

    fun getWeeklySeries(token: String, limit: Int, next: String? = null): Result<SeriesBatchDto> {
        val request = Request.Builder()
            .get()
            .url("$host$SERIES$NEW?limit=$limit${next?.let { "&cursor=$it" } ?: ""}")
            .addAuthorizationHeader(token)
            .build()

        return client.newCall(request).execute().toResult(SeriesBatchDto::class.java)
    }

    fun getSubscribedSeries(
        token: String,
        limit: Int,
        next: String? = null,
        unreadOnly: Boolean
    ): Result<SeriesBatchDto> {
        val request = Request.Builder()
            .get()
            .url("$host$SERIES$SUBSCRIBED?unreadOnly=$unreadOnly&limit=$limit${next?.let { "&cursor=$it" } ?: ""}")
            .addAuthorizationHeader(token)
            .build()

        return client.newCall(request).execute().toResult(SeriesBatchDto::class.java)
    }

    fun buildImageUrl(url: String, size: String): String {
        return "$host$url?size=$size"
    }

    fun getIssues(seriesId: Long, token: String): Result<List<IssueDto>> {
        val path = "$SERIES/$seriesId$ISSUES"
        val request = Request.Builder()
            .get()
            .url("$host$path")
            .addAuthorizationHeader(token)
            .build()

        return client.newCall(request).execute().toResult(ISSUES_RESULT_TYPE)
    }

    fun updateProgress(issueId: Long, currentPage: Int, token: String): Result<Boolean> {
        val progressUpdate = ReadingProgressUpdate(
            currentPage = currentPage,
            updateTime = ZonedDateTime.now(ZoneId.of("UTC")).toEpochSecond()
        )

        val body = Gson().toJson(progressUpdate).toRequestBody(CONTENT_TYPE)

        val path = "$ISSUE/$issueId"
        val request = Request.Builder()
            .put(body)
            .url(host + path)
            .addAuthorizationHeader(token)
            .build()

        val response = client.newCall(request).execute()
        if (response.code != 200) {
            return Result.failure(response.code)
        }

        return Result(true)
    }

    fun getSeries(id: Long, token: String): Result<SeriesDto> {
        val path = "$SERIES/$id"
        val request = Request.Builder()
            .get()
            .url("$host$path")
            .addAuthorizationHeader(token)
            .build()

        return client.newCall(request).execute().toResult<SeriesDto>()
    }


    fun getIssue(id: Long, token: String): Result<IssueDto> {
        val path = "$ISSUE/$id"
        val request = Request.Builder()
            .get()
            .url("$host$path")
            .addAuthorizationHeader(token)
            .build()

        return client.newCall(request).execute().toResult<IssueDto>()
    }

    fun updateSubscription(seriesId: Long, subscribed: Boolean, token: String): Result<Boolean> {
        val tail = if (subscribed) "/subscribe" else "/unsubscribe"
        val path = "$host$SERIES/$seriesId$tail"
        val request = Request.Builder()
            .put(RequestBody.EMPTY)
            .url(path)
            .addAuthorizationHeader(token)
            .build()

        return runCatching {
            val result = client.newCall(request).execute()
            Result(result.code == 200)
        }
            .getOrElse { Result(false) }
    }

    private fun Request.Builder.addAuthorizationHeader(token: String): Request.Builder {
        return this.addHeader("Authorization", "Bearer $token")
    }

    private fun <T> Response.toResult(type: Type): Result<T> {
        if (this.code != 200) {
            return Result.failure(this.code)
        }

        val value = InputStreamReader(this.body.byteStream())
            .use { reader -> Gson().fromJson(reader, type) as T }

        return Result(value)
    }

    private inline fun <reified T> Response.toResult(): Result<T> {
        return this.toResult(TypeToken.get(T::class.java).type)
    }

}