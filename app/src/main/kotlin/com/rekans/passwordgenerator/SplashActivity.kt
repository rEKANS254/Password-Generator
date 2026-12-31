package com.rekans.passwordgenerator

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.view.View
import android.view.animation.DecelerateInterpolator
import android.widget.ImageView
import android.widget.TextView

/**
 * Branded liquid-reveal splash (mirrors the PK Music Player startup pattern):
 * a dark #151515 screen where the approved red PG monogram fills in like liquid,
 * then the untouched crisp logo, soft red glow, title, tagline and bottom
 * "rEKANS Labs" fade in with a gentle stagger before crossfading to MainActivity.
 *
 * Single launcher activity: finishes when opening MainActivity so back never
 * returns here, never replays when re-tapping an existing task's icon, keeps
 * remaining time across rotation, and respects system reduced-motion settings.
 */
class SplashActivity : Activity() {

    companion object {
        private const val KEY_REMAINING_MS = "pg_splash_remaining_ms"
        private const val SPLASH_DURATION_MS = 1700L
        private const val WAVE_DURATION_MS = 680L
    }

    private val handler = Handler(Looper.getMainLooper())
    private var startMain: Runnable? = null
    private var revealView: SplashLogoRevealView? = null
    private var startedAtMs: Long = 0L
    private var remainingMs: Long = SPLASH_DURATION_MS
    private var openedMain = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (!isTaskRoot) {
            finish()
            overridePendingTransition(0, 0)
            return
        }

        if (savedInstanceState != null) {
            remainingMs = savedInstanceState.getLong(KEY_REMAINING_MS, 450L)
                .coerceIn(200L, SPLASH_DURATION_MS)
        }

        val bg = Color.rgb(21, 21, 21) // #151515
        window.statusBarColor = bg
        window.navigationBarColor = bg
        if (Build.VERSION.SDK_INT >= 29) {
            window.isStatusBarContrastEnforced = false
            window.isNavigationBarContrastEnforced = false
        }

        setContentView(R.layout.activity_splash)

        // Native launch window is pure #151515 with no icon bubble: remove cleanly.
        if (Build.VERSION.SDK_INT >= 31) {
            splashScreen.setOnExitAnimationListener { splashView ->
                splashView.remove()
            }
        }

        val root = findViewById<View>(R.id.splashRoot)
        applySplashInsets(root)

        val glow = findViewById<View>(R.id.splashGlow)
        val icon = findViewById<ImageView>(R.id.splashIcon)
        val title = findViewById<TextView>(R.id.splashTitle)
        val tagline = findViewById<TextView>(R.id.splashTagline)
        val branding = findViewById<TextView>(R.id.splashBranding)
        val wave = findViewById<SplashLogoRevealView>(R.id.splashReveal)

        revealView = wave
        val reduced = reducedMotion()
        wave.setOnRevealListener {
            revealLogo(glow, icon, title, tagline, branding, wave, reduced)
        }
        wave.startStartup(WAVE_DURATION_MS)

        val delay = if (reduced) minOf(350L, remainingMs)
            else remainingMs.coerceIn(0L, SPLASH_DURATION_MS)
        startedAtMs = SystemClock.uptimeMillis()
        val task = Runnable { openMain() }
        startMain = task
        handler.postDelayed(task, delay)
    }

    private fun applySplashInsets(root: View) {
        @Suppress("DEPRECATION")
        val listener = View.OnApplyWindowInsetsListener { v, insets ->
            v.setPadding(
                insets.systemWindowInsetLeft,
                insets.systemWindowInsetTop,
                insets.systemWindowInsetRight,
                insets.systemWindowInsetBottom
            )
            insets
        }
        root.setOnApplyWindowInsetsListener(listener)
        root.requestApplyInsets()
    }

    private fun revealLogo(
        glow: View,
        icon: ImageView,
        title: TextView,
        tagline: TextView,
        branding: TextView,
        wave: SplashLogoRevealView,
        reduced: Boolean
    ) {
        if (reduced) {
            glow.alpha = 1f
            icon.alpha = 1f
            title.alpha = 1f
            tagline.alpha = 1f
            branding.alpha = 1f
            wave.visibility = View.INVISIBLE
            return
        }
        glow.animate().alpha(1f).setDuration(420L).setStartDelay(0L)
            .setInterpolator(DecelerateInterpolator()).start()
        icon.animate().alpha(1f).setDuration(420L).setStartDelay(0L)
            .setInterpolator(DecelerateInterpolator())
            .withEndAction { wave.visibility = View.INVISIBLE }
            .start()
        title.animate().alpha(1f).setDuration(360L).setStartDelay(120L)
            .setInterpolator(DecelerateInterpolator()).start()
        tagline.animate().alpha(1f).setDuration(360L).setStartDelay(180L)
            .setInterpolator(DecelerateInterpolator()).start()
        branding.animate().alpha(1f).setDuration(420L).setStartDelay(200L)
            .setInterpolator(DecelerateInterpolator()).start()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        val elapsed = SystemClock.uptimeMillis() - startedAtMs
        outState.putLong(KEY_REMAINING_MS, (remainingMs - elapsed).coerceAtLeast(200L))
        super.onSaveInstanceState(outState)
    }

    override fun onPause() {
        revealView?.setPaused(true)
        super.onPause()
    }

    override fun onResume() {
        super.onResume()
        revealView?.setPaused(false)
    }

    private fun openMain() {
        if (openedMain || isFinishing || isDestroyed) return
        openedMain = true
        startActivity(Intent(this, MainActivity::class.java))
        finish()
        if (reducedMotion()) {
            overridePendingTransition(0, 0)
        } else {
            overridePendingTransition(R.anim.splash_fade_in, R.anim.splash_fade_out)
        }
    }

    private fun reducedMotion(): Boolean = try {
        Settings.Global.getFloat(
            contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1.0f
        ) <= 0.0f
    } catch (_: Exception) {
        false
    }

    override fun onDestroy() {
        startMain?.let { handler.removeCallbacks(it) }
        startMain = null
        revealView?.stop()
        revealView = null
        super.onDestroy()
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        startMain?.let { handler.removeCallbacks(it) }
        startMain = null
        super.onBackPressed()
    }
}
