package com.example.data.repository

import com.example.data.remote.OperationType
import com.example.data.remote.handleFirestoreError
import com.example.domain.model.EducationModule
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class EducationRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private fun requireUserId(): String =
        auth.currentUser?.uid ?: throw IllegalStateException("Pengguna harus masuk dengan Google terlebih dahulu.")

    fun observePublishedModules(): Flow<List<EducationModule>> {
        val uid = auth.currentUser?.uid
        val path = "education_modules"
        return db.collection(path)
            .whereEqualTo("published", true)
            .snapshots()
            .map { snap ->
                val remote = snap.toObjects(
                    EducationModule::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                if (remote.isEmpty()) CURATED_MODULES else remote
            }
            .catch { error ->
                if (error !is CancellationException && auth.currentUser?.uid == uid) {
                    handleFirestoreError(error, OperationType.LIST, path)
                }
                throw error
            }
    }

    suspend fun publishModule(
        title: String,
        category: String,
        summary: String,
        content: String,
        mediaType: String,
        mediaUrl: String?,
        mediaName: String?,
        durationMinutes: Long,
        authorName: String
    ): Result<Unit> {
        val docRef = db.collection("education_modules").document()
        return try {
            val uid = requireUserId()
            require(title.trim().length >= 3) { "Judul modul minimal 3 karakter." }
            require(summary.trim().length >= 5) { "Ringkasan modul minimal 5 karakter." }
            require(content.trim().length >= 10) { "Isi materi minimal 10 karakter." }
            val payload = mapOf(
                "title" to title.trim().take(150),
                "category" to category,
                "summary" to summary.trim().take(400),
                "content" to content.trim().take(8000),
                "mediaType" to mediaType,
                "mediaUrl" to mediaUrl?.take(1000),
                "mediaName" to mediaName?.take(200),
                "durationMinutes" to durationMinutes.coerceIn(1L, 180L),
                "authorName" to authorName.trim().ifBlank { "Konselor Rilassati" }.take(100),
                "authorId" to uid,
                "published" to true,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    companion object {
        val CATEGORIES = listOf(
            "Kecemasan",
            "Manajemen Stres",
            "Fokus & Akademik",
            "Regulasi Emosi",
            "Mindfulness"
        )

        val CURATED_MODULES = listOf(
            EducationModule(
                id = "curated_1",
                title = "Teknik Grounding 5-4-3-2-1 Saat Cemas Menjelang Ujian",
                category = "Kecemasan",
                summary = "Latihan sensori cepat untuk menenangkan pikiran yang penuh kekhawatiran sebelum masuk ruang ujian.",
                content = "Saat kecemasan akademik meningkat, sistem saraf berada dalam mode siaga. Teknik Grounding 5-4-3-2-1 membantu mengembalikan fokus ke saat ini:\n\n" +
                    "1. Sebutkan 5 hal yang dapat kamu lihat di sekitarmu.\n" +
                    "2. Sentuh 4 benda dengan tekstur berbeda (meja, kertas, kain jaket, cangkir).\n" +
                    "3. Dengarkan 3 suara lembut di ruangan atau lingkungan kampus.\n" +
                    "4. Kenali 2 aroma di sekitarmu.\n" +
                    "5. Rasakan 1 hal di mulut atau tarik satu napas dalam dengan hembusan panjang.\n\n" +
                    "Lakukan perlahan selama 3 menit sambil menurunkan bahu dan merelakskan rahang.",
                mediaType = "article",
                durationMinutes = 4L,
                authorName = "Salsa Putri",
                published = true
            ),
            EducationModule(
                id = "curated_2",
                title = "Mengatasi Prokrastinasi Skripsi dengan Langkah Mikro",
                category = "Fokus & Akademik",
                summary = "Cara memecah bab skripsi yang terasa menakutkan menjadi target 15 menit yang ramah energi.",
                content = "Prokrastinasi sering muncul bukan karena malas, melainkan karena otak menilai tugas terlalu besar atau takut gagal.\n\n" +
                    "Langkah praktis yang bisa langsung kamu praktikkan:\n" +
                    "• Gunakan fitur Task Breakdown di Rilassati untuk membagi 1 tugas besar menjadi 3-5 langkah kecil berdurasi 10-20 menit.\n" +
                    "• Mulai dengan 'Versi Draf Jelek': izinkan dirimu menulis 2 paragraf tanpa mengedit.\n" +
                    "• Pasangkan Focus Timer 25 menit dengan jeda istirahat 5 menit tanpa media sosial.\n" +
                    "• Rayakan setiap sub-tugas yang selesai untuk membangun momentum dopamin sehat.",
                mediaType = "pdf",
                mediaName = "Worksheet_Anti_Prokrastinasi_Mahasiswa.pdf",
                durationMinutes = 6L,
                authorName = "Salsa Putri",
                published = true
            ),
            EducationModule(
                id = "curated_3",
                title = "Regulasi Emosi: Menamai Perasaan Sebelum Merespons",
                category = "Regulasi Emosi",
                summary = "Mengenal metode 'Name It to Tame It' agar emosi berat tidak berubah menjadi kelelahan emosional.",
                content = "Penelitian neurosains menunjukkan bahwa memberi nama spesifik pada emosi ('aku merasa kecewa dan kewalahan', bukan sekadar 'aku kacau') menurunkan aktivitas amigdala.\n\n" +
                    "Latihan Refleksi Harian:\n" +
                    "1. Berhenti sejenak saat dada terasa sesak atau pikiran berisik.\n" +
                    "2. Catat di Mood Tracker pribadi: emosi apa yang dominan dan apa pemicunya.\n" +
                    "3. Tanyakan pada diri sendiri: 'Apa kebutuhan kecil yang tubuhku minta saat ini? Air minum, tidur, atau bicara dengan seseorang?'\n" +
                    "4. Jika siap, kamu dapat memilih untuk membagikan catatan tersebut ke konselor menjelang sesi.",
                mediaType = "audio",
                mediaName = "Panduan_Napas_Tenang_5Menit.mp3",
                durationMinutes = 5L,
                authorName = "Salsa Putri",
                published = true
            ),
            EducationModule(
                id = "curated_4",
                title = "Batas Sehat Antara Organisasi Kampus, Kuliah, dan Istirahat",
                category = "Manajemen Stres",
                summary = "Menyusun batasan waktu yang realistis tanpa rasa bersalah saat perlu menolak beban berlebih.",
                content = "Mahasiswa aktif sering merasa harus selalu tersedia untuk semua kepanitiaan dan tugas kelompok. Padahal kelelahan kronis menurunkan daya ingat dan stabilitas emosi.\n\n" +
                    "Tiga kalimat batas sehat yang sopan:\n" +
                    "• 'Terima kasih kepercayaannya, minggu ini jadwalku sudah penuh untuk tugas akhir.'\n" +
                    "• 'Aku bisa bantu di bagian X sampai jam 19.00, setelah itu aku perlu istirahat.'\n" +
                    "• 'Aku butuh waktu satu hari untuk meninjau kesanggupanku dulu ya.'",
                mediaType = "article",
                durationMinutes = 5L,
                authorName = "Salsa Putri",
                published = true
            )
        )
    }
}
