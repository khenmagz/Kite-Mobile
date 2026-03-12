package com.example.kite

import fragments.Career

object AppCache {
    // Only cache the heavy stuff: Categories and Course Lists
    var cachedCategoryData: MutableMap<String, Map<String, Any>> = mutableMapOf()
    val cachedCareersList = mutableListOf<Career>()
    var isCoursesLoaded = false

    fun clearAll() {
        cachedCategoryData.clear()
        cachedCareersList.clear()
        isCoursesLoaded = false
    }
}