package com.automaforge.android.data.ai

enum class AiProvider(
    val id: String,
    val label: String,
    val endpoint: String,
) {
    OPENAI(
        id = "openai",
        label = "OpenAI",
        endpoint = "https://api.openai.com/v1/responses",
    ),
    NVIDIA(
        id = "nvidia",
        label = "NVIDIA NIM",
        endpoint = "https://integrate.api.nvidia.com/v1/chat/completions",
    );

    companion object {
        @JvmStatic
        fun forModel(model: String): AiProvider =
            if (model.startsWith("nvidia/")) NVIDIA else OPENAI
    }
}
