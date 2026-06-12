package com.example.runnerdata.data.model

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass


@JsonClass(generateAdapter = true)
data class UserProfileResponse (
    @Json(name = "_id") val mongoId: String? = null,
    val id: String? = null,
    val username: String,
    val email: String,
    val weight: Double
){
    val validId: String
        get() = mongoId ?: id ?: ""
}

@JsonClass(generateAdapter = true)
data class UserUpdate(
    val weight: Double
)