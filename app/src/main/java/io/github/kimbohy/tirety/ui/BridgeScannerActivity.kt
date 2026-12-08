package io.github.kimbohy.tirety.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.util.AttributeSet
import android.view.View
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.journeyapps.barcodescanner.CaptureActivity
import com.journeyapps.barcodescanner.DecoratedBarcodeView
import com.journeyapps.barcodescanner.ViewfinderView
import io.github.kimbohy.tirety.R

/** Keeps the same offline decoder, permission handling and activity result as ScanContract. */
class BridgeScannerActivity : CaptureActivity() {
    override fun initializeContent(): DecoratedBarcodeView {
        setContentView(R.layout.bridge_scanner)
        val root = findViewById<View>(R.id.scanner_root)
        ViewCompat.setOnApplyWindowInsetsListener(root) { view, insets ->
            val safe = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            view.setPadding(safe.left, safe.top, safe.right, safe.bottom)
            insets
        }
        findViewById<View>(R.id.scanner_back).setOnClickListener { finish() }
        return findViewById(R.id.scanner_camera)
    }
}

/** Draws the guides at the exact crop used by the decoder. */
class BridgeViewfinder(context: Context, attrs: AttributeSet) : ViewfinderView(context, attrs) {
    private val guide = Paint(Paint.ANTI_ALIAS_FLAG)
    private val outline = Path()
    private val density = resources.displayMetrics.density

    override fun onDraw(canvas: Canvas) {
        refreshSizes()
        val frame = framingRect ?: return
        val x = frame.left.toFloat()
        val y = frame.top.toFloat()
        val right = frame.right.toFloat()
        val bottom = frame.bottom.toFloat()
        guide.style = Paint.Style.FILL
        guide.color = 0x900A0C0F.toInt()
        canvas.drawRect(0f, 0f, width.toFloat(), y, guide)
        canvas.drawRect(0f, bottom, width.toFloat(), height.toFloat(), guide)
        canvas.drawRect(0f, y, x, bottom, guide)
        canvas.drawRect(right, y, width.toFloat(), bottom, guide)

        guide.style = Paint.Style.STROKE
        guide.strokeWidth = 3 * density
        guide.strokeCap = Paint.Cap.ROUND
        guide.color = context.getColor(R.color.tirety_amber)
        val arm = minOf(24 * density, frame.width() / 5f, frame.height() / 5f)
        val radius = arm / 3
        outline.rewind()
        fun corner(cx: Float, cy: Float, dx: Int, dy: Int) {
            outline.moveTo(cx + dx * arm, cy)
            outline.lineTo(cx + dx * radius, cy)
            outline.quadTo(cx, cy, cx, cy + dy * radius)
            outline.lineTo(cx, cy + dy * arm)
        }
        corner(x, y, 1, 1)
        corner(right, y, -1, 1)
        corner(right, bottom, -1, -1)
        corner(x, bottom, 1, -1)
        canvas.drawPath(outline, guide)
    }
}
