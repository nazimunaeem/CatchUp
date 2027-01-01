package com.example.cloud

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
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

fun handleFirestoreError(
    error: Throwable,
    operationType: OperationType,
    path: String?,
): Nothing {
    if (error is CancellationException) throw error
    val user = Firebase.auth.currentUser
    val providerInfo = JSONArray().apply {
        user?.providerData?.forEach { p ->
            put(
                JSONObject().apply {
                    put("providerId", p.providerId)
                    put("email", p.email)
                },
            )
        }
    }
    val errInfo = JSONObject().apply {
        put("error", error.message ?: error::class.simpleName ?: "Unknown Firestore error")
        put("operationType", operationType.value)
        put("path", path ?: "")
        put(
            "authInfo",
            JSONObject().apply {
                put("userId", user?.uid)
                put("email", user?.email)
                put("emailVerified", user?.isEmailVerified)
                put("providerInfo", providerInfo)
            },
        )
    }
    val message = errInfo.toString()
    Log.e("FirestoreError", message, error)
    throw IllegalStateException(
        error.message?.takeIf { it.isNotBlank() } ?: "Cloud sync failed (${operationType.value})",
        error,
    )
}
