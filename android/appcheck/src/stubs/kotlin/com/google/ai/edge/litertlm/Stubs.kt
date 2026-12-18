// Compile-only stand-ins for the parts of LiteRT-LM that app/model/GemmaEngine.kt
// calls, copied in shape from google-ai-edge/LiteRT-LM kotlin/java/com/google/ai/edge/litertlm
// at da131a9 (Apache-2.0). The real library comes from Google's Maven in the
// Gradle build; this machine can't reach it. These are never in an APK.
package com.google.ai.edge.litertlm

sealed class Backend(val name: String) {
    data class CPU(val threadCount: Int? = null) : Backend("CPU")
    class GPU : Backend("GPU")
    data class NPU(val nativeLibraryDir: String = "") : Backend("NPU")
}

data class EngineConfig(
    val modelPath: String,
    val backend: Backend? = null,
    val visionBackend: Backend? = null,
    val audioBackend: Backend? = null,
    val maxNumTokens: Int? = null,
    val maxNumImages: Int? = null,
    val cacheDir: String? = null,
)

data class SamplerConfig(val topK: Int? = null, val topP: Double? = null, val temperature: Double? = null, val seed: Int? = null)

class Content
class Contents private constructor() {
    companion object { fun of(text: String): Contents = Contents() }
}

class Message { override fun toString() = "" }

data class ResponseFormat(val schemaOrPattern: String) {
    companion object { fun json(schema: String): ResponseFormat = ResponseFormat(schema) }
}

data class ConversationConfig(
    val systemInstruction: Contents? = null,
    val initialMessages: List<Message> = listOf(),
    val samplerConfig: SamplerConfig? = null,
    val automaticToolCalling: Boolean = true,
    val prefillPrefaceOnInit: Boolean = false,
    val maxOutputToken: Int? = null,
    val enableResponseFormat: Boolean = false,
)

class Conversation : AutoCloseable {
    fun sendMessage(contents: Contents, extraContext: Map<String, Any> = emptyMap(), maxOutputToken: Int? = null,
                    responseFormat: ResponseFormat? = null): Message = Message()
    override fun close() {}
}

class Engine(val engineConfig: EngineConfig) : AutoCloseable {
    fun initialize() {}
    fun createConversation(conversationConfig: ConversationConfig = ConversationConfig()): Conversation = Conversation()
    override fun close() {}
}
