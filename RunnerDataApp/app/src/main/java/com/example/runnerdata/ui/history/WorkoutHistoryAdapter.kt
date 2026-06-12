package com.example.runnerdata.ui.history

import com.example.runnerdata.R
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.constraintlayout.widget.ConstraintSet
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.runnerdata.data.model.Workout
import com.example.runnerdata.databinding.ItemWorkoutHistoryBinding
import com.example.runnerdata.util.Formatter

class WorkoutHistoryAdapter(private val onClick: (Workout) -> Unit): ListAdapter<Workout,
        WorkoutHistoryAdapter.WorkoutHistoryViewHolder>(WorkoutDiffCallback) {

    override fun onCreateViewHolder(
        parent: ViewGroup,
        viewType: Int
    ): WorkoutHistoryViewHolder {
        val binding = ItemWorkoutHistoryBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return WorkoutHistoryViewHolder(binding, onClick)
    }

    override fun onBindViewHolder(
        holder: WorkoutHistoryViewHolder,
        position: Int
    ) {
        holder.bind(getItem(position))
    }

    class WorkoutHistoryViewHolder(private val binding: ItemWorkoutHistoryBinding, private val onClick: (Workout) -> Unit)
        : RecyclerView.ViewHolder(binding.root){
        fun bind(workout: Workout){
                binding.tvWorkoutDate.text = Formatter.formatDate(workout.startTime)
                binding.tvWorkoutDistance.text = Formatter.formatDistance(workout.totalDistance)
                val duration = (workout.endTime ?: 0) - workout.startTime

                binding.tvWorkoutDuration.text = Formatter.formatDuration(duration)
                binding.root.setOnClickListener {
                    onClick(workout)
                }

            val iconRes = when (workout.weatherCode){
                0 -> R.drawable.ic_weather_day
                1,2,3 -> R.drawable.ic_weather_cloudy
                51,53,55,61,63 -> R.drawable.ic_weather_rany
                else -> R.drawable.ic_weather_unknown
            }
            if (workout.weatherCode != null){
                binding.ivWeatherIcon.setImageResource(iconRes)
                binding.ivWeatherIcon.isVisible = true
            } else {
                binding.ivWeatherIcon.isVisible = false
            }
            }
        }
    object  WorkoutDiffCallback: DiffUtil.ItemCallback<Workout>(){
        override fun areItemsTheSame(oldItem: Workout, newItem: Workout): Boolean {
            return oldItem._id == newItem._id
        }

        override fun areContentsTheSame(oldItem: Workout, newItem: Workout): Boolean {
            return oldItem == newItem
        }
    }

}