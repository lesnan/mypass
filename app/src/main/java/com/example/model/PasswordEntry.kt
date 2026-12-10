package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class PasswordCategory(val label: String) {
    SOSIAL("Sosial"),
    PERBANKAN("Perbankan"),
    KERJA("Kerja"),
    BELANJA("Belanja"),
    LAINNYA("Lainnya");

    companion object {
        fun fromLabel(raw: String?): PasswordCategory {
            return entries.firstOrNull { it.label == raw } ?: LAINNYA
        }
    }
}

@Keep
@IgnoreExtraProperties
data class PasswordEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val username: String = "",
    val password: String = "",
    val category: String = PasswordCategory.LAINNYA.label,
    val website: String? = null,
    val notes: String? = null,
    val favorite: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val categoryEnum: PasswordCategory
        get() = PasswordCategory.fromLabel(category)
}
