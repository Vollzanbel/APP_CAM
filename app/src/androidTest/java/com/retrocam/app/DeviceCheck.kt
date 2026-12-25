package com.retrocam.app

import android.Manifest
import android.accessibilityservice.AccessibilityServiceInfo
import android.app.Activity
import android.app.Application
import android.app.Instrumentation
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import android.view.accessibility.AccessibilityNodeInfo
import com.retrocam.app.assistant.AssistantSession
import com.retrocam.app.assistant.AssistantState
import com.retrocam.app.assistant.LiveReader
import com.retrocam.app.assistant.PhotoRecognizer
import com.retrocam.app.recipe.RecipeRepository
import com.retrocam.app.sound.UiSoundPlayer
import com.retrocam.app.ui.UiSound
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/**
 * Runs the real assistant on an Android device or emulator, which unit tests cannot do: native image
 * recognition, face detection, and OpenGL. The pictures come from the `photos` folder of the test assets;
 * the part of a file name before the first underscore is the expected purpose. Afterwards it uses the
 * camera screen the way a person does. The argument `part` picks "pictures" or "screen". See
 * device-check.yml.
 */
class DeviceCheck : Instrumentation() {

    private val report = StringBuilder()
    private val problems = ArrayList<String>()
    private var part: String? = null

    override fun onCreate(arguments: Bundle?) {
        super.onCreate(arguments)
        part = arguments?.getString("part")
        start()
    }

    override fun onStart() {
        super.onStart()
        runCatching {
            checkOffline()
            if (part != "screen") checkAssistant()
            if (part != "pictures") checkScreen()
        }.onFailure { problems += Log.getStackTraceString(it) }
        val text = report.toString() + if (problems.isEmpty()) "RESULT OK" else "RESULT FAILED\n" + problems.joinToString("\n")
        finish(if (problems.isEmpty()) Activity.RESULT_OK else Activity.RESULT_CANCELED, Bundle().apply { putString("report", "\n$text\n") })
    }

    private fun checkOffline() {
        val info = targetContext.packageManager.getPackageInfo(targetContext.packageName, PackageManager.GET_PERMISSIONS)
        val network = info.requestedPermissions.orEmpty().filter { "INTERNET" in it || "NETWORK" in it }
        if (network.isNotEmpty()) problems += "The app asks for $network"
        report.appendLine("permissions: ${info.requestedPermissions.orEmpty().joinToString { it.substringAfterLast('.') }}")
    }

    private fun checkAssistant() {
        val catalog = RecipeRepository.loadFromAssets(targetContext.assets)
        val files = context.assets.list("photos").orEmpty()
        if (files.isEmpty()) problems += "No pictures to check"
        var right = 0
        lateinit var session: AssistantSession
        runOnMainSync { session = AssistantSession(targetContext.applicationContext as Application) }
        for ((index, name) in files.withIndex()) {
            val picture = context.assets.open("photos/$name").use { BitmapFactory.decodeStream(it) } ?: error("$name cannot be read")
            val labels = PhotoRecognizer.labels(picture)
            if (labels == null) problems += "$name: the recognition does not work"

            val started = SystemClock.elapsedRealtime()
            runOnMainSync { session.startWithCamera(picture, catalog) }
            val first = waitFor(session) { it.suggestions.isNotEmpty() || it.error != null }
            val firstMillis = SystemClock.elapsedRealtime() - started
            val scene = first.scene
            if (first.error != null || scene == null) {
                problems += "$name: ${first.error}"
                continue
            }
            val expected = name.substringBefore('_')
            val guess = first.mainGoal?.name?.lowercase()
            if (guess == expected) right++
            report.appendLine("$name -> $guess${if (guess == expected) "" else " (WRONG)"} | ${scene.content} | faces ${scene.faces.size}")
            report.appendLine("   things: ${scene.things.joinToString { "${it.word} ${it.percent}" }}")
            report.appendLine("   labels: ${labels.orEmpty().take(8).joinToString { "%s %.2f".format(it.text, it.confidence) }}")
            report.appendLine("   looks: ${first.suggestions.take(3).joinToString { it.combo.displayName }} after $firstMillis ms, waiting ${first.waiting}")
            if (index == 0) {
                checkRemaining(session, catalog.combos.size)
                checkLive(picture)
            }
        }
        report.appendLine("purpose right: $right of ${files.size}")
    }

    /** Every look has to be tried in the end, by itself or after the user asked for it. */
    private fun checkRemaining(session: AssistantSession, count: Int) {
        val paused = waitFor(session) { it.step == null }
        if (paused.waiting != null) runOnMainSync { session.tryRemaining() }
        val done = waitFor(session) { it.step == null && it.waiting == null && it.pictures.size == count }
        report.appendLine("   all looks: ${done.pictures.size} of $count, suggestions ${done.suggestions.size}")
        if (done.suggestions.size != count) problems += "Only ${done.suggestions.size} of $count looks were tried"
    }

    /** The same picture several times, as the AI mode does with the camera. */
    private fun checkLive(picture: android.graphics.Bitmap) = LiveReader(targetContext).use { reader ->
        val times = List(4) {
            val started = SystemClock.elapsedRealtime()
            if (reader.read(picture) == null) problems += "The live reading does not work"
            SystemClock.elapsedRealtime() - started
        }
        report.appendLine("   live reading: ${times.joinToString()} ms")
    }

    private fun checkScreen() {
        // Without this flag only the window with the focus can be read.
        uiAutomation.serviceInfo = uiAutomation.serviceInfo.apply { flags = flags or AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS }
        uiAutomation.grantRuntimePermission(targetContext.packageName, Manifest.permission.CAMERA)
        targetContext.getSharedPreferences("retrocam_selection", Context.MODE_PRIVATE).edit()
            .putBoolean("welcome_seen", true)
            .putBoolean("photo_result_known", true)
            .putStringSet("tips_seen", setOf("AI", "PRO", "TEMPLATE"))
            .commit()
        val sounds = UiSoundPlayer(enabled = true)
        for (sound in UiSound.entries) sounds.play(sound)
        SystemClock.sleep(1_000)
        sounds.release()
        val opening = MainThreadWatch().apply { start() }
        val activity = startActivitySync(Intent(targetContext, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        SystemClock.sleep(4_000)
        if (activity.isFinishing || activity.isDestroyed) problems += "The app closed by itself"
        report.appendLine("app starts: ${!activity.isFinishing}")

        // An emulator opens its camera slowly; the app then asks to wait.
        var tries = 0
        do {
            press("Ambil foto")
            val answer = see("Foto tersimpan", 40, "Tunggu sebentar", "Kamera belum siap").orEmpty()
            SystemClock.sleep(3_000)
        } while ("Foto tersimpan" !in answer && ++tries < 8)
        report.appendLine("opening the camera, " + opening.finish().trim())
        press("Nyalakan mode Pro")
        see("PRO", 10)
        press("Nyalakan mode AI")
        val live = see("Tekan tombol AI", 40, "Belum ada yang jelas")
        report.appendLine("AI mode says: $live")
        press("Minta saran AI")
        see("Yang terbaca", 60)
        see("Foto dengan gaya yang disarankan", 90)
        press("Benar")
        scrollTo("1 dari 1 foto benar")
        see("1 dari 1 foto benar", 10)
        scrollTo("Pakai gaya ini di kamera")
        val stalls = MainThreadWatch().apply { start() }
        press("Pakai gaya ini di kamera")
        try {
            see("Ambil foto", 40)
        } finally {
            report.appendLine(stalls.finish())
        }
        if (activity.isDestroyed) problems += "The app closed while it was used"
    }

    /** Finds out whether the app itself hangs, or whether the emulator is only slow to show it. */
    private class MainThreadWatch : Thread("MainThreadWatch") {
        @Volatile private var running = true
        private val main = Handler(Looper.getMainLooper())
        private val answers = ArrayList<Long>()
        private var longest = 0L
        private val busyWith = LinkedHashMap<String, Int>()

        override fun run() {
            while (running) {
                val asked = SystemClock.elapsedRealtime()
                val answered = CountDownLatch(1)
                main.post { answered.countDown() }
                while (!answered.await(300, TimeUnit.MILLISECONDS)) {
                    // The effects have their own thread; what it waits for tells who holds the graphics chip.
                    for ((thread, stack) in getAllStackTraces()) {
                        if (thread !== main.looper.thread && thread.name != "EffectEngineGL" && stack.none { "CaptureProcessor" in it.className }) continue
                        val top = stack.firstOrNull()?.let { "${it.className.substringAfterLast('.')}.${it.methodName}" }
                        val own = stack.firstOrNull { it.className.startsWith("com.retrocam") }?.let { "${it.fileName}:${it.lineNumber}" }
                        busyWith.merge("${thread.name}: $top $own", 1, Int::plus)
                    }
                }
                val took = SystemClock.elapsedRealtime() - asked
                answers += took
                longest = maxOf(longest, took)
                sleep(50)
            }
        }

        fun finish(): String {
            running = false
            join(5_000)
            val slow = answers.filter { it >= 300 }
            return "   main thread: longest wait $longest ms, ${slow.size} waits over 300 ms (${slow.sum()} ms together)" +
                busyWith.entries.sortedByDescending { it.value }.take(12).joinToString("") { "\n      ${it.value}x ${it.key}" }
        }
    }

    private fun press(text: String) {
        val node = await(text, 20) ?: return
        var target: AccessibilityNodeInfo? = node
        while (target != null && !target.isClickable) target = target.parent
        if (target?.performAction(AccessibilityNodeInfo.ACTION_CLICK) != true) problems += "\"$text\" cannot be pressed"
        SystemClock.sleep(600)
    }

    /** A list only builds the rows that are on the screen, so move down until [text] exists. */
    private fun scrollTo(text: String) {
        repeat(12) {
            if (roots().any { it.find(listOf(text)) != null }) return
            roots().firstNotNullOfOrNull { it.findScrollable() }?.performAction(AccessibilityNodeInfo.ACTION_SCROLL_FORWARD)
            SystemClock.sleep(700)
        }
    }

    private fun AccessibilityNodeInfo.findScrollable(): AccessibilityNodeInfo? {
        if (isScrollable) return this
        for (index in 0 until childCount) getChild(index)?.findScrollable()?.let { return it }
        return null
    }

    private fun see(text: String, seconds: Int, vararg orElse: String): String? {
        val started = SystemClock.elapsedRealtime()
        val node = await(text, seconds, *orElse) ?: return null
        val words = (node.text ?: node.contentDescription).toString()
        report.appendLine("   saw \"$words\" after ${SystemClock.elapsedRealtime() - started} ms")
        return words
    }

    private fun await(text: String, seconds: Int, vararg orElse: String): AccessibilityNodeInfo? {
        val end = SystemClock.elapsedRealtime() + seconds * 1_000L
        while (SystemClock.elapsedRealtime() < end) {
            for (root in roots()) root.find(listOf(text) + orElse)?.let { return it }
            SystemClock.sleep(150)
        }
        // Everything after this would fail as well, so stop here and say what is on the screen.
        val seen = ArrayList<String>()
        for (root in roots()) {
            seen += "[${root.packageName}]"
            root.collect(seen)
        }
        error("\"$text\" did not appear. On screen: ${seen.take(60).joinToString(" | ")}")
    }

    private fun roots(): List<AccessibilityNodeInfo> {
        // Compose reports changes only to real services, so a kept copy would go stale.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) uiAutomation.clearCache()
        return (listOf(uiAutomation.rootInActiveWindow) + uiAutomation.windows.map { it.root }).filterNotNull()
    }

    private fun AccessibilityNodeInfo.collect(into: MutableList<String>) {
        (text ?: contentDescription)?.let { into += it.toString() }
        for (index in 0 until childCount) getChild(index)?.collect(into)
    }

    private fun AccessibilityNodeInfo.find(texts: List<String>): AccessibilityNodeInfo? {
        if (texts.any { it in (text ?: "") || it in (contentDescription ?: "") }) return this
        for (index in 0 until childCount) getChild(index)?.find(texts)?.let { return it }
        return null
    }

    private fun waitFor(session: AssistantSession, done: (AssistantState) -> Boolean): AssistantState {
        val end = SystemClock.elapsedRealtime() + 120_000
        while (SystemClock.elapsedRealtime() < end) {
            val state = session.state
            if (done(state)) return state
            SystemClock.sleep(50)
        }
        error("The assistant did not finish: ${session.state.step} tried ${session.state.pictures.size}")
    }
}
