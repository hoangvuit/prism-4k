package com.example.data.repository

import com.example.data.model.FavoriteWallpaper
import com.example.data.model.WallpaperItem
import com.example.data.model.sanitizeFavoriteDocId
import com.example.data.model.toFavoriteCreateMap
import com.example.data.model.toFavoriteUpdateMap
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

sealed interface FavoritesUiState {
  data object Loading : FavoritesUiState

  data class Success(val items: List<FavoriteWallpaper>) : FavoritesUiState

  data class Error(val message: String) : FavoritesUiState
}

class FavoritesRepository(
  private val firestore: FirebaseFirestore,
  private val auth: FirebaseAuth = FirebaseAuth.getInstance(),
) {
  private fun favoritesCollection(userId: String) =
    firestore.collection("users").document(userId).collection("favorites")

  private fun requireMatchingUid(userId: String): String {
    val currentUid = auth.currentUser?.uid
    require(!currentUid.isNullOrBlank() && currentUid == userId) {
      "Authentication required to access favorites."
    }
    return currentUid
  }

  fun observeFavorites(userId: String): Flow<FavoritesUiState> {
    val path = "users/$userId/favorites"
    return favoritesCollection(userId)
      .orderBy("createdAt", Query.Direction.DESCENDING)
      .snapshots()
      .map<_, FavoritesUiState> { snapshot ->
        val items =
          snapshot.documents.mapNotNull { doc ->
            doc.toObject(
              FavoriteWallpaper::class.java,
              DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
            )
          }
        FavoritesUiState.Success(items)
      }
      .catch { error ->
        val firestoreError =
          generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (error is CancellationException && firestoreError == null) {
          throw error
        }
        val reported = firestoreError ?: Exception(error)
        handleFirestoreError(reported, OperationType.LIST, path)
        emit(
          FavoritesUiState.Error(
            firestoreError?.localizedMessage
              ?: error.localizedMessage
              ?: "Unable to sync favorites.",
          ),
        )
      }
  }

  suspend fun addFavorite(userId: String, wallpaper: WallpaperItem): Result<Unit> {
    val docId = sanitizeFavoriteDocId(wallpaper.id)
    val path = "users/$userId/favorites/$docId"
    return try {
      requireMatchingUid(userId)
      require(wallpaper.thumbUrl.startsWith("http://") || wallpaper.thumbUrl.startsWith("https://")) {
        "Wallpaper thumbnail URL must be HTTP/HTTPS."
      }
      require(wallpaper.fullUrl.startsWith("http://") || wallpaper.fullUrl.startsWith("https://")) {
        "Wallpaper full URL must be HTTP/HTTPS."
      }
      val docRef = favoritesCollection(userId).document(docId)
      val existing = docRef.get().await()
      if (existing.exists()) {
        docRef.update(wallpaper.toFavoriteUpdateMap()).await()
      } else {
        docRef.set(wallpaper.toFavoriteCreateMap(userId)).await()
      }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, path)
      Result.failure(e)
    }
  }

  suspend fun removeFavorite(userId: String, wallpaperId: String): Result<Unit> {
    val docId = sanitizeFavoriteDocId(wallpaperId)
    val path = "users/$userId/favorites/$docId"
    return try {
      requireMatchingUid(userId)
      favoritesCollection(userId).document(docId).delete().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, path)
      Result.failure(e)
    }
  }
}
