package com.retrocam.app.assistant

import android.app.Application
import android.graphics.Bitmap
import android.graphics.PointF
import android.media.FaceDetector
import android.net.Uri
import android.os.SystemClock
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.asImageBitmap
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.retrocam.app.effects.CaptureProcessor
import com.retrocam.app.recipe.ComboSpec
import com.retrocam.app.recipe.RecipeCatalog
import com.retrocam.app.recipe.RecipeCompositor
import com.retrocam.app.recipe.StyleGoal
import com.retrocam.app.storage.BitmapScaler
import com.retrocam.app.storage.PhotoImporter
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Runs the assistant on one picture and keeps the outcome until the user is back at the camera. */
class AssistantSession(application: Application) : AndroidViewModel(application) {

    private val accuracy = AccuracyStore(application)

    var state by mutableStateOf(AssistantState(tally = accuracy.load()))
        private set

    /** Photo from the phone that is being judged; null for a picture of the camera. */
    var photo: Uri? = null
        private set

    private var job: Job? = null
    private var results: List<Pair<ComboSpec, PhotoStats>> = emptyList()
    private var work: Work? = null
    private var bestBeforeChoice: String? = null

    /** One picture with the looks that were not tried on it yet. Changed on the main thread only. */
    private class Work(val picture: Bitmap, val scene: SceneReading, val catalog: RecipeCatalog) {
        val pace = WorkPace()
        val untried = catalog.combos.toMutableList()
    }

    private val subjects: SubjectCatalog? by lazy { LiveReader.loadSubjects(application) }

    /** Judges what the camera sees; null only shows the explanation. */
    fun startWithCamera(picture: Bitmap?, catalog: RecipeCatalog) {
        photo = null
        if (picture == null) {
            job?.cancel()
            results = emptyList()
            work = null
            state = AssistantState(goal = keptGoal(), tally = state.tally)
        } else {
            start(catalog, fromPhone = false) { picture }
        }
    }

    fun startWithPhoto(uri: Uri, catalog: RecipeCatalog) {
        photo = uri
        start(catalog, fromPhone = true) { PhotoImporter(getApplication()).load(uri, SOURCE_PIXELS) }
    }

    /**
     * Lets go of the picture. The camera needs the graphics chip for itself, and opening the assistant
     * from there always starts with a new picture.
     */
    fun stop() {
        job?.cancel()
        photo = null
        results = emptyList()
        work = null
        state = AssistantState(goal = keptGoal(), tally = state.tally)
    }

    /** Orders the finished looks anew; those that suit the new purpose best are tried next. */
    fun chooseGoal(goal: StyleGoal?) {
        bestBeforeChoice = state.suggestions.firstOrNull()?.combo?.displayName
        state = state.copy(goal = goal, goalNote = null)
        if (state.suggestions.isNotEmpty()) showRanking()
        if (job?.isActive != true) tryMore(all = false)
    }

    /** The user says whether the reading is right; a second tap on the same answer takes it back. */
    fun judge(correct: Boolean) {
        val kind = state.scene?.kind ?: return
        val before = state.judgedRight
        var tally = state.tally
        if (before != null) tally = tally.remove(kind, before)
        val now = correct.takeIf { it != before }
        if (now != null) tally = tally.add(kind, now)
        accuracy.save(tally)
        state = state.copy(judgedRight = now, tally = tally)
    }

    fun clearTally() {
        accuracy.save(AccuracyTally())
        state = state.copy(judgedRight = null, tally = AccuracyTally())
    }

    /** A purpose chosen for the last picture says nothing about the next one. */
    private fun keptGoal(): StyleGoal? = state.goal.takeIf { state.picture == null }

    /** Tries the looks that were left out on a slow phone. */
    fun tryRemaining() {
        if (job?.isActive != true) tryMore(all = true)
    }

    private fun tryMore(all: Boolean) {
        val open = work?.takeIf { it.untried.isNotEmpty() } ?: return
        state = state.copy(waiting = null)
        job = viewModelScope.launch {
            runCatching { withContext(Dispatchers.Default) { tryLooks(open, all) } }
            currentCoroutineContext().ensureActive()
            state = state.copy(step = null)
        }
    }

    private fun start(catalog: RecipeCatalog, fromPhone: Boolean, load: () -> Bitmap?) {
        job?.cancel()
        results = emptyList()
        work = null
        state = AssistantState(
            goal = keptGoal(),
            tally = state.tally,
            fromPhone = fromPhone,
            step = AssistantStep("Membuka foto", 0f),
            lookCount = catalog.combos.size,
        )
        job = viewModelScope.launch {
            val outcome = runCatching { withContext(Dispatchers.Default) { examine(catalog, load) } }
            currentCoroutineContext().ensureActive()
            outcome.onFailure { Log.w(TAG, "Assistant failed", it) }
            state = if (outcome.isSuccess) {
                state.copy(step = null)
            } else {
                state.copy(step = null, error = "Foto ini tidak bisa dinilai. Coba foto lain.")
            }
        }
    }

    private suspend fun examine(catalog: RecipeCatalog, load: () -> Bitmap?) {
        val source = shrink(load() ?: error("The picture cannot be read"))
        publish { copy(picture = source.asImageBitmap(), step = AssistantStep("Mengenali isi foto", 0.04f)) }
        val labels = PhotoRecognizer.labels(source)
        currentCoroutineContext().ensureActive()

        publish { copy(step = AssistantStep("Mengukur cahaya, warna, dan wajah", 0.08f)) }
        val faces = findFaces(source)
        val scene = SceneReading(
            stats = source.measure(faces),
            faces = faces,
            subjects = labels?.let { subjects?.find(it) },
            things = labels?.let { subjects?.things(it) }.orEmpty(),
        )
        val started = Work(source, scene, catalog)
        withContext(Dispatchers.Main) {
            work = started
            state = state.copy(scene = scene)
        }
        tryLooks(started, all = false)
        check(withContext(Dispatchers.Main) { results.isNotEmpty() }) { "No look could be rendered" }
    }

    /**
     * Renders look after look, the most promising first. The first few are enough for a suggestion; the
     * others follow by themselves on a quick phone and wait for the user on a slow one, unless [all] is set.
     */
    private suspend fun tryLooks(work: Work, all: Boolean) {
        val processor = CaptureProcessor(getApplication())
        val total = work.catalog.combos.size
        while (true) {
            currentCoroutineContext().ensureActive()
            // The user may choose another purpose in the meantime, so the order is looked up every time.
            val goal = withContext(Dispatchers.Main) { state.goal }
            val order = StyleAssistant.promising(work.scene, goal, work.catalog.combos)
            val combo = order.firstOrNull { it in work.untried } ?: break
            val first = order.indexOf(combo) < FIRST_LOOKS
            val left = work.untried.size
            if (!first && !all && work.pace.seconds(left) > PATIENCE_SECONDS) {
                publish { copy(step = null, waiting = WaitingLooks(left, WorkPace.describe(work.pace.seconds(left)))) }
                return
            }
            publish {
                copy(
                    step = AssistantStep(
                        text = "Mencoba ${combo.displayName} (${total - left + 1} dari $total)",
                        progress = 0.1f + 0.9f * (total - left) / total,
                        remaining = work.pace.remaining(left),
                    ),
                )
            }
            val started = SystemClock.elapsedRealtime()
            // One look that fails on this phone must not spoil the other suggestions.
            val picture = runCatching { render(processor, work.picture, combo, work.catalog) }.getOrNull()
            val stats = picture?.measure(work.scene.faces)
            work.pace.record(SystemClock.elapsedRealtime() - started)
            withContext(Dispatchers.Main) {
                work.untried -= combo
                if (picture != null && stats != null) {
                    results = results + (combo to stats)
                    state = state.copy(pictures = state.pictures + (combo.id to picture.asImageBitmap()))
                }
                // Once for the first few and once at the end, so the list does not jump while it is read.
                val firstDone = first && order.take(FIRST_LOOKS).none { it in work.untried }
                if (firstDone || work.untried.isEmpty()) showRanking()
            }
            delay(work.pace.breakMillis)
        }
    }

    private suspend fun publish(change: AssistantState.() -> AssistantState) =
        withContext(Dispatchers.Main) { state = state.change() }

    private fun showRanking() {
        val scene = state.scene ?: return
        if (results.isEmpty()) return
        val ranked = StyleAssistant.rank(scene, state.goal, results)
        state = state.copy(
            suggestions = ranked,
            advice = StyleAssistant.advise(scene, state.goal),
            goalNote = state.goal?.let { noteOn(it, ranked.first().combo.displayName) },
        )
    }

    private fun noteOn(goal: StyleGoal, best: String): String {
        val before = bestBeforeChoice
        return if (before == null || before == best) "$best paling cocok untuk ${goal.label} pada foto ini." else "Untuk ${goal.label}, saran berubah dari $before ke $best."
    }

    private fun render(processor: CaptureProcessor, source: Bitmap, combo: ComboSpec, catalog: RecipeCatalog): Bitmap {
        val recipe = RecipeCompositor.compose(
            camera = catalog.cameras.first { it.id == combo.cameraId },
            lens = catalog.lenses.first { it.id == combo.lensId },
            film = catalog.films.first { it.id == combo.filmId },
            archetypes = catalog.archetypes,
            lookTagMap = catalog.lookTagMap,
        )
        return processor.process(
            sourceBitmap = source,
            rotationDegrees = 0,
            mirrorHorizontal = false,
            viewportWidth = source.width,
            viewportHeight = source.height,
            recipe = recipe.copy(dateStampEnabled = false),
        )
    }

    private fun shrink(picture: Bitmap): Bitmap {
        val scale = (WORK_EDGE.toFloat() / maxOf(picture.width, picture.height)).coerceAtMost(1f)
        // The face finder only accepts an even width.
        val width = ((picture.width * scale).roundToInt() / 2 * 2).coerceAtLeast(2)
        val height = (picture.height * scale).roundToInt().coerceAtLeast(2)
        val small = BitmapScaler.cropTo(picture, width, height)
        if (small !== picture) picture.recycle()
        return small
    }

    private fun findFaces(picture: Bitmap): List<FaceBox> = runCatching {
        val gray = picture.copy(Bitmap.Config.RGB_565, false)
        val found = arrayOfNulls<FaceDetector.Face>(MAX_FACES)
        val count = FaceDetector(gray.width, gray.height, MAX_FACES).findFaces(gray, found)
        gray.recycle()
        found.take(count).filterNotNull().filter { it.confidence() > FaceDetector.Face.CONFIDENCE_THRESHOLD }.map { face ->
            val middle = PointF().also(face::getMidPoint)
            val eyes = face.eyesDistance()
            FaceBox(
                left = ((middle.x - eyes) / picture.width).coerceIn(0f, 1f),
                top = ((middle.y - eyes) / picture.height).coerceIn(0f, 1f),
                right = ((middle.x + eyes) / picture.width).coerceIn(0f, 1f),
                bottom = ((middle.y + eyes * 1.6f) / picture.height).coerceIn(0f, 1f),
            )
        }
    }.getOrDefault(emptyList())

    private fun Bitmap.measure(faces: List<FaceBox>): PhotoStats {
        val pixels = IntArray(width * height)
        getPixels(pixels, 0, width, 0, 0, width, height)
        return PhotoStats.of(pixels, width, height, faces)
    }

    private companion object {
        const val TAG = "AssistantSession"
        const val WORK_EDGE = 640
        const val SOURCE_PIXELS = 1_600_000L
        const val MAX_FACES = 6
        const val FIRST_LOOKS = 3

        /** Up to this long the remaining looks are tried without asking. */
        const val PATIENCE_SECONDS = 12
    }
}
