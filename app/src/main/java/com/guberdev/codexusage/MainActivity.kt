package com.guberdev.codexusage

import android.annotation.SuppressLint
import android.app.Activity
import android.app.AlertDialog
import android.app.StatusBarManager
import android.appwidget.AppWidgetManager
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ComponentName
import android.content.res.ColorStateList
import android.content.Intent
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.Icon
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import java.util.concurrent.Executors

@SuppressLint("SetTextI18n")
class MainActivity : Activity() {
    companion object {
        const val ACTION_CONFIRM_RESET = "com.guberdev.codexusage.action.CONFIRM_RESET"
    }

    private val executor = Executors.newSingleThreadExecutor()
    private lateinit var percentText: TextView
    private lateinit var resetText: TextView
    private lateinit var updatedText: TextView
    private lateinit var statusText: TextView
    private lateinit var progress: ProgressBar
    private lateinit var primaryTitleText: TextView
    private lateinit var weeklyBalanceCard: LinearLayout
    private lateinit var weeklyPercentText: TextView
    private lateinit var weeklyProgress: ProgressBar
    private lateinit var weeklyResetText: TextView
    private lateinit var additionalContainer: LinearLayout
    private lateinit var manualResetCountText: TextView
    private lateinit var useResetButton: Button
    private lateinit var loginButton: Button
    private lateinit var refreshButton: Button
    private lateinit var logoutButton: Button
    private lateinit var codePanel: LinearLayout
    private lateinit var codeText: TextView
    private lateinit var codeUrlText: TextView
    private lateinit var loginFeedback: TextView
    private var signInInProgress = false
    private var pendingDeviceCode: DeviceCode? = null
    @Volatile private var destroyed = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(buildContent())
        render(UsageStore(this).load())
        maybeConfirmReset(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        maybeConfirmReset(intent)
    }

    override fun onStart() {
        super.onStart()
        if (SecureTokenStore(this).load() == null) return
        RefreshCoordinator.refresh(this) { result ->
            if (!destroyed && result is RefreshResult.Success) render(result.snapshot)
        }
    }

    override fun onResume() {
        super.onResume()
        if (SecureTokenStore(this).load() != null) {
            UsageBackupJobService.schedule(this)
        }
        render(UsageStore(this).load())
    }

    override fun onDestroy() {
        destroyed = true
        executor.shutdownNow()
        super.onDestroy()
    }

    private fun buildContent(): View {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(30), dp(20), dp(40))
            setBackgroundColor(color(R.color.screen_background))
        }

        root.addView(
            ImageView(this).apply {
                setImageResource(R.mipmap.ic_launcher)
                contentDescription = "OpenAI Codex usage gauge"
                adjustViewBounds = true
            },
            LinearLayout.LayoutParams(dp(96), dp(96)).apply { gravity = Gravity.CENTER_HORIZONTAL },
        )
        root.addView(title("Codex Usage"))
        root.addView(
            bodyText("Unofficial companion for OpenAI Codex", color(R.color.text_secondary)).apply {
                gravity = Gravity.CENTER_HORIZONTAL
            },
        )
        root.addView(spacer(18))

        loginButton = actionButton("Sign in with ChatGPT") { startDeviceLogin() }
        root.addView(loginButton)
        loginFeedback = bodyText("", color(R.color.text_secondary)).apply { visibility = View.GONE }
        root.addView(loginFeedback)

        codePanel = card().apply { visibility = View.GONE }
        codePanel.addView(sectionTitle("Complete sign-in"))
        codePanel.addView(bodyText("Enter this one-time code on the sign-in page:", color(R.color.text_secondary)))
        codeText = TextView(this).apply {
            textSize = 30f
            setTextColor(color(R.color.text_primary))
            setTypeface(Typeface.MONOSPACE, Typeface.BOLD)
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(0, dp(8), 0, dp(8))
            setTextIsSelectable(true)
        }
        codePanel.addView(codeText)
        codeUrlText = bodyText("", color(R.color.text_secondary)).apply { setTextIsSelectable(true) }
        codePanel.addView(codeUrlText)
        codePanel.addView(actionButton("Open sign-in page") { pendingDeviceCode?.let(::openDeviceLogin) })
        codePanel.addView(actionButton("Copy code") { pendingDeviceCode?.let { copyLoginText("Codex sign-in code", it.userCode) } })
        codePanel.addView(actionButton("Copy sign-in link") { pendingDeviceCode?.let { copyLoginText("Codex sign-in link", it.verificationUrl) } })
        root.addView(codePanel)
        root.addView(spacer(14))

        val usageCard = card()
        primaryTitleText = sectionTitle("Current balance").apply {
            textSize = 16f
            setTextColor(color(R.color.theme_accent))
            setPadding(0, 0, 0, dp(2))
        }
        usageCard.addView(primaryTitleText)
        percentText = TextView(this).apply {
            text = "—"
            textSize = 48f
            setTextColor(color(R.color.text_primary))
            setTypeface(typeface, Typeface.BOLD)
            gravity = Gravity.CENTER_HORIZONTAL
        }
        usageCard.addView(percentText)
        progress = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100
            progress = 0
            progressTintList = ColorStateList.valueOf(color(R.color.theme_accent))
            progressBackgroundTintList = ColorStateList.valueOf(color(R.color.screen_background))
        }
        usageCard.addView(
            progress,
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(16)).apply {
                topMargin = dp(14)
                bottomMargin = dp(14)
            },
        )
        resetText = bodyText("Resets —", color(R.color.text_primary))
        updatedText = bodyText("Not updated yet", color(R.color.text_secondary))
        statusText = bodyText("Not signed in", color(R.color.theme_accent))
        usageCard.addView(resetText)
        usageCard.addView(updatedText)
        usageCard.addView(statusText)
        additionalContainer = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        usageCard.addView(additionalContainer)
        root.addView(usageCard)

        weeklyBalanceCard = card().apply {
            val header = LinearLayout(this@MainActivity).apply {
                gravity = Gravity.CENTER_VERTICAL
                orientation = LinearLayout.HORIZONTAL
            }
            header.addView(
                sectionTitle("Weekly balance").apply {
                    textSize = 18f
                    setTextColor(color(R.color.text_primary))
                    setPadding(0, 0, 0, 0)
                },
                LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f),
            )
            weeklyPercentText = TextView(this@MainActivity).apply {
                text = "—"
                textSize = 20f
                setTypeface(typeface, Typeface.BOLD)
                setTextColor(color(R.color.theme_accent))
            }
            header.addView(weeklyPercentText)
            addView(header)
            weeklyProgress = ProgressBar(
                this@MainActivity,
                null,
                android.R.attr.progressBarStyleHorizontal,
            ).apply {
                max = 100
                progressTintList = ColorStateList.valueOf(color(R.color.theme_accent))
                progressBackgroundTintList = ColorStateList.valueOf(color(R.color.screen_background))
            }
            addView(
                weeklyProgress,
                LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(12)).apply {
                    topMargin = dp(12)
                },
            )
            weeklyResetText = bodyText("Resets —", color(R.color.text_secondary))
            addView(weeklyResetText)
            visibility = View.GONE
        }
        root.addView(
            weeklyBalanceCard,
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
                .apply { topMargin = dp(12) },
        )
        root.addView(spacer(14))

        val manualResetCard = card()
        manualResetCard.addView(sectionTitle("Manual resets"))
        manualResetCountText = TextView(this).apply {
            text = "0 available"
            textSize = 30f
            setTextColor(color(R.color.text_primary))
            setTypeface(typeface, Typeface.BOLD)
        }
        manualResetCard.addView(manualResetCountText)
        manualResetCard.addView(
            bodyText(
                "A banked reset immediately refreshes the usage windows reported by OpenAI.",
                color(R.color.text_secondary),
            ),
        )
        useResetButton = actionButton("Use reset") { confirmManualReset() }
        useResetButton.isEnabled = false
        manualResetCard.addView(useResetButton)
        root.addView(manualResetCard)
        root.addView(spacer(14))


        refreshButton = actionButton("Refresh now") { refreshNow() }
        root.addView(refreshButton)
        root.addView(actionButton("Add Quick Settings tile") { requestTile() })
        root.addView(actionButton("Add Home screen widget") { requestWidget() })
        logoutButton = actionButton("Sign out") { confirmLogout() }
        root.addView(logoutButton)

        return ScrollView(this).apply { addView(root) }
    }

    private fun startDeviceLogin() {
        if (signInInProgress) return
        signInInProgress = true
        setLoginFeedback("Requesting sign-in code…")
        setBusy("Requesting sign-in code…")
        executor.execute {
            try {
                val client = CodexAuthClient()
                val code = client.requestDeviceCode()
                runOnUiThread {
                    if (destroyed) return@runOnUiThread
                    pendingDeviceCode = code
                    codeText.text = code.userCode
                    codeUrlText.text = code.verificationUrl
                    codePanel.visibility = View.VISIBLE
                    val message = "Enter the code in your browser, then return here."
                    setLoginFeedback(message)
                    statusText.text = message
                }

                val deadline = System.currentTimeMillis() + 15 * 60 * 1000L
                val pending = pollUntilAuthorized(
                    deadlineMillis = deadline,
                    intervalMillis = code.intervalSeconds * 1000L,
                    onUnknownHost = {
                        if (!destroyed) runOnUiThread {
                            val message = "Waiting for network. Sign-in will resume automatically."
                            setLoginFeedback(message)
                            statusText.text = message
                        }
                    },
                ) {
                    client.pollDeviceCode(code)
                }
                if (pending == null) error("The code expired. Try again.")
                val tokens = client.exchangeCode(pending)
                SecureTokenStore(this).save(tokens)
                if (!destroyed) {
                    runOnUiThread {
                        signInInProgress = false
                        pendingDeviceCode = null
                        codePanel.visibility = View.GONE
                        loginFeedback.visibility = View.GONE
                        statusText.text = "Signed in. Refreshing usage…"
                        UsageBackupJobService.schedule(this)
                        refreshNow()
                    }
                }
            } catch (_: InterruptedException) {
                Thread.currentThread().interrupt()
            } catch (error: Throwable) {
                if (!destroyed) runOnUiThread {
                    signInInProgress = false
                    pendingDeviceCode = null
                    codePanel.visibility = View.GONE
                    val message = when (error) {
                        is HttpStatusException -> "Could not sign in (HTTP ${error.statusCode}). Try again."
                        else -> error.message?.take(160) ?: "Could not sign in. Try again."
                    }
                    setLoginFeedback(message)
                    setBusy(message, busy = false)
                }
            }
        }
    }

    private fun setLoginFeedback(message: String) {
        loginFeedback.text = message
        loginFeedback.visibility = View.VISIBLE
    }

    private fun copyLoginText(label: String, value: String) {
        getSystemService(ClipboardManager::class.java)
            .setPrimaryClip(ClipData.newPlainText(label, value))
        Toast.makeText(this, "Copied", Toast.LENGTH_SHORT).show()
    }

    private fun openDeviceLogin(code: DeviceCode) {
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(code.verificationUrl)))
        } catch (_: ActivityNotFoundException) {
            setLoginFeedback("No browser opened. Copy the sign-in link and open it in a browser on this phone or another device.")
        } catch (_: SecurityException) {
            setLoginFeedback("Android blocked the browser launch. Copy the sign-in link and open it manually.")
        }
    }

    private fun refreshNow() {
        setBusy("Refreshing…")
        RefreshCoordinator.refresh(this) { result ->
            when (result) {
                is RefreshResult.Success -> render(result.snapshot)
                is RefreshResult.Error -> statusText.text = result.message
            }
            setButtonsEnabled(true)
        }
    }

    private fun render(snapshot: UsageSnapshot?) {
        val tokens = SecureTokenStore(this).load()
        val signedIn = tokens != null
        loginButton.visibility = if (signedIn) View.GONE else View.VISIBLE
        logoutButton.visibility = if (signedIn) View.VISIBLE else View.GONE
        refreshButton.isEnabled = signedIn
        useResetButton.isEnabled = signedIn && (snapshot?.availableResetCount ?: 0) > 0
        if (!signInInProgress && (signedIn || loginFeedback.visibility != View.VISIBLE)) {
            statusText.text = tokens?.signedInText() ?: "Not signed in"
        }
        if (snapshot == null) {
            primaryTitleText.text = "Current balance"
            percentText.text = "—"
            progress.progress = 0
            progress.contentDescription = "No current balance"
            resetText.text = "Resets —"
            updatedText.text = "Not updated yet"
            additionalContainer.removeAllViews()
            weeklyBalanceCard.visibility = View.GONE
            manualResetCountText.text = "Reset count unavailable"
            return
        }
        primaryTitleText.text = UsageText.balanceTitle(snapshot.primary.windowSeconds)
        percentText.text = "${snapshot.primary.remainingPercent}%"
        progress.progress = snapshot.primary.remainingPercent
        progress.contentDescription =
            "${primaryTitleText.text}, ${snapshot.primary.remainingPercent}% remaining"
        resetText.text = "Resets ${UsageText.resetDate(snapshot.primary.resetAtEpochSeconds)}"
        updatedText.text = "Updated ${UsageText.resetDate(snapshot.fetchedAtEpochMillis / 1000L)}"
        additionalContainer.removeAllViews()
        snapshot.secondary?.let { window ->
            weeklyBalanceCard.visibility = View.VISIBLE
            weeklyPercentText.text = "${window.remainingPercent}% remaining"
            weeklyProgress.progress = window.remainingPercent.coerceIn(0, 100)
            weeklyProgress.contentDescription = "Weekly balance, ${window.remainingPercent}% remaining"
            weeklyResetText.text = "Resets ${UsageText.resetDate(window.resetAtEpochSeconds)}"
        } ?: run {
            weeklyBalanceCard.visibility = View.GONE
        }
        snapshot.additionalLimits.forEach { limit ->
            additionalContainer.addView(spacer(14))
            additionalContainer.addView(
                bodyText(limit.name ?: UsageText.featureName(limit.feature), color(R.color.theme_accent)).apply {
                    textSize = 17f
                    setTypeface(typeface, Typeface.BOLD)
                },
            )
            limit.windows.sortedBy { it.windowSeconds ?: Long.MAX_VALUE }.forEach { window ->
                additionalContainer.addView(
                    bodyText(
                        "${UsageText.windowName(window.windowSeconds)}: ${window.remainingPercent}% left · " +
                            "resets ${UsageText.resetDate(window.resetAtEpochSeconds)}",
                        color(R.color.text_primary),
                    ),
                )
            }
        }
        manualResetCountText.text = snapshot.availableResetCount?.let { count ->
            "$count ${if (count == 1) "available reset" else "available resets"}"
        } ?: "Reset count unavailable"
        snapshot.creditBalance?.let {
            additionalContainer.addView(bodyText("Credits: $it", color(R.color.text_primary)))
        }
    }

    private fun requestTile() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val manager = getSystemService(StatusBarManager::class.java)
            manager.requestAddTileService(
                ComponentName(this, CodexUsageTileService::class.java),
                "Codex Usage",
                Icon.createWithResource(this, R.drawable.ic_stat_usage),
                mainExecutor,
            ) { result ->
                Toast.makeText(this, "Tile request result: $result", Toast.LENGTH_SHORT).show()
            }
        } else {
            val quickSettingsIntent = Intent("android.settings.QUICK_SETTINGS_SETTINGS")
            val fallback = Intent(Settings.ACTION_SETTINGS)
            runCatching { startActivity(quickSettingsIntent) }
                .onFailure { startActivity(fallback) }
            Toast.makeText(this, "Drag the Codex Usage tile into active tiles", Toast.LENGTH_LONG).show()
        }
    }

    private fun requestWidget() {
        val manager = getSystemService(AppWidgetManager::class.java)
        val provider = ComponentName(this, CodexUsageWidgetProvider::class.java)
        if (manager.isRequestPinAppWidgetSupported && manager.requestPinAppWidget(provider, null, null)) {
            Toast.makeText(this, "Choose where to place the widget", Toast.LENGTH_SHORT).show()
        } else {
            Toast.makeText(this, "Add Codex Usage from your launcher's widget picker", Toast.LENGTH_LONG).show()
        }
    }

    private fun confirmLogout() {
        AlertDialog.Builder(this)
            .setTitle("Sign out of Codex Usage?")
            .setMessage("OAuth tokens will be removed only from this phone.")
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Sign out") { _, _ ->
                UsageBackupJobService.cancel(this)
                SecureTokenStore(this).clear()
                PendingResetStore(this).clear()
                UsageStore(this).clear()
                CodexUsageWidgetProvider.updateAll(this)
                render(null)
                statusText.text = "Signed out"
            }
            .show()
    }

    private fun maybeConfirmReset(intent: Intent?) {
        if (intent?.action != ACTION_CONFIRM_RESET) return
        intent.action = null
        confirmManualReset()
    }

    private fun confirmManualReset() {
        val snapshot = UsageStore(this).load()
        if (SecureTokenStore(this).load() == null) {
            Toast.makeText(this, "Sign in before using a reset", Toast.LENGTH_LONG).show()
            return
        }
        if ((snapshot?.availableResetCount ?: 0) <= 0) {
            val status = if (snapshot?.availableResetCount == null) "Reset count unavailable"
                else "No manual resets are available"
            Toast.makeText(this, status, Toast.LENGTH_LONG).show()
            return
        }
        AlertDialog.Builder(this)
            .setTitle("Use one manual reset?")
            .setMessage(
                "This immediately resets the usage windows reported by OpenAI and uses one banked reset. " +
                    "It cannot be undone.",
            )
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Use reset") { _, _ -> consumeManualReset() }
            .show()
    }

    private fun consumeManualReset() {
        setBusy("Using reset…")
        useResetButton.isEnabled = false
        executor.execute {
            val pendingStore = PendingResetStore(this)
            try {
                val tokenStore = SecureTokenStore(this)
                val original = tokenStore.load() ?: error("Sign in with ChatGPT")
                val authClient = CodexAuthClient()
                var tokens = authClient.ensureFresh(original)
                if (tokens != original) tokenStore.save(tokens)
                val requestId = pendingStore.getOrCreate()
                val response = try {
                    CodexUsageApi().consumeReset(tokens, requestId)
                } catch (error: HttpStatusException) {
                    if (error.statusCode != 401) throw error
                    tokens = authClient.refresh(tokens)
                    tokenStore.save(tokens)
                    CodexUsageApi().consumeReset(tokens, requestId)
                }
                pendingStore.clear()
                if (!destroyed) runOnUiThread {
                    statusText.text = when (response.outcome) {
                        ResetOutcome.RESET -> "Reset applied to ${response.windowsReset} usage windows. Refreshing…"
                        ResetOutcome.ALREADY_REDEEMED -> "Reset already applied. Refreshing…"
                        ResetOutcome.NOTHING_TO_RESET -> "No usage window needs a reset"
                        ResetOutcome.NO_CREDIT -> "No manual reset is available"
                    }
                    RefreshCoordinator.refresh(this) { result ->
                        if (!destroyed && result is RefreshResult.Success) render(result.snapshot)
                        setButtonsEnabled(true)
                    }
                }
            } catch (error: Throwable) {
                if (error is HttpStatusException && error.statusCode in 400..499) pendingStore.clear()
                if (!destroyed) runOnUiThread {
                    statusText.text = if (error is HttpStatusException) {
                        "Could not use reset (HTTP ${error.statusCode})"
                    } else {
                        "Reset result is unknown. Tap Use reset to retry safely."
                    }
                    setButtonsEnabled(true)
                }
            }
        }
    }

    private fun setBusy(message: String, busy: Boolean = true) {
        statusText.text = message
        setButtonsEnabled(!busy)
    }

    private fun setButtonsEnabled(enabled: Boolean) {
        loginButton.isEnabled = enabled
        refreshButton.isEnabled = enabled && SecureTokenStore(this).load() != null
        useResetButton.isEnabled = enabled && (UsageStore(this).load()?.availableResetCount ?: 0) > 0
    }

    private fun title(text: String): TextView = TextView(this).apply {
        this.text = text
        textSize = 30f
        setTextColor(color(R.color.text_primary))
        setTypeface(typeface, Typeface.BOLD)
        gravity = Gravity.CENTER_HORIZONTAL
    }

    private fun sectionTitle(text: String): TextView = TextView(this).apply {
        this.text = text
        textSize = 20f
        setTextColor(color(R.color.text_primary))
        setTypeface(typeface, Typeface.BOLD)
        setPadding(0, 0, 0, dp(10))
    }

    private fun bodyText(text: String, color: Int): TextView = TextView(this).apply {
        this.text = text
        textSize = 15f
        setTextColor(color)
        setPadding(0, dp(4), 0, dp(4))
    }

    private fun card(): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(18), dp(18), dp(18), dp(18))
        background = GradientDrawable().apply {
            setColor(color(R.color.surface))
            cornerRadius = dp(16).toFloat()
        }
        elevation = dp(2).toFloat()
    }

    private fun actionButton(text: String, onClick: () -> Unit): Button = Button(this).apply {
        this.text = text
        setOnClickListener { onClick() }
        layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT,
        ).apply { topMargin = dp(8) }
    }

    private fun spacer(heightDp: Int): View = View(this).apply {
        layoutParams = LinearLayout.LayoutParams(1, dp(heightDp))
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    private fun color(resourceId: Int): Int = getColor(resourceId)
}
