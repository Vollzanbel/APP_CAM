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
import com.retrocam.app.effects.PhotoSession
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
    private val lessons = OwnThingStore(application)

    var state by mutableStateOf(AssistantState(tally = accuracy.load(), formerTally = accuracy.loadFormer()))
        private set

    /** Every word the recognition knows, for suggestions while the user writes a name. */
    var words: List<String> = emptyList()
        private set

    /** Photo from the phone that is being judged; null for a picture of the camera. */
    var photo: Uri? = null
        private set

    private var job: Job? = null
    private var asking: Job? = null
    private var own = OwnThings()
    private var results: List<Pair<ComboSpec, PhotoStats>> = emptyList()
    private var work: Work? = null
    private var bestBeforeChoice: String? = null

    /** One picture and the looks that were tried on it. Changed on the main thread only. */
    private class Work(val picture: Bitmap, var scene: SceneReading, val catalog: RecipeCatalog, val seen: Seen?) {
        val pace = WorkPace()
        val tried = HashSet<String>()

        /** How many looks are tried for one purpose. */
        var reach = StyleAssistant.LOOKS

        /** The looks worth trying for [goal], the most promising first. */
        fun plan(goal: StyleGoal?): List<ComboSpec> = StyleAssistant.shortlist(scene, goal, catalog.combos, reach)

        fun left(goal: StyleGoal?): Int = plan(goal).count { it.id !in tried }

        /** What can still be offered after the plan is done. The pictures of all looks stay in memory, so it ends somewhere. */
        val more: Int get() = minOf(MORE_LOOKS, MOST_LOOKS - tried.size, catalog.combos.size - tried.size).coerceAtLeast(0)

        /** Makes the plan longer by [count] looks that are new. */
        fun widen(goal: StyleGoal?, count: Int) {
            while (reach < catalog.combos.size && left(goal) < count) reach++
        }
    }

    /** What the recognition saw, kept for questions about parts of the picture and for lessons. */
    private class Seen(val reader: PictureReader, val pixels: Pixels, val whole: RawReading, val near: RawReading?) {
        val map = reader.map(whole)

        /** The answer to the last question of the user, with the part it belongs to. */
        var asked: Pair<PicturePart, RawReading>? = null
    }

    /** Judges what the camera sees; null only shows the explanation. */
    fun startWithCamera(picture: Bitmap?, catalog: RecipeCatalog) {
        photo = null
        if (picture == null) {
            startOver()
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
        photo = null
        startOver()
    }

    private fun startOver() {
        job?.cancel()
        asking?.cancel()
        results = emptyList()
        work = null
        state = blank()
    }

    /** Nothing but what outlives a single picture. */
    private fun blank() = AssistantState(goal = keptGoal(), tally = state.tally, formerTally = state.formerTally, ownNames = state.ownNames)

    /** Orders the finished looks anew; those that suit the new purpose best are tried next. */
    fun chooseGoal(goal: StyleGoal?) {
        bestBeforeChoice = state.suggestions.firstOrNull()?.combo?.displayName
        work?.reach = StyleAssistant.LOOKS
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

    /** Looks at the part of the picture around [spot] by itself; null goes back to the whole picture. */
    fun ask(spot: Spot?) {
        asking?.cancel()
        val seen = work?.seen
        seen?.asked = null
        if (spot == null || seen == null) {
            state = state.copy(question = null)
            return
        }
        val part = seen.map.partAt(spot.u, spot.v)
        state = state.copy(question = SpotQuestion(part))
        asking = viewModelScope.launch {
            val raw = SharedRecognizer.use(getApplication()) { it.look(seen.pixels, part) }
            if (raw != null) seen.asked = part to raw
            state = state.copy(question = raw?.let { SpotQuestion(part, seen.reader.readPart(it, part, seen.map, spot.u, spot.v, own)) })
        }
    }

    /**
     * Remembers what the part the user pointed at, the main thing, or the whole picture really shows. The next
     * picture that resembles it gets this name.
     */
    fun teach(name: String) {
        val open = work ?: return
        val seen = open.seen ?: return
        val word = name.trim().take(LONGEST_NAME).replaceFirstChar(Char::uppercase).ifEmpty { return }
        val main = seen.map.main?.part?.takeIf { it.isWorthACloserLook }
        val (part, raw) = seen.asked ?: (if (main != null && seen.near != null) main to seen.near else PicturePart.WHOLE to seen.whole)
        val wrong = seen.reader.wrongFor(word, state.shownReading)
        viewModelScope.launch {
            val kept = runCatching {
                withContext(Dispatchers.IO) { lessons.add(word, wrong, open.picture.cut(part), raw.direction, seen.reader.vocabulary) }
            }.onFailure { Log.w(TAG, "The lesson cannot be kept", it) }.getOrNull()
            if (kept == null) {
                state = state.copy(lessonNote = "Contoh ini tidak bisa disimpan. Periksa ruang kosong di HP.")
                return@launch
            }
            learnt(kept)
            state = state.copy(lessonNote = "Dicatat: $word. Foto yang mirip akan dikenali dengan nama ini.")
        }
    }

    /** Words for what the user has typed so far: what the picture could show while nothing is typed yet. */
    fun suggest(typed: String): List<String> {
        val reading = state.shownReading
        if (typed.isEmpty()) return (state.ownNames.map { it.word } + reading?.maybe.orEmpty().map { it.word } + reading?.things.orEmpty().drop(1).map { it.word }).distinct().take(MOST_SUGGESTIONS)
        val known = state.ownNames.map { it.word } + words
        return (known.filter { it.startsWith(typed, ignoreCase = true) } + known.filter { it.contains(typed, ignoreCase = true) }).distinct().take(MOST_SUGGESTIONS)
    }

    /** Forgets everything the user has taught under this name. */
    fun forget(word: String) {
        viewModelScope.launch {
            learnt(withContext(Dispatchers.IO) { lessons.remove(word) })
            state = state.copy(lessonNote = "Nama $word dihapus dari ajaran Anda.")
        }
    }

    /** The picture on the screen is read again with the new list; the model does not need to look at it once more. */
    private suspend fun learnt(now: OwnThings) {
        own = now
        val names = withContext(Dispatchers.IO) { namesOf(now) }
        val open = work
        val seen = open?.seen
        if (seen != null) {
            open.scene = open.scene.copy(reading = seen.reader.read(seen.whole, seen.map, seen.near, now))
            val question = state.question
            val asked = seen.asked
            state = state.copy(
                scene = open.scene,
                question = if (question == null || asked == null) question else {
                    val (part, raw) = asked
                    SpotQuestion(part, seen.reader.readPart(raw, part, seen.map, (part.left + part.right) / 2, (part.top + part.bottom) / 2, now))
                },
            )
            showRanking()
        }
        state = state.copy(ownNames = names)
    }

    private fun namesOf(things: OwnThings): List<OwnName> = things.lessons.groupBy { it.word }
        .map { (word, same) -> OwnName(word, same.takeLast(SHOWN_EXAMPLES).mapNotNull { lessons.pictureOf(it.id)?.asImageBitmap() }) }
        .sortedBy { it.word }

    fun clearTally() {
        accuracy.save(AccuracyTally())
        state = state.copy(judgedRight = null, tally = AccuracyTally())
    }

    /** A purpose chosen for the last picture says nothing about the next one. */
    private fun keptGoal(): StyleGoal? = state.goal.takeIf { state.picture == null }

    /** Tries the looks that were left out on a slow phone, or a few more when all of the list are done. */
    fun tryRemaining() {
        val open = work ?: return
        if (job?.isActive == true) return
        if (open.left(state.goal) == 0) open.widen(state.goal, open.more)
        tryMore(all = true)
    }

    private fun tryMore(all: Boolean) {
        val open = work?.takeIf { it.tried.size < MOST_LOOKS && it.left(state.goal) > 0 } ?: return
        state = state.copy(waiting = null)
        job = viewModelScope.launch {
            runCatching { withContext(Dispatchers.Default) { tryLooks(open, all) } }
            currentCoroutineContext().ensureActive()
            state = state.copy(step = null)
        }
    }

    private fun start(catalog: RecipeCatalog, fromPhone: Boolean, load: () -> Bitmap?) {
        startOver()
        state = state.copy(fromPhone = fromPhone, step = AssistantStep("Membuka foto", 0f), lookCount = catalog.combos.size)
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
        val large = load() ?: error("The picture cannot be read")
        // Small things need more than the picture the looks are tried on.
        val pixels = Pixels.of(large)
        val source = shrink(large)
        publish { copy(picture = source.asImageBitmap(), step = AssistantStep("Mengenali isi foto", 0.04f)) }
        val seen = recognise(pixels)
        currentCoroutineContext().ensureActive()

        publish { copy(step = AssistantStep("Mengukur cahaya, warna, dan wajah", 0.08f)) }
        val faces = findFaces(source)
        val scene = SceneReading(
            stats = source.measure(faces),
            faces = faces,
            reading = seen?.let { it.reader.read(it.whole, it.map, it.near, own) },
        )
        val started = Work(source, scene, catalog, seen)
        withContext(Dispatchers.Main) {
            work = started
            state = state.copy(scene = scene)
        }
        tryLooks(started, all = false)
        check(withContext(Dispatchers.Main) { results.isNotEmpty() }) { "No look could be rendered" }
    }

    /** Looks at the whole picture and once more at the main thing. Null when the recognition does not work on this phone. */
    private suspend fun recognise(pixels: Pixels): Seen? {
        var known: List<OwnName>? = null
        val seen = SharedRecognizer.use(getApplication()) { recognizer ->
            if (words.isEmpty()) {
                words = recognizer.vocabulary.things.map { it.word }
                own = lessons.refresh(recognizer)
                known = namesOf(own)
            }
            val whole = recognizer.look(pixels)
            val main = recognizer.reader.map(whole).main?.part?.takeIf { it.isWorthACloserLook }
            Seen(recognizer.reader, pixels, whole, main?.let { recognizer.look(pixels, it) })
        }
        known?.let { names -> publish { copy(ownNames = names) } }
        return seen
    }

    /**
     * Renders look after look, the most promising first. The first few are enough for a suggestion; the
     * others follow by themselves on a quick phone and wait for the user on a slow one, unless [all] is set.
     */
    private suspend fun tryLooks(work: Work, all: Boolean) = CaptureProcessor(getApplication()).open(work.picture).use { photo -> tryLooks(photo, work, all) }

    private suspend fun tryLooks(photo: PhotoSession, work: Work, all: Boolean) {
        while (work.tried.size < MOST_LOOKS) {
            currentCoroutineContext().ensureActive()
            // The user may choose another purpose in the meantime, so the plan is made anew every time.
            val plan = withContext(Dispatchers.Main) { work.plan(state.goal) }
            val untried = plan.filter { it.id !in work.tried }
            val combo = untried.firstOrNull() ?: break
            val first = plan.indexOf(combo) < FIRST_LOOKS
            val left = untried.size
            if (!first && !all && work.pace.seconds(left) > PATIENCE_SECONDS) {
                publish { copy(step = null, waiting = WaitingLooks(left, WorkPace.describe(work.pace.seconds(left)))) }
                return
            }
            publish {
                copy(
                    step = AssistantStep(
                        text = "Mencoba ${combo.displayName} (${plan.size - left + 1} dari ${plan.size})",
                        progress = 0.1f + 0.9f * (plan.size - left) / plan.size,
                        remaining = work.pace.remaining(left),
                    ),
                )
            }
            val started = SystemClock.elapsedRealtime()
            // One look that fails on this phone must not spoil the other suggestions.
            val picture = runCatching { render(photo, combo, work.catalog) }.getOrNull()
            val stats = picture?.measure(work.scene.faces)
            work.pace.record(SystemClock.elapsedRealtime() - started)
            withContext(Dispatchers.Main) {
                work.tried += combo.id
                if (picture != null && stats != null) {
                    results = results + (combo to stats)
                    state = state.copy(pictures = state.pictures + (combo.id to picture.asImageBitmap()))
                }
                // Once for the first few and once at the end, so the list does not jump while it is read.
                val firstDone = first && plan.take(FIRST_LOOKS).all { it.id in work.tried }
                if (firstDone || left == 1) showRanking()
            }
            delay(work.pace.breakMillis)
        }
        if (work.more > 0) publish { copy(waiting = WaitingLooks(work.more, WorkPace.describe(work.pace.seconds(work.more)))) }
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

    private fun render(photo: PhotoSession, combo: ComboSpec, catalog: RecipeCatalog): Bitmap {
        val recipe = RecipeCompositor.compose(
            camera = catalog.cameras.first { it.id == combo.cameraId },
            lens = catalog.lenses.first { it.id == combo.lensId },
            film = catalog.films.first { it.id == combo.filmId },
            archetypes = catalog.archetypes,
            lookTagMap = catalog.lookTagMap,
        )
        return photo.render(recipe.copy(dateStampEnabled = false))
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

    private fun Bitmap.cut(part: PicturePart): Bitmap {
        val left = (part.left * width).toInt().coerceIn(0, width - 1)
        val top = (part.top * height).toInt().coerceIn(0, height - 1)
        return Bitmap.createBitmap(this, left, top, (part.width * width).toInt().coerceIn(1, width - left), (part.height * height).toInt().coerceIn(1, height - top))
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

        /** How many more looks the user can ask for at a time, and how many are tried on one picture at most. */
        const val MORE_LOOKS = 8
        const val MOST_LOOKS = 72
        const val LONGEST_NAME = 40
        const val MOST_SUGGESTIONS = 8
        const val SHOWN_EXAMPLES = 3

        /** Up to this long the remaining looks are tried without asking. */
        const val PATIENCE_SECONDS = 12
    }
}
