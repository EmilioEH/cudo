package com.emilioeh.cudo.helper

import android.content.Context
import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.Content
import com.google.ai.edge.litertlm.Contents
import com.google.ai.edge.litertlm.ConversationConfig
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import com.google.ai.edge.litertlm.SamplerConfig
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.File

/** Gemma on the phone through LiteRT-LM: the GPU when it can, the CPU when it can't. */
class GemmaEngine private constructor(private val engine: Engine) : HelperEngine {
    private val busy = Mutex()

    override suspend fun ask(prompt: String, images: List<ByteArray>): String = busy.withLock {
        val config = ConversationConfig(samplerConfig = SamplerConfig(topK = 40, topP = 0.95, temperature = 0.7))
        engine.createConversation(config).use { conversation ->
            val parts = images.map { Content.ImageBytes(it) } + Content.Text(prompt)
            conversation.sendMessage(Contents.of(parts)).toString()
        }
    }

    override suspend fun chat(images: List<ByteArray>, turns: List<(List<String>) -> String>): List<String> = busy.withLock {
        val config = ConversationConfig(samplerConfig = SamplerConfig(topK = 40, topP = 0.95, temperature = 0.7))
        engine.createConversation(config).use { conversation ->
            val answers = ArrayList<String>()
            turns.forEachIndexed { k, turn ->
                val parts = (if (k == 0) images.map { Content.ImageBytes(it) } else emptyList()) + Content.Text(turn(answers))
                answers += conversation.sendMessage(Contents.of(parts)).toString()
            }
            answers
        }
    }

    override fun close() = runCatching { engine.close() }.let { }

    companion object {
        fun open(context: Context, model: File): GemmaEngine {
            fun start(backend: Backend): Engine {
                val e = Engine(
                    EngineConfig(
                        modelPath = model.path,
                        backend = backend,
                        visionBackend = backend,
                        maxNumImages = 4,
                        cacheDir = context.cacheDir.path,
                    ),
                )
                e.initialize()
                return e
            }
            val engine = runCatching { start(Backend.GPU()) }.getOrElse { start(Backend.CPU()) }
            return GemmaEngine(engine)
        }
    }
}
