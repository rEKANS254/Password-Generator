package com.rekans.passwordgenerator

import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.app.Activity
import android.app.AlertDialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.WindowInsets
import android.view.animation.LinearInterpolator
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.PopupMenu
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import java.security.SecureRandom
import java.util.Locale

class MainActivity : Activity() {

    private val random = SecureRandom()

    // Black and red theme
    private val RED = Color.rgb(232, 23, 77)      // #E8174D primary red
    private val BORDER = Color.rgb(232, 23, 77)   // #E8174D card borders
    private val bg = Color.rgb(14, 5, 5)          // #0e0505 deep dark red-black
    private val surface = Color.rgb(10, 8, 10)    // #0a080a near-black cards with red tint
    private val grey = Color.rgb(160, 160, 160)   // #A0A0A0 secondary text
    private val darkGrey = Color.rgb(90, 90, 90)  // unselected controls
    private var ringAnimator: ValueAnimator? = null
    private var typesAnimator: ValueAnimator? = null
    private var appMenu: PopupMenu? = null

    private var passwordText: TextView? = null
    private var lengthValue: TextView? = null
    private var strengthText: TextView? = null
    private var secureBadge: TextView? = null
    private var strengthBar: ProgressBar? = null
    private var lengthBar: SeekBar? = null
    private var upperBox: CheckBox? = null
    private var lowerBox: CheckBox? = null
    private var numberBox: CheckBox? = null
    private var symbolBox: CheckBox? = null
    private var similarBox: CheckBox? = null

    private var password: String = ""
    private var visible = true

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        window.statusBarColor = bg
        window.navigationBarColor = bg
        showLaunchSplash()
    }

    // ---------- helpers ----------

    private fun dp(v: Number): Int =
        (v.toFloat() * resources.displayMetrics.density + 0.5f).toInt()

    private fun shape(color: Int, radius: Number): GradientDrawable =
        GradientDrawable().apply {
            setColor(color)
            cornerRadius = dp(radius).toFloat()
        }

    private fun text(value: String, size: Number, color: Int, bold: Boolean): TextView =
        TextView(this).apply {
            text = value
            textSize = size.toFloat()
            setTextColor(color)
            gravity = Gravity.CENTER_VERTICAL
            if (bold) typeface = Typeface.DEFAULT_BOLD
        }

    private fun centered(value: String, size: Number, color: Int, bold: Boolean): TextView =
        text(value, size, color, bold).apply { gravity = Gravity.CENTER }

    private fun column(): LinearLayout =
        LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }

    private fun params(width: Int, height: Int): LinearLayout.LayoutParams =
        LinearLayout.LayoutParams(width, height)

    private fun addGap(parent: LinearLayout, height: Number) {
        parent.addView(View(this), params(1, dp(height)))
    }

    /**
     * Springy gap: absorbs a share of the leftover height so the sections are
     * spread evenly over the screen instead of clustering at the top.
     */
    private fun spread(parent: LinearLayout, weight: Float = 1f) {
        parent.addView(View(this), LinearLayout.LayoutParams(1, 0, weight))
    }

    private fun button(label: String, primary: Boolean): Button =
        Button(this).apply {
            text = label
            textSize = 14f
            isAllCaps = false
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
            background = shape(if (primary) RED else darkGrey, 14)
            setPadding(dp(12), dp(6), dp(12), dp(6))
            minHeight = 0
            minimumHeight = 0
        }

    private fun card(compact: Boolean = false): LinearLayout =
        column().apply {
            val padY = if (compact) dp(8) else dp(12)
            setPadding(dp(14), padY, dp(14), padY)
            val d = shape(surface, 18)
            d.setStroke(2, BORDER)
            background = d
        }

    private fun check(label: String, checked: Boolean): CheckBox =
        CheckBox(this).apply {
            text = label
            textSize = 13f
            setTextColor(Color.WHITE)
            buttonTintList = ColorStateList.valueOf(RED)
            isChecked = checked
            minHeight = dp(40)
            minimumHeight = dp(40)
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(2), 0, dp(2))
        }

    /**
     * Android 15+ forces edge-to-edge for targetSdk 35+, so the content must
     * inset itself or it ends up under the status/navigation bars.
     */
    private fun applySystemBarInsets(view: View, base: IntArray) {
        view.setOnApplyWindowInsetsListener { v, insets ->
            val (top, bottom, left, right) =
                if (Build.VERSION.SDK_INT >= 30) {
                    val b = insets.getInsets(WindowInsets.Type.systemBars())
                    arrayOf(b.top, b.bottom, b.left, b.right)
                } else {
                    @Suppress("DEPRECATION")
                    arrayOf(
                        insets.systemWindowInsetTop,
                        insets.systemWindowInsetBottom,
                        insets.systemWindowInsetLeft,
                        insets.systemWindowInsetRight
                    )
                }
            v.setPadding(
                base[0] + left,
                base[1] + top,
                base[2] + right,
                base[3] + bottom
            )
            insets
        }
        view.requestApplyInsets()
    }

    // ---------- splash ----------

    private fun showLaunchSplash() {
        val splash = FrameLayout(this).apply { setBackgroundColor(bg) }
        val content = column().apply { gravity = Gravity.CENTER }

        val logo = ImageView(this).apply {
            setImageResource(R.drawable.ic_launcher)
            scaleType = ImageView.ScaleType.FIT_CENTER
            alpha = 0f
        }
        content.addView(logo, params(dp(100), dp(100)))

        val handler = Handler(Looper.getMainLooper())
        val startTime = SystemClock.uptimeMillis()
        val totalDuration = 1500L   // ms: total time splash is visible
        val fadeDuration = 300L     // ms: fade in and fade out each

        // Fade in
        val fadeIn = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = fadeDuration
            addUpdateListener { anim ->
                logo.alpha = anim.animatedValue as Float
            }
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: android.animation.Animator) {
                    // Hold at full opacity so total visibility is ~1.5s,
                    // then fade out. Never blocks the main thread.
                    val elapsed = SystemClock.uptimeMillis() - startTime
                    val delay = maxOf(0L, totalDuration - elapsed - fadeDuration)
                    val runnable = Runnable {
                        if (!isFinishing && !isDestroyed) {
                            val fadeOut = ValueAnimator.ofFloat(1f, 0f).apply {
                                duration = fadeDuration
                                addUpdateListener { a ->
                                    logo.alpha = a.animatedValue as Float
                                }
                                addListener(object : AnimatorListenerAdapter() {
                                    override fun onAnimationEnd(animation: android.animation.Animator) {
                                        if (!isFinishing && !isDestroyed) showWelcome()
                                    }
                                })
                                start()
                            }
                        }
                    }
                    handler.postDelayed(runnable, delay)
                }
            })
            start()
        }

        splash.addView(content, FrameLayout.LayoutParams(-1, -1, Gravity.CENTER))
        setContentView(splash)
    }

    // ---------- menu ----------

    private fun showAppMenu(anchor: View) {
        // Dismiss any menu that is already open so a double tap cannot stack
        // two identical drop-downs on top of each other.
        appMenu?.dismiss()

        val menu = PopupMenu(this, anchor)
        menu.menu.add("About")
        menu.menu.add("Developer")
        menu.menu.add("Contact developer")
        menu.menu.add("Privacy")
        menu.setOnMenuItemClickListener { item ->
            val title = item.title.toString()
            val message = when (title) {
                "About" -> "rEKANS Password Generator\n" +
                    "Generate random passwords using selected character types."
                "Developer" -> "Developer: rEKANS"
                "Contact developer" -> "Email: amisiklvn@gmail.com"
                else -> "Passwords are generated on this device. " +
                    "Avoid sharing generated passwords or storing them " +
                    "where other people can access them."
            }
            AlertDialog.Builder(this)
                .setTitle(title)
                .setMessage(message)
                .setPositiveButton("OK", null)
                .show()
            true
        }
        menu.setOnDismissListener { appMenu = null }
        appMenu = menu
        menu.show()
    }

    // ---------- rotating ring ----------

    private inner class BrokenRing(context: Context) : View(context) {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        private var rotation = 0f

        init {
            paint.color = RED
            paint.style = Paint.Style.FILL
            setLayerType(View.LAYER_TYPE_SOFTWARE, null)
            ringAnimator = ValueAnimator.ofFloat(0f, 360f).apply {
                duration = 1800
                repeatCount = ValueAnimator.INFINITE
                interpolator = LinearInterpolator()
                addUpdateListener { animation ->
                    rotation = animation.animatedValue as Float
                    invalidate()
                }
                start()
            }
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val cx = width / 2f
            val cy = height / 2f
            val radius = minOf(cx, cy) * 0.78f
            val count = 12
            for (i in 0 until count) {
                // Leave a gap in the circle; dots rotate around the logo.
                if (i in 8..9) continue
                val angle = Math.toRadians(
                    (rotation + i * 360f / count).toDouble()
                )
                val x = cx + (Math.cos(angle) * radius).toFloat()
                val y = cy + (Math.sin(angle) * radius).toFloat()
                val dot = if (i % 3 == 0) dp(3).toFloat() else dp(2).toFloat()
                paint.alpha = 90 + (i * 13) % 166
                canvas.drawCircle(x, y, dot, paint)
            }
        }

        override fun onDetachedFromWindow() {
            ringAnimator?.cancel()
            ringAnimator = null
            super.onDetachedFromWindow()
        }
    }

    // ---------- welcome ----------

    private fun showWelcome() {
        val root = column().apply {
            setBackgroundColor(bg)
            setPadding(dp(20), dp(16), dp(20), dp(8))
        }
        applySystemBarInsets(root, intArrayOf(dp(20), dp(16), dp(20), dp(8)))

        val middle = FrameLayout(this)
        val content = column().apply {
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(0, dp(4), 0, dp(4))
        }

        val logoFrame = FrameLayout(this)
        logoFrame.addView(
            BrokenRing(this),
            FrameLayout.LayoutParams(dp(120), dp(120), Gravity.CENTER)
        )
        val logo = ImageView(this).apply {
            setImageResource(R.drawable.ic_launcher)
            scaleType = ImageView.ScaleType.FIT_CENTER
        }
        logoFrame.addView(logo, FrameLayout.LayoutParams(dp(88), dp(88), Gravity.CENTER))
        content.addView(logoFrame, params(-1, dp(124)))

        content.addView(centered("Password Generator", 25, Color.WHITE, true), params(-1, dp(40)))
        addGap(content, 2)
        content.addView(
            centered(
                "Welcome! Create strong passwords in seconds to help protect your online accounts.",
                14, Color.LTGRAY, false
            ),
            params(-1, dp(52))
        )
        content.addView(
            centered("Simple. Secure. Private.", 15, RED, true),
            params(-1, dp(26))
        )
        addGap(content, 10)

        val start = button("GET STARTED   \u2192", true)
        content.addView(start, params(-1, dp(50)))
        start.setOnClickListener { showGenerator() }

        middle.addView(content, FrameLayout.LayoutParams(-1, -2, Gravity.CENTER))
        root.addView(middle, LinearLayout.LayoutParams(-1, 0, 1f))

        root.addView(
            centered("PRIVATE BY rEKANS", 12, Color.GRAY, true),
            LinearLayout.LayoutParams(-1, dp(36))
        )

        setContentView(root)
    }

    // ---------- generator (compact, single screen) ----------

    /**
     * Vertical scale used by the single-screen generator layout. On short
     * screens every fixed height and gap shrinks proportionally so nothing is
     * clipped, instead of falling back to scrolling.
     */
    private var vScale = 1f

    private fun v(value: Number): Int = (dp(value) * vScale).toInt()

    private fun showGenerator() {
        val metrics = resources.displayMetrics
        val heightDp = metrics.heightPixels / metrics.density
        // Leave room for status + navigation bars when estimating the budget.
        val usable = heightDp - 96f
        vScale = (usable / 520f).coerceIn(0.78f, 1f)

        // Deliberately NOT a ScrollView: everything must fit on one screen.
        val root = column().apply {
            setBackgroundColor(bg)
            setPadding(dp(16), v(8), dp(16), v(8))
        }
        applySystemBarInsets(root, intArrayOf(dp(16), v(8), dp(16), v(8)))

        // Title row.
        val header = FrameLayout(this)
        header.addView(
            centered("Password Generator", 19, Color.WHITE, true),
            FrameLayout.LayoutParams(-1, -1, Gravity.CENTER)
        )
        val menuButton = button("\u22ee", true).apply {
            textSize = 20f
            minimumWidth = dp(40)
            setPadding(0, 0, 0, 0)
            contentDescription = "Open menu"
        }
        header.addView(
            menuButton,
            FrameLayout.LayoutParams(dp(40), v(36), Gravity.END or Gravity.CENTER_VERTICAL)
        )
        menuButton.setOnClickListener { showAppMenu(menuButton) }
        root.addView(header, params(-1, v(38)))

        // --- password card ---
        spread(root)
        val passwordCard = card()

        val cardHeader = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        cardHeader.addView(
            text("YOUR PASSWORD", 11, Color.LTGRAY, true),
            LinearLayout.LayoutParams(0, -2, 1f)
        )
        secureBadge = text("\u25cf READY", 10, Color.LTGRAY, true)
        cardHeader.addView(secureBadge)
        passwordCard.addView(cardHeader)

        addGap(passwordCard, v(4))
        passwordText = centered("Tap Generate to begin", 19, Color.WHITE, true).apply {
            typeface = Typeface.MONOSPACE
            maxLines = 2
            gravity = Gravity.CENTER
        }
        passwordCard.addView(passwordText, params(-1, v(52)))

        strengthText = text("Ready to generate", 11, Color.LTGRAY, false)
        passwordCard.addView(strengthText)

        addGap(passwordCard, v(6))
        strengthBar = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100
            progress = 0
            progressBackgroundTintList = ColorStateList.valueOf(darkGrey)
            progressTintList = ColorStateList.valueOf(Color.LTGRAY)
            minimumHeight = dp(6)
        }
        passwordCard.addView(strengthBar, params(-1, v(6)))

        addGap(passwordCard, v(10))
        val actions = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val visibility = button("Show / Hide", false)
        val copy = button("Copy", true)
        actions.addView(visibility, LinearLayout.LayoutParams(0, v(46), 1f))
        actions.addView(View(this), params(dp(10), 1))
        actions.addView(copy, LinearLayout.LayoutParams(0, v(46), 1f))
        passwordCard.addView(actions)

        visibility.setOnClickListener { toggleVisibility() }
        copy.setOnClickListener { copyPassword() }
        root.addView(passwordCard)

        // --- length card ---
        spread(root)
        val lengthCard = card(vScale < 0.95f)
        val lengthHeader = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        lengthHeader.addView(
            text("Password length", 15, Color.WHITE, true),
            LinearLayout.LayoutParams(0, -2, 1f)
        )
        lengthValue = text("16", 17, RED, true)
        lengthHeader.addView(lengthValue)
        lengthCard.addView(lengthHeader)

        lengthBar = SeekBar(this).apply {
            max = 124
            progress = 12
            setPadding(0, 0, 0, 0)
            minHeight = v(30)
        }
        lengthCard.addView(lengthBar, params(-1, v(30)))
        lengthBar?.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                lengthValue?.text = (progress + 4).toString()
            }
            override fun onStartTrackingTouch(seekBar: SeekBar?) {}
            override fun onStopTrackingTouch(seekBar: SeekBar?) {}
        })
        root.addView(lengthCard)

        // --- character types: collapsible section, header is the toggle ---
        spread(root)
        val typesRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = shape(surface, 12)
            setPadding(dp(14), dp(10), dp(14), dp(10))
            contentDescription = "Character Types - tap to expand or collapse"
        }
        typesRow.addView(
            text("CHARACTER TYPES", 11, Color.LTGRAY, true),
            LinearLayout.LayoutParams(0, -2, 1f)
        )

        // options panel: starts expanded (visible), collapsible on tap
        val optionsContainer = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val options = card(vScale < 0.95f)
        val grid = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val colA = column()
        val colB = column()

        upperBox = check("A\u2013Z uppercase", false)
        lowerBox = check("a\u2013z lowercase", false)
        numberBox = check("0\u20139 numbers", false)
        symbolBox = check("!@# symbols", false)

        colA.addView(upperBox)
        colA.addView(lowerBox)
        colB.addView(numberBox)
        colB.addView(symbolBox)
        grid.addView(colA, LinearLayout.LayoutParams(0, -2, 1f))
        grid.addView(colB, LinearLayout.LayoutParams(0, -2, 1f))
        options.addView(grid)

        similarBox = check("Exclude similar (O, 0, I, l, 1)", false)
        options.addView(similarBox)
        optionsContainer.addView(options)

        // Measure natural height so we can animate expanded -> collapsed and back.
        optionsContainer.measure(
            View.MeasureSpec.makeMeasureSpec(
                metrics.widthPixels - 2 * dp(16), View.MeasureSpec.EXACTLY
            ),
            View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
        )
        val typesHeight = optionsContainer.measuredHeight.coerceAtLeast(1)

        var typesCurrent = typesHeight
        var typesExpanded = true
        optionsContainer.layoutParams = LinearLayout.LayoutParams(-1, typesHeight)
        root.addView(optionsContainer)

        // Collapse/expand toggle with smooth animation.
        fun toggleTypes() {
            typesAnimator?.cancel()
            typesExpanded = !typesExpanded
            val target = if (typesExpanded) typesHeight else 0
            val anim = ValueAnimator.ofInt(typesCurrent, target)
            anim.duration = 220
            anim.addUpdateListener { a ->
                typesCurrent = a.animatedValue as Int
                val lp = optionsContainer.layoutParams as LinearLayout.LayoutParams
                lp.height = typesCurrent
                optionsContainer.requestLayout()
            }
            anim.start()
        }

        root.addView(typesRow, params(-1, -2))
        typesRow.setOnClickListener { toggleTypes() }

        spread(root)
        val generate = button("GENERATE PASSWORD", true)
        root.addView(generate, params(-1, v(54)))
        generate.setOnClickListener { generatePassword() }

        setContentView(root)
        updateTheme()
    }

    private fun updateTheme() {
        window.statusBarColor = bg
        window.navigationBarColor = bg
        lengthValue?.setTextColor(RED)
        lengthBar?.apply {
            progressTintList = ColorStateList.valueOf(RED)
            thumbTintList = ColorStateList.valueOf(RED)
        }
        listOfNotNull(upperBox, lowerBox, numberBox, symbolBox, similarBox)
            .forEach { it.buttonTintList = ColorStateList.valueOf(RED) }
    }

    // ---------- generation (algorithm unchanged) ----------

    private fun generatePassword() {
        var upper = "ABCDEFGHIJKLMNOPQRSTUVWXYZ"
        var lower = "abcdefghijklmnopqrstuvwxyz"
        var digits = "0123456789"
        val symbols = "!@#$%^&*()-_=+[]{}?"

        if (similarBox?.isChecked == true) {
            upper = withoutSimilar(upper)
            lower = withoutSimilar(lower)
            digits = withoutSimilar(digits)
        }

        val pool = StringBuilder()
        val result = StringBuilder()
        var groups = 0

        if (upperBox?.isChecked == true) {
            pool.append(upper)
            result.append(upper[random.nextInt(upper.length)])
            groups++
        }
        if (lowerBox?.isChecked == true) {
            pool.append(lower)
            result.append(lower[random.nextInt(lower.length)])
            groups++
        }
        if (numberBox?.isChecked == true) {
            pool.append(digits)
            result.append(digits[random.nextInt(digits.length)])
            groups++
        }
        if (symbolBox?.isChecked == true) {
            pool.append(symbols)
            result.append(symbols[random.nextInt(symbols.length)])
            groups++
        }

        if (pool.isEmpty()) {
            Toast.makeText(this, "Select at least one character type", Toast.LENGTH_SHORT).show()
            return
        }

        val target = (lengthBar?.progress ?: 12) + 4
        while (result.length < target) {
            result.append(pool[random.nextInt(pool.length)])
        }

        // Fisher-Yates shuffle so the guaranteed characters are not stuck at the front.
        val chars = result.toString().toCharArray()
        for (i in chars.indices.reversed()) {
            if (i == 0) break
            val j = random.nextInt(i + 1)
            val tmp = chars[i]
            chars[i] = chars[j]
            chars[j] = tmp
        }

        password = String(chars)
        visible = true
        showPasswordText()
        updateStrength(target, pool.length, groups)
    }

    private fun showPasswordText() {
        val field = passwordText ?: return
        // Shrink long passwords so they stay readable without clipping.
        field.textSize = when {
            password.length > 96 -> 10f
            password.length > 64 -> 12f
            password.length > 40 -> 15f
            password.length > 24 -> 17f
            else -> 19f
        }
        field.text = if (visible) password
        else "\u2022".repeat(password.length)
    }

    private fun updateStrength(length: Int, poolSize: Int, groups: Int) {
        // Entropy in bits: length * log2(size of the character pool).
        val entropy = length * (Math.log(poolSize.toDouble()) / Math.log(2.0))

        val label: String
        val color: Int
        var score: Int
        if (length < 8 || entropy < 40 || (groups == 1 && entropy < 60)) {
            label = "Weak"
            color = Color.rgb(244, 63, 94)
            score = maxOf(8, minOf(39, entropy.toInt()))
        } else if (entropy < 70 || groups == 1) {
            label = "Medium"
            color = Color.rgb(245, 158, 11)
            score = maxOf(40, minOf(69, entropy.toInt()))
        } else {
            label = "Strong"
            color = Color.rgb(52, 211, 153)
            score = minOf(100, (70 + (entropy - 70) * 0.6).toInt())
        }
        score = maxOf(0, minOf(100, score))

        strengthBar?.apply {
            progress = score
            progressTintList = ColorStateList.valueOf(color)
        }
        strengthText?.apply {
            text = "$label \u2022 ${Math.round(entropy)} bits of entropy"
            setTextColor(color)
        }
        secureBadge?.apply {
            text = "\u25cf ${label.uppercase(Locale.ROOT)}"
            setTextColor(color)
        }
    }

    // ---------- checker ----------

    private fun showChecker() {
        val scroll = ScrollView(this).apply {
            isFillViewport = true
            isVerticalScrollBarEnabled = false
            isHorizontalScrollBarEnabled = false
        }

        val root = column().apply {
            setPadding(dp(16), dp(10), dp(16), dp(12))
            setBackgroundColor(bg)
        }
        applySystemBarInsets(root, intArrayOf(dp(16), dp(10), dp(16), dp(12)))
        scroll.addView(root, ViewGroup.LayoutParams(-1, -2))

        val header = FrameLayout(this)
        header.addView(
            centered("Check a password", 19, Color.WHITE, true),
            FrameLayout.LayoutParams(-1, -1, Gravity.CENTER)
        )
        val back = button("\u2190", false).apply {
            textSize = 18f
            minimumWidth = dp(42)
            setPadding(0, 0, 0, 0)
            contentDescription = "Back to the generator"
            background = shape(darkGrey, 12)
        }
        header.addView(
            back,
            FrameLayout.LayoutParams(dp(42), dp(38), Gravity.START or Gravity.CENTER_VERTICAL)
        )
        back.setOnClickListener { showGenerator() }
        root.addView(header, params(-1, dp(42)))

        addGap(root, 4)
        root.addView(
            text(
                "Score a password you already use. It stays on this device.",
                12, Color.LTGRAY, false
            )
        )

        addGap(root, 12)
        val inputCard = card()
        root.addView(inputCard)

        val input = EditText(this).apply {
            hint = "Type or paste a password"
            setHintTextColor(Color.GRAY)
            setTextColor(Color.WHITE)
            textSize = 16f
            typeface = Typeface.MONOSPACE
            isSingleLine = true
            inputType = InputType.TYPE_CLASS_TEXT or
                InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
            backgroundTintList = ColorStateList.valueOf(RED)
            setPadding(dp(8), dp(8), dp(8), dp(8))
        }
        inputCard.addView(input)

        addGap(root, 10)
        val verdictCard = card()
        root.addView(verdictCard)

        val verdict = text("Type something to begin", 17, Color.LTGRAY, true)
        verdictCard.addView(verdict)

        addGap(verdictCard, 4)
        val bits = text("", 12, Color.LTGRAY, false)
        verdictCard.addView(bits)

        addGap(verdictCard, 10)
        val meter = Segments(this, darkGrey)
        verdictCard.addView(meter.row, params(-1, dp(8)))

        addGap(verdictCard, 10)
        val crack = text("", 12, Color.WHITE, false)
        verdictCard.addView(crack)

        input.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(editable: Editable?) {
                paintCheckerMeter(editable?.toString() ?: "", verdict, bits, crack, meter)
            }
        })

        addGap(root, 12)
        root.addView(text("WHAT TO IMPROVE", 11, Color.LTGRAY, true))

        addGap(root, 6)
        val checks = card()
        root.addView(checks)

        val labels = arrayOf(
            "At least 12 characters",
            "Upper and lower case",
            "At least one number",
            "At least one symbol",
            "Not a common or predictable password"
        )
        val rows = Array(labels.size) {
            text("\u2717  ${labels[it]}", 12, Color.GRAY, false).also { r ->
                checks.addView(r)
            }
        }

        input.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(editable: Editable?) {
                val passed = checkerChecks(editable?.toString() ?: "")
                for (i in rows.indices) {
                    rows[i].text = "${if (passed[i]) "\u2713" else "\u2717"}  ${labels[i]}"
                    rows[i].setTextColor(
                        if (passed[i]) Color.rgb(52, 211, 153) else Color.GRAY
                    )
                }
            }
        })

        addGap(root, 14)
        val toGenerator = button("Back to the generator", false)
        root.addView(toGenerator, params(-1, dp(46)))
        toGenerator.setOnClickListener { showGenerator() }

        addGap(root, 8)
        root.addView(
            centered(
                "Nothing you type is saved, logged or sent anywhere.",
                11, Color.GRAY, false
            ),
            params(-1, dp(24))
        )

        setContentView(scroll)
    }

    private fun checkerChecks(value: String): BooleanArray {
        val lower = value.lowercase(Locale.ROOT)
        var hasUpper = false
        var hasLower = false
        var hasDigit = false
        var hasSymbol = false
        for (c in value) {
            when {
                c.isUpperCase() -> hasUpper = true
                c.isLowerCase() -> hasLower = true
                c.isDigit() -> hasDigit = true
                else -> hasSymbol = true
            }
        }
        return booleanArrayOf(
            value.length >= 12,
            hasUpper && hasLower,
            hasDigit,
            hasSymbol,
            !COMMON.contains(lower) && !COMMON.contains(stripEnds(value))
        )
    }

    private fun paintCheckerMeter(
        value: String,
        verdict: TextView,
        bits: TextView,
        crack: TextView,
        meter: Segments
    ) {
        val inactive = darkGrey
        if (value.isEmpty()) {
            verdict.text = "Type something to begin"
            verdict.setTextColor(Color.LTGRAY)
            bits.text = ""
            crack.text = ""
            meter.bars.forEach { it.setBackgroundColor(inactive) }
            return
        }

        val passed = checkerChecks(value)
        val lengthOk = passed[0]
        val caseOk = passed[1]
        val digitOk = passed[2]
        val symbolOk = passed[3]
        val unique = passed[4]

        // Estimate the alphabet the password actually draws from.
        var alphabet = 0
        if (caseOk) alphabet += 26
        else if (value.any { it.isLetter() }) alphabet += 26
        if (digitOk) alphabet += 10
        if (symbolOk) alphabet += 19
        if (alphabet == 0) alphabet = 26

        // Repetition and padding make a password far easier than length suggests.
        val allSame = value.all { it == value[0] }
        val stripped = stripEnds(value).length <= 3 && value.length > 6
        var entropy = value.length * (Math.log(alphabet.toDouble()) / Math.log(2.0))
        if (stripped) entropy *= 0.55
        if (allSame) entropy = minOf(entropy, 12.0)

        val strength: Int
        val label: String
        val color: Int
        when {
            !unique || entropy < 40 -> {
                strength = 1; label = "Very weak"; color = Color.rgb(220, 38, 38)
            }
            entropy < 60 || !lengthOk -> {
                strength = 2; label = "Weak"; color = Color.rgb(244, 63, 94)
            }
            entropy < 80 -> {
                strength = 3; label = "Fair"; color = Color.rgb(245, 158, 11)
            }
            entropy < 100 -> {
                strength = 4; label = "Good"; color = Color.rgb(132, 204, 22)
            }
            else -> {
                strength = 4; label = "Strong"; color = Color.rgb(52, 211, 153)
            }
        }

        verdict.text = label
        verdict.setTextColor(color)
        bits.text = "${value.length} characters \u00b7 about ${Math.round(entropy)} bits of entropy"
        crack.text = "At 10 billion guesses a second: ${crackTime(entropy)}"

        for (i in meter.bars.indices) {
            meter.bars[i].setBackgroundColor(if (i < strength) color else inactive)
        }
    }

    /** Trim padding so "password123!" still counts as common. */
    private fun stripEnds(value: String): String {
        var start = 0
        var end = value.length
        while (start < end && !value[start].isLetterOrDigit()) start++
        while (end > start && !value[end - 1].isLetterOrDigit()) end--
        val core = value.substring(start, end).lowercase(Locale.ROOT)
        // Drop trailing digit padding ("password" + "1234").
        var cut = core.length
        while (cut > 0 && core[cut - 1].isDigit()) cut--
        return core.substring(0, cut)
    }

    private fun crackTime(entropy: Double): String {
        // Average guesses to exhaust half the keyspace at 10 billion guesses/s.
        val seconds = Math.pow(2.0, entropy - 1) / 1e10
        if (seconds < 1) return "instantly"
        if (seconds < 60) return String.format(Locale.ROOT, "%.0f seconds", seconds)
        val minutes = seconds / 60
        if (minutes < 60) return String.format(Locale.ROOT, "%.0f minutes", minutes)
        val hours = minutes / 60
        if (hours < 24) return String.format(Locale.ROOT, "%.0f hours", hours)
        val days = hours / 24
        if (days < 365) return String.format(Locale.ROOT, "%.0f days", days)
        val years = days / 365
        if (years < 1000) return String.format(Locale.ROOT, "%.0f years", years)
        if (years < 1e6) return String.format(Locale.ROOT, "%.0f thousand years", years / 1000)
        if (years < 1e9) return String.format(Locale.ROOT, "%.0f million years", years / 1e6)
        return "longer than the age of the universe"
    }

    // ---------- actions ----------

    private fun toggleVisibility() {
        if (password.isEmpty()) {
            Toast.makeText(this, "Generate a password first", Toast.LENGTH_SHORT).show()
            return
        }
        visible = !visible
        showPasswordText()
    }

    private fun copyPassword() {
        if (password.isEmpty()) {
            Toast.makeText(this, "Generate a password first", Toast.LENGTH_SHORT).show()
            return
        }
        val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("Password", password))
        Toast.makeText(this, "Password copied", Toast.LENGTH_SHORT).show()
    }

    /** A 4-segment strength meter. */
    private class Segments(context: Context, inactive: Int) {
        val row = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
        val bars = Array(4) { i ->
            View(context).apply {
                setBackgroundColor(inactive)
                val lp = LinearLayout.LayoutParams(0, -1, 1f)
                if (i > 0) lp.leftMargin = 6
                row.addView(this, lp)
            }
        }
    }

    companion object {
        private val RED = Color.rgb(232, 23, 77)
        private const val SIMILAR = "O0Il1"

        private fun withoutSimilar(chars: String): String =
            chars.filter { SIMILAR.indexOf(it) < 0 }

        // Passwords that show up at the top of every leaked-password list.
        private val COMMON = setOf(
            "123456", "12345678", "123456789", "1234567890", "password", "abc123",
            "qwerty", "qwerty123", "1q2w3e4r", "qazwsx", "zaq12wsx", "asdfgh",
            "asdfghjkl", "iloveyou", "princess", "monkey", "dragon", "football",
            "baseball", "superman", "batman", "starwars", "trustno1", "sunshine",
            "freedom", "whatever", "letmein", "master", "admin", "login",
            "passw0rd", "hello", "charlie", "donald", "secret", "test", "host",
            "app"
        )
    }
}
