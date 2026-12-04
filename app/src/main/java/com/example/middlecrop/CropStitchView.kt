package com.example.middlecrop

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View

/**
 * Shows the image with two draggable horizontal lines. The two vertical edges
 * are fixed at the image bounds; only the horizontal crop lines move.
 */
class CropStitchView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private val paintLine = Paint().apply {
        color = Color.parseColor("#00C853")
        strokeWidth = 6f
        style = Paint.Style.FILL
        isAntiAlias = true
    }

    private val paintGlow = Paint().apply {
        color = Color.argb(0x66, 0x00, 0xC8, 0x53)
        style = Paint.Style.FILL
        isAntiAlias = true
    }

    private var bitmap: Bitmap? = null
    private val matrix = Matrix()
    private val drawRectF = RectF()

    private var cropTopY = 0f
    private var cropBottomY = 0f

    private var draggingTop = false
    private var draggingBottom = false
    private val touchSlopPx = 80f // Larger touch slop for easier grabbing on mobile

    fun setBitmap(bmp: Bitmap) {
        bitmap = bmp
        cropTopY = bmp.height * 0.33f
        cropBottomY = bmp.height * 0.66f
        requestLayout()
        invalidate()
    }

    fun resetCrop() {
        val bmp = bitmap ?: return
        cropTopY = 0f
        cropBottomY = bmp.height.toFloat()
        invalidate()
    }

    val cropTop: Float get() = cropTopY
    val cropBottom: Float get() = cropBottomY

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val bmp = bitmap
        if (bmp == null) {
            setMeasuredDimension(MeasureSpec.getSize(widthMeasureSpec), 200)
            return
        }
        val viewWidth = if (MeasureSpec.getMode(widthMeasureSpec) == MeasureSpec.UNSPECIFIED)
            bmp.width else MeasureSpec.getSize(widthMeasureSpec)
        val viewHeight = (viewWidth.toFloat() * bmp.height / bmp.width).toInt()
        setMeasuredDimension(viewWidth, viewHeight)
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        val bmp = bitmap ?: return
        val scale = w.toFloat() / bmp.width
        val scaledHeight = bmp.height * scale
        val offsetY = (h - scaledHeight) / 2f
        matrix.reset()
        matrix.setScale(scale, scale)
        matrix.postTranslate(0f, offsetY)
        drawRectF.set(0f, offsetY, w.toFloat(), offsetY + scaledHeight)
    }

    private fun scaleFactor(): Float = bitmap?.let { width.toFloat() / it.width } ?: 1f

    private fun imageToScreenY(imageY: Float): Float =
        drawRectF.top + imageY * scaleFactor()

    private fun screenToImageY(screenY: Float): Float =
        (screenY - drawRectF.top) / scaleFactor()

    override fun onDraw(canvas: Canvas) {
        canvas.drawColor(Color.parseColor("#1E1E1E"))
        val bmp = bitmap ?: return
        canvas.drawBitmap(bmp, matrix, null)

        val w = width.toFloat()
        val topScreen = imageToScreenY(cropTopY)
        val bottomScreen = imageToScreenY(cropBottomY)

        // Draw generous touch target visualization/glow around the lines
        canvas.drawRect(0f, topScreen - 20f, w, topScreen + 20f, paintGlow)
        canvas.drawRect(0f, bottomScreen - 20f, w, bottomScreen + 20f, paintGlow)

        // Solid center lines
        canvas.drawRect(0f, topScreen - 4f, w, topScreen + 4f, paintLine)
        canvas.drawRect(0f, bottomScreen - 4f, w, bottomScreen + 4f, paintLine)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (bitmap == null) return false
        val screenY = event.y
        val imageY = screenToImageY(screenY)

        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                // Disallow ScrollView from intercepting touches once we touch the crop view
                parent?.requestDisallowInterceptTouchEvent(true)

                val topScreen = imageToScreenY(cropTopY)
                val bottomScreen = imageToScreenY(cropBottomY)
                val dTop = Math.abs(screenY - topScreen)
                val dBottom = Math.abs(screenY - bottomScreen)

                // Pick whichever line is closest, or default to top if within slop
                draggingTop = dTop <= dBottom
                draggingBottom = !draggingTop

                updateLine(imageY)
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                parent?.requestDisallowInterceptTouchEvent(true)
                updateLine(imageY)
                return true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                parent?.requestDisallowInterceptTouchEvent(false)
                draggingTop = false
                draggingBottom = false
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    private fun updateLine(imageY: Float) {
        val h = bitmap?.height?.toFloat() ?: return
        val clamped = imageY.coerceIn(0f, h)
        if (draggingTop) {
            cropTopY = clamped.coerceAtMost(cropBottomY - 10f) // Keep minimum gap
        } else if (draggingBottom) {
            cropBottomY = clamped.coerceAtLeast(cropTopY + 10f)
        }
        invalidate()
        performClick()
    }

    override fun performClick(): Boolean {
        super.performClick()
        return true
    }
}