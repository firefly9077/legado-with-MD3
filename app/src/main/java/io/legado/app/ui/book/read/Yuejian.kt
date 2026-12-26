package io.legado.app.ui.book.read

import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.lifecycle.lifecycleScope
import coil3.ImageLoader
import coil3.request.allowHardware
import coil3.toBitmap
import io.legado.app.data.entities.Book
import io.legado.app.domain.gateway.CoverSettingsGateway
import io.legado.app.help.coil.isDefaultCoverPath
import io.legado.app.ui.widget.components.image.cover.buildCoverImageRequest
import io.legado.app.utils.toastOnUi
import java.io.ByteArrayOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.koin.core.context.GlobalContext

private tailrec fun Context.readerHost(): ComponentActivity? = when (this) {
    is ComponentActivity -> this
    is ContextWrapper -> baseContext.readerHost()
    else -> null
}

// Repeated jumps within the same session should not fetch or encode the cover again.
private val thumbnails = object : android.util.LruCache<String, ByteArray>(1024 * 1024) {
    override fun sizeOf(key: String, value: ByteArray): Int = value.size
}

// A small JPEG avoids sharing file paths, source credentials or temporary cover URLs.
private suspend fun thumbnail(context: Context, book: Book): ByteArray? = withContext(Dispatchers.IO) {
    val path = book.getDisplayCover()
    if (isDefaultCoverPath(path)) return@withContext null
    val key = book.bookUrl + "\n" + path
    thumbnails.get(key)?.let { return@withContext it }
    val koin = GlobalContext.get()
    val request = buildCoverImageRequest(
        context, path, book.origin, koin.get<CoverSettingsGateway>().currentSettings.loadOnlyOnWifi,
        crossfade = false, bookUrl = book.bookUrl, preferCache = true,
    ) {
        size(360, 540)
        allowHardware(false)
    }
    val bitmap = koin.get<ImageLoader>().execute(request).image?.toBitmap() ?: return@withContext null
    val out = ByteArrayOutputStream()
    if (bitmap.compress(Bitmap.CompressFormat.JPEG, 85, out) && out.size() <= 192 * 1024)
        out.toByteArray().also { thumbnails.put(key, it) } else null
}

@Suppress("DEPRECATION")
internal fun openYuejian(context: Context, book: Book?) {
    val host = context.readerHost()
    if (host == null || book == null || book.name.isBlank()) {
        context.toastOnUi("请等待书籍加载完成")
        return
    }
    host.lifecycleScope.launch {
        val intent = Intent("app.novelnotes.OPEN_BOOK")
            .setClassName("app.novelnotes", "app.novelnotes.ReaderEntryActivity")
            .putExtra("title", book.name.trim())
            .putExtra("author", book.author.trim())
        val cover = try {
            withTimeoutOrNull(1800) { thumbnail(host, book) }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
        if (cover != null) intent.putExtra("cover", cover)
        if (!host.isFinishing && !host.isDestroyed) {
            runCatching {
                // Launch for result so the receiver can verify the calling package.
                host.startActivityForResult(intent, 19231)
            }.onFailure { host.toastOnUi("请安装或升级阅笺至 0.21.0 及以上版本") }
        }
    }
}
