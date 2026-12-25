package com.example.ui

import android.opengl.GLSurfaceView
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.model.*
import com.example.render.GlIsoRenderer
import kotlinx.coroutines.isActive
import kotlin.math.*

@Composable
fun GameCanvas(
    viewModel: GameViewModel,
    modifier: Modifier = Modifier,
    onMovePlayer: (Float, Float) -> Unit = { _, _ -> }
) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val renderer = remember { GlIsoRenderer() }
    val surface = remember(context, renderer) {
        GLSurfaceView(context).apply {
            setEGLContextClientVersion(3)
            setEGLConfigChooser(8, 8, 8, 8, 16, 0)
            setRenderer(renderer)
            renderMode = GLSurfaceView.RENDERMODE_WHEN_DIRTY
        }
    }
    DisposableEffect(owner, surface) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> surface.onResume()
                Lifecycle.Event.ON_PAUSE -> surface.onPause()
                else -> Unit
            }
        }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer); surface.onPause() }
    }

    val tileWidth = 72f
    val zHeightOffset = 50f
    var camX by remember { mutableFloatStateOf(0f) }
    var camY by remember { mutableFloatStateOf(0f) }
    var fps by remember { mutableIntStateOf(0) }

    LaunchedEffect(viewModel, surface) {
        var px = viewModel.player.pos.x
        var py = viewModel.player.pos.y
        var previousZ = -1
        var lastFrame = 0L
        var lastFPS = 0L
        var sourceMap: GameLevelMap? = null
        var mapRevision = -1L
        var renderMap: GameLevelMap? = null
        var sourceExplored: Set<String>? = null
        var explored: Array<BooleanArray>? = null
        val renderEnemies = mutableMapOf<String, Offset>()
        while (isActive) {
            withFrameNanos { now ->
                val low = viewModel.isLowSpecPerformanceMode
                val interval = if (low) 30_000_000L else 12_000_000L
                if (lastFrame != 0L && now - lastFrame < interval) return@withFrameNanos
                val dt = if (lastFrame == 0L) 0.016f else ((now-lastFrame)/1e9f).coerceIn(0.001f,0.05f)
                lastFrame = now
                if (!owner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) return@withFrameNanos
                val player = viewModel.player
                val z = viewModel.currentZLevel
                val map = viewModel.gameLevels[z]
                if (map !== sourceMap || map?.revision != mapRevision) {
                    sourceMap = map
                    mapRevision = map?.revision ?: -1L
                    renderMap = map?.detachedCopy()
                }
                val exploredSet = viewModel.exploredTiles[z]
                if (exploredSet !== sourceExplored || z != previousZ || explored == null) {
                    sourceExplored = exploredSet
                    explored = Array(viewModel.mapSize) { BooleanArray(viewModel.mapSize) }
                    for (point in exploredSet.orEmpty()) {
                        val parts = point.split(',')
                        val x = parts.getOrNull(0)?.toIntOrNull() ?: continue
                        val y = parts.getOrNull(1)?.toIntOrNull() ?: continue
                        if (x in 0 until viewModel.mapSize && y in 0 until viewModel.mapSize) explored!![x][y] = true
                    }
                }
                val snap = z != previousZ || abs(px-player.pos.x)>3f || abs(py-player.pos.y)>3f
                if (snap) {
                    px=player.pos.x; py=player.pos.y; renderEnemies.clear()
                } else {
                    val t = (18f*dt).coerceIn(0f,1f)
                    px += (player.pos.x-px)*t; py += (player.pos.y-py)*t
                }
                val targetCamX = (px-py)*tileWidth/2f
                val targetCamY = (px+py)*(tileWidth/1.8f)/2f - z*zHeightOffset
                val cameraBlend = if (snap) 1f else (12f*dt).coerceIn(0f,1f)
                camX += (targetCamX-camX)*cameraBlend
                camY += (targetCamY-camY)*cameraBlend
                previousZ=z

                val enemies = viewModel.enemies.filter { it.pos.z.toInt()==z && !it.isDead }.map { it.copy(pos=it.pos.copy()) }
                renderEnemies.keys.retainAll(enemies.map { it.id }.toSet())
                for (enemy in enemies) {
                    val target = Offset(enemy.pos.x,enemy.pos.y)
                    val old = renderEnemies[enemy.id] ?: target
                    val t = (12f*dt).coerceIn(0f,1f)
                    renderEnemies[enemy.id] = old + (target-old)*t
                }
                renderer.submit(GlIsoRenderer.Frame(
                    z, renderMap, player.copy(pos=player.pos.copy()), px, py, enemies, renderEnemies.toMap(),
                    viewModel.noiseRipples.filter { it.pos.z.toInt()==z }.map { it.copy(pos=it.pos.copy()) },
                    viewModel.activeProjectiles.filter { it.first.z.toInt()==z }.map { it.first.copy() to it.second.copy() },
                    explored, viewModel.isTacticalOverlayActive, viewModel.lastMoveX, viewModel.lastMoveY,
                    tileWidth,zHeightOffset,camX,camY,low,viewModel.gbcGraphicsSettings
                ))
                surface.requestRender()
                if (now-lastFPS>=1_000_000_000L) { fps=renderer.measuredFps; lastFPS=now }
            }
        }
    }

    Box(modifier=modifier.fillMaxSize()) {
        AndroidView(factory = { surface }, modifier=Modifier.fillMaxSize())
        if (viewModel.isIsoCoordinateGridActive) {
            IsometricGridNavigationCanvas(viewModel=viewModel,tileWidth=tileWidth,zHeightOffset=zHeightOffset,
                renderCamX=camX,renderCamY=camY,onNavigateWaypoint={ viewModel.navigateTo(it) },onDirectMovementVector=onMovePlayer)
        }
        if (viewModel.isTacticalOverlayActive || viewModel.activeGridAction != GridActionType.NONE) {
            IsoActionGridOverlay(viewModel=viewModel,tileWidth=tileWidth,zHeightOffset=zHeightOffset,
                renderCamX=camX,renderCamY=camY)
        }
        Text("GL: $fps FPS", color=Color(0xFF90E8BE), fontSize=10.sp,
            modifier=Modifier.align(Alignment.CenterEnd).padding(6.dp))
    }
}
