package com.example.data.firestore

import android.util.Log
import com.example.lifecycle.ErrorDomain
import com.example.lifecycle.WesalCrashlytics
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import org.json.JSONArray
import org.json.JSONObject

enum class OperationType(val value: String) {
    CREATE("create"),
    UPDATE("update"),
    DELETE("delete"),
    LIST("list"),
    GET("get"),
    WRITE("write"),
}

fun handleFirestoreError(exception: Throwable, operationType: OperationType, path: String?): String {
    val causes = generateSequence(exception) { it.cause }
    val rootError = causes.firstOrNull { it is FirebaseFirestoreException }
        ?: causes.firstOrNull { it !is CancellationException }
        ?: exception

    val currentUser = Firebase.auth.currentUser
    val providerInfoList = currentUser?.providerData?.map { provider ->
        JSONObject().apply {
            put("providerId", provider.providerId)
            put("email", provider.email)
        }
    } ?: emptyList()

    val authInfoJson = JSONObject().apply {
        put("userId", currentUser?.uid)
        put("email", currentUser?.email)
        put("emailVerified", currentUser?.isEmailVerified)
        put("tenantId", currentUser?.tenantId)
        put("providerInfo", JSONArray(providerInfoList))
    }

    val errorInfoJson = JSONObject().apply {
        put("error", rootError.message ?: rootError.toString())
        put("operationType", operationType.value)
        put("path", path)
        put("authInfo", authInfoJson)
    }

    val jsonString = errorInfoJson.toString()
    Log.e("FirestoreError", "Firestore Error: $jsonString")
    if (rootError !is CancellationException) {
        val sanitizedPath = path?.substringBefore('?')?.take(120) ?: "unknown"
        WesalCrashlytics.reportError(
            domain = ErrorDomain.FIRESTORE,
            stage = "firestore_${operationType.value}",
            throwable = rootError,
            extras = mapOf(
                "firestore_operation" to operationType.value,
                "firestore_path" to sanitizedPath,
            ),
            deduplicate = false,
        )
    }
    return jsonString
}

fun extractRootFirestoreMessage(error: Throwable, fallback: String): String {
    val firestoreError = generateSequence(error) { it.cause }
        .filterIsInstance<FirebaseFirestoreException>()
        .firstOrNull()
    return when (firestoreError?.code) {
        FirebaseFirestoreException.Code.PERMISSION_DENIED -> "ليس لديك صلاحية للوصول إلى هذه البيانات."
        FirebaseFirestoreException.Code.UNAVAILABLE -> "تعذر الاتصال بالخادم حالياً، يرجى المحاولة لاحقاً."
        else -> firestoreError?.localizedMessage ?: error.localizedMessage ?: fallback
    }
}
