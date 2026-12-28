package com.nboard.ime

import android.content.res.ColorStateList
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.InputMethodManager
import android.widget.*
import androidx.activity.OnBackPressedCallback
import androidx.core.content.res.ResourcesCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import kotlin.math.roundToInt

internal class SettingsPages(
    private val host: MainActivity,
    private val choose: (Pack, Boolean, Boolean) -> Unit
) {
    private val dark = host.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK ==
        Configuration.UI_MODE_NIGHT_YES || KeyboardModeSettings.loadThemeMode(host) == AppThemeMode.AMOLED
    private val canvas = if (KeyboardModeSettings.loadThemeMode(host) == AppThemeMode.AMOLED)
        Color.BLACK else if (dark) 0xff1c1c1c.toInt() else Color.WHITE
    private val ink = if (dark) 0xfff2f1ee.toInt() else 0xff191816.toInt()
    private val muted = if (dark) 0xffa4a4a0.toInt() else 0xff625d53.toInt()
    private val rule = if (dark) 0x20ffffff else 0x3025251f
    private val serif = ResourcesCompat.getFont(host, R.font.instrument_serif)
    private val sans = ResourcesCompat.getFont(host, R.font.inter_variable)
    private fun dp(value: Int) = (value * host.resources.displayMetrics.density).roundToInt()
    private val wrap = ViewGroup.LayoutParams.WRAP_CONTENT
    private val fill = ViewGroup.LayoutParams.MATCH_PARENT
    private fun weight() = LinearLayout.LayoutParams(0, wrap, 1f)
    private fun column() = LinearLayout(host).apply { orientation = LinearLayout.VERTICAL }
    private fun bar() = LinearLayout(host).apply { gravity = Gravity.CENTER_VERTICAL }
    private fun label(value: String, size: Int = 16, color: Int = ink) = TextView(host).apply {
        text = value
        typeface = sans
        textSize = size.toFloat()
        setTextColor(color)
        includeFontPadding = false
        textDirection = View.TEXT_DIRECTION_FIRST_STRONG_LTR
    }
    private fun pill(selected: Boolean = false) = GradientDrawable().apply {
        cornerRadius = dp(40).toFloat()
        setColor(if (selected) ink else canvas)
        setStroke(1, if (selected) ink else muted)
    }
    fun choiceChip(name: String, selected: Boolean) = label(if (selected) "$name  ✓" else name, 14, if (selected) canvas else ink).apply {
        background = pill(selected)
        gravity = Gravity.CENTER
        minimumHeight = dp(48)
        isSelected = selected
        setPadding(dp(16), dp(8), dp(16), dp(8))
        interactive()
    }

    private fun View.interactive() {
        isFocusable = true
        foreground = RippleDrawable(ColorStateList.valueOf(rule), null, null)
    }
    private fun icon(resource: Int) = ImageView(host).apply {
        setImageResource(resource)
        setColorFilter(muted)
    }
    private fun LinearLayout.group(title: String) {
        if (this !== catalog) {
            addView(label(title, 13).apply {
                setTypeface(sans, Typeface.BOLD)
                setPadding(0, dp(18), 0, dp(10))
                ViewCompat.setAccessibilityHeading(this, true)
            })
            val section = column().apply {
                setBackgroundResource(R.drawable.bg_settings_card)
                clipToOutline = true
            }
            tag = section
            addView(section)
            return
        }
        addView(label(title.uppercase(), 11, muted).apply {
            typeface = Typeface.MONOSPACE
            letterSpacing = 0.13f
            setPadding(0, dp(24), 0, dp(6))
            ViewCompat.setAccessibilityHeading(this, true)
        })
    }

    private val pages = linkedMapOf<String, LinearLayout>()
    private val stack = FrameLayout(host)
    private val title = label("Nboard", 38).apply {
        typeface = serif
        letterSpacing = -0.025f
        ViewCompat.setAccessibilityHeading(this, true)
    }
    private val back = icon(R.drawable.ic_chevron_left_lucide).apply {
        contentDescription = "Back"
        setPadding(0, dp(10), dp(12), dp(10))
        setColorFilter(ink)
        interactive()
        setOnClickListener { show("Nboard") }
    }
    private val version = label(BuildConfig.VERSION_NAME, 12, muted).apply {
        typeface = Typeface.MONOSPACE
    }
    private val navigation = object : OnBackPressedCallback(false) {
        override fun handleOnBackPressed() = show("Nboard")
    }
    var current = "Nboard"
        private set
    var layouts = true
        private set

    private fun page(name: String, content: LinearLayout.() -> Unit): LinearLayout {
        val body = column()
        body.setPadding(0, 0, 0, dp(32))
        pages[name] = body
        stack.addView(ScrollView(host).apply {
            isVerticalScrollBarEnabled = false
            isFillViewport = true
            addView(body, fill, wrap)
        }, fill, fill)
        body.content()
        return body
    }

    fun show(name: String, layoutTab: Boolean = layouts) {
        current = name
        layouts = layoutTab
        val home = name == "Nboard"
        navigation.isEnabled = !home
        title.text = name
        back.visibility = if (home) View.GONE else View.VISIBLE
        version.visibility = if (home) View.VISIBLE else View.GONE
        host.currentFocus?.let {
            host.getSystemService(InputMethodManager::class.java)?.hideSoftInputFromWindow(it.windowToken, 0)
            it.clearFocus()
        }
        pages.forEach { (key, body) ->
            val scroller = body.parent as ScrollView
            scroller.visibility = if (name == key) View.VISIBLE else View.GONE
            if (name == key && !home) scroller.scrollTo(0, 0)
        }
        refreshCatalog()
    }

    private val switches = mutableMapOf<Int, androidx.appcompat.widget.SwitchCompat>()
    private val switchIds = setOf(R.id.numberRowSettingValue, R.id.autoSpaceAfterPunctuationValue,
        R.id.autoCapitalizeAfterPunctuationValue, R.id.returnToLettersAfterNumberSpaceValue,
        R.id.wordPredictionValue, R.id.swipeTypingValue, R.id.swipeTrailValue, R.id.voiceInputValue)

    private fun LinearLayout.row(
        name: String, rowId: Int = View.NO_ID, valueId: Int = View.NO_ID,
        detail: String = "", titleId: Int = View.NO_ID, destination: String? = null
    ) {
        val container = column().apply {
            id = rowId
            interactive()
            if (destination != null) setOnClickListener { show(destination) }
        }
        val stacked = valueId in switchIds || rowId == R.id.apiKeyRow || host.resources.configuration.fontScale > 1.15f
        val text = (if (stacked) column() else bar()).apply {
            val heading = label(name, 15).apply { id = titleId }
            if (stacked) addView(heading) else addView(heading, weight())
            if (valueId != View.NO_ID || detail.isNotEmpty()) {
                addView(label(detail, 13, muted).apply {
                    id = valueId
                    if (stacked) setPadding(0, dp(4), 0, 0) else {
                        maxWidth = dp(160)
                        setPadding(dp(6), 0, dp(8), 0)
                    }
                })
            }
        }
        container.addView(bar().apply {
            minimumHeight = dp(60)
            setPadding(dp(16), dp(10), dp(16), dp(10))
            addView(text, weight())
            if (valueId in switchIds) {
                val toggle = androidx.appcompat.widget.SwitchCompat(host).apply {
                    isClickable = false
                    isFocusable = false
                    importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
                    val states = arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf())
                    thumbTintList = ColorStateList(states, intArrayOf(ink, muted))
                    trackTintList = ColorStateList(states, intArrayOf(muted, rule))
                }
                switches[valueId] = toggle
                addView(toggle)
            } else {
                val glyph = if (destination != null || rowId == R.id.chatAccount)
                    R.drawable.ic_chevron_right_lucide else R.drawable.ic_chevron_down_lucide
                addView(icon(glyph).apply { setColorFilter(ink) }, dp(16), dp(16))
            }
        })
        val section = tag as? LinearLayout ?: this
        if (section.childCount > 0) section.addView(View(host).apply { setBackgroundColor(rule) }, fill, dp(1))
        section.addView(container)
    }

    fun attach() {
        val root = column().apply {
            setBackgroundColor(canvas)
            isFocusableInTouchMode = true
        }
        ViewCompat.setOnApplyWindowInsetsListener(root) { view, window ->
            val safe = window.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            view.setPadding(safe.left + dp(22), safe.top, safe.right + dp(22), safe.bottom)
            window
        }
        val header = bar().apply {
            setPadding(0, dp(8), 0, dp(4))
            addView(back, dp(44), dp(48))
            addView(title, weight())
            addView(version)
            addView(label("×", 26).apply {
                contentDescription = "Close settings"
                gravity = Gravity.CENTER
                interactive()
                setOnClickListener { host.finish() }
            }, dp(48), dp(48))
        }
        root.addView(header, fill, wrap)
        root.addView(stack, LinearLayout.LayoutParams(fill, 0, 1f))
        page("Nboard") {
            host.layoutInflater.inflate(R.layout.settings_home, this, true)
            findViewById<View>(R.id.downloadLayouts).setOnClickListener { show("Downloads", true) }
            findViewById<View>(R.id.downloadLanguages).setOnClickListener { show("Downloads", false) }
            group("Preferences")
            row("Typing", valueId = R.id.typingSummary, detail = "Predictions, gestures and punctuation", destination = "Typing")
            row("Appearance", valueId = R.id.lookSummary, detail = "Theme, font and key controls", destination = "Appearance")
            row("AI tools", valueId = R.id.aiSummary, detail = "Provider, model and API key", destination = "AI tools")
            row("About", valueId = R.id.systemSummary, detail = "Android settings, onboarding and credits", destination = "About")
        }
        page("Typing") {
            group("Suggestions")
            row("Word prediction", R.id.wordPredictionRow, R.id.wordPredictionValue)
            row("Number row", R.id.numberRowSettingRow, R.id.numberRowSettingValue)
            group("Punctuation")
            row("Add a space after punctuation", R.id.autoSpaceAfterPunctuationRow, R.id.autoSpaceAfterPunctuationValue)
            row("Capitalize after punctuation", R.id.autoCapitalizeAfterPunctuationRow, R.id.autoCapitalizeAfterPunctuationValue)
            row("Return to letters after numbers", R.id.returnToLettersAfterNumberSpaceRow, R.id.returnToLettersAfterNumberSpaceValue)
            group("Input")
            row("Swipe typing", R.id.swipeTypingRow, R.id.swipeTypingValue)
            row("Show swipe trail", R.id.swipeTrailRow, R.id.swipeTrailValue)
            row("Voice input · hold send", R.id.voiceInputRow, R.id.voiceInputValue)
        }
        page("Appearance") {
            group("Display")
            row("Theme", R.id.themeRow, R.id.themeValue)
            row("Keyboard font", R.id.fontRow, R.id.fontValue)
            group("Key controls")
            row("Vibration", R.id.hapticModeRow, R.id.hapticModeValue)
            row("Left key", R.id.leftKeyModesRow, R.id.leftKeyModesValue)
            row("Right key", R.id.rightKeyModesRow, R.id.rightKeyModesValue)
        }
        page("AI tools") {
            addView(label("Connect with OpenAI", 16, canvas).apply {
                id = R.id.chatAccount
                typeface = Typeface.create(sans, Typeface.BOLD)
                gravity = Gravity.CENTER
                background = pill(true)
                minimumHeight = dp(54)
                setPadding(dp(16), dp(12), dp(16), dp(12))
                interactive()
            }, LinearLayout.LayoutParams(fill, wrap).apply { topMargin = dp(14) })
            addView(label("", 13, muted).apply {
                id = R.id.chatStatus
                gravity = Gravity.CENTER
                setPadding(0, dp(9), 0, dp(8))
            })
            group("Text generation")
            row("Provider", R.id.aiProviderRow, R.id.aiProviderValue)
            row("Provider configuration", R.id.apiKeyRow, R.id.statusText)
            addView(label("Model", 15).apply {
                id = R.id.aiModelLabel
                setTypeface(sans, Typeface.BOLD)
                setPadding(0, dp(26), 0, dp(12))
            })
            addView(modelChips)
            addView(bar().apply {
                id = R.id.geminiModelRow
                interactive()
                addView(label("", 14).apply {
                    id = R.id.geminiModelValue
                    setPadding(0, dp(12), 0, dp(12))
                }, weight())
                addView(icon(R.drawable.ic_chevron_down_lucide), dp(18), dp(18))
            })
            addView(label("AI tools send your prompt and selected text to the provider you choose. Typing suggestions work offline.", 14, muted).apply {
                setPadding(0, dp(18), 0, 0)
            })
        }
        page("About") {
            group("Credits")
            row("Libraries and licenses", R.id.librariesRow)
            row("Made by @MathieuDvv", R.id.authorRow)
            row("Support Nboard", R.id.koFiButton, detail = "Ko-fi")
        }
        page("Downloads") { addView(catalog) }
        host.setContentView(root)
        host.onBackPressedDispatcher.addCallback(host, navigation)
    }

    private val modelChips = com.google.android.material.chip.ChipGroup(host).apply {
        chipSpacingHorizontal = dp(8)
        chipSpacingVertical = dp(10)
    }

    private fun updateModels() {
        val settings = KeyboardModeSettings
        modelChips.removeAllViews()
        fun model(name: String, selected: Boolean, save: () -> Unit) {
            modelChips.addView(choiceChip(name, selected).apply {
                setOnClickListener {
                    save()
                    host.refreshValues()
                }
            })
        }
        when (settings.loadAiProvider(host)) {
            AiProvider.GEMINI -> GeminiModel.entries.forEach { option ->
                model(option.displayName, settings.loadGeminiModel(host) == option) {
                    settings.saveGeminiModel(host, option)
                }
            }
            AiProvider.ANTHROPIC -> AnthropicModel.entries.forEach { option ->
                model(option.displayName, settings.loadAnthropicModel(host) == option) {
                    settings.saveAnthropicModel(host, option)
                }
            }
            AiProvider.OPENAI_COMPATIBLE -> {
                val preset = settings.loadOpenAiPreset(host)
                if (preset == OpenAiProviderPreset.DEEPSEEK) {
                    for (variant in listOf("Pro", "Flash")) {
                        val slug = "deepseek-v4-" + variant.lowercase()
                        model("DeepSeek V4 $variant", settings.loadOpenAiModel(host) == slug) {
                            settings.saveOpenAiConfiguration(host, preset, settings.loadOpenAiBaseUrl(host),
                                slug, settings.loadOpenAiApiKey(host))
                        }
                    }
                }
            }
            AiProvider.CHATGPT -> Unit
        }
        val fallback = host.findViewById<View>(R.id.geminiModelRow)
        fallback.visibility = if (modelChips.childCount == 0) View.VISIBLE else View.GONE
    }

    fun update(values: List<TextView>, appearance: String, provider: String) {
        values.forEach { value ->
            switches[value.id]?.isChecked = value.text == "Enabled"
        }
        fun summary(id: Int, value: String) {
            host.findViewById<TextView>(id).text = value
        }
        val chat = ChatSession(host)
        summary(R.id.chatAccount, if (chat.isConfigured) "Manage OpenAI connection" else "Connect with OpenAI")
        summary(R.id.chatStatus, chat.description())
        updateModels()
        summary(R.id.aiSummary, if (provider == "ChatGPT") chat.description() else provider)
        summary(R.id.lookSummary, appearance)
        summary(R.id.systemSummary, "Nboard " + BuildConfig.VERSION_NAME)
        val prediction = if (switches[R.id.wordPredictionValue]?.isChecked == true) "Predictive" else "Manual"
        val swipe = if (switches[R.id.swipeTypingValue]?.isChecked == true) "Swipe on" else "Swipe off"
        summary(R.id.typingSummary, "$prediction · $swipe")
        summary(R.id.packLanguageValue, PackCatalog.active(host)?.name ?: "Built-in")
        refreshCatalog()
    }

    private val catalog = column()
    fun refreshCatalog() {
        if (current != "Downloads") return
        catalog.removeAllViews()
        val installed = LayoutPackManager.listInstalled(host).map { it.id }
        val active = if (layouts) LayoutPackManager.resolveActive(host).id else PackCatalog.active(host)?.id
        catalog.addView(bar().apply {
            listOf("Layouts", "Languages").forEachIndexed { index, name ->
                val selected = layouts == (index == 0)
                addView(label(if (selected) "$name  ✓" else name, 14, if (selected) canvas else ink).apply {
                    background = pill(selected)
                    gravity = Gravity.CENTER
                    minimumHeight = dp(48)
                    isSelected = selected
                    interactive()
                    setOnClickListener { show("Downloads", index == 0) }
                }, weight().apply { if (index == 0) marginEnd = dp(10) })
            }
        })
        catalog.group(if (layouts) "Community layouts" else "Offline dictionaries")
        val packs = if (layouts) PackCatalog.layouts else PackCatalog.languages
        for (pack in packs) {
            val local = if (layouts) pack.id in installed else pack.file(host).isFile
            val selected = active == pack.id
            val info = when (pack.id) {
                "community.arabic.pro" -> "Arabic" to "Tashkeel"
                "community.pinyin.qwerty" -> "Chinese" to "Pinyin · QWERTY"
                "community.german.pro" -> "German" to "QWERTZ · Deutsch Pro"
                "community.hindi.inscript" -> "Hindi" to "Inscript"
                "community.japanese.romaji" -> "Japanese" to "Romaji · QWERTY"
                "community.russian.qwerty" -> "Russian" to "Cyrillic"
                else -> pack.name to when (pack.id) {
                    "ar" -> "Arabic · 787 KB"
                    "de" -> "German · 647 KB"
                    "es" -> "Spanish · 643 KB"
                    "it" -> "Italian · 638 KB"
                    else -> "Portuguese · 638 KB"
                }
            }
            val action = when { selected -> "✓  Active"; local -> "Installed"; else -> "↓  Get" }
            catalog.addView(bar().apply {
                setPadding(0, dp(12), 0, dp(12))
                interactive()
                setOnClickListener { choose(pack, layouts, local) }
                addView(column().apply {
                    addView(label(info.first, 17).apply { gravity = Gravity.LEFT })
                    addView(label(info.second, 13, muted).apply { setPadding(0, dp(4), 0, 0) })
                }, weight())
                addView(label(action, 14, if (selected) canvas else ink).apply {
                    background = pill(selected)
                    gravity = Gravity.CENTER
                    minWidth = dp(82)
                    setPadding(dp(14), dp(9), dp(14), dp(9))
                })
            })
            catalog.addView(View(host).apply { setBackgroundColor(rule) }, fill, 1)
        }
        if (!layouts) {
            catalog.row("Built-in languages", R.id.builtInLanguages, detail = "French and English")
            catalog.findViewById<View>(R.id.builtInLanguages).setOnClickListener {
                host.findViewById<View>(R.id.languageRow).performClick()
            }
        }
    }
}
