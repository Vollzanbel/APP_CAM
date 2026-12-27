package com.retrocam.app

import android.Manifest
import android.accessibilityservice.AccessibilityServiceInfo
import android.app.Activity
import android.app.Application
import android.app.Instrumentation
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Shader
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.MediaStore
import android.util.Log
import android.view.InputDevice
import android.view.MotionEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.retrocam.app.assistant.AssistantSession
import com.retrocam.app.assistant.AssistantState
import com.retrocam.app.assistant.FoundThing
import com.retrocam.app.assistant.LiveReader
import com.retrocam.app.assistant.OwnThings
import com.retrocam.app.assistant.Pixels
import com.retrocam.app.assistant.SharedRecognizer
import com.retrocam.app.assistant.Spot
import com.retrocam.app.assistant.StyleAssistant
import com.retrocam.app.camera.ProMath
import com.retrocam.app.edit.Framing
import com.retrocam.app.effects.CaptureProcessor
import com.retrocam.app.recipe.ColorGrade
import com.retrocam.app.recipe.FinalRecipe
import com.retrocam.app.recipe.RecipeRepository
import com.retrocam.app.storage.BitmapScaler
import com.retrocam.app.storage.GalleryItem
import com.retrocam.app.storage.GalleryRepository
import com.retrocam.app.storage.PhotoSaver
import com.retrocam.app.touch.PhoneTouch
import com.retrocam.app.ui.FeatureTip
import com.retrocam.app.ui.kit.Feel
import com.retrocam.app.video.Darkroom
import com.retrocam.app.video.LabJob
import com.retrocam.app.video.LabOrder
import com.retrocam.app.video.VideoNotes
import com.retrocam.app.video.VideoOrder
import com.retrocam.app.video.VideoShape
import com.retrocam.app.video.VideoSize
import com.retrocam.app.video.VideoThemes
import com.retrocam.app.video.VideoWords
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.math.abs
import kotlin.math.sqrt
import kotlinx.coroutines.runBlocking
import org.json.JSONObject

/**
 * Runs the real app on an Android device or emulator, which unit tests cannot do: native image recognition,
 * face detection, OpenGL, and video codecs. The argument `part` picks one of three. "pictures" shows the
 * assistant the pictures from the `photos` folder of the test assets; the part of a file name before the first
 * underscore is the expected purpose. "screen" uses the camera the way a person does and keeps a picture of every
 * screen. "video" films, plays, and edits, and looks into every file that comes out. See device-check.yml.
 */
class DeviceCheck : Instrumentation() {

    private val report = StringBuilder()
    private val problems = ArrayList<String>()
    private var part: String? = null
    private val catalog by lazy { RecipeRepository.loadFromAssets(targetContext.assets) }
    private val gallery by lazy { GalleryRepository(targetContext) }

    override fun onCreate(arguments: Bundle?) {
        super.onCreate(arguments)
        part = arguments?.getString("part")
        start()
    }

    override fun onStart() {
        super.onStart()
        runCatching {
            checkOffline()
            if (runs("pictures")) {
                checkDeveloping()
                checkCutting()
                checkRecognition()
                checkAssistant()
            }
            if (runs("screen")) checkScreen()
            if (runs("video")) checkVideo()
        }.onFailure { problems += Log.getStackTraceString(it) }
        val text = report.toString() + if (problems.isEmpty()) "RESULT OK" else "RESULT FAILED\n" + problems.joinToString("\n")
        finish(if (problems.isEmpty()) Activity.RESULT_OK else Activity.RESULT_CANCELED, Bundle().apply { putString("report", "\n$text\n") })
    }

    private fun runs(name: String) = part == null || part == name

    /** Goes into the report and at once into the device log, which is all that is left when the device stops. */
    private fun say(line: String) {
        Log.i(TAG, line)
        report.appendLine(line)
    }

    private fun checkOffline() {
        val info = targetContext.packageManager.getPackageInfo(targetContext.packageName, PackageManager.GET_PERMISSIONS)
        val network = info.requestedPermissions.orEmpty().filter { "INTERNET" in it || "NETWORK" in it }
        if (network.isNotEmpty()) problems += "The app asks for $network"
        say("permissions: ${info.requestedPermissions.orEmpty().joinToString { it.substringAfterLast('.') }}")
    }

    /** Gives painted pictures of every size a look. They run from black on the left to white on the right, and so must the photos. */
    private fun checkDeveloping() {
        val looks = listOf("plain" to FinalRecipe(), "graded" to FinalRecipe(clarity = 0.4f, grade = ColorGrade(contrast = 0.3f, vibrance = 0.4f)))
        val processor = CaptureProcessor(targetContext)
        for ((width, height) in listOf(640 to 480, 1856 to 1392, 4000 to 3000)) {
            val painted = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            val light = LinearGradient(0f, 0f, width.toFloat(), 0f, Color.BLACK, Color.WHITE, Shader.TileMode.CLAMP)
            Canvas(painted).drawPaint(Paint().apply { shader = light })
            for ((name, recipe) in looks) {
                val started = SystemClock.elapsedRealtime()
                val result = runCatching { processor.open(painted).use { it.render(recipe) } }
                val lights = result.map { it.lights() }
                say("developing $width x $height $name: ${lights.getOrElse { it.message }} after ${SystemClock.elapsedRealtime() - started} ms")
                if (lights.getOrNull()?.let { it.first < 40 && it.last > 200 } != true) problems += "A $name photo of $width x $height is developed wrong"
                result.getOrNull()?.recycle()
            }
            painted.recycle()
        }
    }

    /** Cuts and turns a picture with another colour in every corner, as the edit screen does. */
    private fun checkCutting() {
        val colours = linkedMapOf("red" to Color.RED, "green" to Color.GREEN, "blue" to Color.BLUE, "white" to Color.WHITE)
        val painted = Bitmap.createBitmap(400, 300, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(painted)
        colours.values.forEachIndexed { place, colour ->
            canvas.drawRect((place % 2) * 200f, (place / 2) * 150f, (place % 2 + 1) * 200f, (place / 2 + 1) * 150f, Paint().apply { color = colour })
        }

        /** From the upper left corner clockwise; the very last pixels must be covered as well. */
        fun Bitmap.corners() = listOf(0 to 0, width - 1 to 0, width - 1 to height - 1, 0 to height - 1).map { (x, y) -> colours.entries.firstOrNull { it.value == getPixel(x, y) }?.key }
        val cuts = listOf(
            Triple("turned", Framing.WHOLE.quarterTurned(), listOf("blue", "red", "green", "white")),
            Triple("mirrored", Framing.WHOLE.turnedOver(), listOf("green", "red", "blue", "white")),
            Triple("tilted", Framing.WHOLE.tilted(8f), listOf("red", "green", "white", "blue")),
            Triple("cut", Framing(x = 0.2f, y = 0.2f, shape = 1f, zoom = 4f), listOf("red", "red", "red", "red")),
        )
        for ((name, framing, wanted) in cuts) {
            val kept = BitmapScaler.framed(painted, framing)
            val seen = kept.corners()
            say("cutting $name: ${kept.width} x ${kept.height}, corners $seen")
            val size = framing.size(painted.width, painted.height)
            if (seen != wanted || kept.width != size.width || kept.height != size.height) problems += "A $name picture has the corners $seen instead of $wanted"
        }
        if (BitmapScaler.framed(painted, Framing.WHOLE) !== painted) problems += "A photo that is not cut is copied"
    }

    /** The pictures that are part of the app, against the answers the same model gave where it was made. */
    private fun checkRecognition() {
        val expected = JSONObject(context.assets.open("expected.json").bufferedReader().use { it.readText() })
        val times = ArrayList<Long>()
        for (name in expected.keys()) {
            val wanted = expected.getJSONObject(name)
            val id = targetContext.resources.getIdentifier(name, "drawable", targetContext.packageName)
            val picture = BitmapFactory.decodeResource(targetContext.resources, id, BitmapFactory.Options().apply { inScaled = false }) ?: error("$name is missing")
            val started = SystemClock.elapsedRealtime()
            val (seen, vocabulary) = runBlocking { SharedRecognizer.use(targetContext) { it.look(Pixels.of(picture)) to it.vocabulary } } ?: error("The recognition does not work")
            times += SystemClock.elapsedRealtime() - started
            val things = wanted.getJSONObject("things")
            val words = things.keys().asSequence().toList()
            val off = words.maxOf { word -> abs(seen.things[vocabulary.things.indexOfFirst { it.word == word }] - things.getDouble(word).toFloat()) }
            val direction = wanted.getJSONArray("direction").let { list -> FloatArray(list.length()) { list.getDouble(it).toFloat() } }
            val alike = likeness(seen.direction, direction)
            say("recognition $name: ${words.first()}, off by at most ${(off * 100).toInt()} points, direction the same to ${"%.3f".format(alike)}")
            if (off > 0.15f || alike < 0.95f) problems += "The recognition sees something else in $name than where it was made"
        }
        say("recognition: ${times.first()} ms with opening the model, then ${times.drop(1).joinToString()} ms")
    }

    /** 1 when both point the same way as far as [short] goes. */
    private fun likeness(long: FloatArray, short: FloatArray): Float {
        var both = 0f
        var first = 0f
        var second = 0f
        for (i in short.indices) {
            both += long[i] * short[i]
            first += long[i] * long[i]
            second += short[i] * short[i]
        }
        return both / sqrt(first * second)
    }

    private fun checkAssistant() {
        val files = context.assets.list("photos").orEmpty()
        if (files.isEmpty()) problems += "No pictures to check"
        var right = 0
        lateinit var session: AssistantSession
        runOnMainSync { session = AssistantSession(targetContext.applicationContext as Application) }
        for ((index, name) in files.withIndex()) {
            val picture = context.assets.open("photos/$name").use { BitmapFactory.decodeStream(it) } ?: error("$name cannot be read")
            // The assistant keeps its picture for itself and lets go of it when it is done.
            val live = if (index == 0) picture.copy(Bitmap.Config.ARGB_8888, false) else null
            val started = SystemClock.elapsedRealtime()
            runOnMainSync { session.startWithCamera(picture, catalog) }
            val first = waitFor(session) { it.suggestions.isNotEmpty() || it.error != null }
            val firstMillis = SystemClock.elapsedRealtime() - started
            val scene = first.scene
            val reading = scene?.reading
            if (first.error != null || scene == null || reading == null) {
                problems += "$name: ${first.error ?: "the recognition does not work"}"
                continue
            }
            val expected = name.substringBefore('_')
            val guess = first.mainGoal?.name?.lowercase()
            if (guess == expected) right++
            say("$name -> $guess${if (guess == expected) "" else " (WRONG)"} | ${scene.content} | faces ${scene.faces.size}")
            say("   things: ${reading.things.named()} | maybe ${reading.maybe.named()} | ${reading.manner.named()}")
            say("   areas: ${reading.areas.joinToString { "${it.word} ${it.percent}" }} | main ${reading.main?.let { "${it.thing.word} ${it.thing.percent}, ${(it.share * 100).toInt()}% of the picture" }}")
            say("   looks: ${first.suggestions.take(3).joinToString { it.combo.displayName }} after $firstMillis ms, waiting ${first.waiting}")
            if (live != null) {
                checkRemaining(session)
                checkLessons(session)
                checkLive(live)
            }
        }
        say("purpose right: $right of ${files.size}")
    }

    /** The promising looks are tried by themselves, or once the user asks for them. After that there are a few more to ask for. */
    private fun checkRemaining(session: AssistantSession) {
        var state = waitFor(session) { it.step == null }
        if (state.pictures.size < StyleAssistant.LOOKS) {
            runOnMainSync { session.tryRemaining() }
            state = waitFor(session) { it.step == null && it.pictures.size >= StyleAssistant.LOOKS }
        }
        val more = state.waiting?.count ?: 0
        val wanted = state.pictures.size + more
        runOnMainSync { session.tryRemaining() }
        state = waitFor(session) { it.step == null && it.pictures.size >= wanted }
        say("   looks tried: ${state.pictures.size} of ${state.lookCount}, the last $more on request, suggestions ${state.suggestions.size}")
        if (more == 0 || state.suggestions.size != wanted) problems += "Only ${state.suggestions.size} of $wanted looks were tried"
    }

    private fun List<FoundThing>.named() = joinToString { "${it.word} ${it.percent}" }

    /**
     * A part of the picture can be asked about, a name the user gives is used at once, and it can be taken back.
     * The part on the screen may have left a name of its own on the same phone.
     */
    private fun checkLessons(session: AssistantSession) {
        runOnMainSync { session.ask(Spot(0.5f, 0.5f)) }
        val asked = waitFor(session) { it.question?.answer != null }
        say("   in the middle: ${asked.question?.answer?.headline?.let { "${it.word} ${it.percent}" }}")
        runOnMainSync {
            session.ask(null)
            session.teach(LESSON)
        }
        val taught = waitFor(session) { state -> state.ownNames.any { it.word == LESSON } }
        say("   taught: ${taught.scene?.reading?.things.orEmpty().named()}")
        if (taught.scene?.reading?.things?.firstOrNull()?.word != LESSON) problems += "The name the user gave is not used"
        runOnMainSync { session.forget(LESSON) }
        val forgotten = waitFor(session) { state -> state.ownNames.none { it.word == LESSON } }
        if (forgotten.scene?.reading?.things.orEmpty().any { it.word == LESSON }) problems += "The name the user gave cannot be taken back"
    }

    /** The same picture several times, as the AI mode does with the camera, and at last with a finger on it. */
    private fun checkLive(picture: Bitmap) {
        val reader = LiveReader(OwnThings())
        val times = List(4) { turn ->
            val started = SystemClock.elapsedRealtime()
            val spot = if (turn < 3) null else Spot(0.5f, 0.5f)
            val seen = runBlocking { SharedRecognizer.use(targetContext) { reader.read(it, picture, spot) } }
            if (seen == null || (seen.spot == null) != (spot == null)) problems += "The live reading does not work"
            SystemClock.elapsedRealtime() - started
        }
        say("   live reading: ${times.joinToString()} ms")
    }

    /** Starts the app the way it is after its first day: with its permissions, and without the guide. */
    private fun open(): Activity {
        // Without this flag only the window with the focus can be read.
        uiAutomation.serviceInfo = uiAutomation.serviceInfo.apply { flags = flags or AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS }
        for (permission in listOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO)) uiAutomation.grantRuntimePermission(targetContext.packageName, permission)
        targetContext.getSharedPreferences("retrocam_selection", Context.MODE_PRIVATE).edit()
            .putBoolean("welcome_seen", true)
            .putBoolean("photo_result_known", true)
            // By itself the strength ring stays for three seconds, which a slow emulator can miss.
            .putBoolean("effect_dial", false)
            // The picture of the camera itself is kept as well, so an empty photo tells who lost it.
            .putBoolean("keep_original", true)
            .putStringSet("tips_seen", FeatureTip.entries.map { it.name }.toSet())
            .commit()
        val opening = MainThreadWatch().apply { start() }
        val activity = startActivitySync(Intent(targetContext, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        SystemClock.sleep(4_000)
        if (activity.isFinishing || activity.isDestroyed) problems += "The app closed by itself"
        say("app starts: ${!activity.isFinishing}")
        gone("Membuka kamera", 30)
        say("opening the camera, " + opening.finish().trim())
        return activity
    }

    private fun checkScreen() {
        val touch = PhoneTouch(targetContext)
        for (feel in Feel.entries) {
            touch.feel(feel, 1f)
            SystemClock.sleep(60)
        }
        SystemClock.sleep(600)
        touch.release()
        val activity = open()
        takePhoto("right after the start")
        keep("kamera")
        checkExposures()
        checkSeries()
        press("Kamera,")
        press("Kamera,")
        see("Tutup pilihan", 10)
        keep("daftar-kamera")
        press("Tutup pilihan")
        turn("Kamera", 3)
        press("Efek,")
        press("Efek,")
        // The one on the picture says what it is for; the big ring below only has its name.
        see("Kekuatan efek ", 20)
        keep("kekuatan-efek")
        turn("Mode kamera", MODE_TEMPLATE)
        checkLayout()
        turn("Mode kamera", MODE_PRO)
        checkProCamera()
        checkColours()
        turn("Mode kamera", MODE_AI)
        val live = see("Tekan tombol AI", 60, "Belum dikenal")
        say("AI mode says: $live")
        keep("ai")
        tap(0.5f, 0.35f)
        see("Bagian yang Anda sentuh", 30)
        keep("ai-sentuh")
        press("Minta saran AI")
        see("Yang terbaca", 60)
        see("Foto dengan gaya yang disarankan", 90)
        keep("asisten")
        scrollTo("Benar")
        press("Benar")
        scrollTo("Beri nama sendiri")
        press("Beri nama sendiri")
        write("Layar emulator")
        keep("asisten-ajari")
        press("Ajari")
        see("Dicatat: Layar emulator", 20)
        scrollTo("1 dari 1 foto benar")
        see("1 dari 1 foto benar", 10)
        scrollTo("Pakai gaya ini di kamera")
        val stalls = MainThreadWatch().apply { start() }
        press("Pakai gaya ini di kamera")
        try {
            see("Ambil foto", 40)
        } finally {
            say(stalls.finish())
        }
        press("Buka galeri")
        see("Susun foto dari HP", 20)
        SystemClock.sleep(1_500)
        keep("galeri")
        checkSearch()
        checkFraming()
        newest()?.let { press(it.recipeLabel) }
        press("Susun foto ini")
        see("Atur susunan", 20)
        // The photo is opened first.
        see("Simpan", 20)
        SystemClock.sleep(1_500)
        keep("susunan-galeri")
        press("Kembali")
        // The photo is still open.
        see("Susun foto ini", 20)
        press("Kembali")
        see("Susun foto dari HP", 20)
        press("Kembali")
        // This one lies on the back of the drum with the icons, where a screen reader has to turn it to the front.
        scrollTo("Nyalakan garis bantu")
        press("Nyalakan garis bantu")
        press("Matikan garis bantu")
        press("Pengaturan")
        see("Badan kamera", 20)
        // The page is still coming in.
        SystemClock.sleep(1_000)
        keep("pengaturan")
        if (activity.isDestroyed) problems += "The app closed while it was used"
    }

    /** Two photos on one piece of film. */
    private fun checkExposures() {
        press("Nyalakan paparan ganda")
        shoot("Ambil foto 1/2", next = "Ambil foto 2/2")
        SystemClock.sleep(1_500)
        keep("ganda")
        val before = newest()?.mediaId
        val started = SystemClock.elapsedRealtime()
        press("Ambil foto 2/2")
        val photo = awaitNew(before, 60) ?: stopHere("A photo with two exposures")
        val picture = gallery.loadPreviewBitmap(photo.uri, 1600) ?: stopHere("The picture with two exposures")
        picture("ganda-hasil").outputStream().use { picture.compress(Bitmap.CompressFormat.JPEG, 90, it) }
        say("   two exposures after ${SystemClock.elapsedRealtime() - started} ms: light ${picture.lights()}, noted ${photo.metadata?.exposures}")
        if (photo.metadata?.exposures != 2 || picture.lights().isEven) problems += "Two exposures did not become one photo"
        press("Matikan paparan ganda")
        see("Ambil foto", 10)
    }

    /** The phone takes three photos by itself. */
    private fun checkSeries() {
        press("Timer dan foto beruntun")
        press("Jumlah 3")
        press("Jeda 3 dtk")
        keep("timer")
        press("Tutup timer")
        val before = newest()?.mediaId ?: 0L
        val started = SystemClock.elapsedRealtime()
        press("Ambil foto")
        fun taken() = gallery.entries(most = 6).getOrThrow().count { it.mediaId > before }
        while (taken() < 3 && SystemClock.elapsedRealtime() - started < 90_000L) SystemClock.sleep(500)
        // Nothing more may come after the last one.
        see("Ambil foto", 20)
        SystemClock.sleep(4_000)
        say("   series: ${taken()} photos after ${SystemClock.elapsedRealtime() - started} ms")
        if (taken() != 3) problems += "A series of 3 has ${taken()} photos"
        press("Timer dan foto beruntun")
        press("Jumlah 1")
        press("Tutup timer")
    }

    /** Finds photos by how they were made, by their date, and by another photo, and lets the assistant judge one of them. */
    private fun checkSearch() {
        val all = gallery.entries().getOrThrow()
        val started = SystemClock.elapsedRealtime()
        press("Cari foto dan video")
        see("Waktu", 60)
        gone("Membaca isi foto", 240)
        say("   ${all.size} photos are known after ${SystemClock.elapsedRealtime() - started} ms")
        SystemClock.sleep(4_000)
        keep("cari-indeks")
        write("paparan ganda")
        see("1 cocok", 20)
        write("hari ini")
        see("${all.size} cocok", 20)
        SystemClock.sleep(1_500)
        keep("cari-hasil")
        // The first step back only takes the words away.
        press("Kembali")
        see("Waktu", 20)
        press("Kembali")
        see("Susun foto dari HP", 20)

        press(newest()?.recipeLabel ?: return)
        SystemClock.sleep(1_500)
        keep("penampil")
        press("Cari yang mirip foto ini")
        say("   photos like the newest one: " + see("cocok", 60, "mungkin juga", "Belum ada yang mirip"))
        SystemClock.sleep(1_500)
        keep("mirip")
        press("Kembali")
        press("Tanya AI tentang foto ini")
        see("Yang terbaca", 90)
        press("Kembali")
        see("Edit foto", 20)
        press("Kembali")
        see("Susun foto dari HP", 20)
    }

    /** Opens the newest photo for editing, turns it, cuts it to a square, and saves only that. */
    private fun checkFraming() {
        val whole = newest() ?: return
        press(whole.recipeLabel)
        press("Edit foto")
        gone("Menerapkan gaya", 60)
        press("Potong dan putar")
        press("Putar,")
        turn("Bentuk bingkai", FRAME_SQUARE)
        SystemClock.sleep(1_500)
        keep("potong")
        press("Simpan potongannya saja")
        val cut = awaitNew(whole.mediaId, 60) ?: stopHere("The cut photo")
        val picture = gallery.loadPreviewBitmap(cut.uri, 640) ?: stopHere("The picture of the cut photo")
        say("   cut photo ${picture.width} x ${picture.height}, light ${picture.lights()}, look ${cut.recipeLabel}")
        if (picture.width != picture.height || picture.lights().isEven || cut.recipeLabel != whole.recipeLabel) problems += "The cut photo is wrong"
        if (!gallery.exists(whole.uri)) problems += "The original of a cut photo is gone"
        see("Susun foto dari HP", 20)
    }

    /**
     * Two photos on white paper, with words of its own and the names of the equipment, from the list to the gallery.
     * On the way it becomes a layout of the user's own, which has to be in the list afterwards.
     */
    private fun checkLayout() {
        see("Susunan foto", 20)
        // The small pictures of the list come a moment later.
        SystemClock.sleep(2_500)
        keep("susunan")
        press("Sedang Bersantai")
        // The list lies over the ring that changes the mode.
        press("Tutup susunan foto")
        shoot("Ambil foto 1/2", next = "Ambil foto 2/2")
        keep("susunan-kamera")
        shoot("Ambil foto 2/2", next = "Atur susunan")
        press("Jadikan, Milik saya")
        write(OWN_LAYOUT)
        press("Simpan")
        see("$OWN_LAYOUT, 2 foto", 20)
        press("Tulisan")
        press("Isi, Tulis")
        write("dibuat di emulator")
        keep("susunan-tulisan")
        press("Selesai")
        press("Keterangan")
        SystemClock.sleep(600)
        keep("susunan-meja")
        val before = newest()?.mediaId
        val started = SystemClock.elapsedRealtime()
        press("Simpan")
        val saved = awaitNew(before, 60) ?: stopHere("The finished layout")
        say("   layout after ${SystemClock.elapsedRealtime() - started} ms")
        checkPage(gallery.loadPreviewBitmap(saved.uri, 1600) ?: stopHere("The picture of the layout"))
        see("Ambil foto 1/2", 20)
        press("Susunan, $OWN_LAYOUT")
        see("Ganti nama susunan ini", 20)
        SystemClock.sleep(2_500)
        keep("susunan-sendiri")
        press("Tutup susunan foto")
    }

    /** White paper around the photos, and letters printed below them. */
    private fun checkPage(page: Bitmap) {
        picture("susunan-hasil").outputStream().use { page.compress(Bitmap.CompressFormat.JPEG, 90, it) }
        val paper = page.getPixel(page.width / 50, page.height * 49 / 50).light
        val rows = page.height * 86 / 100 until page.height * 97 / 100
        val print = rows.minOf { y -> (0 until page.width).minOf { x -> page.getPixel(x, y).light } }
        val photos = Bitmap.createBitmap(page, 0, 0, page.width, page.height * 3 / 4).lights()
        say("   layout ${page.width} x ${page.height}: paper $paper, print $print, photos $photos")
        if (paper < 235 || print > 140 || photos.isEven) problems += "The finished layout is wrong"
    }

    /** Presses the shutter in a layout until the [next] thing is there. */
    private fun shoot(place: String, next: String) {
        repeat(5) {
            press(place)
            val end = SystemClock.elapsedRealtime() + 20_000L
            while (SystemClock.elapsedRealtime() < end) {
                if (roots().any { root -> root.find { next in (it.text ?: "") || next in (it.contentDescription ?: "") } != null }) return
                SystemClock.sleep(250)
            }
        }
        stopHere("\"$next\" after a photo")
    }

    /** Values set by hand, one photo that needs a camera of its own, and back to automatic. */
    private fun checkProCamera() {
        see("ISO A,", 10)
        keep("pro")
        press("S A,")
        turn("Kecepatan rana")
        see("S,", 10)
        // The other values and the light meter need a moment to follow.
        SystemClock.sleep(2_500)
        keep("pro-rana")
        val slow = takePhoto("with the slowest time").shot.shutterNs ?: 0L
        if (slow < 100_000_000L) problems += "The slowest photo took ${ProMath.formatShutter(slow)}"
        press("Kembalikan Kecepatan ke otomatis")
        val usual = takePhoto("with everything automatic again").shot.shutterNs ?: 0L
        if (usual <= 0L || usual >= slow) problems += "After the slow photo the time is ${ProMath.formatShutter(usual)}"
    }

    /** Every page with colours, and a photo that has to know its own. */
    private fun checkColours() {
        for (page in listOf("Cahaya", "Warna", "Campuran", "Roda", "Kurva", "Detail", "LUT", "Simpanan")) {
            press(page)
            if (page in listOf("Campuran", "Roda", "Kurva")) keep("pro-" + page.lowercase())
        }
        turn("Racikan warna", 4)
        SystemClock.sleep(1_500)
        keep("pro-racikan")
        val photo = takePhoto("with colours of its own")
        if (photo.metadata?.grade?.isNeutral != false) problems += "The photo does not know its colours"
        press("Alat")
        turn("Histogram", 1)
        press("Zona,")
        turn("Zona", 1)
        SystemClock.sleep(1_500)
        keep("pro-zona")
        turn("Zona", 0)
    }

    /**
     * Presses the shutter until a new photo lies in the gallery. The notes on the screen are gone after three
     * seconds, which a slow emulator can miss, so only the photo itself counts.
     */
    private fun takePhoto(what: String): GalleryItem {
        val before = newest()?.mediaId
        val started = SystemClock.elapsedRealtime()
        repeat(5) {
            press("Ambil foto")
            val photo = awaitNew(before, 20)
            if (photo != null) {
                val took = SystemClock.elapsedRealtime() - started
                val lights = gallery.loadPreviewBitmap(photo.uri, 320)?.lights()
                val original = newestOriginal()?.let { gallery.loadPreviewBitmap(it, 320) }?.lights()
                say("   photo $what after $took ms: ${photo.shot.describe()}, light $lights, from the camera $original")
                // One even area means that the picture went lost on its way. The camera of an emulator can deliver one itself.
                if (lights.isEven && !original.isEven) problems += "The photo $what is empty"
                if (original == null) problems += "The original of the photo $what is missing"
                return photo
            }
        }
        stopHere("A new photo $what")
    }

    /** Films in both modes, takes a photo meanwhile, and then plays and edits what came out. */
    private fun checkVideo() {
        val activity = open()
        turn("Mode kamera", MODE_VIDEO)
        see("Mulai merekam", 20)
        gone("Menyiapkan video", 30)
        SystemClock.sleep(1_500)
        keep("video")
        // An emulator draws and packs every picture with its processor, so it gets the smallest ones.
        press("Ukuran,")
        turn("Ukuran video", 0)
        keep("video-ukuran")
        val plain = film("with the look of the photos", 4) {
            keep("video-rekam")
            val before = newest()?.mediaId
            press("Ambil foto")
            val photo = awaitNew(before, 20)
            say("   photo while filming: ${photo?.let { gallery.loadPreviewBitmap(it.uri, 320)?.lights() }}")
            if (photo == null || photo.clip != null) problems += "No photo can be taken while a video is recorded"
            0L..0L
        }
        judge(plain, ratio = 16f / 9f, sound = true)

        press("Tema,")
        val themes = JSONObject(targetContext.assets.open(VideoThemes.PATH).bufferedReader().use { it.readText() }).getJSONArray("themes")
        turn("Tema video", (0 until themes.length()).first { themes.getJSONObject(it).getString("id") == "noir" } + 1)
        gone("Menyiapkan video", 30)
        SystemClock.sleep(1_500)
        keep("video-tema")
        val noir = film("in black and white, with a pause", 2) {
            val pausing = SystemClock.elapsedRealtime()
            press("Jeda rekaman")
            val paused = SystemClock.elapsedRealtime()
            SystemClock.sleep(8_000)
            keep("video-jeda")
            val resuming = SystemClock.elapsedRealtime()
            press("Lanjutkan rekaman")
            val resumed = SystemClock.elapsedRealtime()
            SystemClock.sleep(2_000)
            resuming - paused..resumed - pausing
        }
        val grey = judge(noir, ratio = 1.85f, sound = true)
        if ((grey.middle?.colour() ?: 0) > 40) problems += "A video in black and white has colours"
        if (noir.video.clip?.theme != "noir") problems += "The video does not know its theme"

        turn("Mode kamera", MODE_VIDEO_PRO)
        see("Mulai merekam", 20)
        gone("Menyiapkan video", 30)
        press("Format")
        press("Ukuran,")
        turn("Ukuran video", 0)
        SystemClock.sleep(1_500)
        keep("video-pro")
        val pro = film("with the desk of the professionals", 3)
        judge(pro, ratio = 16f / 9f, sound = true, fastest = 25.0)

        checkSlowMotion(plain.video)
        checkVideoGallery(plain.video)
        if (activity.isDestroyed) problems += "The app closed while it filmed"
    }

    /** A recording, and how many seconds it can have lasted at least and at most by the clock of the phone. */
    private class Take(val video: GalleryItem, val seconds: ClosedFloatingPointRange<Double>)

    /**
     * Records for about so many [seconds] and does something [meanwhile], which tells for how many milliseconds the
     * recording was held.
     */
    private fun film(what: String, seconds: Int, meanwhile: () -> LongRange = { 0L..0L }): Take {
        val starting = SystemClock.elapsedRealtime()
        press("Mulai merekam")
        see("Hentikan rekaman", 20)
        val started = SystemClock.elapsedRealtime()
        SystemClock.sleep(seconds * 1_000L)
        val held = meanwhile()
        val before = newest()?.mediaId
        val stopping = SystemClock.elapsedRealtime()
        press("Hentikan rekaman")
        val stopped = SystemClock.elapsedRealtime()
        val video = awaitNew(before, 60) ?: stopHere("A new video $what")
        say("video $what after ${SystemClock.elapsedRealtime() - stopping} ms: ${VideoWords.kind(video.clip?.order ?: VideoOrder())}")
        see("Mulai merekam", 20)
        roots().firstNotNullOfOrNull { root -> root.find { "Video tersimpan" in (it.text ?: "") } }?.let { say("   the app says: ${it.text}") }
        return Take(video, (stopping - started - held.last) / 1e3..(stopped - starting - held.first) / 1e3)
    }

    /** What lies in a file, read with the tools of Android instead of those of the app. */
    private class Filmed(val width: Int, val height: Int, val times: List<Long>, val sound: List<Long>, val middle: Bitmap?) {
        val seconds: Double get() = (times.last() - times.first()) / 1e6
        val pace: Double get() = if (times.size < 2) 0.0 else (times.size - 1) / seconds
        val longestGap: Long get() = times.zipWithNext { a, b -> b - a }.maxOrNull() ?: 0L
    }

    private fun lookInto(video: Uri): Filmed {
        fun <T> read(kind: String, use: (MediaExtractor, MediaFormat) -> T): T? {
            val extractor = MediaExtractor()
            try {
                extractor.setDataSource(targetContext, video, null)
                val track = (0 until extractor.trackCount).firstOrNull { extractor.getTrackFormat(it).getString(MediaFormat.KEY_MIME).orEmpty().startsWith(kind) } ?: return null
                extractor.selectTrack(track)
                return use(extractor, extractor.getTrackFormat(track))
            } finally {
                extractor.release()
            }
        }
        fun MediaExtractor.times() = generateSequence { sampleTime.takeIf { it >= 0L }?.also { advance() } }.toList().sorted()
        val sound = read("audio/") { extractor, _ -> extractor.times() }.orEmpty()
        val (size, times) = read("video/") { extractor, format -> (format.getInteger(MediaFormat.KEY_WIDTH) to format.getInteger(MediaFormat.KEY_HEIGHT)) to extractor.times() } ?: error("$video has no pictures")
        val reader = MediaMetadataRetriever()
        val middle = try {
            reader.setDataSource(targetContext, video)
            reader.getFrameAtTime((times.first() + times.last()) / 2, MediaMetadataRetriever.OPTION_CLOSEST)
        } finally {
            reader.release()
        }
        return Filmed(size.first, size.second, times, sound, middle)
    }

    private fun judge(take: Take, ratio: Float, sound: Boolean, fastest: Double = 61.0): Filmed = judge(take.video, ratio, take.seconds, sound, fastest)

    private fun judge(video: GalleryItem, ratio: Float, seconds: ClosedFloatingPointRange<Double>, sound: Boolean, fastest: Double = 61.0): Filmed {
        val file = lookInto(video.uri)
        val lights = file.middle?.lights()
        val heard = if (file.sound.isEmpty()) null else (file.sound.last() - file.sound.first()) / 1e6
        // An emulator draws only a few pictures each second, and nothing tells how long the last one lasts.
        val room = 1.0 + file.longestGap / 1e6
        val wanted = "${"%.1f".format(seconds.start)} to ${"%.1f".format(seconds.endInclusive)} s"
        say("   ${file.width} x ${file.height}, ${"%.1f".format(file.seconds)} s of $wanted, ${file.times.size} pictures (${"%.1f".format(file.pace)} each second, longest gap ${file.longestGap / 1000} ms), sound ${heard?.let { "%.1f".format(it) }} s, light $lights, look ${video.recipeLabel}")
        file.middle?.let { middle -> picture("berkas-${video.mediaId}").outputStream().use { middle.compress(Bitmap.CompressFormat.JPEG, 88, it) } }
        val shape = maxOf(file.width, file.height) / minOf(file.width, file.height).toFloat()
        if (abs(shape - ratio) > 0.03f) problems += "A video has the shape $shape instead of $ratio"
        if (file.seconds !in seconds.start - room..seconds.endInclusive + room) problems += "A video lasts ${file.seconds} s instead of $wanted"
        if (file.times.size < 5 || file.times.zipWithNext().any { (a, b) -> b <= a }) problems += "The pictures of a video are not in order: ${file.times.take(8)}"
        if (file.pace > fastest) problems += "A video has ${file.pace} pictures each second"
        if (lights.isEven) problems += "A video shows nothing"
        if (video.metadata == null || video.clip?.order == null) problems += "A video does not know how it was made"
        if (abs(video.entry.lengthMs / 1_000.0 - file.seconds) > room) problems += "The gallery says a video lasts ${video.entry.lengthMs} ms"
        if (!sound && heard != null) problems += "A video has sound that does not belong to it"
        if (sound && heard == null) problems += "A video has no sound"
        if (sound && heard != null && abs(heard - file.seconds) > room) problems += "The sound lasts $heard s and the pictures ${file.seconds} s"
        if (sound && heard != null && heard !in seconds.start - 1.0..seconds.endInclusive + 1.0) problems += "The sound lasts $heard s instead of $wanted"
        return file
    }

    /** What follows after a recording with 120 or 240 pictures per second. The camera of an emulator is too slow for that, so a usual video takes its place. */
    private fun checkSlowMotion(source: GalleryItem) {
        val length = lookInto(source.uri).seconds
        val darkroom = Darkroom.of(targetContext)
        val roll = darkroom.newRoll()
        targetContext.contentResolver.openInputStream(source.uri)!!.use { input -> roll.outputStream().use { input.copyTo(it) } }
        val before = newest()?.mediaId
        val started = SystemClock.elapsedRealtime()
        val order = VideoOrder(size = VideoSize.HD, rate = 60, speed = 0.5f, shape = VideoShape.SQUARE)
        val work = LabOrder(order = order, dateStamp = true, day = 261226, notes = VideoNotes(look = source.metadata, order = order))
        darkroom.develop(LabJob(Uri.fromFile(roll).toString(), work, isRecording = true))
        val slow = awaitNew(before, 180) ?: stopHere("The slow motion")
        say("slow motion after ${SystemClock.elapsedRealtime() - started} ms")
        judge(slow, ratio = 1f, seconds = length * 2..length * 2, sound = false)
        SystemClock.sleep(1_000)
        if (roll.exists()) problems += "The recording still takes up room after its video was made"
    }

    /** Finds the video among the others, plays it, and makes a new one from it. */
    private fun checkVideoGallery(source: GalleryItem) {
        press("Buka galeri")
        see("Edit dari HP", 20)
        SystemClock.sleep(2_500)
        keep("galeri-video")
        press("Video ${VideoWords.clock(source.entry.lengthMs * 1_000_000L)}, ${source.recipeLabel}")
        press("Putar video")
        SystemClock.sleep(2_500)
        keep("video-putar")
        val place = see("Garis waktu video", 10)
        if ("0:00 dari" in place) problems += "The video does not play"
        press("Edit video")
        see("Tema video", 20)
        gone("Membuka video", 30)
        keep("video-edit-tema")
        press("Sinematik Malam")
        press("Tutup tema")
        SystemClock.sleep(1_500)
        keep("video-edit")
        press("Format")
        keep("video-edit-format")
        val before = newest()?.mediaId
        val started = SystemClock.elapsedRealtime()
        press("Simpan sebagai video baru")
        see("Edit dari HP", 20)
        keep("galeri-mengembangkan")
        val edited = awaitNew(before, 180) ?: stopHere("The edited video")
        say("edited video after ${SystemClock.elapsedRealtime() - started} ms")
        val length = lookInto(source.uri).seconds
        judge(edited, ratio = 1.85f, seconds = length..length, sound = true)
        if (edited.clip?.theme != "sinematik_malam") problems += "The edited video does not know its theme"
        if (!gallery.exists(source.uri)) problems += "The original of an edited video is gone"
        see("Video baru tersimpan", 20)
    }

    /** How far the colours of a picture are from grey at most, leaving out a few odd places. */
    private fun Bitmap.colour(): Int {
        val places = (0 until SPOTS * SPOTS).map { spot -> getPixel((spot % SPOTS) * (width - 1) / (SPOTS - 1), (spot / SPOTS) * (height - 1) / (SPOTS - 1)) }
        return places.map { maxOf(Color.red(it), Color.green(it), Color.blue(it)) - minOf(Color.red(it), Color.green(it), Color.blue(it)) }.sorted()[places.size * 95 / 100]
    }

    /** What comes into the gallery next, after the photo or video with the number [before]. */
    private fun awaitNew(before: Long?, seconds: Int): GalleryItem? {
        val end = SystemClock.elapsedRealtime() + seconds * 1_000L
        while (SystemClock.elapsedRealtime() < end) {
            newest()?.takeIf { it.mediaId != before }?.let { return it }
            SystemClock.sleep(250)
        }
        return null
    }

    private fun newest(): GalleryItem? = gallery.entries(most = 1).getOrThrow().firstOrNull()?.let { gallery.open(it, catalog) }

    /** The photo as the camera delivered it, kept in an album of its own. */
    private fun newestOriginal(): Uri? {
        val photos = MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        return targetContext.contentResolver.query(
            photos,
            arrayOf(MediaStore.Images.Media._ID),
            "${MediaStore.Images.Media.RELATIVE_PATH} LIKE ?",
            arrayOf("%/${PhotoSaver.ORIGINAL_ALBUM}/%"),
            "${MediaStore.Images.Media._ID} DESC",
        )?.use { if (it.moveToFirst()) ContentUris.withAppendedId(photos, it.getLong(0)) else null }
    }

    /** Darkest and lightest of many places spread over a picture. */
    private fun Bitmap.lights(): IntRange {
        val lights = (0 until SPOTS * SPOTS).map { spot -> getPixel((spot % SPOTS) * (width - 1) / (SPOTS - 1), (spot / SPOTS) * (height - 1) / (SPOTS - 1)).light }
        return lights.min()..lights.max()
    }

    private val Int.light: Int get() = (Color.red(this) * 3 + Color.green(this) * 6 + Color.blue(this)) / 10

    private val IntRange?.isEven: Boolean get() = this == null || last - first < 20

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
        Log.i(TAG, "press \"$text\"")
        // A slow emulator can redraw the screen between looking and pressing; then look again.
        repeat(8) {
            var target: AccessibilityNodeInfo? = await(text, 20)
            while (target != null && !target.isClickable) target = target.parent
            if (target?.performAction(AccessibilityNodeInfo.ACTION_CLICK) == true) {
                SystemClock.sleep(600)
                return
            }
            SystemClock.sleep(500)
        }
        problems += "\"$text\" cannot be pressed"
    }

    /** Fills the place for words that is open. */
    private fun write(text: String) {
        val words = Bundle().apply { putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text) }
        if (!awaitNode("A place for words", 20) { it.isEditable }.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, words)) problems += "\"$text\" cannot be written"
        SystemClock.sleep(600)
    }

    /** A real finger on the screen, for places a screen reader cannot point at. [u] and [v] run from 0 to 1. */
    private fun tap(u: Float, v: Float) {
        val screen = Rect().also { uiAutomation.rootInActiveWindow.getBoundsInScreen(it) }
        val began = SystemClock.uptimeMillis()
        for ((action, after) in listOf(MotionEvent.ACTION_DOWN to 0L, MotionEvent.ACTION_UP to 60L)) {
            val event = MotionEvent.obtain(began, began + after, action, screen.left + screen.width() * u, screen.top + screen.height() * v, 0)
            event.source = InputDevice.SOURCE_TOUCHSCREEN
            if (!uiAutomation.injectInputEvent(event, true)) problems += "The screen cannot be touched"
            event.recycle()
        }
        SystemClock.sleep(600)
    }

    /** Turns the ring named [ring] to [place], or to its last one, as a screen reader would. */
    private fun turn(ring: String, place: Int? = null) {
        Log.i(TAG, "turn \"$ring\" to ${place ?: "its end"}")
        val node = awaitNode("the ring \"$ring\"", 20) { it.rangeInfo != null && it.contentDescription?.toString() == ring }
        val to = Bundle().apply { putFloat(AccessibilityNodeInfo.ACTION_ARGUMENT_PROGRESS_VALUE, place?.toFloat() ?: node.rangeInfo.max) }
        if (!node.performAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SET_PROGRESS.id, to)) problems += "\"$ring\" cannot be turned"
        SystemClock.sleep(900)
    }

    /** Keeps a picture of the whole screen; the check publishes them, so the real app can be looked at. */
    private fun keep(name: String) {
        val screen = uiAutomation.takeScreenshot()
        if (screen == null) {
            say("   no picture of $name")
            return
        }
        picture(name).outputStream().use { screen.copy(Bitmap.Config.ARGB_8888, false).compress(Bitmap.CompressFormat.JPEG, 90, it) }
    }

    private fun picture(name: String) = File(File(targetContext.getExternalFilesDir(null), "check").apply { mkdirs() }, "$name.jpg")

    /** A list only builds the rows that are on the screen, so move on until [text] exists. */
    private fun scrollTo(text: String) {
        repeat(12) {
            if (roots().any { root -> root.find { text in (it.text ?: "") || text in (it.contentDescription ?: "") } != null }) return
            roots().firstNotNullOfOrNull { it.findScrollable() }?.performAction(AccessibilityNodeInfo.ACTION_SCROLL_FORWARD)
            SystemClock.sleep(700)
        }
    }

    private fun AccessibilityNodeInfo.findScrollable(): AccessibilityNodeInfo? {
        if (isScrollable) return this
        for (index in 0 until childCount) getChild(index)?.findScrollable()?.let { return it }
        return null
    }

    private fun see(text: String, seconds: Int, vararg orElse: String): String {
        val started = SystemClock.elapsedRealtime()
        val node = await(text, seconds, *orElse)
        val words = (node.text ?: node.contentDescription).toString()
        say("   saw \"$words\" after ${SystemClock.elapsedRealtime() - started} ms")
        return words
    }

    private fun await(text: String, seconds: Int, vararg orElse: String): AccessibilityNodeInfo {
        val texts = listOf(text) + orElse
        return awaitNode("\"$text\"", seconds) { node -> texts.any { it in (node.text ?: "") || it in (node.contentDescription ?: "") } }
    }

    /** Waits until [text] has left the screen. */
    private fun gone(text: String, seconds: Int) {
        val end = SystemClock.elapsedRealtime() + seconds * 1_000L
        while (roots().any { root -> root.find { text in (it.text ?: "") } != null }) {
            if (SystemClock.elapsedRealtime() > end) stopHere("The end of \"$text\"")
            SystemClock.sleep(300)
        }
    }

    private fun awaitNode(what: String, seconds: Int, wanted: (AccessibilityNodeInfo) -> Boolean): AccessibilityNodeInfo {
        val end = SystemClock.elapsedRealtime() + seconds * 1_000L
        while (SystemClock.elapsedRealtime() < end) {
            for (root in roots()) root.find(wanted)?.let { return it }
            SystemClock.sleep(150)
        }
        stopHere(what)
    }

    /** Everything after a missing [what] would fail as well, so this ends the check and says what is on the screen. */
    private fun stopHere(what: String): Nothing {
        keep("berhenti-di-sini")
        val seen = ArrayList<String>()
        for (root in roots()) {
            seen += "[${root.packageName}]"
            root.collect(seen)
        }
        error("$what did not appear. On screen: ${seen.take(60).joinToString(" | ")}")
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

    private fun AccessibilityNodeInfo.find(wanted: (AccessibilityNodeInfo) -> Boolean): AccessibilityNodeInfo? {
        if (wanted(this)) return this
        for (index in 0 until childCount) getChild(index)?.find(wanted)?.let { return it }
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

    private companion object {
        const val TAG = "DeviceCheck"
        const val SPOTS = 48
        const val LESSON = "Ajaran percobaan"
        const val OWN_LAYOUT = "Susunan emulator"

        /** Place on the ring with the shapes of a frame. */
        const val FRAME_SQUARE = 2

        /** Places on the mode ring. */
        const val MODE_AI = 0
        const val MODE_TEMPLATE = 1
        const val MODE_PRO = 3
        const val MODE_VIDEO = 4
        const val MODE_VIDEO_PRO = 5
    }
}
