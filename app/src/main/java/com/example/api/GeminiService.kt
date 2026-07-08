package com.example.api

import com.example.BuildConfig
import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException

// Data models for Gemini API matching Moshi JSON conversion
@JsonClass(generateAdapter = true)
data class GeminiRequest(
    @Json(name = "contents") val contents: List<Content>,
    @Json(name = "systemInstruction") val systemInstruction: Content? = null,
    @Json(name = "generationConfig") val generationConfig: GenerationConfig? = null
)

@JsonClass(generateAdapter = true)
data class Content(
    @Json(name = "parts") val parts: List<Part>
)

@JsonClass(generateAdapter = true)
data class Part(
    @Json(name = "text") val text: String
)

@JsonClass(generateAdapter = true)
data class GenerationConfig(
    @Json(name = "temperature") val temperature: Double? = 0.4
)

@JsonClass(generateAdapter = true)
data class GeminiResponse(
    @Json(name = "candidates") val candidates: List<Candidate>?
)

@JsonClass(generateAdapter = true)
data class Candidate(
    @Json(name = "content") val content: Content?
)

object GeminiService {
    private const val BASE_URL = "https://generativelanguage.googleapis.com/v1beta/models/gemini-3.5-flash:generateContent"

    private val moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val requestAdapter = moshi.adapter(GeminiRequest::class.java)
    private val responseAdapter = moshi.adapter(GeminiResponse::class.java)

    private val client = OkHttpClient.Builder()
        .connectTimeout(60, java.util.concurrent.TimeUnit.SECONDS)
        .readTimeout(60, java.util.concurrent.TimeUnit.SECONDS)
        .writeTimeout(60, java.util.concurrent.TimeUnit.SECONDS)
        .build()

    // Retrieve API key with safety checks
    fun getApiKey(): String {
        val key = BuildConfig.GEMINI_API_KEY
        return if (key == "MY_GEMINI_API_KEY" || key.isEmpty()) "" else key
    }

    suspend fun generateContent(prompt: String, systemInstruction: String? = null): Result<String> = withContext(Dispatchers.IO) {
        val apiKey = getApiKey()
        if (apiKey.isEmpty()) {
            return@withContext Result.failure(Exception("Gemini API Key is not configured. Please add your GEMINI_API_KEY to the secrets panel in AI Studio."))
        }

        val requestBodyData = GeminiRequest(
            contents = listOf(Content(parts = listOf(Part(text = prompt)))),
            systemInstruction = systemInstruction?.let { Content(parts = listOf(Part(text = it))) }
        )

        val jsonStr = requestAdapter.toJson(requestBodyData)
        val mediaType = "application/json; charset=utf-8".toMediaType()
        val requestBody = jsonStr.toRequestBody(mediaType)

        val url = "$BASE_URL?key=$apiKey"
        val request = Request.Builder()
            .url(url)
            .post(requestBody)
            .build()

        try {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    val errBody = response.body?.string() ?: ""
                    return@withContext Result.failure(Exception("HTTP Error ${response.code}: $errBody"))
                }
                val respBody = response.body?.string() ?: return@withContext Result.failure(Exception("Empty API Response"))
                val geminiResponse = responseAdapter.fromJson(respBody)
                val responseText = geminiResponse?.candidates?.firstOrNull()?.content?.parts?.firstOrNull()?.text
                if (responseText != null) {
                    Result.success(responseText)
                } else {
                    Result.failure(Exception("No content candidate returned by the model."))
                }
            }
        } catch (e: IOException) {
            Result.failure(e)
        }
    }

    // High-level prompt generators
    suspend fun summarizeDocument(docTitle: String, docText: String): Result<String> {
        val prompt = """
            Summarize the following document titled "$docTitle". Provide:
            1. An executive high-level summary (1-2 sentences).
            2. A brief, bulleted list of 4-5 critical key points or insights.
            3. A short action plan or takeaway block.
            
            Keep the tone professional and extremely clear.
            
            Document Content:
            $docText
        """.trimIndent()
        return generateContent(prompt, systemInstruction = "You are an expert Document Management Assistant.")
    }

    suspend fun explainDocument(docTitle: String, docText: String): Result<String> {
        val prompt = """
            Explain the complex concepts and terms within the document "$docTitle" in simple, clear, conversational terms. 
            Highlight any technical jargon, financial details, or complex requirements, and translate them so a non-expert can easily understand.
            
            Document Content:
            $docText
        """.trimIndent()
        return generateContent(prompt, systemInstruction = "You are an expert Educator and technical translator.")
    }

    suspend fun askQuestion(docTitle: String, docText: String, question: String): Result<String> {
        val prompt = """
            You are analyzing the document titled "$docTitle".
            Please answer the user's question directly, using the provided document content as source-of-truth. If the answer cannot be found or inferred from the document, state that clearly but try your best to assist.
            
            Question: "$question"
            
            Document Content:
            $docText
        """.trimIndent()
        return generateContent(prompt, systemInstruction = "You are a helpful Q&A Document Assistant.")
    }

    suspend fun translateDocument(docText: String, targetLanguage: String): Result<String> {
        val prompt = """
            Translate the following document text into $targetLanguage.
            Ensure that formatting is preserved as closely as possible and the translation is natural, professional, and accurate.
            
            Text:
            $docText
        """.trimIndent()
        return generateContent(prompt, systemInstruction = "You are an expert multi-lingual document translator.")
    }

    suspend fun analyzeResume(docText: String): Result<String> {
        val prompt = """
            Perform a professional Resume Analysis on the following text.
            Identify and present:
            - **Candidate Match Quality**: Strengths and highlighted skill levels.
            - **Key Experience & Achievements**: Notable career accomplishments.
            - **Missing / Growth Areas**: Skills or details that would make the profile even stronger.
            - **Optimized Pitch**: A 1-sentence career summary statement.
            
            Resume Text:
            $docText
        """.trimIndent()
        return generateContent(prompt, systemInstruction = "You are an expert HR Recruiter and Resume Coach.")
    }

    suspend fun analyzeInvoice(docText: String): Result<String> {
        val prompt = """
            Perform an Invoice Analysis on the following text.
            Extract and summarize:
            - **Vendor Name & Client Name**
            - **Invoice Number & Date & Due Date**
            - **Itemized Breakdown** (names and total amounts)
            - **Grand Total Due**
            - **Compliance Alert**: Mention if any payment details or Swift codes appear missing or standard.
            
            Invoice Text:
            $docText
        """.trimIndent()
        return generateContent(prompt, systemInstruction = "You are an expert Corporate Accountant and Financial Auditor.")
    }

    suspend fun generateFlashcards(docText: String): Result<String> {
        val prompt = """
            Generate 5 high-quality Question & Answer flashcards from the key facts in this document. 
            Format them exactly as follows:
            Card 1:
            Q: [Question]
            A: [Answer]
            
            Card 2:
            Q: [Question]
            A: [Answer]
            
            and so on. Keep them short, high-yield, and easy to memorize.
            
            Document Text:
            $docText
        """.trimIndent()
        return generateContent(prompt, systemInstruction = "You are a professional Study Coach and Memorization expert.")
    }

    suspend fun generateMCQs(docText: String): Result<String> {
        val prompt = """
            Generate 3 Multiple Choice Questions (MCQs) from this document content. 
            For each question:
            - State the question.
            - Provide 4 options (A, B, C, D).
            - Indicate the correct answer with a short 1-sentence explanation of why it is correct.
            
            Document Text:
            $docText
        """.trimIndent()
        return generateContent(prompt, systemInstruction = "You are a professional curriculum designer and test examiner.")
    }
}
