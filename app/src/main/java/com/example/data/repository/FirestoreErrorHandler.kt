package com.example.data.repository

import android.util.Log
import com.google.firebase.auth.FirebaseAuth
import org.json.JSONObject

enum class OperationType {
  CREATE,
  UPDATE,
  DELETE,
  GET,
  LIST,
  WRITE,
}

fun handleFirestoreError(
  error: Exception,
  operationType: OperationType,
  path: String?,
) {
  val auth = FirebaseAuth.getInstance()
  val user = auth.currentUser
  val payload =
    JSONObject().apply {
      put("error", error.localizedMessage ?: error.toString())
      put("operationType", operationType.name.lowercase())
      put("path", path ?: JSONObject.NULL)
      put(
        "authInfo",
        JSONObject().apply {
          put("userId", user?.uid ?: JSONObject.NULL)
          put("email", user?.email ?: JSONObject.NULL)
          put("emailVerified", user?.isEmailVerified ?: false)
          put("providerId", user?.providerData?.firstOrNull()?.providerId ?: JSONObject.NULL)
        },
      )
    }
  Log.e("FirestoreError", payload.toString(), error)
}
