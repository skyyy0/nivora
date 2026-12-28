package com.example.data.remote

import android.content.Context
import com.example.R
import com.example.core.model.AdDto
import com.example.core.model.AdItem
import com.example.core.model.AdPlacement
import com.example.core.model.AdSize
import com.example.core.model.PartnerContentDto
import com.example.core.model.PartnerLockedItem
import com.example.core.model.UserRole
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

/**
 * Repositori Firestore untuk slot iklan Nivora dan vault konten terkunci khusus Partner/Developer.
 * Tidak pernah menyimpan data dummy di jalur produksi.
 */
class AdsAndPartnerRepository(context: Context) {

    private val appContext: Context = context.applicationContext

    private fun dbOrNull(): FirebaseFirestore? = FirebaseAvailability.firestoreOrNull(appContext)
    private fun requireDb(): FirebaseFirestore =
        dbOrNull() ?: throw IllegalStateException("Layanan cloud belum aktif (google-services.json tidak ditemukan).")

    private fun adsCol(db: FirebaseFirestore) = db.collection("ads")
    private fun partnerCol(db: FirebaseFirestore) = db.collection("partner_content")

    fun observeAllAds(): Flow<List<AdItem>> {
        val db = dbOrNull() ?: return flowOf(emptyList())
        return adsCol(db)
            .orderBy("updatedAt", Query.Direction.DESCENDING)
            .limit(30)
            .snapshots()
            .map { snapshot ->
                snapshot.documents.mapNotNull { it.toAdItem() }
            }
    }

    fun observeActiveAds(): Flow<List<AdItem>> {
        val db = dbOrNull() ?: return flowOf(emptyList())
        return adsCol(db)
            .whereEqualTo("enabled", true)
            .limit(20)
            .snapshots()
            .map { snapshot ->
                snapshot.documents.mapNotNull { it.toAdItem() }
                    .sortedByDescending { it.updatedAt }
            }
    }

    fun observePartnerContent(role: UserRole): Flow<List<PartnerLockedItem>> {
        if (role == UserRole.USER) return flowOf(emptyList())
        val db = dbOrNull() ?: return flowOf(emptyList())
        val query = if (role == UserRole.DEVELOPER) {
            partnerCol(db).limit(50)
        } else {
            // Sesuai firestore.rules: Partner hanya boleh membaca tier == PARTNER
            partnerCol(db).whereEqualTo("tier", UserRole.PARTNER.name).limit(50)
        }
        return query.snapshots().map { snapshot ->
            snapshot.documents.mapNotNull { it.toPartnerItem() }
                .sortedByDescending { it.updatedAt }
        }
    }

    suspend fun saveAd(
        existingId: String?,
        title: String,
        description: String,
        targetUrl: String,
        imageUrl: String?,
        requestedSize: AdSize,
        placement: AdPlacement = AdPlacement.HOME,
        enabled: Boolean,
        ownerUid: String,
        role: UserRole
    ): Result<Unit> {
        if (ownerUid.isBlank()) return Result.failure(IllegalStateException("Harus login terlebih dahulu."))
        if (role == UserRole.USER) return Result.failure(SecurityException("Hanya Partner atau Developer yang dapat memasang iklan."))

        val cleanTitle = title.trim()
        val cleanUrl = targetUrl.trim()
        val cleanImage = imageUrl?.trim()?.takeIf { it.isNotBlank() }
        if (cleanTitle.length < 2 || cleanTitle.length > 120) {
            return Result.failure(IllegalArgumentException("Judul iklan harus 2–120 karakter."))
        }
        if (!isHttpUrl(cleanUrl)) {
            return Result.failure(IllegalArgumentException("Tautan situs wajib diawali https:// atau http://."))
        }
        if (cleanImage != null && !isHttpUrl(cleanImage)) {
            return Result.failure(IllegalArgumentException("URL foto iklan wajib diawali https:// atau http://."))
        }

        // Batasan ukuran Partner = SMALL saja (juga ditegakkan oleh firestore.rules)
        val effectiveSize = if (role == UserRole.DEVELOPER) requestedSize else AdSize.SMALL
        val adId = existingId?.takeIf { it.isNotBlank() } ?: "ad_${UUID.randomUUID().toString().replace("-", "").take(14)}"
        val path = "ads/$adId"

        return try {
            val db = requireDb()
            if (existingId.isNullOrBlank()) {
                val payload = buildMap<String, Any> {
                    put("title", cleanTitle)
                    if (description.isNotBlank()) put("description", description.trim().take(300))
                    put("targetUrl", cleanUrl.take(2048))
                    if (cleanImage != null) put("imageUrl", cleanImage.take(2048))
                    put("size", effectiveSize.name)
                    put("placement", placement.name)
                    put("enabled", enabled)
                    put("ownerUid", ownerUid)
                    put("ownerRole", role.name)
                    put("createdAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                adsCol(db).document(adId).set(payload).await()
            } else {
                val updates = buildMap<String, Any> {
                    put("title", cleanTitle)
                    put("description", description.trim().take(300))
                    put("targetUrl", cleanUrl.take(2048))
                    if (cleanImage != null) put("imageUrl", cleanImage.take(2048)) else put("imageUrl", FieldValue.delete())
                    put("size", effectiveSize.name)
                    put("placement", placement.name)
                    put("enabled", enabled)
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                adsCol(db).document(adId).update(updates).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (existingId == null) OperationType.CREATE else OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteAd(adId: String): Result<Unit> {
        val path = "ads/$adId"
        return try {
            val db = requireDb()
            adsCol(db).document(adId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun savePartnerContent(
        title: String,
        body: String,
        category: String,
        linkUrl: String?,
        tier: UserRole,
        authorName: String?
    ): Result<Unit> {
        val cleanTitle = title.trim()
        val cleanBody = body.trim()
        val cleanCategory = category.trim().ifBlank { "Pembaruan" }
        val cleanLink = linkUrl?.trim()?.takeIf { it.isNotBlank() }
        if (cleanTitle.length < 2 || cleanBody.length < 2) {
            return Result.failure(IllegalArgumentException("Judul dan isi wajib diisi."))
        }
        if (cleanLink != null && !isHttpUrl(cleanLink)) {
            return Result.failure(IllegalArgumentException("URL tautan wajib diawali http:// atau https://."))
        }

        val docId = "pc_${UUID.randomUUID().toString().replace("-", "").take(14)}"
        val path = "partner_content/$docId"
        return try {
            val db = requireDb()
            val payload = buildMap<String, Any> {
                put("title", cleanTitle.take(140))
                put("body", cleanBody.take(2000))
                put("category", cleanCategory.take(60))
                if (cleanLink != null) put("linkUrl", cleanLink.take(2048))
                if (!authorName.isNullOrBlank()) put("authorName", authorName.take(100))
                put("tier", if (tier == UserRole.DEVELOPER) UserRole.DEVELOPER.name else UserRole.PARTNER.name)
                put("createdAt", FieldValue.serverTimestamp())
                put("updatedAt", FieldValue.serverTimestamp())
            }
            partnerCol(db).document(docId).set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deletePartnerContent(docId: String): Result<Unit> {
        val path = "partner_content/$docId"
        return try {
            val db = requireDb()
            partnerCol(db).document(docId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    private fun isHttpUrl(url: String): Boolean =
        url.startsWith("https://") || url.startsWith("http://")

    private fun DocumentSnapshot.toAdItem(): AdItem? {
        val dto = toObject(AdDto::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) ?: return null
        if (dto.title.isBlank() || dto.targetUrl.isBlank()) return null
        val created = dto.createdAt?.toDate()?.time ?: System.currentTimeMillis()
        val updated = dto.updatedAt?.toDate()?.time ?: created
        return AdItem(
            id = dto.id,
            title = dto.title,
            description = dto.description.orEmpty(),
            targetUrl = dto.targetUrl,
            imageUrl = dto.imageUrl,
            size = AdSize.entries.firstOrNull { it.name == dto.size } ?: AdSize.SMALL,
            placement = AdPlacement.entries.firstOrNull { it.name == dto.placement } ?: AdPlacement.HOME,
            enabled = dto.enabled,
            ownerUid = dto.ownerUid,
            ownerRole = UserRole.entries.firstOrNull { it.name == dto.ownerRole } ?: UserRole.PARTNER,
            createdAt = created,
            updatedAt = updated
        )
    }

    private fun DocumentSnapshot.toPartnerItem(): PartnerLockedItem? {
        val dto = toObject(PartnerContentDto::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) ?: return null
        if (dto.title.isBlank()) return null
        val created = dto.createdAt?.toDate()?.time ?: System.currentTimeMillis()
        val updated = dto.updatedAt?.toDate()?.time ?: created
        return PartnerLockedItem(
            id = dto.id,
            title = dto.title,
            body = dto.body,
            category = dto.category,
            linkUrl = dto.linkUrl,
            authorName = dto.authorName,
            tier = UserRole.entries.firstOrNull { it.name == dto.tier } ?: UserRole.PARTNER,
            createdAt = created,
            updatedAt = updated
        )
    }
}
