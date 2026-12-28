package com.example.data.remote

import android.content.Context
import com.example.R
import com.example.core.model.AppSettings
import com.example.core.model.BlockCategory
import com.example.core.model.BlockRule
import com.example.core.model.BlockRuleDto
import com.example.core.model.BookmarkDto
import com.example.core.model.BookmarkItem
import com.example.core.model.FolderDto
import com.example.core.model.FolderItem
import com.example.core.model.HistoryDto
import com.example.core.model.HistoryItem
import com.example.core.model.SyncState
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

/**
 * Adapter sinkronisasi Firestore per pengguna.
 * Memakai named database dari R.string.firestore_database_id.
 * Aman bila FirebaseApp belum diinisialisasi (mis. APK build tanpa google-services.json).
 * Cookie TIDAK PERNAH dikirim ke Firestore.
 */
class FirestoreSyncRepository(
    private val dbProvider: () -> FirebaseFirestore?,
    private val authProvider: () -> FirebaseAuth? = { FirebaseAvailability.authOrNull() }
) {

    constructor(db: FirebaseFirestore) : this(dbProvider = { db })

    constructor(context: Context) : this(
        dbProvider = { FirebaseAvailability.firestoreOrNull(context.applicationContext) },
        authProvider = { FirebaseAvailability.authOrNull(context.applicationContext) }
    )

    private fun requireDb(): FirebaseFirestore =
        dbProvider() ?: throw IllegalStateException("Sinkronisasi cloud belum aktif (google-services.json tidak ditemukan).")

    private fun requireUserId(): String =
        authProvider()?.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("Pengguna harus masuk dengan Google sebelum sinkronisasi.")

    private fun sanitizeDocId(raw: String): String =
        raw.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(128).ifBlank { "doc_${System.currentTimeMillis()}" }

    fun observeBookmarks(uid: String): Flow<List<BookmarkItem>> = flow {
        val db = dbProvider() ?: return@flow
        val auth = authProvider() ?: return@flow
        if (uid.isBlank() || auth.currentUser?.uid != uid) return@flow
        val path = "users/$uid/bookmarks"
        emitAll(
            db.collection("users").document(uid).collection("bookmarks")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(BookmarkDto::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .map { dto ->
                            BookmarkItem(
                                id = dto.id,
                                url = dto.url,
                                title = dto.title,
                                folderId = dto.folderId,
                                createdAt = dto.createdAt?.toDate()?.time ?: System.currentTimeMillis(),
                                updatedAt = dto.updatedAt?.toDate()?.time ?: System.currentTimeMillis(),
                                deletedAt = dto.deletedAt,
                                syncState = SyncState.SYNCED
                            )
                        }
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsErr ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeHistory(uid: String): Flow<List<HistoryItem>> = flow {
        val db = dbProvider() ?: return@flow
        val auth = authProvider() ?: return@flow
        if (uid.isBlank() || auth.currentUser?.uid != uid) return@flow
        val path = "users/$uid/history"
        emitAll(
            db.collection("users").document(uid).collection("history")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(HistoryDto::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .map { dto ->
                            HistoryItem(
                                id = dto.id,
                                url = dto.url,
                                title = dto.title,
                                visitCount = dto.visitCount.toInt().coerceAtLeast(1),
                                visitedAt = dto.visitedAt,
                                updatedAt = dto.updatedAt?.toDate()?.time ?: dto.visitedAt,
                                deletedAt = dto.deletedAt,
                                syncState = SyncState.SYNCED
                            )
                        }
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsErr ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeFolders(uid: String): Flow<List<FolderItem>> = flow {
        val db = dbProvider() ?: return@flow
        val auth = authProvider() ?: return@flow
        if (uid.isBlank() || auth.currentUser?.uid != uid) return@flow
        val path = "users/$uid/folders"
        emitAll(
            db.collection("users").document(uid).collection("folders")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(FolderDto::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .map { dto ->
                            FolderItem(
                                id = dto.id,
                                name = dto.name,
                                parentId = dto.parentId,
                                createdAt = dto.createdAt?.toDate()?.time ?: System.currentTimeMillis(),
                                updatedAt = dto.updatedAt?.toDate()?.time ?: System.currentTimeMillis(),
                                deletedAt = dto.deletedAt,
                                syncState = SyncState.SYNCED
                            )
                        }
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsErr ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeBlockRules(uid: String): Flow<List<BlockRule>> = flow {
        val db = dbProvider() ?: return@flow
        val auth = authProvider() ?: return@flow
        if (uid.isBlank() || auth.currentUser?.uid != uid) return@flow
        val path = "users/$uid/blocklist"
        emitAll(
            db.collection("users").document(uid).collection("blocklist")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(BlockRuleDto::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .map { dto ->
                            val category = BlockCategory.entries.firstOrNull { it.name == dto.category }
                                ?: BlockCategory.PELACAK
                            BlockRule(
                                id = dto.id,
                                pattern = dto.pattern,
                                category = category,
                                enabled = dto.enabled,
                                isBuiltIn = false,
                                updatedAt = dto.updatedAt?.toDate()?.time ?: System.currentTimeMillis(),
                                deletedAt = dto.deletedAt
                            )
                        }
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsErr ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun pushSettings(settings: AppSettings, displayName: String?): Result<Unit> {
        var path = "users/${authProvider()?.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val db = requireDb()
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid)
            path = docRef.path
            val existing = docRef.get().await()
            val allowedScale = if (settings.fontScale in listOf(85, 100, 115, 130)) settings.fontScale else 100
            val engineId = settings.defaultEngineId.take(64).ifBlank { "google" }
            if (existing.exists()) {
                val updatePayload = buildMap<String, Any> {
                    if (!displayName.isNullOrBlank()) put("displayName", displayName.take(100))
                    put("themeMode", settings.themeMode.name)
                    put("fontScale", allowedScale)
                    put("desktopMode", settings.desktopMode)
                    put("defaultEngineId", engineId)
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                docRef.update(updatePayload).await()
            } else {
                val createPayload = buildMap<String, Any> {
                    if (!displayName.isNullOrBlank()) put("displayName", displayName.take(100))
                    put("themeMode", settings.themeMode.name)
                    put("fontScale", allowedScale)
                    put("desktopMode", settings.desktopMode)
                    put("defaultEngineId", engineId)
                    put("createdAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                docRef.set(createPayload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun upsertBookmark(item: BookmarkItem): Result<Unit> {
        var path = "users/${authProvider()?.currentUser?.uid ?: "unauthenticated"}/bookmarks"
        return try {
            val db = requireDb()
            val uid = requireUserId()
            val docId = sanitizeDocId(item.id)
            val docRef = db.collection("users").document(uid).collection("bookmarks").document(docId)
            path = docRef.path
            val existing = docRef.get().await()
            if (existing.exists()) {
                val payload = buildMap<String, Any> {
                    put("url", item.url.take(2048))
                    put("title", item.title.take(300))
                    item.folderId?.take(128)?.let { put("folderId", it) }
                    item.deletedAt?.let { put("deletedAt", it) }
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                docRef.update(payload).await()
            } else {
                val payload = buildMap<String, Any> {
                    put("url", item.url.take(2048))
                    put("title", item.title.take(300))
                    item.folderId?.take(128)?.let { put("folderId", it) }
                    item.deletedAt?.let { put("deletedAt", it) }
                    put("createdAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun upsertFolder(item: FolderItem): Result<Unit> {
        var path = "users/${authProvider()?.currentUser?.uid ?: "unauthenticated"}/folders"
        return try {
            val db = requireDb()
            val uid = requireUserId()
            val docId = sanitizeDocId(item.id)
            val docRef = db.collection("users").document(uid).collection("folders").document(docId)
            path = docRef.path
            val existing = docRef.get().await()
            if (existing.exists()) {
                val payload = buildMap<String, Any> {
                    put("name", item.name.take(100))
                    item.parentId?.take(128)?.let { put("parentId", it) }
                    item.deletedAt?.let { put("deletedAt", it) }
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                docRef.update(payload).await()
            } else {
                val payload = buildMap<String, Any> {
                    put("name", item.name.take(100))
                    item.parentId?.take(128)?.let { put("parentId", it) }
                    item.deletedAt?.let { put("deletedAt", it) }
                    put("createdAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun upsertHistory(item: HistoryItem): Result<Unit> {
        var path = "users/${authProvider()?.currentUser?.uid ?: "unauthenticated"}/history"
        return try {
            val db = requireDb()
            val uid = requireUserId()
            val docId = sanitizeDocId(item.id)
            val docRef = db.collection("users").document(uid).collection("history").document(docId)
            path = docRef.path
            val existing = docRef.get().await()
            if (existing.exists()) {
                val payload = buildMap<String, Any> {
                    put("url", item.url.take(2048))
                    put("title", item.title.take(300))
                    put("visitCount", item.visitCount.coerceIn(1, 1_000_000))
                    put("visitedAt", item.visitedAt.coerceAtLeast(0L))
                    item.deletedAt?.let { put("deletedAt", it) }
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                docRef.update(payload).await()
            } else {
                val payload = buildMap<String, Any> {
                    put("url", item.url.take(2048))
                    put("title", item.title.take(300))
                    put("visitCount", item.visitCount.coerceIn(1, 1_000_000))
                    put("visitedAt", item.visitedAt.coerceAtLeast(0L))
                    item.deletedAt?.let { put("deletedAt", it) }
                    put("createdAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun upsertBlockRule(rule: BlockRule): Result<Unit> {
        var path = "users/${authProvider()?.currentUser?.uid ?: "unauthenticated"}/blocklist"
        return try {
            val db = requireDb()
            val uid = requireUserId()
            val docId = sanitizeDocId(rule.id)
            val docRef = db.collection("users").document(uid).collection("blocklist").document(docId)
            path = docRef.path
            val existing = docRef.get().await()
            if (existing.exists()) {
                val payload = buildMap<String, Any> {
                    put("pattern", rule.pattern.take(256))
                    put("category", rule.category.name)
                    put("enabled", rule.enabled)
                    rule.deletedAt?.let { put("deletedAt", it) }
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                docRef.update(payload).await()
            } else {
                val payload = buildMap<String, Any> {
                    put("pattern", rule.pattern.take(256))
                    put("category", rule.category.name)
                    put("enabled", rule.enabled)
                    rule.deletedAt?.let { put("deletedAt", it) }
                    put("createdAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }
}
