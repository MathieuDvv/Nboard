package com.nboard.ime

import android.content.ClipDescription
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.ColorDrawable
import android.net.Uri
import android.os.Build
import android.util.Log
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.InputConnection
import androidx.core.view.inputmethod.InputConnectionCompat
import androidx.core.view.inputmethod.InputContentInfoCompat
import android.widget.Button
import android.widget.LinearLayout
import android.widget.PopupWindow
import androidx.appcompat.widget.AppCompatButton
import androidx.appcompat.widget.AppCompatImageButton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File
import androidx.core.content.FileProvider
import kotlinx.coroutines.launch

internal fun NboardImeService.renderRecentClipboardRow() {
    if (!isRecentClipboardChipInitialized()) {
        return
    }
    val text = latestClipboardText.orEmpty().replace('\n', ' ')
    val imageUri = latestClipboardImageUri
    if (text.isBlank() && imageUri == null) {
        return
    }

    val isImage = imageUri != null && text.isBlank()
    val display = if (isImage) {
        "Image copied"
    } else if (text.length > RECENT_CLIPBOARD_PREVIEW_CHAR_LIMIT) {
        "${text.take(RECENT_CLIPBOARD_PREVIEW_CHAR_LIMIT - 1)}…"
    } else {
        text
    }
    recentClipboardChip.text = display
    recentClipboardChip.contentDescription = if (isImage) {
        "Paste recent clipboard image"
    } else {
        "Paste recent clipboard text"
    }

    val chipDrawable = if (isImage) {
        latestClipboardImagePreview?.let { bitmap ->
            BitmapDrawable(resources, bitmap)
        } ?: uiDrawable(R.drawable.ic_clipboard_lucide)?.mutate()?.apply {
            setTint(uiColor(R.color.key_text))
        }
    } else {
        uiDrawable(R.drawable.ic_clipboard_lucide)?.mutate()?.apply {
            setTint(uiColor(R.color.key_text))
        }
    }
    recentClipboardChip.setCompoundDrawablesRelativeWithIntrinsicBounds(chipDrawable, null, null, null)
    recentClipboardChip.compoundDrawablePadding = dp(6)
    recentClipboardChip.minWidth = 0
    recentClipboardChip.minimumWidth = 0
    (recentClipboardChip.layoutParams as? LinearLayout.LayoutParams)?.width = ViewGroup.LayoutParams.WRAP_CONTENT
    if (isKeyboardRootInitialized() && keyboardRoot.width > 0) {
        recentClipboardChip.maxWidth = keyboardRoot.width - dp(58)
    } else {
        recentClipboardChip.maxWidth = dp(280)
    }
}


internal fun NboardImeService.shouldShowRecentClipboardRow(): Boolean {
    if (privateEditor() || showingAutofill() || isAiMode || isClipboardOpen || isEmojiMode) {
        return false
    }
    val hasText = latestClipboardText.orEmpty().isNotBlank()
    val hasImage = latestClipboardImageUri != null
    if ((!hasText && !hasImage) || latestClipboardDismissed) {
        return false
    }
    return (System.currentTimeMillis() - latestClipboardAtMs) <= RECENT_CLIPBOARD_WINDOW_MS
}


internal fun NboardImeService.renderClipboardItems() {
    if (!isClipboardItemsContainerInitialized()) {
        return
    }

    clipboardItemsContainer.removeAllViews()
    val items = clipboardHistoryStore.getItems()

    if (!isAiMode) {
        for ((uri, preview) in imageHistory) {
            val row = buildClipboardRow()
            val paste = AppCompatButton(clipboardItemsContainer.context).apply {
                text = "Paste image"
                setAllCaps(false)
                background = uiDrawable(R.drawable.bg_chip)
                setTextColor(uiColor(R.color.key_text))
                setCompoundDrawablesRelativeWithIntrinsicBounds(BitmapDrawable(resources, preview), null, null, null)
                layoutParams = LinearLayout.LayoutParams(0, dp(48), 1f)
                setOnClickListener {
                    if (commitRecentClipboardImage(uri, contentResolver.getType(uri))) {
                        isClipboardOpen = false
                        latestClipboardDismissed = true
                        refreshUi()
                    }
                }
            }
            row.addView(paste)
            row.addView(AppCompatImageButton(clipboardItemsContainer.context).apply {
                contentDescription = "Remove image"
                setIcon(this, R.drawable.ic_trash_lucide, R.color.key_text)
                background = uiDrawable(R.drawable.bg_chip)
                setOnClickListener {
                    imageHistory.removeAll { it.first == uri }
                    contentResolver.delete(uri, null, null)
                    if (latestClipboardImageUri == uri) {
                        latestClipboardImageUri = null
                        latestClipboardImagePreview = null
                    }
                    renderClipboardItems()
                    refreshUi()
                }
            }, dp(48), dp(48))
            clipboardItemsContainer.addView(row)
        }
    }
    if (items.isEmpty() && clipboardItemsContainer.childCount == 0) {
        val row = buildClipboardRow()
        row.addView(buildClipboardButton("Clipboard is empty", pinned = false, enabled = false) {
            // no-op
        })
        row.addView(buildClipboardSpacer())
        clipboardItemsContainer.addView(row)
        return
    }

    val gridItems = items
    val rows = gridItems.chunked(2)
    rows.forEachIndexed { rowIndex, rowItems ->
        val row = buildClipboardRow()
        rowItems.forEach { item ->
            val text = item.text
            val button = buildClipboardButton(text, pinned = item.pinned, enabled = true) {
                if (isAiMode) {
                    appendPromptText(text)
                } else {
                    currentInputConnection?.commitText(text, 1)
                }
                isClipboardOpen = false
                refreshUi()
            }
            row.addView(button)
        }
        if (rowItems.size == 1) {
            row.addView(buildClipboardSpacer())
        }
        if (rowIndex < rows.lastIndex) {
            (row.layoutParams as? LinearLayout.LayoutParams)?.bottomMargin = dp(8)
        }
        clipboardItemsContainer.addView(row)
    }
}

internal fun NboardImeService.buildClipboardRow(): LinearLayout {
    return LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        )
    }
}

internal fun NboardImeService.buildClipboardSpacer(): View {
    return View(this).apply {
        layoutParams = LinearLayout.LayoutParams(0, dp(52), 1f).also {
            it.marginStart = dp(5)
        }
    }
}

internal fun NboardImeService.buildClipboardButton(
    text: String,
    pinned: Boolean,
    enabled: Boolean,
    onClick: () -> Unit
): Button {
    return AppCompatButton(this).apply {
        this.text = if (pinned) "• $text" else text
        setAllCaps(false)
        applyInterTypeface(this)
        isEnabled = enabled
        maxLines = 2
        ellipsize = android.text.TextUtils.TruncateAt.END
        textSize = 13f
        setPadding(dp(12), dp(4), dp(12), dp(4))
        background = uiDrawable(R.drawable.bg_chip)
        setTextColor(uiColor(R.color.key_text))
        gravity = Gravity.START or Gravity.CENTER_VERTICAL
        flattenView(this)
        configureKeyTouch(
            view = this,
            repeatOnHold = false,
            longPressAction = { anchor, rawX, rawY ->
                showClipboardItemActionsPopup(anchor, text, pinned, rawX, rawY)
            },
            tapOnDown = false,
            onTap = onClick
        )
        layoutParams = LinearLayout.LayoutParams(0, dp(52), 1f).also {
            it.marginEnd = dp(5)
        }
    }
}

internal fun NboardImeService.showClipboardItemActionsPopup(
    anchor: View,
    text: String,
    pinned: Boolean,
    touchRawX: Float,
    touchRawY: Float
) {
    dismissActivePopup()

    val row = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        background = uiDrawable(R.drawable.bg_variant_popup)
        setPadding(dp(8), dp(8), dp(8), dp(8))
    }

    val optionViews = mutableListOf<View>()
    val optionActions = mutableListOf<(() -> Unit)?>()
    val optionEnabled = mutableListOf<Boolean>()

    fun addAction(iconRes: Int, selected: Boolean = false, enabled: Boolean = true, onAction: () -> Unit) {
        val action = AppCompatImageButton(this).apply {
            background = uiDrawable(
                if (selected) R.drawable.bg_popup_option_selected else R.drawable.bg_popup_option
            )
            setIcon(this, iconRes, R.color.key_text)
            isEnabled = enabled
            alpha = if (enabled) 1f else 0.42f
            flattenView(this)
            layoutParams = LinearLayout.LayoutParams(
                dp(40),
                dp(40)
            ).also {
                it.marginEnd = dp(4)
            }
        }
        optionViews.add(action)
        optionActions.add {
            try {
                onAction()
                renderClipboardItems()
                refreshUi()
            } catch (error: Exception) {
                Log.e(TAG, "Clipboard action failed", error)
            }
        }
        optionEnabled.add(enabled)
        row.addView(action)
    }

    val aiEnabled = isAiAllowedInCurrentContext()
    addAction(R.drawable.ic_ai_custom, enabled = aiEnabled) {
        if (!aiEnabled) {
            return@addAction
        }
        isEmojiMode = false
        isClipboardOpen = false
        isAiMode = true
        refreshUi()
        aiPromptInput.setText(text)
        aiPromptInput.setSelection(aiPromptInput.text?.length ?: 0)
        aiPromptInput.requestFocus()
        inlineInputTarget = InlineInputTarget.AI_PROMPT
    }
    addAction(R.drawable.ic_pin_lucide, selected = pinned) {
        clipboardHistoryStore.setPinned(text, !pinned)
    }
    addAction(R.drawable.ic_trash_lucide) {
        clipboardHistoryStore.removeItem(text)
    }

    val popup = PopupWindow(
        row,
        ViewGroup.LayoutParams.WRAP_CONTENT,
        ViewGroup.LayoutParams.WRAP_CONTENT,
        false
    ).apply {
        isOutsideTouchable = false
        isTouchable = false
        isClippingEnabled = false
        setBackgroundDrawable(ColorDrawable(0x00000000))
        elevation = dp(6).toFloat()
        setOnDismissListener {
            if (activePopupWindow === this) {
                activePopupWindow = null
                activeSwipePopupSession = null
            }
        }
    }

    activePopupWindow = popup
    showPopupNearTouch(anchor, popup, row, touchRawX, touchRawY)
    activeSwipePopupSession = SwipePopupSession(
        optionViews = optionViews,
        optionActions = optionActions,
        optionEnabled = optionEnabled,
        selectedIndex = 0
    )
    highlightSwipePopupSelection(0)
}

internal fun NboardImeService.commitRecentClipboardImage(uri: Uri, mimeType: String?): Boolean {
    return commitImage(uri, mimeType, "Nboard clipboard image")
}

internal fun NboardImeService.commitImage(uri: Uri, mimeType: String?, title: String): Boolean {
    val inputConnection = currentInputConnection ?: return false
    val info = currentInputEditorInfo ?: return false
    val accepted = androidx.core.view.inputmethod.EditorInfoCompat.getContentMimeTypes(info)
    if (mimeType == null || accepted.none { ClipDescription.compareMimeTypes(mimeType, it) }) {
        toast("Image paste isn't supported in this field")
        return false
    }

    return try {
        val description = ClipDescription(title, arrayOf(mimeType))
        val contentInfo = InputContentInfoCompat(uri, description, null)
        val committed = InputConnectionCompat.commitContent(
            inputConnection,
            info,
            contentInfo,
            InputConnection.INPUT_CONTENT_GRANT_READ_URI_PERMISSION,
            null
        )
        if (!committed) {
            toast("Image paste isn't supported in this field")
        }
        committed
    } catch (_: Throwable) {
        toast("Unable to paste this image")
        false
    }
}

internal fun NboardImeService.resolveClipboardImageMimeType(
    description: ClipDescription?,
    uri: Uri?
): String? {
    if (uri?.scheme != "content") return null
    if (description != null) {
        for (index in 0 until description.mimeTypeCount) {
            val type = description.getMimeType(index)
            if (type.startsWith("image/") && type != "image/*") return type
        }
    }
    return contentResolver.getType(uri)?.takeIf { it.startsWith("image/") && it != "image/*" }
}

// Snapshot while Android still grants clipboard access. Only expose verified images.
internal fun NboardImeService.cacheClipboardImage(source: Uri, mime: String, generation: Long) {
    val size = dp(32)
    serviceScope.launch(Dispatchers.IO) {
        val dir = File(cacheDir, "clipboard-images")
        var copy: File? = null
        try {
            val ext = android.webkit.MimeTypeMap.getSingleton().getExtensionFromMimeType(mime) ?: return@launch
            dir.mkdirs()
            val file = File.createTempFile("clip-", ".$ext", dir)
            copy = file
            contentResolver.openInputStream(source)?.use { input ->
                file.outputStream().use { output ->
                    val buffer = ByteArray(16384)
                    var total = 0
                    while (true) {
                        val count = input.read(buffer)
                        if (count < 0) break
                        total += count
                        if (total > 16 * 1024 * 1024) return@launch
                        output.write(buffer, 0, count)
                    }
                }
            } ?: return@launch
            val uri = FileProvider.getUriForFile(this@cacheClipboardImage, "$packageName.images", file)
            val preview = decodeClipboardImagePreview(uri, size) ?: return@launch
            withContext(Dispatchers.Main) {
                if (generation == clipboardGeneration) {
                    latestClipboardImageUri = uri
                    latestClipboardImageMimeType = mime
                    latestClipboardImagePreview = preview
                }
                imageHistory.add(0, uri to preview)
                copy = null
                if (imageHistory.size > 4) {
                    val old = imageHistory.removeAt(imageHistory.lastIndex)
                    contentResolver.delete(old.first, null, null)
                }
                renderClipboardItems()
                renderRecentClipboardRow()
                if (isAiModeButtonInitialized()) refreshUi()
            }
        } catch (_: Exception) {
            // Clipboard grants may expire while another app replaces the clip.
        } finally {
            copy?.delete()
        }
    }
}

internal fun NboardImeService.decodeClipboardImagePreview(uri: Uri, targetSizePx: Int): Bitmap? {
    val bounds = BitmapFactory.Options().apply {
        inJustDecodeBounds = true
    }
    contentResolver.openInputStream(uri)?.use { stream ->
        BitmapFactory.decodeStream(stream, null, bounds)
        Unit
    } ?: return null

    val width = bounds.outWidth
    val height = bounds.outHeight
    if (width <= 0 || height <= 0) {
        return null
    }

    var sampleSize = 1
    while ((width / sampleSize) > targetSizePx * 2 || (height / sampleSize) > targetSizePx * 2) {
        sampleSize *= 2
    }

    val options = BitmapFactory.Options().apply {
        inSampleSize = sampleSize.coerceAtLeast(1)
    }
    val bitmap = contentResolver.openInputStream(uri)?.use { stream ->
        BitmapFactory.decodeStream(stream, null, options)
    } ?: return null

    val scaledWidth = ((bitmap.width * targetSizePx.toFloat() / bitmap.height).toInt()).coerceIn(1, targetSizePx * 2)
    return Bitmap.createScaledBitmap(bitmap, scaledWidth, targetSizePx, true)
}

internal fun NboardImeService.scheduleRecentClipboardExpiry() {
    recentClipboardExpiryJob?.cancel()
    if (latestClipboardDismissed) {
        return
    }
    val remaining = RECENT_CLIPBOARD_WINDOW_MS - (System.currentTimeMillis() - latestClipboardAtMs)
    if (remaining <= 0L) {
        if (isAiModeButtonInitialized()) {
            refreshUi()
        }
        return
    }
    recentClipboardExpiryJob = serviceScope.launch {
        delay(remaining)
        if (!latestClipboardDismissed && isAiModeButtonInitialized()) {
            refreshUi()
        }
    }
}

internal fun NboardImeService.captureClipboardPrimary() {
    val manager = clipboardManager ?: return
    try {
        val clipData = manager.primaryClip
        val description = clipData?.description
        val item = if (clipData != null && clipData.itemCount > 0) clipData.getItemAt(0) else null
        val sensitive = description?.extras?.getBoolean("android.content.extra.IS_SENSITIVE", false) == true
        val stamp = if (Build.VERSION.SDK_INT >= 28) description?.timestamp else null
        val identity = if (sensitive || item == null) null else Triple(stamp, item.uri, item.text?.toString())
        if (identity == clipboardIdentity) return
        clipboardIdentity = identity
        clipboardGeneration++
        latestClipboardText = null
        latestClipboardImageUri = null
        latestClipboardImagePreview = null
        latestClipboardDismissed = true
        if (sensitive || item == null) {
            if (isAiModeButtonInitialized()) refreshUi()
            return
        }
        val itemUri = item.uri
        val imageMimeType = resolveClipboardImageMimeType(description, itemUri)
        if (itemUri != null && imageMimeType != null) {
            latestClipboardAtMs = System.currentTimeMillis()
            latestClipboardDismissed = false
            scheduleRecentClipboardExpiry()
            cacheClipboardImage(itemUri, imageMimeType, clipboardGeneration)
            if (isAiModeButtonInitialized()) refreshUi()
            return
        }
        val itemText = item.text?.toString()?.trim().orEmpty()
        if (itemText.isBlank()) {
            return
        }
        clipboardHistoryStore.addItem(itemText)
        latestClipboardText = itemText
        latestClipboardImageUri = null
        latestClipboardImageMimeType = null
        latestClipboardImagePreview = null
        latestClipboardAtMs = System.currentTimeMillis()
        latestClipboardDismissed = false
        scheduleRecentClipboardExpiry()
        renderClipboardItems()
        renderRecentClipboardRow()
        if (isAiModeButtonInitialized()) {
            refreshUi()
        }
    } catch (error: SecurityException) {
        Log.w(TAG, "Clipboard access denied", error)
    } catch (error: Exception) {
        Log.w(TAG, "Clipboard read failed", error)
    }
}

