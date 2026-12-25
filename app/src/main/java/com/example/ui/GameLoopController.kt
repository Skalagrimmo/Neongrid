package com.example.ui

import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class GameLoopController(
    private val timeProvider: () -> Long = { System.nanoTime() / 1_000_000L }
) {
    private var loopJob: Job? = null

    val isRunning: Boolean
        get() = loopJob?.isActive == true

    fun start(
        scope: CoroutineScope,
        dispatcher: CoroutineDispatcher = Dispatchers.Main.immediate,
        targetDelayMillis: () -> Long,
        onTick: (deltaTimeSeconds: Float) -> Unit
    ) {
        stop()
        val job = scope.launch(dispatcher, start = CoroutineStart.LAZY) {
            var lastTime = timeProvider()
            while (isActive) {
                val currentTime = timeProvider()
                val deltaTime = ((currentTime - lastTime) / 1000f).coerceIn(0f, 0.05f)
                lastTime = currentTime

                onTick(deltaTime)
                delay(targetDelayMillis().coerceAtLeast(1L))
            }
        }
        loopJob = job
        job.start()
    }

    fun stop() {
        loopJob?.cancel()
        loopJob = null
    }
}
