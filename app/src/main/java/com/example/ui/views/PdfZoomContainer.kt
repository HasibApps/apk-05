package com.hasib.guide.ui.views

import android.content.Context
import android.util.AttributeSet
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.View
import android.view.ViewConfiguration
import android.widget.FrameLayout
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import kotlin.math.abs

/**
 * Pinch-to-zoom & smooth 2D pan container wrapping a vertical PDF RecyclerView.
 *
 * Uses pure GPU scale/translation during active two-finger pinches (zero relayout stutter,
 * smooth zoom-in AND zoom-out) and commits exact width/scroll on gesture end without jumps.
 */
class PdfZoomContainer @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : FrameLayout(context, attrs) {

    var minZoom: Float = 1f
    var maxZoom: Float = 4f

    var layoutZoom: Float = 1f
        private set

    var horizontalOffsetPx: Float = 0f
        private set

    var onZoomChanged: ((zoom: Float, settled: Boolean) -> Unit)? = null

    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop
    private var isPinching = false
    private var blockSingleFingerAfterPinch = false
    private var startScaleRatio = 1f
    private var currentPinchZoom = 1f
    private var anchorChildX = 0f
    private var anchorChildY = 0f
    private var lastTouchX = 0f
    private var lastTouchY = 0f
    private var accumulatedDragX = 0f

    private val scaleDetector = ScaleGestureDetector(
        context,
        object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
            override fun onScaleBegin(detector: ScaleGestureDetector): Boolean {
                val child = pdfRecyclerView() ?: return false
                isPinching = true
                startScaleRatio = 1f
                currentPinchZoom = layoutZoom
                anchorChildX = detector.focusX + horizontalOffsetPx
                anchorChildY = detector.focusY
                child.pivotX = 0f
                child.pivotY = 0f
                return true
            }

            override fun onScale(detector: ScaleGestureDetector): Boolean {
                val child = pdfRecyclerView() ?: return false
                val vw = width.coerceAtLeast(1).toFloat()
                val nextZoom = (currentPinchZoom * detector.scaleFactor).coerceIn(minZoom, maxZoom)
                currentPinchZoom = nextZoom
                val s = nextZoom / layoutZoom

                var tx = detector.focusX - anchorChildX * s
                val maxNegTx = vw - vw * nextZoom
                tx = if (maxNegTx >= 0f) {
                    0f
                } else {
                    tx.coerceIn(maxNegTx, 0f)
                }
                val ty = detector.focusY - anchorChildY * s

                child.scaleX = s
                child.scaleY = s
                child.translationX = tx
                child.translationY = ty
                onZoomChanged?.invoke(currentPinchZoom, false)
                return true
            }

            override fun onScaleEnd(detector: ScaleGestureDetector) {
                commitPinchResult()
            }
        }
    ).apply {
        isQuickScaleEnabled = false
    }

    private val gestureDetector = GestureDetector(
        context,
        object : GestureDetector.SimpleOnGestureListener() {
            override fun onDoubleTap(e: MotionEvent): Boolean {
                val target = if (layoutZoom > 1.25f) 1f else 2.2f
                setZoom(target, e.x, e.y)
                return true
            }
        }
    )

    private fun pdfRecyclerView(): RecyclerView? =
        if (childCount > 0) getChildAt(0) as? RecyclerView else null

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val vw = MeasureSpec.getSize(widthMeasureSpec)
        val vh = MeasureSpec.getSize(heightMeasureSpec)
        setMeasuredDimension(vw, vh)

        val child = getChildAt(0) ?: return
        val scaledWidth = (vw * layoutZoom).toInt().coerceAtLeast(vw)
        child.measure(
            MeasureSpec.makeMeasureSpec(scaledWidth, MeasureSpec.EXACTLY),
            MeasureSpec.makeMeasureSpec(vh, MeasureSpec.EXACTLY)
        )
    }

    override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
        val child = getChildAt(0) ?: return
        child.layout(0, 0, child.measuredWidth, child.measuredHeight)
        if (!isPinching) {
            val maxOffset = (child.measuredWidth - width).coerceAtLeast(0).toFloat()
            horizontalOffsetPx = horizontalOffsetPx.coerceIn(0f, maxOffset)
            child.translationX = -horizontalOffsetPx
        }
    }

    fun setZoom(targetZoom: Float, focusX: Float? = null, focusY: Float? = null) {
        val child = pdfRecyclerView()
        val vw = width.coerceAtLeast(1).toFloat()
        val vh = height.coerceAtLeast(1).toFloat()
        val fx = focusX ?: (vw * 0.5f)
        val fy = focusY ?: (vh * 0.5f)

        val oldZoom = layoutZoom
        val newZoom = targetZoom.coerceIn(minZoom, maxZoom)
        val s = newZoom / oldZoom

        val targetTx = if (newZoom <= 1.005f) {
            0f
        } else {
            val anchorX = fx + horizontalOffsetPx
            val rawTx = fx - anchorX * s
            rawTx.coerceIn(vw - vw * newZoom, 0f)
        }
        val targetTy = if (newZoom <= 1.005f) 0f else fy - fy * s

        commitZoomValues(child, newZoom, s, targetTx, targetTy)
    }

    private fun commitPinchResult() {
        val child = pdfRecyclerView()
        isPinching = false
        val newZoom = currentPinchZoom.coerceIn(minZoom, maxZoom)
        val s = newZoom / layoutZoom
        val tx = child?.translationX ?: -horizontalOffsetPx
        val ty = child?.translationY ?: 0f
        commitZoomValues(child, newZoom, s, tx, ty)
    }

    private fun commitZoomValues(
        child: RecyclerView?,
        newZoom: Float,
        scaleRatio: Float,
        visualTx: Float,
        visualTy: Float
    ) {
        val vw = width.coerceAtLeast(1).toFloat()
        val maxOffset = (vw * newZoom - vw).coerceAtLeast(0f)
        val nextOffset = if (newZoom <= 1.005f) 0f else (-visualTx).coerceIn(0f, maxOffset)

        val lm = child?.layoutManager as? LinearLayoutManager
        val firstPos = lm?.findFirstVisibleItemPosition() ?: RecyclerView.NO_POSITION
        val firstView = if (firstPos != RecyclerView.NO_POSITION) lm?.findViewByPosition(firstPos) else null
        val targetFirstTop = if (firstView != null && child != null) {
            val raw = (firstView.top * scaleRatio + visualTy).toInt()
            if (firstPos == 0) raw.coerceAtMost(child.paddingTop) else raw
        } else {
            0
        }

        layoutZoom = newZoom
        horizontalOffsetPx = nextOffset

        child?.let { rv ->
            rv.scaleX = 1f
            rv.scaleY = 1f
            rv.translationX = -horizontalOffsetPx
            rv.translationY = 0f
            rv.requestLayout()
            if (lm != null && firstPos != RecyclerView.NO_POSITION) {
                lm.scrollToPositionWithOffset(firstPos, targetFirstTop)
            }
        }
        requestLayout()
        onZoomChanged?.invoke(layoutZoom, true)
    }

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        val child = pdfRecyclerView()
        val action = ev.actionMasked

        if (action == MotionEvent.ACTION_DOWN) {
            isPinching = false
            blockSingleFingerAfterPinch = false
            lastTouchX = ev.x
            lastTouchY = ev.y
            accumulatedDragX = 0f
        }

        scaleDetector.onTouchEvent(ev)
        if (!isPinching) {
            gestureDetector.onTouchEvent(ev)
        }

        if (ev.pointerCount >= 2 || scaleDetector.isInProgress) {
            if (!isPinching) {
                isPinching = true
                cancelChildTouch(ev)
            }
            if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
                if (isPinching) commitPinchResult()
            }
            return true
        }

        if (action == MotionEvent.ACTION_POINTER_UP && isPinching) {
            //Wait for final finger lift or remaining scale end cleanly without a 1-finger jump
            blockSingleFingerAfterPinch = true
            commitPinchResult()
            return true
        }

        if (blockSingleFingerAfterPinch) {
            if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
                blockSingleFingerAfterPinch = false
            }
            return true
        }

        // Smooth simultaneous 1-finger horizontal pan when zoomed in while RecyclerView handles vertical scroll
        if (action == MotionEvent.ACTION_MOVE && ev.pointerCount == 1 && layoutZoom > 1.01f && child != null) {
            val dx = ev.x - lastTouchX
            val dy = ev.y - lastTouchY
            lastTouchX = ev.x
            lastTouchY = ev.y
            accumulatedDragX += abs(dx)
            if (accumulatedDragX > touchSlop * 0.4f || abs(dx) > abs(dy) * 0.35f) {
                val maxOffset = (width * layoutZoom - width).coerceAtLeast(0f)
                horizontalOffsetPx = (horizontalOffsetPx - dx).coerceIn(0f, maxOffset)
                child.translationX = -horizontalOffsetPx
            }
        } else if (action == MotionEvent.ACTION_MOVE) {
            lastTouchX = ev.x
            lastTouchY = ev.y
        }

        return super.dispatchTouchEvent(ev)
    }

    private fun cancelChildTouch(ev: MotionEvent) {
        val cancel = MotionEvent.obtain(ev).apply {
            action = MotionEvent.ACTION_CANCEL
        }
        super.dispatchTouchEvent(cancel)
        cancel.recycle()
    }
}
