package com.example.luma.data.remote.osmr

import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query

interface OsmrApi {
    @GET("routed-foot/route/v1/walking/{coordinates}")
    suspend fun route(
        @Path("coordinates", encoded = true) coordinates: String,
        @Query("overview") overview: String = "full",
        @Query("geometries") geometries: String = "geojson",
        @Query("steps") steps: Boolean = true,
        @Query("alternatives") alternatives: Boolean = true
    ): OsrmResponse
}

//routed-foot