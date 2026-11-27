package com.example.data.repository

import android.util.Log
import com.google.firebase.auth.FirebaseAuth
import org.json.JSONObject

enum class OperationType(val label: String) {
    CREATE("create"),
    UPDATE("update"),
    DELETE("delete"),
    LIST("list"),
    GET("get"),
    WRITE("write")
}

fun handleFirestoreError(
    operationType: OperationType,
    path: String,
    e: Exception
) {
    val user = FirebaseAuth.getInstance().currentUser
    val payload = JSONObject().apply {
        put("error", e.message ?: e.javaClass.simpleName)
        put("operationType", operationType.label)
        put("path", path)
        put(
            "authInfo",
            JSONObject().apply {
                put("userId", user?.uid ?: "null")
                put("email", user?.email ?: "null")
                put("emailVerified", user?.isEmailVerified ?: false)
                put("isAnonymous", user?.isAnonymous ?: false)
                put(
                    "providerInfo",
                    org.json.JSONArray().apply {
                        user?.providerData?.forEach { p ->
                            put(
                                JSONObject().apply {
                                    put("providerId", p.providerId)
                                    put("uid", p.uid)
                                }
                            )
                        }
                    }
                )
            }
        )
    }
    Log.e("FirestoreSecurityError", payload.toString(), e)
}
