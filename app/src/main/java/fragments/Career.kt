package fragments

import com.google.firebase.firestore.IgnoreExtraProperties

@IgnoreExtraProperties
data class Career(
    var id: String? = null,
    var title: String? = null,
    var description: String? = null,
    var duration: String? = null,
    var type: String? = null,
    var category: String? = null,
    // 🔥 ADDED THIS FOR CLOUDINARY
    var imageUrl: String? = null
)