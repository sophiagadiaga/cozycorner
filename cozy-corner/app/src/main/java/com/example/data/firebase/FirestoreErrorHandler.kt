package com.example.data.firebase

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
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

/**
 * Structured Firestore error reporter logging full auth & operation context for debugging
 * security rule rejections without crashing the UI.
 */
fun buildFirestoreErrorJson(
    exception: Throwable,
    operationType: OperationType,
    path: String?,
): String {
    val user = Firebase.auth.currentUser
    val providersArray = JSONArray()
    user?.providerData?.forEach { info ->
        providersArray.put(
            JSONObject().apply {
                put("providerId", info.providerId)
                put("displayName", info.displayName)
                put("email", info.email)
                put("photoUrl", info.photoUrl?.toString())
            },
        )
    }

    val authJson = JSONObject().apply {
        put("userId", user?.uid)
        put("email", user?.email)
        put("emailVerified", user?.isEmailVerified)
        put("isAnonymous", user?.isAnonymous)
        put("tenantId", user?.tenantId)
        put("providerInfo", providersArray)
    }

    return JSONObject().apply {
        put("error", exception.message ?: exception.toString())
        put("operationType", operationType.value)
        put("path", path)
        put("authInfo", authJson)
    }.toString()
}

fun logFirestoreError(
    exception: Throwable,
    operationType: OperationType,
    path: String?,
) {
    val json = buildFirestoreErrorJson(exception, operationType, path)
    Log.e("FirestoreError", json, exception)
}

fun handleFirestoreError(
    exception: Throwable,
    operationType: OperationType,
    path: String?,
): Nothing {
    val json = buildFirestoreErrorJson(exception, operationType, path)
    Log.e("FirestoreError", json, exception)
    throw RuntimeException(json, exception)
}

/**
 * Unwraps nested CancellationExceptions to find a root FirebaseFirestoreException if present.
 */
fun Throwable.findFirestoreException(): FirebaseFirestoreException? =
    generateSequence(this) { it.cause }
        .filterIsInstance<FirebaseFirestoreException>()
        .firstOrNull()
