package com.example.runnerdata.ui.workoutDetails.detailChild.Charts

import android.graphics.Color

import android.os.Bundle
import android.util.Log
import androidx.fragment.app.Fragment
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.example.runnerdata.R
import com.example.runnerdata.data.model.ChartDataPoint
import com.example.runnerdata.databinding.FragmentDetailChartsBinding
import com.example.runnerdata.ui.workoutDetails.WorkoutDetailViewModel
import com.example.runnerdata.ui.workoutDetails.detailChild.Map.CustomMarkerView
import com.example.runnerdata.util.collectInLifecycle
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import com.github.mikephil.charting.charts.LineChart
import com.github.mikephil.charting.components.AxisBase
import com.github.mikephil.charting.components.XAxis
import com.github.mikephil.charting.data.Entry
import com.github.mikephil.charting.data.LineData
import com.github.mikephil.charting.data.LineDataSet
import com.github.mikephil.charting.formatter.ValueFormatter
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit
import androidx.core.content.ContextCompat
import com.example.runnerdata.data.model.RunWeatherPoint
import com.example.runnerdata.data.model.TempStat
import com.github.mikephil.charting.charts.ScatterChart
import com.github.mikephil.charting.components.Legend
import com.github.mikephil.charting.data.BarData
import com.github.mikephil.charting.data.BarDataSet
import com.github.mikephil.charting.data.BarEntry
import com.github.mikephil.charting.data.ScatterData
import com.github.mikephil.charting.data.ScatterDataSet
import com.github.mikephil.charting.formatter.IndexAxisValueFormatter
import kotlin.math.E

@AndroidEntryPoint
class DetailChartsFragment : Fragment() {
    private var _binding: FragmentDetailChartsBinding? = null
    private val binding get() = _binding!!

    private val viewModel: ChartsViewModel by viewModels()

    private val sharedViewModel: WorkoutDetailViewModel by viewModels(
        ownerProducer = {requireParentFragment().requireParentFragment()}
    )

    private var startTime: Long = 0L

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        _binding = FragmentDetailChartsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED){
                Log.d("DetailChartFragment", "Waiting for valid workoutId")
                val workoutId = sharedViewModel.workoutId.filterNotNull().first()
                Log.d("DetailChartFragment", "Got workoutId: $workoutId, loading charts")
                viewModel.loadChartData(workoutId)
            }
        }
        viewModel.uiState.collectInLifecycle(viewLifecycleOwner) { state ->
            binding.progressBar.isVisible = state is ChartsUiState.Loading
            binding.tvError.isVisible = state is ChartsUiState.Error
            binding.chartsContent.isVisible = state is ChartsUiState.Success

            if (state is ChartsUiState.Error){
                binding.tvError.text = state.message
            }
            if(state is ChartsUiState.Success){
               if (state.data.isNotEmpty()){
                   startTime = state.data.first().timeStamp?.time ?: 0L
                   setupChart(state.data)
               }else{
                   Log.d("DetailChartFragment", "There  is no data")
               }
               if (state.weatherStats.isNotEmpty()){
                   setupWeatherBarChart(state.weatherStats)
               }

                if (state.scatterChartData.isNotEmpty()){
                    setupWeatherScatterChart(state.scatterChartData)
                }
            }
        }
    }
    private fun setupChart(data: List<ChartDataPoint>){
        val orange = ContextCompat.getColor(requireContext(), R.color.primary_orange)
        val teal = ContextCompat.getColor(requireContext(), R.color.secondary_teal)

        val hrRaw = getEntries(data) {it.avgHeartRate}
        val speedRaw = getEntries(data){it.avgSpeed?.times(3.6)}
        val altRaw = getEntries(data){it.avgAltitude}

        val hrSmooth = smoothData(hrRaw, 5)
        val speedSmoothed = smoothData(speedRaw, 5)
        val altSmoothed = smoothData(altRaw, 10)

        setupLineChart(
            binding.chartHeartRate,
            hrSmooth,
            "Heart Rate",
            orange,
            "bpm"

        )
        setupLineChart(
            binding.chartSpeed,
            speedSmoothed,
            "Speed",
            teal,
            "km/h"
        )
        setupLineChart(
            binding.chartAltitude,
            altSmoothed,
            "Altitude",
            orange,
            "m"
        )
    }
    private fun getEntries(data: List<ChartDataPoint>, getValue: (ChartDataPoint) -> Double?): List<Entry> {
        return data.mapNotNull { point ->
            val value = getValue(point)
            val timestamp = point.timeStamp?.time
            if (value != null && timestamp != null) {
                Entry(((timestamp - startTime) / 1000).toFloat(), value.toFloat())
            } else {
                null
            }
        }
    }

    private fun smoothData(input: List<Entry>, windwSize: Int): List<Entry>{
        if (input.size < windwSize) return input
        val smoothed = mutableListOf<Entry>()
        for (i in input.indices){
            val start = (i-windwSize/2).coerceAtLeast(0)
            val end = (i+ windwSize/2).coerceAtMost(input.size - 1)
            var sumY = 0f
            var count = 0
            for (j in start..end){
                sumY += input[j].y
                count++
            }
            smoothed.add(Entry(input[i].x, sumY / count))

        }
        return smoothed
    }

    private fun setupLineChart(
        chart: LineChart,
        entries: List<Entry>,
        label: String,
        color: Int,
        unit: String
    ) {
        val textWhite = ContextCompat.getColor(requireContext(), R.color.text_primary)
        val gridGrey = ContextCompat.getColor(requireContext(), R.color.divider_color)

        val dataSet = LineDataSet(entries, label).apply {
            this.color = color
            this.valueTextColor = textWhite
            this.setDrawCircles(false)
            this.setDrawValues(false)
            this.lineWidth = 2f

            setDrawFilled(true)
            fillColor = color
            fillAlpha = 50


            highLightColor = textWhite

            mode = LineDataSet.Mode.CUBIC_BEZIER
        }

        chart.data = LineData(dataSet)
        chart.description.isEnabled = false
        chart.legend.isEnabled = false

        chart.legend.apply {
            isEnabled = true
            textColor = textWhite
            textSize = 12f
            form = Legend.LegendForm.CIRCLE
            verticalAlignment = Legend.LegendVerticalAlignment.TOP
            horizontalAlignment = Legend.LegendHorizontalAlignment.RIGHT
        }

        val mv = CustomMarkerView(requireContext(), R.layout.custom_marker_view, unit)
        mv.chartView = chart
        chart.marker = mv



        chart.xAxis.apply {
            position = XAxis.XAxisPosition.BOTTOM
            isGranularityEnabled = true
            setDrawGridLines(false)
            granularity = 1f
            valueFormatter = TimeAxisFormatter()

            textColor = textWhite
            axisLineColor = gridGrey

            labelCount = 3
            setAvoidFirstLastClipping(true)
        }

        chart.axisLeft.apply {

            textColor = textWhite
            gridColor = gridGrey
            axisLineColor = gridGrey

            setDrawGridLines(true)
            gridLineWidth = 0.5f

            if (entries.isNotEmpty()) {
                axisMinimum = (entries.minOf { it.y } * 0.9f)
                axisMaximum = (entries.maxOf { it.y } * 1.1f)
            }

            valueFormatter = object : ValueFormatter() {
                override fun getAxisLabel(value: Float, axis: AxisBase?): String? {
                    return "${value.toInt()} $unit"
                }
            }
        }

        chart.axisRight.isEnabled = false

        chart.invalidate()
        chart.setTouchEnabled(true)
        chart.setPinchZoom(true)
        chart.isHighlightPerTapEnabled = true
        chart.isHighlightPerDragEnabled = true
        chart.animateX(1000)


    }

    private fun setupWeatherBarChart(stats: List<TempStat>){
        val chart = binding.chartWeatherAnalysis
        val orange = ContextCompat.getColor(requireContext(), R.color.primary_orange)
        val teal = ContextCompat.getColor(requireContext(), R.color.secondary_teal)
        val red = ContextCompat.getColor(requireContext(), R.color.stop_red)

        val entries = stats.mapIndexed { index, stat ->
            BarEntry(index.toFloat(), stat.avgSpeed.toFloat())
        }

        val colors = stats.map { stat ->
            val temp = stat._id ?: 0
            when {
                temp < 5 -> teal
                temp > 25 -> red
                else -> orange
            }
        }

        val dataSet = BarDataSet(entries, "Avg Speed (km/h)").apply {
            this.colors = colors
            valueTextColor = Color.WHITE
            valueTextSize = 12f
        }

        val barData = BarData(dataSet)
        barData.barWidth = 0.6f
        chart.data = barData

        chart.description.isEnabled = false
        chart.legend.isEnabled = false
        chart.xAxis.position = XAxis.XAxisPosition.BOTTOM
        chart.xAxis.textColor = Color.WHITE
        chart.xAxis.setDrawGridLines(false)
        chart.axisLeft.textColor = Color.WHITE
        chart.axisRight.isEnabled = false


        chart.xAxis.valueFormatter = IndexAxisValueFormatter(stats.map { stat ->
            val t = stat._id ?: 0
            when {
                t < 5 -> "<5°C"
                t < 15 -> "5-15°"
                t < 25 -> "15-25°"
                else -> ">25°C"
            }
        })

        chart.axisLeft.apply {
            valueFormatter = object : ValueFormatter() {
                override fun getAxisLabel(value: Float, axis: AxisBase?): String {
                    return "${value.toInt()} km/h"
                }
            }
        }

        chart.invalidate()
        chart.animateY(1000)
    }

    private fun setupWeatherScatterChart(point: List<RunWeatherPoint>){
        val chart = binding.chartWeatherScatter
        val orange = ContextCompat.getColor(requireContext(), R.color.primary_orange)
        val teal = ContextCompat.getColor(requireContext(), R.color.secondary_teal)
        val red = ContextCompat.getColor(requireContext(), R.color.stop_red)

        val entries = point.map { point ->
            Entry(point.avgTemperature.toFloat(), point.avgSpeed.toFloat())
        }

        val colors = point.map { point ->
            when {
                point.avgTemperature < 5 -> teal
                point.avgTemperature > 25 -> red
                else -> orange
            }
        }

        val dataSet = ScatterDataSet(entries, "Individual Runs").apply {
            setScatterShape(ScatterChart.ScatterShape.CIRCLE)
            scatterShapeSize = 12f
            this.colors = colors
            setDrawValues(false)
            highLightColor = Color.WHITE
        }

        chart.data = ScatterData(dataSet)

        chart.description.isEnabled = false
        chart.legend.isEnabled = false
        chart.xAxis.position = XAxis.XAxisPosition.BOTTOM
        chart.xAxis.textColor = Color.WHITE
        chart.axisLeft.textColor = Color.WHITE
        chart.axisRight.isEnabled = false

        chart.xAxis.valueFormatter = object : ValueFormatter() {
            override fun getFormattedValue(value: Float): String {
                return "${value.toInt()}°C"
            }
        }

        chart.axisLeft.apply {
            valueFormatter= object : ValueFormatter() {
                override fun getAxisLabel(value: Float, axis: AxisBase?): String {
                    return "${value.toInt()} km/h"
                }
            }
        }

        chart.invalidate()
    }

    inner class TimeAxisFormatter : ValueFormatter(){
        private val format = SimpleDateFormat("mm:ss", Locale.getDefault())
        override fun getAxisLabel(value: Float, axis: AxisBase?): String {
            return format.format(Date(TimeUnit.SECONDS.toMillis(value.toLong())))
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}