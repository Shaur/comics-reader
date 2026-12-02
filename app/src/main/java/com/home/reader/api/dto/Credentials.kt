package com.home.reader.api.dto

import com.google.gson.annotations.SerializedName

data class Credentials(
    @SerializedName("username") val username: String,
    @SerializedName("password") val password: String
)
