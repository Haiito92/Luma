package com.example.luma.data.remote.overpass

import okhttp3.ResponseBody
import retrofit2.http.GET
import retrofit2.http.Query
import retrofit2.http.Url

interface OverpassApi {
    @GET
    suspend fun query(
        @Url url: String = "https://overpass.private.coffee/api/interpreter",
        @Query("data") query: String
    ): ResponseBody
}