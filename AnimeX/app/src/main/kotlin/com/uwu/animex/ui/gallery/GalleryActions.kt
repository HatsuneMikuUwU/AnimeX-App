package com.uwu.animex.ui.gallery

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.OpenableColumns
import androidx.compose.material3.SnackbarHostState
import com.uwu.animex.R
import com.uwu.animex.core.network.NetworkModule
import com.uwu.animex.core.network.runSuspendCatching
import com.uwu.animex.core.network.toUserMessage
import com.uwu.animex.data.api.Api
import com.uwu.animex.data.model.MovieArtwork
import com.uwu.animex.data.user.UserSession
import com.uwu.animex.ui.common.show
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream

internal fun shareArtworkUrl(
    context: Context,
    title: String?,
    imageUrl: String,
) {
    val resolved = Api.absUrl(imageUrl) ?: imageUrl
    val text = if (!title.isNullOrBlank()) "$title\n$resolved" else resolved
    val intent =
        Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
    try {
        context.startActivity(Intent.createChooser(intent, context.getString(R.string.str_share)))
    } catch (_: Throwable) {
    }
}

internal suspend fun saveArtworkToGallery(
    context: Context,
    imageUrl: String,
    prefix: String,
): Boolean =
    withContext(Dispatchers.IO) {
        val resolved = Api.absUrl(imageUrl) ?: return@withContext false
        try {
            val req = Request
                .Builder()
                .url(resolved)
                .get()
                .build()
            val (bytes, contentType) =
                NetworkModule.apiClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@withContext false
                    val bodyBytes = resp.body.bytes()
                    if (bodyBytes.isEmpty()) return@withContext false
                    bodyBytes to (resp.header("Content-Type") ?: "image/jpeg")
                }
            val mime =
                when {
                    contentType.contains("png", ignoreCase = true) -> "image/png"
                    contentType.contains("webp", ignoreCase = true) -> "image/webp"
                    else -> "image/jpeg"
                }
            val ext =
                when (mime) {
                    "image/png" -> "png"
                    "image/webp" -> "webp"
                    else -> "jpg"
                }
            val fileName = "${prefix}_${System.currentTimeMillis()}.$ext"
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values =
                    ContentValues().apply {
                        put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                        put(MediaStore.Images.Media.MIME_TYPE, mime)
                        put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/AnimeX")
                        put(MediaStore.Images.Media.IS_PENDING, 1)
                    }
                val resolver = context.contentResolver
                val uri =
                    resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return@withContext false
                try {
                    val out = resolver.openOutputStream(uri)
                    if (out == null) {
                        val _ = runCatching { resolver.delete(uri, null, null) }
                        return@withContext false
                    }
                    out.use { it.write(bytes) }
                    values.clear()
                    values.put(MediaStore.Images.Media.IS_PENDING, 0)
                    resolver.update(uri, values, null, null)
                    true
                } catch (e: Throwable) {
                    val _ = runCatching { resolver.delete(uri, null, null) }
                    if (e is CancellationException) throw e
                    false
                }
            } else {
                @Suppress("DEPRECATION")
                val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), "AnimeX")
                if (!dir.exists()) dir.mkdirs()
                val outFile = File(dir, fileName)
                FileOutputStream(outFile).use { it.write(bytes) }
                true
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Throwable) {
            false
        }
    }

internal suspend fun readArtworkUploadBytes(
    context: Context,
    uri: Uri,
    fallbackPrefix: String,
): Pair<String, ByteArray>? =
    withContext(Dispatchers.IO) {
        try {
            val resolver = context.contentResolver
            var name: String? = null
            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) name = cursor.getString(idx)
                }
            }
            val bytes = resolver.openInputStream(uri)?.use { it.readBytes() } ?: return@withContext null
            if (bytes.isEmpty()) return@withContext null
            val mime = resolver.getType(uri).orEmpty()
            val ext =
                when {
                    mime.contains("png", ignoreCase = true) -> "png"
                    mime.contains("webp", ignoreCase = true) -> "webp"
                    else -> "jpg"
                }
            val fileName = name?.takeIf { it.isNotBlank() } ?: "${fallbackPrefix}_${System.currentTimeMillis()}.$ext"
            fileName to bytes
        } catch (e: CancellationException) {
            throw e
        } catch (_: Throwable) {
            null
        }
    }

internal fun requireGalleryLogin(
    ctx: Context,
    snackbar: SnackbarHostState,
    scope: CoroutineScope,
    onNeedLogin: () -> Unit,
): Boolean {
    if (UserSession.isLoggedIn()) return true
    snackbar.show(scope, ctx.getString(R.string.gallery_login_required))
    onNeedLogin()
    return false
}

internal fun executeGalleryVote(
    ctx: Context,
    snackbar: SnackbarHostState,
    scope: CoroutineScope,
    onNeedLogin: () -> Unit,
    artwork: MovieArtwork,
    target: String,
    getItems: () -> List<MovieArtwork>,
    setItems: (List<MovieArtwork>) -> Unit,
    getViewerItem: () -> Pair<String, MovieArtwork?>?,
    setViewerItem: (Pair<String, MovieArtwork?>?) -> Unit,
    voteApi: suspend (String, String) -> Any?,
) {
    if (!requireGalleryLogin(ctx, snackbar, scope, onNeedLogin)) return
    val id = artwork.id?.takeIf { it.isNotBlank() } ?: return
    val (updated, nextAction) = artwork.withToggledVote(target)
    val prev = getItems()
    setItems(prev.map { if (it.id == id) updated else it })
    val curViewer = getViewerItem()
    if (curViewer?.second?.id == id) {
        setViewerItem(curViewer.first to updated)
    }
    scope.launch {
        runSuspendCatching { voteApi(id, nextAction) }
            .onFailure { err ->
                setItems(prev)
                val v = getViewerItem()
                if (v?.second?.id == id) {
                    setViewerItem(v.first to artwork)
                }
                snackbar.show(scope, err.toUserMessage())
            }
    }
}

internal fun executeGalleryReport(
    ctx: Context,
    snackbar: SnackbarHostState,
    scope: CoroutineScope,
    onNeedLogin: () -> Unit,
    artworkId: String,
    reportApi: suspend (String) -> Any?,
) {
    if (!requireGalleryLogin(ctx, snackbar, scope, onNeedLogin)) return
    scope.launch {
        runSuspendCatching { reportApi(artworkId) }
            .onSuccess { snackbar.show(scope, ctx.getString(R.string.gallery_reported)) }
            .onFailure { err -> snackbar.show(scope, err.toUserMessage()) }
    }
}

internal fun executeGalleryDelete(
    ctx: Context,
    snackbar: SnackbarHostState,
    scope: CoroutineScope,
    onNeedLogin: () -> Unit,
    artworkId: String,
    onDeleted: () -> Unit,
    deleteApi: suspend (String) -> Any?,
) {
    if (!requireGalleryLogin(ctx, snackbar, scope, onNeedLogin)) return
    scope.launch {
        runSuspendCatching { deleteApi(artworkId) }
            .onSuccess {
                onDeleted()
                snackbar.show(scope, ctx.getString(R.string.gallery_deleted))
            }.onFailure { err ->
                snackbar.show(scope, err.toUserMessage())
            }
    }
}
