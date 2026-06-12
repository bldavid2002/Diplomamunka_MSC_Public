package com.example.runnerdata.ui.workoutDetails.detailChild.Map

import android.location.Location
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.runnerdata.data.manager.AuthManager
import com.example.runnerdata.data.manager.WorkoutManager
import com.example.runnerdata.data.model.DataPoint
import com.example.runnerdata.data.model.KmMarkerData
import com.example.runnerdata.data.model.WorkoutStats
import com.google.android.gms.maps.model.LatLng
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import okhttp3.internal.userAgent
import javax.inject.Inject

data class MapUiState(
    val isLoading: Boolean = true,
    val errorMessage: String? = null,
    val basePath: List<DataPoint> = emptyList(),
    val kmMarkers: List<KmMarkerData> = emptyList(),
    val showHeatmap: Boolean = false,
    val kmMakerToggled: Boolean = false,
    val selectedAreaStats: WorkoutStats? = null,
    val selectionTextDetails: String? = null
)
@HiltViewModel
class MapsViewModel @Inject constructor(
    private val workoutManager: WorkoutManager,
    private val authManager: AuthManager
): ViewModel(){


    private val _uiState = MutableStateFlow(MapUiState())
    val uiState: StateFlow<MapUiState> = _uiState.asStateFlow()
    fun loadBaseData(workoutId: String){
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            try {
                val data = workoutManager.getWorkoutDataPoints(workoutId)
                val userWeight = authManager.getWeight().first()
                if (data.isNotEmpty()){
                    val markers = calculateKmMarkers(data, userWeight)

                    _uiState.update {it.copy(
                        basePath = data,
                        kmMarkers = markers,
                        isLoading = false
                    )}
                } else {
                    _uiState.update { it.copy(isLoading = false, errorMessage = "No location data found.") }
                }
            } catch (e: Exception) {
                _uiState.update { it.copy(isLoading = false, errorMessage = e.message ?: "Failed to load run data") }
            }
        }
    }



    private fun calculateKmMarkers(data: List<DataPoint>, weight: Double): List<KmMarkerData>{
        val markers = mutableListOf<KmMarkerData>()
        if(data.size < 2) return markers
        var totalDistance = 0.0
        var nextKmThreshold = 1000.0
        val kmSegmentPoint = mutableListOf<DataPoint>()
        var kmCount = 1

        for (i in 0 until data.size -1){
            val p1 = data [i]
            val p2 = data [i+1]
            kmSegmentPoint.add(p1)
            val result  = FloatArray(1)
            Location.distanceBetween(
                p1.location.coordinates[1], p1.location.coordinates[0],
                p2.location.coordinates[1], p2.location.coordinates[0],
                result
            )
            totalDistance += result[0]

            if(totalDistance >= nextKmThreshold){
               val avgSpeed = kmSegmentPoint.map {it.speed}.average() *3.6
               val avgHr = kmSegmentPoint.mapNotNull { it.heartRate }.average()
               val totalKm = nextKmThreshold / 1000.0
               val calories = (totalKm * weight  *1.036).toInt()
               markers.add(
                   KmMarkerData(
                       kmNumber = kmCount,
                       dataPoint = p2,
                       avgSpeedKmh = avgSpeed,
                       avgHr = if (avgHr.isNaN()) 0 else avgHr.toInt(),
                       calorieSoFar = calories
                   )
               )
                nextKmThreshold += 1000.0
                kmCount++
                kmSegmentPoint.clear()
            }
        }

        return markers
    }

    fun toggleKmMarkers() { _uiState.update { it.copy(kmMakerToggled = !it.kmMakerToggled) } }
    fun toggleHeatmap() { _uiState.update { it.copy(showHeatmap = !it.showHeatmap) } }


    fun calculateSelectionStats(workoutId: String, polygonLatLngs: List<LatLng>){
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            val validPolygon = getConvexHull(polygonLatLngs)
            val finalPoints = if(validPolygon.first() != validPolygon.last()){
                validPolygon + validPolygon.first()
            }else{
                validPolygon
            }
            val mongoPolygon = finalPoints.map{
                listOf(it.longitude, it.latitude)
            }
            if (mongoPolygon.isEmpty()){
                _uiState.update { it.copy(isLoading = false) }
                return@launch
            }
            try {
                val statsList = workoutManager.getStatsInArea(workoutId, mongoPolygon)
                if (statsList.isNotEmpty()){
                    val formattedText = formatSegmentedStats(statsList)
                    _uiState.update { it.copy(
                        isLoading = false,
                        selectedAreaStats = null,
                        selectionTextDetails = formattedText
                    )}
                } else {
                    _uiState.update { it.copy(
                        isLoading = false,
                        errorMessage = "Nincs adat ebben a zónában"
                    )}
                }
            } catch (e: Exception) {
                _uiState.update { it.copy(
                    isLoading = false,
                    errorMessage = "Selection error: ${e.message}"
                )}
            }
        }
    }
    private fun formatSegmentedStats(statsList: List<WorkoutStats>): String {
        val sb = StringBuilder()
        val df = java.text.DecimalFormat("#.##")

        if (statsList.size == 1) {
            sb.append("Összesített (1 áthaladás):\n")
            sb.append(formatSingleStat(statsList[0], df))
        } else {
            sb.append("Találatok: ${statsList.size} kör/áthaladás\n")
            sb.append("----------------\n")

            val listToShow = statsList.takeLast(5)

            listToShow.forEachIndexed { index, stat ->
                val realIndex = statsList.size - listToShow.size + index + 1
                sb.append("#$realIndex. kör:\n")
                sb.append(formatSingleStat(stat, df))
                sb.append("\n----------------\n")
            }

            if (statsList.size > 5) {
                sb.insert(0, "(Csak az utolsó 5 látható)\n")
            }
        }
        return sb.toString()
    }

    private fun formatSingleStat(stat: WorkoutStats, df: java.text.DecimalFormat): String {
        val speedKmH = (stat.avgSpeed ?: 0.0) * 3.6
        val durationSec = stat.totalSteps ?: 0
        val minutes = durationSec / 60
        val seconds = durationSec % 60
        val timeStr = String.format("%02d:%02d", minutes, seconds)

        return "Idő: $timeStr | Seb: ${df.format(speedKmH)} km/h\n" +
                "Pulzus: ${stat.avgHeartRate?.toInt() ?: "--"} bpm | Elev: ${stat.totalElevationGain?.toInt()} m"
    }

    private fun getConvexHull(points: List<LatLng>): List<LatLng>{
        if(points.size <= 2) return points
        val sortPoints = points.sortedWith(compareBy({ it.longitude}, {it.latitude}))
        val upper = mutableListOf<LatLng>()
        val lower = mutableListOf<LatLng>()

        for (p in sortPoints){
            while (lower.size >= 2 && isNotRightTurn(lower[lower.size - 2], lower.last(), p)) {
                lower.removeAt(lower.size - 1)
            }
            lower.add(p)
        }
        for (p in sortPoints.reversed()) {
            while (upper.size >= 2 && isNotRightTurn(upper[upper.size - 2], upper.last(), p)) {
                upper.removeAt(upper.size - 1)
            }
            upper.add(p)
        }
        lower.removeAt(lower.size - 1)
        upper.removeAt(upper.size -1)
        return lower + upper
    }

    private fun isNotRightTurn(a: LatLng, b: LatLng, c: LatLng): Boolean{
        val crossProduct = (b.longitude -a.longitude) * (c.latitude -a.latitude) -
                (b.latitude - a.latitude) * (c.longitude - a.longitude)
        return crossProduct <= 0
    }

    fun selectKmMarker(markerData: KmMarkerData) {
        val df = java.text.DecimalFormat("#.##")
        val sb = java.lang.StringBuilder()
        sb.append("Részletek: ${markerData.kmNumber}. km\n")
        sb.append("----------------\n")
        sb.append("Átlagsebesség: ${df.format(markerData.avgSpeedKmh)} km/h\n")
        sb.append("Pulzus: ${markerData.avgHr} bpm\n")
        sb.append("Kalória: ${markerData.calorieSoFar} kcal")

        _uiState.update { it.copy(
            selectionTextDetails = sb.toString()
        ) }
    }


    fun clearSelection(){
        _uiState.update { it.copy(selectedAreaStats = null, errorMessage = null, selectionTextDetails = null) }
    }


}