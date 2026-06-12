package com.example.runnerdata.ui.workoutDetails.detailChild.Map

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.util.AttributeSet
import android.view.View
import android.graphics.Path
import android.graphics.Point
import android.view.MotionEvent

class SelectionOverlay (context: Context, attrs: AttributeSet?): View(context, attrs) {
    private val path = Path()
    private val paint = Paint().apply{
        color = Color.RED
        style = Paint.Style.STROKE
        strokeWidth = 8f
        isAntiAlias = true
        strokeJoin = Paint.Join.ROUND
        strokeCap = Paint.Cap.ROUND
    }

    var onSelectionFinished: ((List<Point>) -> Unit)? = null

    private val capturedPoints = mutableListOf<Point>()
    var isDrawingEnabled = false

    override fun onTouchEvent(event: MotionEvent?): Boolean {
        if(!isDrawingEnabled) return false
        val x = event!!.x
        val y = event!!.y

        when (event.action){
            MotionEvent.ACTION_DOWN -> {
                path.reset()
                capturedPoints.clear()
                path.moveTo(x, y)
                capturedPoints.add(Point(x.toInt(), y.toInt()))
                invalidate()
                return true
            }
            MotionEvent.ACTION_MOVE ->{
                path.lineTo(x,y)
                capturedPoints.add(Point(x.toInt(), y.toInt()))
                invalidate()
            }
            MotionEvent.ACTION_UP -> {
                path.close()
                invalidate()
                onSelectionFinished?.invoke(capturedPoints.toList())
            }
        }
        return true

    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        canvas.drawPath(path, paint)
    }

    fun clear(){
        path.reset()
        capturedPoints.clear()
        invalidate()
    }

}