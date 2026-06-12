package com.example.runnerdata.ui.workoutDetails.detailChild.Map

import android.graphics.Color
import android.graphics.Point
import android.os.Bundle
import android.util.Log
import androidx.fragment.app.Fragment
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.example.runnerdata.R
import com.example.runnerdata.data.model.DataPoint
import com.example.runnerdata.data.model.KmMarkerData
import com.example.runnerdata.databinding.FragmentDetailMapBinding
import com.example.runnerdata.ui.workoutDetails.WorkoutDetailViewModel
import com.example.runnerdata.util.collectInLifecycle
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.GoogleMap
import com.google.android.gms.maps.MapView
import com.google.android.gms.maps.OnMapReadyCallback
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.LatLngBounds
import com.google.android.gms.maps.model.Marker
import com.google.android.gms.maps.model.MarkerOptions
import com.google.android.gms.maps.model.Polygon
import com.google.android.gms.maps.model.PolygonOptions
import com.google.android.gms.maps.model.Polyline
import com.google.android.gms.maps.model.PolylineOptions
import com.google.android.gms.maps.model.StrokeStyle
import com.google.android.gms.maps.model.StyleSpan
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.text.DecimalFormat

@AndroidEntryPoint
class DetailMapFragment : Fragment(), OnMapReadyCallback, GoogleMap.OnMarkerClickListener {

    private var _binding: FragmentDetailMapBinding? = null
    private val binding get() = _binding!!

    private val viewModel: MapsViewModel by viewModels()

    private val sharedViewModel: WorkoutDetailViewModel by viewModels(
        ownerProducer = { requireParentFragment().requireParentFragment() }
    )

    private var mapView: MapView? = null
    private var googleMap: GoogleMap? = null
    private var baseRunPolylines = mutableListOf<Polyline>()
    private var kmMarkers = mutableMapOf<Marker, KmMarkerData>()
    private var isDrawingMode = false
    private var userPolygon: Polygon? = null


    private var isFirstDraw = true

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        _binding = FragmentDetailMapBinding.inflate(inflater, container, false)
        mapView = binding.mapView
        mapView?.onCreate(savedInstanceState)
        mapView?.getMapAsync(this)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        setupButtonListener()
        observeWorkoutId()
        observeMapUiState()

    }

    private fun setupButtonListener(){
        binding.btnTogglePois.setOnClickListener { viewModel.toggleKmMarkers() }
        binding.btnToggleHeatmap.setOnClickListener { viewModel.toggleHeatmap() }
        binding.btnDrawSelection.setOnClickListener { toggleDrawingMOde() }
        binding.selectionOverlay.onSelectionFinished = {screenPoints ->
            handleSelectionFinished(screenPoints)
        }
    }

    private fun observeWorkoutId(){
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED){
                val workoutId = sharedViewModel.workoutId.filterNotNull().first()
                viewModel.loadBaseData(workoutId)
            }
        }
    }

    private fun observeMapUiState(){
        viewModel.uiState.collectInLifecycle(viewLifecycleOwner){state ->
            binding.progressBar.isVisible = state.isLoading && state.basePath.isEmpty()
            binding.tvError.isVisible = state.errorMessage != null
            state.errorMessage?.let { binding.tvError.text = it }
            updateMapVisuals(state)
        }
    }



    override fun onMapReady(map: GoogleMap) {
        googleMap = map
        googleMap?.uiSettings?.isZoomControlsEnabled = true
        googleMap?.setOnMarkerClickListener(this)
        googleMap?.setOnMapClickListener {
            viewModel.clearSelection()
        }
        updateMapVisuals(viewModel.uiState.value)
    }

    private fun updateMapVisuals(state: MapUiState){
        googleMap ?: return

        baseRunPolylines.forEach { it.remove() }; baseRunPolylines.clear()
        kmMarkers.keys.forEach { it?.remove() }; kmMarkers.clear()

        if (state.basePath.isNotEmpty()){
            if (state.showHeatmap){
                drawHeatMap(state.basePath)
            }else{
                drawBaseRun(state.basePath)
            }

            if (isFirstDraw){
                moveCameraToRun(state.basePath)
                isFirstDraw = false
            }
        }

        if (state.kmMakerToggled && state.kmMarkers.isNotEmpty()) {
            drawKmMarkers(state.kmMarkers)
        }

        if(state.selectionTextDetails != null){
            binding.cardSelectionStats.isVisible = true
            binding.tvSelectionStats.text = state.selectionTextDetails

        } else{
            binding.cardSelectionStats.isVisible = false
        }
    }

    private fun drawBaseRun(dataPoint: List<DataPoint>) {
        val path = PolylineOptions()
            .color(ContextCompat.getColor(requireContext(), R.color.purple_500))
            .width(10f)

        val latLngs = dataPoint.map {
            LatLng(it.location.coordinates[1], it.location.coordinates[0])
        }

        path.addAll(latLngs)
        googleMap?.addPolyline(path)?.let { baseRunPolylines.add(it) }
    }

    private fun drawHeatMap(dataPoint: List<DataPoint>){
        if (dataPoint.size < 2) return
        val maxSpeed = dataPoint.maxOfOrNull { it.speed }?.takeIf { it > 0f } ?: 1f
        val latLngs = dataPoint.map {
            LatLng(it.location.coordinates[1], it.location.coordinates[0])
        }
        val span = mutableListOf<StyleSpan>()

        for (i in 0 until dataPoint.size - 1){
            val p1 = dataPoint[i]
            val speedNormalized = p1.speed / maxSpeed
            val color = interpolateColor(Color.RED, Color.GREEN, speedNormalized)
            span.add(StyleSpan(StrokeStyle.colorBuilder(color).build(), 1.0))
        }
        val polyline = googleMap?.addPolyline(
            PolylineOptions()
                .addAll(latLngs)
                .width(12f)
                .geodesic(true)
        )
        polyline?.tag = "heatmap"
        polyline?.spans = span

        polyline?.let { baseRunPolylines.add(it) }
    }

    private fun drawKmMarkers(markers: List<KmMarkerData>){
        val df = DecimalFormat("#.#")

        markers.forEach{ markerData ->
            val latLng = LatLng(markerData.dataPoint.location.coordinates[1], markerData.dataPoint.location.coordinates[0])
            val title = "KM ${markerData.kmNumber}"
            val snippets = "Cals: ${markerData.calorieSoFar}| avg Speed: ${df.format(markerData.avgSpeedKmh)} km/h | Avg HR: ${markerData.avgHr} bpm"
            val marker = googleMap?.addMarker(
                MarkerOptions()
                    .position(latLng)
                    .title(title)
                    .snippet(snippets)
            )
            if(marker != null){
                kmMarkers[marker] = markerData
            }
        }
    }

    private fun moveCameraToRun(dataPoints: List<DataPoint>) {
        val boundsBuilder = LatLngBounds.builder()
        dataPoints.forEach {
            boundsBuilder.include(LatLng(it.location.coordinates[1], it.location.coordinates[0]))
        }
        val bounds = boundsBuilder.build()

        googleMap?.animateCamera(CameraUpdateFactory.newLatLngBounds(bounds, 100))
    }

    private fun interpolateColor(color1: Int, color2: Int, fraction: Float): Int {
        val f = fraction.coerceIn(0f, 1f)
        val a = (Color.alpha(color1) + (Color.alpha(color2) - Color.alpha(color1)) * f).toInt()
        val r = (Color.red(color1) + (Color.red(color2) - Color.red(color1)) * f).toInt()
        val g = (Color.green(color1) + (Color.green(color2) - Color.green(color1)) * f).toInt()
        val b = (Color.blue(color1) + (Color.blue(color2) - Color.blue(color1)) * f).toInt()
        return Color.argb(a, r, g, b)
    }


    override fun onResume() {
        super.onResume()
        mapView?.onResume()
    }

    override fun onStart() {
        super.onStart()
        mapView?.onStart()
    }

    override fun onStop() {
        super.onStop()
        mapView?.onStop()
    }

    override fun onPause() {
        super.onPause()
        mapView?.onPause()
    }

    override fun onLowMemory() {
        super.onLowMemory()
        mapView?.onLowMemory()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        mapView?.onSaveInstanceState(outState)
    }

    override fun onDestroy() {
        super.onDestroy()
        googleMap = null
        mapView?.onDestroy()
        _binding = null
    }

    override fun onMarkerClick(p0: Marker): Boolean {
        val markerData = kmMarkers[p0]
        if (markerData != null){
            Log.i("DetailedMap", "Clicked on KM marker: ${p0.title}")
            viewModel.selectKmMarker(markerData)
            return true
        }
        return false
    }

    private fun toggleDrawingMOde(){
        isDrawingMode = !isDrawingMode
        binding.selectionOverlay.isVisible = isDrawingMode
        binding.selectionOverlay.isDrawingEnabled = isDrawingMode
        googleMap?.uiSettings?.setAllGesturesEnabled(!isDrawingMode)

        if (isDrawingMode){
            binding.selectionOverlay.clear()
            viewModel.clearSelection()
            userPolygon?.remove()
            binding.cardSelectionStats.isVisible = false
            binding.tvError.isVisible = false
        }
    }

    private fun handleSelectionFinished(screenPoints: List<Point>){
        val projection = googleMap?.projection?:return
        val latLngList = screenPoints.map { point ->
            projection.fromScreenLocation(point)
        }

        drawUserPolygon(latLngList)

        lifecycleScope.launch {
            val workoutId = sharedViewModel.workoutId.filterNotNull().first()
            viewModel.calculateSelectionStats(workoutId,latLngList)
        }

        toggleDrawingMOde()
    }

    private fun drawUserPolygon(point: List<LatLng>){
        userPolygon?.remove()
        val polyOption = PolygonOptions()
            .addAll(point)
            .strokeColor(Color.YELLOW)
            .strokeWidth(5f)
            .fillColor(Color.argb(70, 255, 255, 0))

        userPolygon = googleMap?.addPolygon(polyOption)
    }



}