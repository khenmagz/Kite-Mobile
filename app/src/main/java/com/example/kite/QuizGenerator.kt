package com.example.kite

import android.util.Log
import com.google.ai.client.generativeai.GenerativeModel
import com.google.ai.client.generativeai.type.content
import org.json.JSONArray

object QuizGenerator {

    private const val API_KEY = "AIzaSyClyTZjnQkgxTGINxMEFwdys3OAGEuc39c"

    private val generativeModel = GenerativeModel(
        modelName = "gemini-2.5-flash",
        apiKey = API_KEY
    )


    suspend fun generateCheckpointQuiz(lessonContents: List<String>, isFinalQuiz: Boolean): List<QuizQuestion> {
        val combinedLessons = lessonContents.joinToString("\n\n--- NEXT LESSON ---\n\n")

        val questionCount = if (isFinalQuiz) 10 else 5

        // 🔥 We dynamically inject the required question count into the prompt
        val prompt = """
            You are an expert teacher creating a checkpoint quiz for a student. 
            Read the following lesson materials carefully.
            Generate exactly $questionCount multiple-choice questions based ONLY on the provided lesson content.
            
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

            val cleanJson = responseText.removePrefix("```json").removePrefix("```").removeSuffix("```").trim()

            parseQuizJson(cleanJson)
        } catch (e: Exception) {
            Log.e("QuizGenerator", "Failed to generate quiz from Gemini: ${e.message}")
            emptyList()
        }
    }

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