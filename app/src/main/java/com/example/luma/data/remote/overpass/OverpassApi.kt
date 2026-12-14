package com.example.luma.data.remote.overpass

import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.Field
import retrofit2.http.FormUrlEncoded
import retrofit2.http.Headers
import retrofit2.http.POST

interface OverpassApi {
    @Headers("Accept: application/json")
    @FormUrlEncoded
    @POST("api/interpreter")
    suspend fun query(
        @Field("data") query: String
    ): OverpassResponse
}