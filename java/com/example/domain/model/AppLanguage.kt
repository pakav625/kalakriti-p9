package com.example.domain.model

/**
 * Supported application display, AI cataloguing, and live voice/translation languages.
 */
enum class AppLanguage(
    val code: String,
    val englishName: String,
    val nativeName: String,
    val bcp47Tag: String
) {
    ENGLISH("en", "English", "English", "en-IN"),
    HINDI("hi", "Hindi", "हिन्दी", "hi-IN"),
    GUJARATI("gu", "Gujarati", "ગુજરાતી", "gu-IN"),
    MARATHI("mr", "Marathi", "मराठी", "mr-IN"),
    TAMIL("ta", "Tamil", "தமிழ்", "ta-IN"),
    TELUGU("te", "Telugu", "తెలుగు", "te-IN"),
    BENGALI("bn", "Bengali", "বাংলা", "bn-IN"),
    KANNADA("kn", "Kannada", "ಕನ್ನಡ", "kn-IN"),
    MALAYALAM("ml", "Malayalam", "മലയാളം", "ml-IN"),
    PUNJABI("pa", "Punjabi", "ਪੰਜਾਬੀ", "pa-IN");

    val displayLabel: String
        get() = if (this == ENGLISH) englishName else "$nativeName ($englishName)"

    companion object {
        fun fromCode(code: String?): AppLanguage =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: ENGLISH
    }
}
