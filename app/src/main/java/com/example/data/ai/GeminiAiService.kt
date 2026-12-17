package com.example.data.ai

import android.graphics.Bitmap
import android.util.Log
import com.example.data.model.AiDishRecognitionResult
import com.example.data.model.DishReview
import com.example.data.model.FlavorDna
import com.example.data.model.ViralDish
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.ImagePart
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "GeminiAiService"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private const val IMAGE_GEN_TIMEOUT_MS = 60_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

class GeminiAiService {

    private val dishRecognitionSchema = Schema.obj(
        properties = mapOf(
            "dishName" to Schema.string(description = "Specific appetizing name of the dish"),
            "cuisineTag" to Schema.string(description = "Short cuisine label such as Japanese Fusion or Korean Street Food"),
            "ingredients" to Schema.array(
                items = Schema.string(),
                description = "Up to 6 visible key ingredients on the plate"
            ),
            "umami" to Schema.double(description = "Estimated Umami score 1.0 to 10.0"),
            "heat" to Schema.double(description = "Estimated Heat/Spice score 1.0 to 10.0"),
            "acid" to Schema.double(description = "Estimated Acidity/Brightness score 1.0 to 10.0"),
            "sweet" to Schema.double(description = "Estimated Sweetness score 1.0 to 10.0"),
            "crunch" to Schema.double(description = "Estimated Crunch/Texture contrast score 1.0 to 10.0"),
            "suggestedTags" to Schema.array(
                items = Schema.string(),
                description = "Up to 4 viral food hashtags starting with #"
            ),
            "tastingHint" to Schema.string(description = "One punchy sentence highlighting what looks Crack or potentially Wack")
        )
    )

    private fun dishRecognitionConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = dishRecognitionSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryDishModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = dishRecognitionConfig(ThinkingLevel.LOW)
        )
    }

    private val fallbackDishModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = dishRecognitionConfig(ThinkingLevel.MINIMAL)
        )
    }

    private fun consensusConfig(level: ThinkingLevel) = generationConfig {
        maxOutputTokens = 1024
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryConsensusModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = consensusConfig(ThinkingLevel.LOW)
        )
    }

    private val fallbackConsensusModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = consensusConfig(ThinkingLevel.MINIMAL)
        )
    }

    // Image generation model: gemini-nano-banana-2.1 (Nano Banana 2.1)
    private val mascotImageModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-nano-banana-2.1",
            generationConfig = generationConfig {
                responseModalities = listOf(ResponseModality.IMAGE)
            }
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun analyzeDishPhoto(
        bitmap: Bitmap,
        extraHint: String = ""
    ): AiDishRecognitionResult {
        val scaled = scaleDownIfNeeded(bitmap, maxDim = 1024)
        val promptContent = content {
            image(scaled)
            text(
                buildString {
                    append("You are the Crack or Wack culinary AI scout. Inspect this dish photo carefully. ")
                    append("Identify the specific dish name, cuisine tag, visible ingredients, estimated 5-axis Flavor DNA (umami, heat, acid, sweet, crunch on a 1.0-10.0 scale), ")
                    append("viral food hashtags (pick from or inspired by #TikTokMadeMeEatIt, #WorthTheLine, #Overhyped, #HiddenGem, #UmamiBomb, #CrispyLevel10), ")
                    append("and a punchy one-sentence tasting hint.")
                    if (extraHint.isNotBlank()) {
                        append(" Context from diner: $extraHint")
                    }
                }
            )
        }

        val jsonString = runWithFallback(primaryDishModel, fallbackDishModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(promptContent).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }

        if (jsonString.isBlank()) {
            throw IllegalStateException("Gemini returned an empty dish analysis response.")
        }

        val json = JSONObject(jsonString)
        val ingredientsArr = json.optJSONArray("ingredients")
        val ingredients = buildList {
            if (ingredientsArr != null) {
                for (i in 0 until ingredientsArr.length()) {
                    add(ingredientsArr.optString(i))
                }
            }
        }.filter { it.isNotBlank() }.take(6)

        val tagsArr = json.optJSONArray("suggestedTags")
        val tags = buildList {
            if (tagsArr != null) {
                for (i in 0 until tagsArr.length()) {
                    val raw = tagsArr.optString(i).trim()
                    if (raw.isNotBlank()) add(if (raw.startsWith("#")) raw else "#$raw")
                }
            }
        }.take(4)

        return AiDishRecognitionResult(
            dishName = json.optString("dishName", "Chef's Special Plate"),
            cuisineTag = json.optString("cuisineTag", "Night Market"),
            ingredients = ingredients,
            suggestedFlavorDna = FlavorDna(
                umami = json.optDouble("umami", 7.0).coerceIn(1.0, 10.0),
                heat = json.optDouble("heat", 5.0).coerceIn(1.0, 10.0),
                acid = json.optDouble("acid", 6.0).coerceIn(1.0, 10.0),
                sweet = json.optDouble("sweet", 5.0).coerceIn(1.0, 10.0),
                crunch = json.optDouble("crunch", 6.5).coerceIn(1.0, 10.0)
            ),
            suggestedTags = tags,
            tastingHint = json.optString("tastingHint", "Check the sear and crunch before calling Crack or Wack.")
        )
    }

    suspend fun synthesizeConsensus(
        dish: ViralDish,
        reviews: List<DishReview>,
        viewerFlavorDna: FlavorDna
    ): String {
        val axis = dish.granularModel()
        val dishFlavor = dish.flavorModel()
        val matchPct = viewerFlavorDna.tasteTwinMatchPercent(dishFlavor)
        val pinSnippets = reviews.flatMap { it.parsedPins() }
            .take(8)
            .joinToString("; ") { "${it.label} (${it.verdict})" }
        val reviewSnippets = reviews.take(6).joinToString(" | ") { rev ->
            "${rev.verdict} ${rev.compositeScore}/10: ${rev.notes.take(120)}"
        }

        val prompt = """
            You are the Crack or Wack community consensus engine.
            Dish: ${dish.dishName} at ${dish.restaurantName} (${dish.cuisineTag})
            Community Verdict: ${(dish.crackRatio * 100).toInt()}% CRACK (${dish.crackCount} Crack vs ${dish.wackCount} Wack), Composite ${dish.averageCompositeScore}/10.
            Axis Averages: Taste ${axis.taste}, Freshness ${axis.freshness}, Doneness ${axis.doneness}, Presentation ${axis.presentation}.
            Dish Flavor DNA: Umami ${dishFlavor.umami}, Heat ${dishFlavor.heat}, Acid ${dishFlavor.acid}, Sweet ${dishFlavor.sweet}, Crunch ${dishFlavor.crunch}.
            Viewer Flavor DNA (${matchPct}% Taste Twin match): Umami ${viewerFlavorDna.umami}, Heat ${viewerFlavorDna.heat}, Acid ${viewerFlavorDna.acid}, Sweet ${viewerFlavorDna.sweet}, Crunch ${viewerFlavorDna.crunch}.
            Spatial Bite Pins: ${pinSnippets.ifBlank { "None yet" }}
            Recent Reviews: ${reviewSnippets.ifBlank { "Community starter ratings" }}

            Write a crisp 2-sentence highlight banner formatted as:
            "Why It's Crack: ... Why It's Wack / Your Match ($matchPct%): ..."
            Keep under 360 characters, vivid, punchy, no markdown bullet symbols.
        """.trimIndent()

        val result = runWithFallback(primaryConsensusModel, fallbackConsensusModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) buffer.append(delta)
            }
            buffer.toString().trim()
        }

        if (result.isBlank()) {
            throw IllegalStateException("Gemini returned an empty consensus summary.")
        }
        return result.take(780)
    }

    suspend fun generateFoodMascotAvatar(
        mascotConcept: String,
        flavorDna: FlavorDna
    ): Bitmap {
        val dominantAxis = listOf(
            "umami miso" to flavorDna.umami,
            "fiery chili" to flavorDna.heat,
            "electric yuzu citrus" to flavorDna.acid,
            "glazed honey" to flavorDna.sweet,
            "crispy tempura crunch" to flavorDna.crunch
        ).maxByOrNull { it.second }?.first ?: "electric yuzu"

        val prompt = "Stylized 3D vinyl toy food mascot character portrait of ${mascotConcept.trim().ifBlank { "a cool cyber yuzu ramen bowl" }}, " +
            "inspired by $dominantAxis flavor energy, wearing tiny neon lime sunglasses, dramatic studio rim lighting on deep charred purple #14111D background, " +
            "centered square avatar composition, clean high-contrast illustration, no text"

        val bitmap = withTimeout(IMAGE_GEN_TIMEOUT_MS) {
            val response = mascotImageModel.generateContent(prompt)
            response.candidates.firstOrNull()
                ?.content?.parts
                ?.filterIsInstance<ImagePart>()
                ?.firstOrNull()
                ?.image
        }

        return bitmap ?: throw IllegalStateException("No mascot image was returned by Gemini.")
    }

    private fun scaleDownIfNeeded(bitmap: Bitmap, maxDim: Int): Bitmap {
        val w = bitmap.width
        val h = bitmap.height
        if (w <= maxDim && h <= maxDim) return bitmap
        val ratio = maxDim.toFloat() / maxOf(w, h).toFloat()
        return Bitmap.createScaledBitmap(
            bitmap,
            (w * ratio).toInt().coerceAtLeast(1),
            (h * ratio).toInt().coerceAtLeast(1),
            true
        )
    }
}
