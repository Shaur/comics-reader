package com.home.reader.api.dto

import com.google.gson.annotations.SerializedName

data class Result<T>(
    @SerializedName("value") val value: T?,
    @SerializedName("type") val type: Type = Type.SUCCESS,
    @SerializedName("failReason") val failReason: FailReason? = null
) {
    enum class Type {
        SUCCESS,
        FAIL
    }

    data class FailReason(val code: Int, val text: String? = null)

    companion object {
        fun <T> failure(code: Int, reason: String? = null): Result<T> {
            return Result(null, Type.FAIL, FailReason(code, reason))
        }
    }

    fun isSuccess(): Boolean = (value != null)


}
