package com.example.kite // Change to your actual package name

// This is what Gemini will return to us
data class QuizQuestion(
    val question: String,
    val options: List<String>,
    val correctIndex: Int // 0 for A, 1 for B, 2 for C, 3 for D
)