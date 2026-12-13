package com.example.luma.data.local.map

sealed interface SearchResult {
    data class Success(val places: List<Place>) : SearchResult
    object NoConnection : SearchResult
    object ServiceUnavailable : SearchResult      // server error, throttled, bad data
    object NoUserLocation : SearchResult      // server error, throttled, bad data
}
