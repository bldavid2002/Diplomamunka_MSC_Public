package com.example.runnerdata.ui.workoutDetails.detailChild.Map

import com.example.runnerdata.R
import android.content.Context
import android.widget.TextView
import com.github.mikephil.charting.components.MarkerView
import com.github.mikephil.charting.data.Entry
import com.github.mikephil.charting.highlight.Highlight
import com.github.mikephil.charting.utils.MPPointF
import java.text.DecimalFormat

class CustomMarkerView(context: Context, layoutResource: Int, private val unit: String) : MarkerView(context, layoutResource) {
    private val tvContent: TextView = findViewById(R.id.tvContent)
    private val format = DecimalFormat("#.##")

    override fun refreshContent(e: Entry?, highlight: Highlight?) {
        if (e == null) return
        tvContent.text = "${format.format(e.y)} $unit"
        super.refreshContent(e, highlight)
    }

    override fun getOffset(): MPPointF? {
        return MPPointF(-(width/2).toFloat(), -height.toFloat())
    }
}