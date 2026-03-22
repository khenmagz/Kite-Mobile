package com.example.kite

data class LessonData(
    var id: String = "",
    var title: String = "",
    var content: String = "",
    var examples: ArrayList<String> = arrayListOf(),
    var order: Int = 0,
    var isActive: Boolean = true
)

sealed class CurriculumItem {
    data class Header(val title: String) : CurriculumItem()

    data class Lesson(
        val lessonData: LessonData,
        val type: String,
        var isCompleted: Boolean,
        var isLocked: Boolean,
        var isExpanded: Boolean = false
    ) : CurriculumItem()
}
