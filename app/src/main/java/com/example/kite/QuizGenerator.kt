package com.example.kite // Change to your actual package name

import android.util.Log
import com.google.ai.client.generativeai.GenerativeModel
import com.google.ai.client.generativeai.type.content
import org.json.JSONArray

object QuizGenerator {

    // ⚠️ Replace with your actual API key for now, but be careful not to upload it to GitHub!
    private const val API_KEY = "AIzaSyClyTZjnQkgxTGINxMEFwdys3OAGEuc39c"

    // We use gemini-1.5-flash because it is lightning fast for text generation
    private val generativeModel = GenerativeModel(
        modelName = "gemini-2.5-flash",
        apiKey = API_KEY
    )

    /**
     * Pass in the text content of Lessons 1 to 5, and it returns a list of QuizQuestions!
     */
    suspend fun generateCheckpointQuiz(lessonContents: List<String>): List<QuizQuestion> {
        // Combine all the lesson text into one big string for Gemini to read
        val combinedLessons = lessonContents.joinToString("\n\n--- NEXT LESSON ---\n\n")

        // The Prompt: We explicitly tell it to act like a teacher and output ONLY JSON.
        val prompt = """
            You are an expert teacher creating a checkpoint quiz for a student. 
            Read the following lesson materials carefully.
            Generate exactly 3 multiple-choice questions based ONLY on the provided lesson content.
            
            You MUST return your response as a raw JSON array. Do not include markdown formatting like ```json.
            Each object in the array must have exactly these keys:
            - "question": The question text.
            - "options": An array of exactly 4 string options.
            - "correctIndex": The integer index (0 to 3) of the correct option.
            
            Lesson Material:
            $combinedLessons
        """.trimIndent()

        return try {
            val response = generativeModel.generateContent(content { text(prompt) })
            val responseText = response.text?.trim() ?: "[]"

            // Sometimes AI adds markdown tags even when told not to, so we clean it up just in case
            val cleanJson = responseText.removePrefix("```json").removePrefix("```").removeSuffix("```").trim()

            parseQuizJson(cleanJson)
        } catch (e: Exception) {
            Log.e("QuizGenerator", "Failed to generate quiz from Gemini: ${e.message}")
            emptyList() // Return empty if something breaks
        }
    }

    // This turns the AI's JSON text into our Kotlin Data Classes
    private fun parseQuizJson(jsonString: String): List<QuizQuestion> {
        val quizList = mutableListOf<QuizQuestion>()
        try {
            val jsonArray = JSONArray(jsonString)
            for (i in 0 until jsonArray.length()) {
                val jsonObject = jsonArray.getJSONObject(i)

                val question = jsonObject.getString("question")
                val correctIndex = jsonObject.getInt("correctIndex")

                val optionsArray = jsonObject.getJSONArray("options")
                val optionsList = mutableListOf<String>()
                for (j in 0 until optionsArray.length()) {
                    optionsList.add(optionsArray.getString(j))
                }

                quizList.add(QuizQuestion(question, optionsList, correctIndex))
            }
        } catch (e: Exception) {
            Log.e("QuizGenerator", "Failed to parse JSON: ${e.message}\nRaw JSON was: $jsonString")
        }
        return quizList
    }
}