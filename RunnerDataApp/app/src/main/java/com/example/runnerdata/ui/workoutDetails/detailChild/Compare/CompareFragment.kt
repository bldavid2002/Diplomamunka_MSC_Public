package com.example.runnerdata.ui.workoutDetails.detailChild.Compare

import android.graphics.Color
import android.os.Bundle
import android.util.Log
import androidx.fragment.app.Fragment
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.AdapterView
import android.widget.ArrayAdapter
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.fragment.app.viewModels
import com.example.runnerdata.R
import com.example.runnerdata.data.model.PeriodStats
import com.example.runnerdata.data.model.Workout
import com.example.runnerdata.databinding.FragmentCompareBinding
import com.example.runnerdata.ui.workoutDetails.detailChild.Map.CustomMarkerView
import com.example.runnerdata.util.Formatter
import com.example.runnerdata.util.collectInLifecycle
import com.github.mikephil.charting.components.XAxis
import com.github.mikephil.charting.data.BarData
import com.github.mikephil.charting.data.BarDataSet
import com.github.mikephil.charting.data.BarEntry
import com.github.mikephil.charting.data.Entry
import com.github.mikephil.charting.data.LineData
import com.github.mikephil.charting.data.LineDataSet
import com.github.mikephil.charting.formatter.IndexAxisValueFormatter
import com.github.mikephil.charting.formatter.ValueFormatter
import dagger.hilt.android.AndroidEntryPoint
import java.text.DecimalFormat


@AndroidEntryPoint
class CompareFragment : Fragment() {

    private var _binding: FragmentCompareBinding? = null
    private val binding get() = _binding!!
    private val viewModel: CompareViewModel by viewModels()

    private var workoutsForSelection: List<Workout> = emptyList()



    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
       _binding = FragmentCompareBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        setupListener()
        binding.toggleGroup.check(R.id.btnWeekly)
        viewModel.loadData(CompareMode.WEEKLY)
        viewModel.uiState.collectInLifecycle(viewLifecycleOwner){ state ->
            binding.progressBar.isVisible = state is CompareUiState.Loading
            binding.tvError.isVisible = state is CompareUiState.Error
            binding.barChartPeriods.isVisible = false
            binding.lineChartCompare.isVisible = false
            binding.layoutRunSelectors.isVisible = false
            binding.layoutComparisonStats.isVisible = false

            when (state) {
                is CompareUiState.PeriodSuccess -> {
                    binding.barChartPeriods.isVisible = true
                    setupPeriodChart(state.periods)
                }
                is CompareUiState.ReadyToSelectRuns -> {
                    binding.layoutRunSelectors.isVisible = true
                    workoutsForSelection = state.allWorkouts
                    setupSpinners()
                }
                is CompareUiState.RunComparisonSuccess -> {
                    binding.layoutRunSelectors.isVisible = true
                    binding.lineChartCompare.isVisible = true
                    binding.layoutComparisonStats.isVisible = true
                    setupRunComparisonChart(state.run1, state.run2)
                    updateComparisonStats(state.run1, state.run2)
                }
                is CompareUiState.Error -> {
                    binding.tvError.text = state.message
                    binding.tvError.isVisible = true
                }
                else -> {}
            }
        }

    }

    private fun setupListener(){
        binding.toggleGroup.addOnButtonCheckedListener { _, checkedId, isChecked ->
            if (isChecked) {
                when (checkedId) {
                    R.id.btnWeekly -> {
                        Log.d("CompareFragment", "Switching to Weekly")
                        viewModel.loadData(CompareMode.WEEKLY)
                    }
                    R.id.btnMonthly -> {
                        Log.d("CompareFragment", "Switching to Monthly")
                        viewModel.loadData(CompareMode.MONTHLY)
                    }
                    R.id.btnRunVsRun -> {
                        Log.d("CompareFragment", "Switching to Run vs Run")
                        viewModel.loadData(CompareMode.RUN_VS_RUN)
                    }
                }
            }
        }

        val selectionListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                val idx1 = binding.spinnerRun1.selectedItemPosition
                val idx2 = binding.spinnerRun2.selectedItemPosition

                Log.d("CompareFragment", "Spinner Selection Changed: Run1_Index=$idx1, Run2_Index=$idx2")

                if (workoutsForSelection.isNotEmpty() && idx1 >= 0 && idx2 >= 0) {
                    val id1 = workoutsForSelection[idx1]._id
                    val id2 = workoutsForSelection[idx2]._id

                    Log.d("CompareFragment", "Comparing IDs: $id1 VS $id2")

                    viewModel.compareSpecificRuns(id1, id2)
                } else {
                    Log.w("CompareFragment", "Selection Invalid or List Empty")
                }
            }

            override fun onNothingSelected(parent: AdapterView<*>?) {
                Log.d("CompareFragment", "Nothing Selected")
            }
        }

        binding.spinnerRun1.onItemSelectedListener = selectionListener
        binding.spinnerRun2.onItemSelectedListener = selectionListener
    }


    private fun setupSpinners(){
        val displayList = workoutsForSelection.map {
            "${Formatter.formatDate(it.startTime)} (${Formatter.formatDistance(it.totalDistance)})"
        }

        val adapter = ArrayAdapter(requireContext(), R.layout.item_spinner, displayList)


        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)

        binding.spinnerRun1.adapter = adapter
        binding.spinnerRun2.adapter = adapter


        if (workoutsForSelection.size > 1) {
            binding.spinnerRun1.setSelection(0)
            binding.spinnerRun2.setSelection(1)
        }
    }

    private fun setupPeriodChart(stats: List<PeriodStats>){
        val chart = binding.barChartPeriods
        val entriesDistance = stats.mapIndexed { index, stats -> BarEntry(index.toFloat(), (stats.totalDistance/1000).toFloat()) }

        val orange = ContextCompat.getColor(requireContext(), R.color.primary_orange)
        val textWhite = ContextCompat.getColor(requireContext(), R.color.text_primary)

        val set1 = BarDataSet(entriesDistance, "Distance (km)").apply {
            color = orange
            valueTextColor = textWhite
            valueTextSize = 10f
        }
        val data = BarData(set1)
        data.barWidth = 0.9f
        chart.data = data
        chart.description.isEnabled = false
        chart.legend.textColor = textWhite

        chart.xAxis.apply {
            valueFormatter = IndexAxisValueFormatter(stats.map { stat ->
                formatDateForChart(stat.label)
            })
            position = XAxis.XAxisPosition.BOTTOM
            textColor = Color.WHITE
            granularity = 1f
            setDrawGridLines(false)
        }
        chart.axisLeft.apply{
            textColor = Color.WHITE
            axisMinimum = 0f}
        chart.axisRight.isEnabled = false
        chart.invalidate()
        chart.animateY(1000)
    }

    private fun setupRunComparisonChart(run1: Workout, run2: Workout) {
        val chart = binding.lineChartCompare
        val orange = ContextCompat.getColor(requireContext(), R.color.primary_orange)
        val teal = ContextCompat.getColor(requireContext(), R.color.secondary_teal)
        val textWhite = ContextCompat.getColor(requireContext(), R.color.text_primary)
        val gridGrey = ContextCompat.getColor(requireContext(), R.color.divider_color)
        fun getEntries(workout: Workout): List<Entry> {
            val sortedPoints = workout.dataPoint.sortedBy { it.timestamp }
            if (sortedPoints.isEmpty()) return emptyList()
            val startTime = sortedPoints.first().timestamp.time

            return sortedPoints.map { dp ->
                val secondsFromStart = (dp.timestamp.time - startTime) / 1000f
                val speedKmh = dp.speed * 3.6f

                Entry(secondsFromStart, speedKmh)
            }
        }
        val rawEntries1 = getEntries(run1)
        val rawEntries2 = getEntries(run2)
        val entries1 = smoothData(rawEntries1, 5)
        val entries2 = smoothData(rawEntries2, 5)
        val set1 = LineDataSet(entries1, "Run 1").apply {
            color = orange
            setDrawCircles(false)
            lineWidth = 2f
            setDrawValues(false)
            isHighlightEnabled = true
            highLightColor = textWhite
            mode = LineDataSet.Mode.CUBIC_BEZIER
        }
        val set2 = LineDataSet(entries2, "Run 2").apply {
            color = teal
            setDrawCircles(false)
            lineWidth = 2f
            setDrawValues(false)
            isHighlightEnabled = true
            highLightColor = textWhite
            mode = LineDataSet.Mode.CUBIC_BEZIER
        }
        val data = LineData(set1, set2)
        chart.data = data
        val vm = CustomMarkerView(requireContext(), R.layout.custom_marker_view, "km/h")
        vm.chartView = chart
        chart.marker = vm
        chart.xAxis.apply {
            textColor = textWhite
            position = XAxis.XAxisPosition.BOTTOM
            setDrawGridLines(false)
            axisLineColor = gridGrey
            granularity = 1f
            valueFormatter = object : ValueFormatter() {
                override fun getFormattedValue(value: Float): String? {
                    val totalSecond = value.toLong()
                    val minutes = totalSecond / 60
                    val seconds = totalSecond % 60
                    return String.format("%02d:%02d", minutes, seconds)
                }
            }
            chart.invalidate()
        }
        chart.axisLeft.apply {
            textColor = textWhite
            gridColor = gridGrey
            axisMinimum = 0f
        }
        chart.axisRight.isEnabled = false
        chart.legend.textColor = textWhite
        chart.description.isEnabled = false

        chart.setTouchEnabled(true)
        chart.isHighlightPerTapEnabled = true
        chart.isHighlightPerDragEnabled = true

        chart.invalidate()
        chart.animateX(1000)
    }

    private  fun updateComparisonStats(run1: Workout, run2: Workout){
        val df = DecimalFormat("#.##")
        binding.tvRun1Dist.text = "${Formatter.formatDistance(run1.totalDistance)}"
        val speed1 = run1.dataPoint.map { it.speed }.average() * 3.6
        binding.tvRun1Speed.text = "${df.format(speed1)} km/h"
        val hr1 = run1.dataPoint.mapNotNull { it.heartRate }.average()
        binding.tvRun1HR.text = "${if(hr1.isNaN()) "--" else hr1.toInt()} bpm"

        binding.tvRun2Dist.text = "${Formatter.formatDistance(run2.totalDistance)}"

        val speed2 = run2.dataPoint.map { it.speed }.average() * 3.6
        binding.tvRun2Speed.text = "${df.format(speed2)} km/h"

        val hr2 = run2.dataPoint.mapNotNull { it.heartRate }.average()
        binding.tvRun2HR.text = "${if(hr2.isNaN()) "--" else hr2.toInt()} bpm"
    }

    private fun smoothData(input: List<Entry>, windowSize: Int): List<Entry> {
        if (input.size < windowSize) return input
        val smoothed = mutableListOf<Entry>()
        for (i in input.indices) {
            val start = (i - windowSize / 2).coerceAtLeast(0)
            val end = (i + windowSize / 2).coerceAtMost(input.size - 1)
            var sumY = 0f
            var count = 0
            for (j in start..end) {
                sumY += input[j].y
                count++
            }
            smoothed.add(Entry(input[i].x, sumY / count))
        }
        return smoothed
    }


    private fun formatDateForChart(date: java.util.Date?): String {
        if (date == null) return ""
        val isWeekly = binding.toggleGroup.checkedButtonId == R.id.btnWeekly

        return if (isWeekly) {
            "Wk " + java.text.SimpleDateFormat("w", java.util.Locale.getDefault()).format(date)
        } else {
            java.text.SimpleDateFormat("MMM yy", java.util.Locale.getDefault()).format(date)
        }
    }
}

