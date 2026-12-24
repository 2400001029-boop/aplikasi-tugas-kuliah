package com.example.domain.util

import android.net.Uri

enum class UserRole(val rawValue: String, val label: String) {
    KONSELI("konseli", "Mahasiswa (Konseli)"),
    KONSELOR("konselor", "Konselor");

    companion object {
        fun fromRaw(raw: String?): UserRole =
            entries.firstOrNull { it.rawValue.equals(raw, ignoreCase = true) } ?: KONSELI
    }
}

object Constants {
    const val APP_SUBTITLE = "Online Counseling Prokrastinasi Akademik"

    // Data Statis Konselor Tunggal & Asisten Chatbot
    const val BOT_NAME = "Asisten Konseling Rilassati"
    const val COUNSELOR_NAME = "Salsa Putri"
    const val COUNSELOR_FULL_TITLE = "Konselor Akademik & Kesehatan Mental"
    const val COUNSELOR_SPECIALIZATION =
        "Prokrastinasi Akademik, Manajemen Waktu Kuliah, Kecemasan Skripsi & Regulasi Emosi"
    const val COUNSELOR_WA_NUMBER = "6285199737655"
    const val COUNSELOR_WA_DISPLAY = "085199737655"
    const val COUNSELOR_WA_BASE_URL = "https://wa.me/$COUNSELOR_WA_NUMBER"
    const val COUNSELOR_EMAIL = "2400001029@webmail.uad.ac.id"
    const val COUNSELOR_OFFICE_HOURS = "Senin - Jumat • 09.00 - 17.00 WIB"
    const val COUNSELOR_BIO =
        "Mendampingi mahasiswa mengenali akar penundaan tugas akademik, membangun ritme belajar yang manusiawi, dan menjaga kesejahteraan mental selama masa studi."

    // Emergency Contacts
    const val EMERGENCY_HOTLINE_NUMBER = "119"
    const val EMERGENCY_HOTLINE_LABEL = "Layanan Konseling Darurat SEJIWA (119 ext. 8)"

    fun getCounselorWhatsAppUrl(prefillMessage: String? = null): String {
        return if (prefillMessage.isNullOrBlank()) {
            COUNSELOR_WA_BASE_URL
        } else {
            "$COUNSELOR_WA_BASE_URL?text=${Uri.encode(prefillMessage)}"
        }
    }

    fun isCounselorEmail(email: String?): Boolean {
        return !email.isNullOrBlank() && email.trim().equals(COUNSELOR_EMAIL, ignoreCase = true)
    }
}
