package com.example.engine3d

import android.annotation.SuppressLint
import android.opengl.GLSurfaceView
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.CameraPreset
import com.example.game.MatchSimulationState
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10

@SuppressLint("ClickableViewAccessibility")
@Composable
fun StadiumGLViewport(
    spec: StadiumRenderSpec,
    matchState: MatchSimulationState,
    cameraPresetTrigger: Pair<CameraPreset, Int>,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var glError by remember { mutableStateOf<String?>(null) }

    val renderer = remember(matchState, context) {
        StadiumRenderer(matchState, context.applicationContext)
    }

    val safeRenderer = remember(renderer) {
        object : GLSurfaceView.Renderer {
            override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
                try {
                    renderer.onSurfaceCreated(gl, config)
                } catch (t: Throwable) {
                    glError = "Error onSurfaceCreated:\n${t.stackTraceToString()}"
                }
            }

            override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
                try {
                    renderer.onSurfaceChanged(gl, width, height)
                } catch (t: Throwable) {
                    glError = "Error onSurfaceChanged:\n${t.stackTraceToString()}"
                }
            }

            override fun onDrawFrame(gl: GL10?) {
                if (glError != null) return
                try {
                    renderer.onDrawFrame(gl)
                } catch (t: Throwable) {
                    glError = "Error onDrawFrame:\n${t.stackTraceToString()}"
                }
            }
        }
    }

    if (glError != null) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(Color.Black)
                .padding(24.dp)
                .verticalScroll(rememberScrollState())
        ) {
            Text(
                text = glError!!,
                color = Color.White,
                fontSize = 12.sp
            )
        }
        return
    }

    val glSurfaceView = remember(context, safeRenderer) {
        GLSurfaceView(context).apply {
            setEGLContextClientVersion(2)
            setEGLConfigChooser(8, 8, 8, 8, 16, 0)
            preserveEGLContextOnPause = true
            setRenderer(safeRenderer)
            renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY

            val scaleDetector = ScaleGestureDetector(
                context,
                object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
                    override fun onScale(detector: ScaleGestureDetector): Boolean {
                        val factor = detector.scaleFactor.coerceIn(0.8f, 1.25f)
                        renderer.targetDistance = (renderer.targetDistance / factor).coerceIn(58f, 240f)
                        return true
                    }
                }
            )
            val gestureDetector = GestureDetector(
                context,
                object : GestureDetector.SimpleOnGestureListener() {
                    override fun onDoubleTap(e: MotionEvent): Boolean {
                        renderer.applyCameraPreset(CameraPreset.HERO)
                        return true
                    }
                }
            )

            var lastX = 0f
            var lastY = 0f
            var dragging = false

            setOnTouchListener { _, event ->
                scaleDetector.onTouchEvent(event)
                gestureDetector.onTouchEvent(event)
                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        lastX = event.x
                        lastY = event.y
                        dragging = true
                    }
                    MotionEvent.ACTION_MOVE -> {
                        if (dragging && !scaleDetector.isInProgress && event.pointerCount == 1) {
                            val dx = event.x - lastX
                            val dy = event.y - lastY
                            renderer.targetYawDeg -= dx * 0.28f
                            renderer.targetPitchDeg = (renderer.targetPitchDeg + dy * 0.22f).coerceIn(6.5f, 78f)
                            lastX = event.x
                            lastY = event.y
                        }
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL, MotionEvent.ACTION_POINTER_UP -> {
                        dragging = false
                    }
                }
                true
            }
        }
    }

    LaunchedEffect(spec) {
        renderer.renderSpec = spec
    }

    LaunchedEffect(cameraPresetTrigger) {
        renderer.applyCameraPreset(cameraPresetTrigger.first)
    }

    DisposableEffect(lifecycleOwner, glSurfaceView) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> glSurfaceView.onResume()
                Lifecycle.Event.ON_PAUSE -> glSurfaceView.onPause()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            glSurfaceView.onPause()
        }
    }

    AndroidView(
        factory = { glSurfaceView },
        modifier = modifier
    )
}

