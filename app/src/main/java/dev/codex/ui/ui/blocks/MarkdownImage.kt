package dev.codex.ui.ui.blocks

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import dev.codex.ui.ui.Tokens
import dev.codex.ui.ui.canvas.ruleBottom
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import android.content.Intent
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.util.concurrent.TimeUnit

private const val MaxImageBytes = 20 * 1024 * 1024
private const val MaxImageDimension = 4096

private object MarkdownImageCache {
    val bitmaps = object : LruCache<String, Bitmap>(
        (Runtime.getRuntime().maxMemory() / 8L).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
    ) {}
}

private val imageHttp = OkHttpClient.Builder()
    .connectTimeout(15, TimeUnit.SECONDS)
    .readTimeout(30, TimeUnit.SECONDS)
    .build()

private suspend fun loadMarkdownBitmap(
    context: android.content.Context,
    source: String,
    cwd: String,
): Result<Bitmap> = withContext(Dispatchers.IO) {
    runCatching {
        val resolved = resolveLocalSource(source, cwd)
        MarkdownImageCache.bitmaps.get(resolved)?.let { return@runCatching it }
        val bytes = when {
            resolved.startsWith("data:image/", ignoreCase = true) -> decodeDataUri(resolved)
            resolved.startsWith("http://", ignoreCase = true) ||
                resolved.startsWith("https://", ignoreCase = true) -> downloadImage(resolved)
            resolved.startsWith("content://", ignoreCase = true) ->
                context.contentResolver.openInputStream(Uri.parse(resolved))?.use(::readLimited)
                    ?: error("无法读取 content URI")
            resolved.startsWith("file://", ignoreCase = true) ->
                File(Uri.parse(resolved).path ?: error("无效 file URI")).inputStream().use(::readLimited)
            else -> File(resolved).inputStream().use(::readLimited)
        } ?: error("图片超过 20 MB")

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) error("不支持的图片格式")
        var sample = 1
        while (
            bounds.outWidth / sample > MaxImageDimension * 2 ||
            bounds.outHeight / sample > MaxImageDimension * 2
        ) {
            sample *= 2
        }
        val opts = BitmapFactory.Options().apply { inSampleSize = sample.coerceAtLeast(1) }
        val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
            ?: error("图片解码失败")
        MarkdownImageCache.bitmaps.put(resolved, bitmap)
        bitmap
    }
}

internal fun resolveLocalSource(source: String, cwd: String): String {
    var cleaned = source.trim().removePrefix("sandbox:")
    if (cleaned.startsWith("file://", ignoreCase = true)) return cleaned
    cleaned = cleaned.removePrefix("file:")
    if (
        cleaned.startsWith("data:", ignoreCase = true) ||
        cleaned.startsWith("http://", ignoreCase = true) ||
        cleaned.startsWith("https://", ignoreCase = true) ||
        cleaned.startsWith("content://", ignoreCase = true)
    ) {
        return cleaned
    }
    val file = File(cleaned)
    return if (file.isAbsolute || cwd.isBlank()) cleaned else File(cwd, cleaned).path
}

private fun decodeDataUri(source: String): ByteArray? {
    val comma = source.indexOf(',')
    if (comma < 0) error("无效 data URI")
    val meta = source.substring(5, comma)
    if (!meta.contains(";base64", ignoreCase = true)) error("仅支持 base64 data URI")
    val data = source.substring(comma + 1)
    if (data.length > (MaxImageBytes * 4L / 3L) + 4) error("图片超过 20 MB")
    return Base64.decode(data, Base64.DEFAULT)
}

private fun downloadImage(source: String): ByteArray? {
    val response = imageHttp.newCall(Request.Builder().url(source).build()).execute()
    response.use {
        if (!it.isSuccessful) error("HTTP ${it.code}")
        val body = it.body ?: error("空响应")
        if (body.contentLength() > MaxImageBytes) error("图片超过 20 MB")
        return body.byteStream().use(::readLimited)
    }
}

private fun readLimited(input: InputStream): ByteArray? {
    val out = ByteArrayOutputStream()
    val buffer = ByteArray(16 * 1024)
    var total = 0
    while (true) {
        val count = input.read(buffer)
        if (count < 0) break
        total += count
        if (total > MaxImageBytes) return null
        out.write(buffer, 0, count)
    }
    return out.toByteArray()
}

@Composable
internal fun MarkdownImage(
    source: String,
    alt: String,
    cwd: String = "",
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var expanded by remember(source) { mutableStateOf(false) }
    val state by produceState<Result<Bitmap>?>(initialValue = null, source, cwd) {
        value = loadMarkdownBitmap(context, source, cwd)
    }

    when (val result = state) {
        null -> Box(
            modifier
                .fillMaxWidth()
                .heightIn(min = 72.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(Tokens.Fog),
            contentAlignment = Alignment.Center,
        ) {
            Text("图片加载中…", color = Tokens.Faint, fontSize = 12.sp)
        }

        else -> result.fold(
            onSuccess = { bitmap ->
                Image(
                    bitmap = bitmap.asImageBitmap(),
                    contentDescription = alt.ifBlank { "图片" },
                    contentScale = ContentScale.Fit,
                    modifier = modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(Tokens.CodeBg)
                        .clickable { expanded = true },
                )
            },
            onFailure = {
                Column(
                    modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(9.dp))
                        .background(Tokens.Fog)
                        .padding(10.dp),
                ) {
                    Text(alt.ifBlank { "图片无法加载" }, color = Tokens.Muted, fontSize = 12.sp)
                    Text(
                        source.take(240).let { if (source.length > 240) "$it…" else it },
                        color = Tokens.Faint,
                        fontSize = 10.sp,
                    )
                }
            },
        )
    }

    val expandedBitmap = state?.getOrNull()
    if (expanded && expandedBitmap != null) {
        Dialog(
            onDismissRequest = { expanded = false },
            properties = DialogProperties(usePlatformDefaultWidth = false),
        ) {
            // .image-viewer{width:100vw;height:100dvh;background:#101010}
            Column(Modifier.fillMaxSize().background(Color(0xFF101010))) {
                // .image-viewer-toolbar{height:48px;gap:10px;padding:0 9px 0 14px;border-bottom:1px solid rgba(255,255,255,.09);background:#181818}
                Row(
                    Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .background(Tokens.Bg)
                        .ruleBottom(Tokens.BorderStrong)
                        .padding(start = 14.dp, end = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    // .image-viewer-heading{min-width:0;flex:1;gap:9px;align-items:baseline}
                    Column(Modifier.weight(1f)) {
                        Text(
                            alt.ifBlank { "图片" },
                            color = Tokens.Text,
                            fontSize = 13.sp,
                            fontWeight = FontWeight(550),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (source.isNotBlank()) {
                            Text(
                                source,
                                color = Tokens.Muted,
                                fontSize = 11.sp,
                                fontFamily = FontFamily.Monospace,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    // .image-viewer-original{height:30px;display:inline-flex;padding:0 9px;radius:7px;color:rgba(255,255,255,.72);font-size:12px}
                    val strings = dev.codex.ui.ui.webui.LocalWebuiStrings.current
                    if (source.startsWith("http://", true) || source.startsWith("https://", true)) {
                        Box(
                            Modifier.height(30.dp).clip(RoundedCornerShape(7.dp)).clickable {
                                runCatching {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(source)))
                                }
                            }.padding(horizontal = 9.dp),
                            contentAlignment = Alignment.CenterVertically,
                        ) {
                            Text(strings.openOriginal, color = Color(0xB3FFFFFF), fontSize = 12.sp)
                        }
                    }
                    // 关闭按钮
                    Box(
                        Modifier.size(32.dp).clip(RoundedCornerShape(8.dp)).clickable { expanded = false },
                        contentAlignment = Alignment.Center,
                    ) {
                        dev.codex.ui.ui.webui.WebuiIcon(dev.codex.ui.ui.webui.Svg.x, Color(0xB3FFFFFF), 16.dp)
                    }
                }
                // .image-viewer-stage{flex:1;place-items:center;overflow:auto;padding:20px;background:#0d0d0d}
                Box(
                    Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .background(Color(0xFF0D0D0D))
                        .padding(20.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Image(
                        bitmap = expandedBitmap.asImageBitmap(),
                        contentDescription = alt.ifBlank { "图片" },
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }
    }
}
