package com.gust4av033.appcopilotomoto

import android.content.Context
import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import com.google.ai.edge.litertlm.ThinkingConfig
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlin.coroutines.coroutineContext

internal class GemmaRouteLanguageModel(private val context: Context) : RouteLanguageModel {
    override suspend fun selectTopic(prompt: String): String {
        check(inference.tryLock()) { "Local model busy" }
        try {
            val config = EngineConfig(modelPath = TripRouteCopilot.modelFile(context).absolutePath,
                backend = Backend.CPU(), maxNumTokens = 4096, cacheDir = context.cacheDir.absolutePath)
            Engine(config).use { engine ->
                engine.initialize()
                coroutineContext.ensureActive()
                return engine.createConversation().use { conversation ->
                    val text = StringBuilder()
                    conversation.sendMessageAsync(prompt, maxOutputToken = 16,
                        thinkingConfig = ThinkingConfig(enableThinking = false)).collect { chunk ->
                        text.append(chunk.contents.toString())
                    }
                    text.toString()
                }
            }
        } finally {
            inference.unlock()
        }
    }

    private companion object { val inference = Mutex() }
}
