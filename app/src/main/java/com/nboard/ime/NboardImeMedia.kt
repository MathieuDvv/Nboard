package com.nboard.ime

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ImageDecoder
import android.graphics.Paint
import android.graphics.drawable.AnimatedImageDrawable
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import android.view.ViewGroup
import android.webkit.MimeTypeMap
import android.widget.ImageView
import android.widget.TextView
import androidx.core.content.FileProvider
import androidx.core.view.children
import androidx.core.view.inputmethod.EditorInfoCompat
import androidx.core.view.isVisible
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.ByteBuffer

private const val MEDIA_CELL_DP = 84
private const val MEDIA_COLUMN_DP = 120
private const val STICKER_CELL_DP = 62
private const val STICKER_COLUMN_DP = 84
private const val MEDIA_FILE_LIFETIME_MS = 5 * 60_000L

private val STICKER_SOURCES = listOf(MediaKind.ANIMATED_EMOJI, MediaKind.STICKER)

/** Everything behind the GIF and sticker tabs. A null kind means the emoji tab is showing. */
internal class MediaState {
    var kind: MediaKind? = null
    var stickerSource = MediaKind.ANIMATED_EMOJI
    var animatedEmoji: Map<String, String>? = null
    var query = ""
    val items = mutableListOf<MediaItem>()
    var nextPage: Int? = null
    var loading: Job? = null
    var inserting: Job? = null
}

internal fun NboardImeService.resetMedia() {
    media.loading?.cancel()
    media.kind = null
    media.query = ""
    media.items.clear()
    media.nextPage = null
    mediaGrid.adapter?.notifyDataSetChanged()
}

internal fun NboardImeService.setupMediaPanel() {
    Klipy.cacheAnimatedEmoji(File(cacheDir, "animated-emoji"))
    mediaSwitch.children.forEachIndexed { index, tab ->
        tab.setOnClickListener {
            performKeyHaptic(tab)
            showMediaTab(when (index) { 0 -> null; 1 -> MediaKind.GIF; else -> media.stickerSource })
        }
    }
    stickerSources.children.forEachIndexed { index, tab ->
        tab.setOnClickListener {
            performKeyHaptic(tab)
            media.stickerSource = STICKER_SOURCES[index]
            showMediaTab(media.stickerSource)
        }
    }
    mediaGrid.adapter = MediaAdapter(this)
    mediaGrid.itemAnimator = null
    mediaGrid.addOnScrollListener(object : RecyclerView.OnScrollListener() {
        override fun onScrolled(view: RecyclerView, dx: Int, dy: Int) {
            val last = (view.layoutManager as GridLayoutManager).findLastVisibleItemPosition()
            if (dy > 0 && last >= media.items.size - 6) loadMedia(more = true)
        }
    })
}

internal fun NboardImeService.showMediaTab(kind: MediaKind?) {
    if (media.kind == kind) return
    val query = if (kind == null) "" else media.query
    resetMedia()
    media.kind = kind
    media.query = query
    emojiSearchInput.setText(query)
    refreshUi()
    loadMedia()
}

/** Leaves media search and shows its results. An empty search returns to trending. */
internal fun NboardImeService.submitMediaSearch(query: String = emojiSearchInput.text.toString().trim()) {
    isEmojiSearchMode = false
    emojiSearchInput.clearFocus()
    emojiSearchInput.setText(query)
    val changed = query != media.query
    media.query = query
    refreshUi()
    if (changed || media.items.isEmpty()) loadMedia()
}

internal fun NboardImeService.refreshMediaPanel() {
    if (media.kind != null && (privateEditor() || !isEmojiMode)) resetMedia()
    val kind = media.kind
    val browsing = isEmojiMode && !isEmojiSearchMode
    // Both tabs use the network, so private and password fields only get emoji.
    mediaSwitch.isVisible = browsing && !privateEditor()
    mediaSwitch.background = uiDrawable(R.drawable.bg_media_switch)
    selectMediaTab(mediaSwitch, when (kind) { null -> 0; MediaKind.GIF -> 1; else -> 2 })
    stickerSources.isVisible = kind in STICKER_SOURCES
    stickerSources.background = uiDrawable(R.drawable.bg_media_switch)
    selectMediaTab(stickerSources, STICKER_SOURCES.indexOf(kind))
    mediaPanel.isVisible = browsing && kind != null
    mediaStatus.setTextColor(uiColor(R.color.key_text))
    emojiSearchInput.hint = when (kind) {
        null -> "Search emoji"
        MediaKind.ANIMATED_EMOJI -> "Search stickers"
        else -> "Search KLIPY"
    }
}

private fun NboardImeService.selectMediaTab(row: ViewGroup, selected: Int) {
    row.children.forEachIndexed { index, tab ->
        tab.isSelected = index == selected
        tab.background = if (index == selected) uiDrawable(R.drawable.bg_media_tab) else null
        (tab as? ImageView)?.setColorFilter(uiColor(R.color.key_text))
        (tab as? TextView)?.setTextColor(uiColor(R.color.key_text))
        tab.alpha = if (index == selected) 1f else 0.6f
    }
}

internal fun NboardImeService.loadMedia(more: Boolean = false) {
    val kind = media.kind ?: return
    val page = if (more) media.nextPage ?: return else 1
    if (more && media.loading?.isActive == true) return
    media.loading?.cancel()
    if (!more) {
        media.items.clear()
        media.nextPage = null
        val columns = (resources.displayMetrics.widthPixels / dp(if (kind == MediaKind.GIF) MEDIA_COLUMN_DP else STICKER_COLUMN_DP)).coerceAtLeast(3)
        mediaGrid.layoutManager = GridLayoutManager(this, columns)
        mediaGrid.adapter?.notifyDataSetChanged()
    }
    if (kind == MediaKind.ANIMATED_EMOJI) {
        loadAnimatedEmoji()
        return
    }
    val key = Klipy.key(this)
    if (key.isBlank()) {
        showMediaStatus("KLIPY needs a free key.\nTap to add it in Settings.") {
            startActivity(Intent(this, MainActivity::class.java)
                .putExtra(MainActivity.EXTRA_PAGE, "Typing").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP))
        }
        return
    }
    if (!more) showMediaStatus("Loading…")
    val query = media.query
    media.loading = serviceScope.launch {
        try {
            val result = Klipy.load(key, kind, query, page)
            val start = media.items.size
            media.items += result.items
            media.nextPage = if (result.hasNext) page + 1 else null
            mediaGrid.adapter?.notifyItemRangeInserted(start, result.items.size)
            showMediaStatus(if (media.items.isEmpty()) "No ${kind.label} found" else null)
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            // The request address holds the key, so never log the error itself.
            if (!more) showMediaStatus(mediaErrorText(error)) { loadMedia() }
        }
    }
}

private fun NboardImeService.loadAnimatedEmoji() {
    val query = media.query
    showMediaStatus(null)
    media.loading = serviceScope.launch {
        val index = media.animatedEmoji ?: withContext(Dispatchers.IO) {
            assets.open("animated_emoji.tsv").bufferedReader().useLines { stickers ->
                assets.open("emoji.tsv").bufferedReader().useLines { names -> AnimatedEmoji.index(stickers, names) }
            }
        }.also { media.animatedEmoji = it }
        media.items += AnimatedEmoji.find(index, query)
        mediaGrid.adapter?.notifyDataSetChanged()
        if (media.items.isEmpty()) showMediaStatus("No stickers found")
    }
}

internal fun mediaErrorText(error: Exception): String = when ((error as? KlipyException)?.code) {
    null -> "Couldn't reach KLIPY.\nTap to try again."
    429 -> "Too many searches for now.\nTap to try again."
    in 500..599 -> "KLIPY isn't responding.\nTap to try again."
    else -> "KLIPY didn't accept this key.\nCheck it in Settings, Typing."
}

private fun NboardImeService.showMediaStatus(message: String?, action: (() -> Unit)? = null) {
    mediaStatus.text = message
    mediaStatus.isVisible = message != null
    mediaStatus.setOnClickListener(action?.let { run -> android.view.View.OnClickListener { run() } })
    mediaStatus.isClickable = action != null
}

private fun NboardImeService.insertMedia(item: MediaItem, cell: ImageView) {
    val info = currentInputEditorInfo ?: return
    if (media.inserting?.isActive == true) return
    val file = item.fileFor(Klipy.accepts(EditorInfoCompat.getContentMimeTypes(info)))
    if (file == null) {
        toast("This text field doesn't accept ${item.kind.label}")
        return
    }
    cell.alpha = 0.4f
    media.inserting = serviceScope.launch {
        try {
            val uri = withContext(Dispatchers.IO) {
                val copy = File.createTempFile("media-", "." + MimeTypeMap.getSingleton().getExtensionFromMimeType(file.mime),
                    mediaDirectory(System.currentTimeMillis() - MEDIA_FILE_LIFETIME_MS))
                copy.writeBytes(Klipy.image(file, item.kind))
                FileProvider.getUriForFile(this@insertMedia, "$packageName.images", copy)
            }
            val now = currentInputEditorInfo
            // The download can outlive the field it was meant for.
            if (now?.packageName == info.packageName && now?.fieldId == info.fieldId) {
                commitImage(uri, file.mime, item.title.ifBlank { "Image" })
            }
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
            toast("Couldn't download this one. Try again.")
        } finally {
            cell.alpha = 1f
        }
    }
}

/** Android hands images over as files. Each one is only kept long enough for the app to read it. */
internal fun NboardImeService.mediaDirectory(deleteBefore: Long): File {
    val directory = File(cacheDir, "media").apply { mkdirs() }
    directory.listFiles()?.filter { it.lastModified() < deleteBefore }?.forEach { it.delete() }
    return directory
}

private class MediaAdapter(private val ime: NboardImeService) : RecyclerView.Adapter<MediaAdapter.Cell>() {
    class Cell(val image: ImageView) : RecyclerView.ViewHolder(image) {
        var loading: Job? = null
    }

    override fun getItemCount() = ime.media.items.size

    override fun getItemViewType(position: Int) = if (ime.media.items[position].kind == MediaKind.GIF) 0 else 1

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Cell {
        val gap = ime.dp(3)
        val height = ime.dp(if (viewType == 0) MEDIA_CELL_DP else STICKER_CELL_DP)
        return Cell(ImageView(parent.context).apply {
            layoutParams = RecyclerView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, height)
                .apply { setMargins(gap, gap, gap, gap) }
            clipToOutline = true
        })
    }

    override fun onBindViewHolder(cell: Cell, position: Int) {
        val item = ime.media.items[position]
        val sticker = item.kind != MediaKind.GIF
        cell.image.apply {
            background = ime.uiDrawable(R.drawable.bg_key)
            val inset = if (sticker) ime.dp(6) else 0
            setPadding(inset, inset, inset, inset)
            scaleType = if (sticker) ImageView.ScaleType.FIT_CENTER else ImageView.ScaleType.CENTER_CROP
            alpha = 1f
            contentDescription = item.title
            setImageDrawable(null)
            setOnClickListener { ime.insertMedia(item, this) }
        }
        cell.loading?.cancel()
        val file = item.preview(animatedWebp = Build.VERSION.SDK_INT >= 28) ?: return
        cell.loading = ime.serviceScope.launch {
            try {
                val bytes = Klipy.image(file, item.kind)
                val drawable = withContext(Dispatchers.Default) { decode(bytes) }
                cell.image.setImageDrawable(drawable)
                if (Build.VERSION.SDK_INT >= 28) (drawable as? AnimatedImageDrawable)?.start()
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                // Tapping a tile still downloads the full image. Offline, show the phone's own emoji.
                if (item.kind == MediaKind.ANIMATED_EMOJI) cell.image.setImageBitmap(glyph(item.title))
            }
        }
    }

    override fun onViewRecycled(cell: Cell) {
        cell.loading?.cancel()
        cell.image.setImageDrawable(null)
    }

    private fun glyph(emoji: String): Bitmap {
        val size = ime.dp(48)
        return Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888).also {
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = size * 0.8f; textAlign = Paint.Align.CENTER }
            Canvas(it).drawText(emoji, size / 2f, (size - paint.ascent() - paint.descent()) / 2f, paint)
        }
    }

    private fun decode(bytes: ByteArray): Drawable? {
        if (Build.VERSION.SDK_INT < 28) {
            return BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.let { BitmapDrawable(ime.resources, it) }
        }
        return ImageDecoder.decodeDrawable(ImageDecoder.createSource(ByteBuffer.wrap(bytes)))
    }
}
