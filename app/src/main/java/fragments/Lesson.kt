package fragments

data class Lesson(
    val id: String,
    val title: String,
    val category: String, // Extracted from the parent collection
    val difficulty: String, // Placeholder for now
    val duration: String, // Placeholder for now
    val views: String // Placeholder for now
)