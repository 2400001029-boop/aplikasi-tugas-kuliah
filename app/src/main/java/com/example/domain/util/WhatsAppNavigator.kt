package com.example.domain.util

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast

object WhatsAppNavigator {
    const val COUNSELOR_WHATSAPP_BASE_URL = Constants.COUNSELOR_WA_BASE_URL

    fun openCounselorWhatsApp(context: Context, prefillMessage: String? = null) {
        val targetUrl = Constants.getCounselorWhatsAppUrl(prefillMessage)
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(targetUrl)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(
                context,
                "Tidak ditemukan aplikasi browser atau WhatsApp untuk membuka tautan.",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    fun openEmergencyCall(context: Context) {
        val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${Constants.EMERGENCY_HOTLINE_NUMBER}")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(
                context,
                "Tidak ditemukan aplikasi telepon untuk menghubungi ${Constants.EMERGENCY_HOTLINE_NUMBER}.",
                Toast.LENGTH_SHORT
            ).show()
        }
    }
}
