package models

// This represents the main user data we fetch from the "users" collection
data class UserModel(
    val id: String = "",
    val displayName: String = "",
    val email: String = "",
    val educationLevel: String = "",
    val topCareer: String = "",
    val assessmentDate: String = "",
    val photoUrl: String = "",
    val courseProgressData: List<ProgressItem> = emptyList(),
    val careerProgressData: List<ProgressItem> = emptyList(),
    // 🔥 Assessment map
    val assessmentResults: Map<String, Long> = emptyMap(),
    val certificates: List<String> = emptyList()
)

data class ProgressItem(
    val courseName: String,
    val completedCount: Int,
    val isFinished: Boolean
)