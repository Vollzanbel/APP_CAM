package com.retrocam.app

import android.app.Activity
import android.app.Application
import android.app.Instrumentation
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.os.Bundle
import android.os.SystemClock
import android.util.Log
import com.retrocam.app.assistant.AssistantSession
import com.retrocam.app.assistant.AssistantState
import com.retrocam.app.assistant.PhotoRecognizer
import com.retrocam.app.recipe.RecipeRepository

/**
 * Runs the real assistant on an Android device or emulator, which unit tests cannot do: native image
 * recognition, face detection, and OpenGL. The pictures come from the `photos` folder of the test assets;
 * the part of a file name before the first underscore is the expected purpose. See device-check.yml.
 */
class DeviceCheck : Instrumentation() {

    private val report = StringBuilder()
    private val problems = ArrayList<String>()

    override fun onCreate(arguments: Bundle?) {
        super.onCreate(arguments)
        start()
    }

    override fun onStart() {
        super.onStart()
        runCatching {
            checkOffline()
            checkAssistant()
            checkStart()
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
            report.appendLine("   labels: ${labels.orEmpty().take(8).joinToString { "%s %.2f".format(it.text, it.confidence) }}")
            report.appendLine("   looks: ${first.suggestions.take(3).joinToString { it.combo.displayName }} after $firstMillis ms, waiting ${first.waiting}")
            if (index == 0) checkRemaining(session, catalog.combos.size)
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

    private fun checkStart() {
        val activity = startActivitySync(Intent(targetContext, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        SystemClock.sleep(4_000)
        if (activity.isFinishing || activity.isDestroyed) problems += "The app closed by itself"
        report.appendLine("app starts: ${!activity.isFinishing}")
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
