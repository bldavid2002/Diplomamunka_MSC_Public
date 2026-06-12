package com.example.runnerdata.data.entity

data class GeoPointEntity(
    var type: String = "Point",
    var coordinates: List<Double> = emptyList()
){
    companion object{
        fun fromLatLon(lat: Double, lon: Double): GeoPointEntity{
            return GeoPointEntity(coordinates = listOf(lon, lat))
        }
    }
}
