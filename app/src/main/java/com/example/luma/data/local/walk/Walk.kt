package com.example.luma.data.local.walk

import com.example.luma.data.local.location.LatLng
import com.example.luma.data.local.map.Place
import com.example.luma.data.local.map.route.Route

data class Walk(
    val id: String,
    val destination: Place,
    val route: Route,
    val walkerLocation: LatLng,
    val walkerId: String,
    val sosActive: Boolean
)
