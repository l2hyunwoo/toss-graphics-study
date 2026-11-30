package io.github.l2hyunwoo.graphics.week1

import android.app.Activity
import android.opengl.GLSurfaceView
import android.os.Bundle
import android.view.Gravity
import android.widget.FrameLayout
import android.widget.TextView

class MainActivity : Activity() {
    private lateinit var surfaceView: GLSurfaceView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val label = TextView(this).apply {
            setTextColor(0xFFFFFFFF.toInt())
            setPadding(48, 160, 48, 48)
        }
        surfaceView = GLSurfaceView(this).apply {
            // Request an ES 3.x context. The driver returns the highest 3.x version it supports (3.2 needed).
            setEGLContextClientVersion(3)
            setRenderer(ShapeRenderer(assets) { info -> runOnUiThread { label.text = info } })
            renderMode = GLSurfaceView.RENDERMODE_WHEN_DIRTY
        }
        setContentView(FrameLayout(this).apply {
            addView(surfaceView)
            addView(label, FrameLayout.LayoutParams(-2, -2, Gravity.TOP or Gravity.START))
        })
    }

    override fun onResume() {
        super.onResume()
        surfaceView.onResume()
    }

    override fun onPause() {
        surfaceView.onPause()
        super.onPause()
    }
}
