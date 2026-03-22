package fragments

import com.google.firebase.firestore.IgnoreExtraProperties

@IgnoreExtraProperties
data class Career(
    var id: String? = null,
    val title: String? = null,
    var category: String? = null,
    val description: String? = null,
    val duration: String? = null,
    val imageUrl: String? = null,
    val type: String? = null,

    var totalLessons: Int = 0,
    var enrollmentCount: Int = 0,
    var isActive: Boolean = true

)