package com.retrocam.app.assistant

import com.retrocam.app.recipe.ComboSpec
import com.retrocam.app.recipe.LightRange
import com.retrocam.app.recipe.StyleGoal
import kotlin.math.abs

/** The scene as the assistant understands it. */
data class SceneReading(
    val stats: PhotoStats,
    val faces: List<FaceBox>,
    /** What is in the picture; null when the recognition did not work. */
    val reading: PictureReading? = null,
) {

    val isDark: Boolean get() = stats.brightness < 0.27f
    val isVeryBright: Boolean get() = stats.brightness > 0.72f || stats.whiteShare > 0.12f

    /** The kinds of subject in one sentence. */
    val content: String = when {
        reading == null -> "Isi foto tidak bisa dikenali di HP ini, jadi saran hanya memakai cahaya dan warna."
        reading.groups.isEmpty() -> "Belum jelas"
        else -> reading.groups.joinToString(", ") { "${it.group.name} (yakin ${it.percent}%)" }
    }

    /** What the reading is counted under when the user judges it. */
    val kind: String get() = reading?.groups?.firstOrNull()?.group?.name ?: "Tidak terbaca"

    fun isClear(kind: SubjectKind): Boolean = reading?.groups.orEmpty().any { it.group.id == kind.id }

    /** Short findings shown to the user, so a wrong reading is easy to spot. */
    val findings: List<String> = buildList {
        add(
            when {
                stats.brightness < 0.15f -> "Sangat gelap"
                isDark -> "Cahaya redup"
                isVeryBright -> "Sangat terang"
                else -> "Cahaya cukup"
            },
        )
        when {
            stats.isMonochrome -> add("Hampir tanpa warna")
            stats.warmth > 0.07f -> add("Warna hangat")
            stats.warmth < -0.05f -> add("Warna sejuk")
            else -> add("Warna netral")
        }
        if (stats.contrast > 0.27f) add("Kontras kuat") else if (stats.contrast < 0.12f) add("Kontras rendah")
        if (stats.greenShare > 0.3f) add("Banyak hijau")
        if (stats.blueShare > 0.3f) add("Banyak biru")
        add(if (faces.isEmpty()) "Wajah tidak terbaca" else "${faces.size} wajah")
    }
}

enum class StyleFit(val label: String) {
    BEST("Paling cocok"),
    GOOD("Cocok"),
    TRY("Bisa dicoba"),
}

data class StyleSuggestion(
    val combo: ComboSpec,
    /** From 0 to 1; only used to put the looks in order. */
    val score: Float,
    val fit: StyleFit,
    val reasons: List<String>,
    /** The most important drawback, or null. */
    val caution: String?,
)

/** Feature of the app that helps in the scene. */
enum class AdviceTopic { FOCUS, FLASH, STEADY, BRIGHTNESS, PRO, GRID, TIMER, ZOOM, TEMPLATE }

data class ShootingAdvice(val topic: AdviceTopic, val text: String)

/**
 * Puts the ready-made looks in order for one scene. It is a set of fixed, readable rules and runs
 * entirely on the phone: image recognition tells what is in the picture, every look is rendered on the
 * real picture, and then judged by its purpose, the light it was made for, and what is left of shadows,
 * highlights, and colours. It can be wrong.
 */
object StyleAssistant {

    /** So many looks are tried on a picture. All of them would take long and leave nobody a better choice. */
    const val LOOKS = 16

    /** Looks with the same film resemble each other, so a short list holds no more of them than this. */
    private const val SAME_FILM = 2

    private const val PURPOSE_WEIGHT = 0.42f
    private const val LIGHT_WEIGHT = 0.20f
    private const val PICTURE_WEIGHT = 0.38f
    private const val GOOD_SCORE = 0.78f

    /** What a look loses for every place its purpose stands behind the first one. */
    private const val SIDE_PURPOSE_LOSS = 0.18f

    /** More for a purpose the user chose: then a look made for it goes before one that also suits it. */
    private const val CHOSEN_SIDE_PURPOSE_LOSS = 0.30f

    /** The part of its purpose that a look only fulfils with the things it was made for. */
    private const val SUBJECT_SHARE = 0.35f

    /** A second thing of a look's list says a little more than one alone. */
    private const val SECOND_SUBJECT = 0.25f

    /** From here on a thing in the picture is given as the reason. */
    private const val CLEAR_SUBJECT = 0.5f

    /** How much each purpose fits the scene, from 0 to 1; the strongest one always has 1. */
    fun guessGoals(scene: SceneReading): Map<StyleGoal, Float> {
        val stats = scene.stats
        val faceArea = scene.faces.sumOf { it.area.toDouble() }.toFloat()
        val dark = ramp(stats.brightness, 0.30f, 0.15f)
        val portrait = if (scene.faces.isEmpty()) 0f else (0.6f + faceArea * 4f).coerceAtMost(1f)
        val nature = ((stats.greenShare + stats.blueShare) * 1.4f).coerceAtMost(1f)
        val landscape = nature * (1f - dark) * (1f - 0.7f * portrait)
        val raw = mapOf(
            StyleGoal.PORTRAIT to portrait,
            StyleGoal.PARTY to if (scene.faces.isEmpty()) 0.15f else (0.3f + 0.2f * (scene.faces.size - 1) + 0.6f * dark).coerceAtMost(1f),
            StyleGoal.LANDSCAPE to landscape,
            // People in the dark are more often a party than a night view.
            StyleGoal.NIGHT to dark * (1f - 0.3f * portrait),
            StyleGoal.FOOD to if (scene.faces.isEmpty()) 0.6f * ramp(stats.warmth, 0f, 0.15f) * (1f - nature) * (1f - dark) else 0f,
            StyleGoal.STREET to 0.5f * (1f - 0.6f * landscape) * (1f - 0.5f * portrait),
            StyleGoal.MONOCHROME to if (stats.colorfulness < 0.06f) 0.7f else 0.2f,
            StyleGoal.RETRO to 0.25f,
            StyleGoal.OBJECT to 0.2f,
            StyleGoal.INDOOR to 0.15f,
        )
        val guessed = if (scene.reading == null) raw else withSubjects(raw, scene, scene.reading)
        val strongest = guessed.values.max()
        return guessed.mapValues { it.value / strongest }
    }

    /** What the picture shows counts more than what its colours hint at. */
    private fun withSubjects(byColor: Map<StyleGoal, Float>, scene: SceneReading, reading: PictureReading): Map<StyleGoal, Float> {
        val seen = PurposeGuess.of(reading, scene.stats.brightness)
        val clarity = seen.values.max()
        val nearby = listOf(StyleGoal.OBJECT, StyleGoal.FOOD, StyleGoal.INDOOR).maxOf { seen[it] ?: 0f }
        val people = seen[StyleGoal.PORTRAIT] ?: 0f
        return byColor.mapValues { (goal, value) ->
            val hint = when (goal) {
                // Whether it is dark or without colour is measured, not guessed.
                StyleGoal.MONOCHROME -> value * (1f - 0.5f * clarity)
                StyleGoal.RETRO -> value
                StyleGoal.NIGHT -> value * (1f - 0.45f * nearby)
                // Figures and pictures of people have faces too.
                StyleGoal.PORTRAIT, StyleGoal.PARTY -> if (scene.faces.isNotEmpty()) value * (1f - 0.6f * (clarity - people).coerceAtLeast(0f)) else value * (1f - clarity)
                // Warm colours only mean food as long as nothing has been recognised.
                else -> value * (1f - ramp(clarity, 0f, 0.5f))
            }
            maxOf(hint, seen[goal] ?: 0f)
        }
    }

    /** The purpose the advice is about: the chosen one, or the most likely one. */
    fun mainGoal(scene: SceneReading, chosen: StyleGoal?): StyleGoal = chosen ?: guessGoals(scene).maxBy { it.value }.key

    private fun goalWeights(scene: SceneReading, goal: StyleGoal?): Map<StyleGoal, Float> =
        if (goal == null) guessGoals(scene) else guessGoals(scene).mapValues { it.value * 0.15f } + (goal to 1f)

    /** All looks, the most promising first, judged before anything is rendered. */
    fun promising(scene: SceneReading, goal: StyleGoal?, combos: List<ComboSpec>): List<ComboSpec> {
        val goals = goalWeights(scene, goal)
        return combos.sortedByDescending { combo ->
            val unsuited = if (combo.avoidFaces && scene.faces.isNotEmpty()) 0.35f else 0f
            PURPOSE_WEIGHT * purposeOf(combo, goals, goal != null, scene.reading).fit + LIGHT_WEIGHT * lightFit(scene.stats.brightness, combo.light) -
                PICTURE_WEIGHT * unsuited
        }
    }

    /** The [size] looks worth trying on the picture, the most promising first. */
    fun shortlist(scene: SceneReading, goal: StyleGoal?, combos: List<ComboSpec>, size: Int = LOOKS): List<ComboSpec> {
        val seen = HashMap<String, Int>()
        val (varied, others) = promising(scene, goal, combos).partition { combo ->
            val before = seen[combo.filmId] ?: 0
            seen[combo.filmId] = before + 1
            before < SAME_FILM
        }
        return (varied + others).take(size)
    }

    /** Best look first. [results] holds every look with the measurements of the picture it produced. */
    fun rank(scene: SceneReading, goal: StyleGoal?, results: List<Pair<ComboSpec, PhotoStats>>): List<StyleSuggestion> {
        val goals = goalWeights(scene, goal)
        val judged = results.map { (combo, result) -> judge(scene, goals, goal != null, combo, result) }.sortedByDescending { it.score }
        return judged.mapIndexed { index, suggestion ->
            val fit = when {
                index == 0 -> StyleFit.BEST
                suggestion.score >= GOOD_SCORE -> StyleFit.GOOD
                else -> StyleFit.TRY
            }
            suggestion.copy(fit = fit)
        }
    }

    private class Remark(val text: String, val weight: Float)

    private fun judge(scene: SceneReading, goals: Map<StyleGoal, Float>, chosen: Boolean, combo: ComboSpec, result: PhotoStats): StyleSuggestion {
        val good = ArrayList<Remark>()
        val bad = ArrayList<Remark>()

        val purpose = purposeOf(combo, goals, chosen, scene.reading)
        if (purpose.fit > 0.45f) good += Remark("dibuat untuk ${purpose.subject?.lowercase() ?: purposeText(purpose.goal)}", purpose.fit)

        val light = lightFit(scene.stats.brightness, combo.light)
        if (light > 0.95f) {
            good += Remark(if (scene.isDark) "sesuai untuk cahaya redup" else "sesuai dengan cahaya saat ini", 0.5f)
        } else if (light < 0.5f) {
            bad += Remark(
                if (scene.stats.brightness < combo.light.from) "sebenarnya butuh cahaya lebih terang" else "lebih pas untuk tempat yang lebih redup",
                1f - light,
            )
        }

        val picture = judgePicture(scene, combo, result, good, bad)
        return StyleSuggestion(
            combo = combo,
            score = PURPOSE_WEIGHT * purpose.fit + LIGHT_WEIGHT * light + PICTURE_WEIGHT * picture,
            fit = StyleFit.TRY,
            reasons = good.sortedByDescending { it.weight }.take(3).map { it.text },
            caution = bad.maxByOrNull { it.weight }?.text,
        )
    }

    /** What a look is good for in a scene, how good from 0 to 1, and the thing in the picture it was made for. */
    private class Purpose(val goal: StyleGoal, val fit: Float, val subject: String?)

    private fun purposeOf(combo: ComboSpec, goals: Map<StyleGoal, Float>, chosen: Boolean, reading: PictureReading?): Purpose {
        val loss = if (chosen) CHOSEN_SIDE_PURPOSE_LOSS else SIDE_PURPOSE_LOSS
        val (goal, fit) = combo.goals
            .mapIndexed { rank, goal -> goal to (goals[goal] ?: 0f) * (1f - loss * rank).coerceAtLeast(0f) }
            .maxBy { it.second }
        val words = reading?.words.orEmpty()
        if (words.isEmpty()) return Purpose(goal, fit, null)
        // A purpose somebody chose must not lose against the things in the picture, so these only ever take away from it.
        val subjects = combo.subjects.mapNotNull { word -> words[word]?.let { word to it } }.sortedByDescending { it.second }
        val match = ((subjects.getOrNull(0)?.second ?: 0f) + SECOND_SUBJECT * (subjects.getOrNull(1)?.second ?: 0f)).coerceAtMost(1f)
        return Purpose(goal, fit * (1f - SUBJECT_SHARE + SUBJECT_SHARE * match), subjects.firstOrNull()?.takeIf { it.second >= CLEAR_SUBJECT }?.first)
    }

    /** Quality of the rendered picture from 0 to 1; compared with the scene, which may itself be dark or flat. */
    private fun judgePicture(
        scene: SceneReading,
        combo: ComboSpec,
        result: PhotoStats,
        good: MutableList<Remark>,
        bad: MutableList<Remark>,
    ): Float {
        var score = 1f
        fun fault(amount: Float, text: String) {
            if (amount <= 0f) return
            score -= amount
            if (amount > 0.08f) bad += Remark(text, amount * 2f)
        }

        val lostShadows = (result.blackShare - scene.stats.blackShare - 0.04f).coerceAtLeast(0f)
        fault((lostShadows * 1.6f).coerceAtMost(0.5f), "sebagian bayangan jadi pekat")
        if (lostShadows == 0f && scene.stats.brightness < 0.45f) good += Remark("bagian gelap masih terbaca", 0.45f)

        val lostHighlights = (result.whiteShare - scene.stats.whiteShare - 0.03f).coerceAtLeast(0f)
        fault((lostHighlights * 2f).coerceAtMost(0.5f), "bagian terang mudah memutih")
        if (lostHighlights == 0f && scene.stats.brightness > 0.6f) good += Remark("bagian terang tetap terjaga", 0.45f)

        fault((0.2f - result.brightness).coerceAtLeast(0f) * 1.5f, "hasilnya cukup gelap")
        // A flat scene is not the fault of the look.
        fault((minOf(0.11f, scene.stats.contrast) - result.contrast).coerceAtLeast(0f) * 4f, "hasilnya agak datar")
        if (scene.stats.contrast < 0.15f && result.contrast > scene.stats.contrast + 0.02f) {
            good += Remark("menambah kontras pada cahaya yang datar", 0.5f)
        }

        val skin = result.skin
        if (skin != null) {
            if (combo.avoidFaces) fault(0.35f, "kurang ramah untuk wajah")
            if (!result.isMonochrome) {
                // Skin of every tone lies between red and yellow; far outside it looks ill or sunburnt.
                val offHue = maxOf(hueDistance(skin.hue, 24f) - 16f, 0f) / 40f
                val offStrength = maxOf(skin.saturation - 0.58f, 0.10f - skin.saturation, 0f) * 1.5f
                val off = (offHue + offStrength).coerceAtMost(0.5f)
                fault(off, "warna kulit bisa bergeser")
                if (off < 0.05f) good += Remark("warna kulit tetap wajar", 0.8f)
            }
            fault((0.25f - skin.brightness).coerceAtLeast(0f), "wajah tampak gelap")
        } else if (!result.isMonochrome) {
            fault((result.colorfulness - 0.36f).coerceAtLeast(0f) * 2f, "warnanya sangat pekat")
            if (result.colorfulness in 0.12f..0.36f && result.colorfulness > scene.stats.colorfulness * 1.08f) {
                good += Remark("warna lebih hidup tanpa berlebihan", 0.6f)
            }
        }
        if (result.isMonochrome) {
            if (result.contrast in 0.17f..0.3f) good += Remark("gradasi abu-abunya kaya", 0.5f)
            // Black and white throws away colours, which hurts most where colour is the subject.
            fault((scene.stats.colorfulness - 0.18f).coerceIn(0f, 0.25f), "warna di tempat ini ikut hilang")
        }
        return score.coerceIn(0f, 1f)
    }

    /** What to do and which feature to use in this scene; at most four, the most useful first. */
    fun advise(scene: SceneReading, goal: StyleGoal?): List<ShootingAdvice> {
        val stats = scene.stats
        val main = mainGoal(scene, goal)
        return buildList {
            if (scene.isDark && scene.faces.isNotEmpty()) {
                add(ShootingAdvice(AdviceTopic.FLASH, "Nyalakan Flash bila orangnya dekat, sekitar 1 sampai 3 meter."))
            }
            if (scene.isDark) {
                add(ShootingAdvice(AdviceTopic.STEADY, "Cahaya redup: tahan HP dengan dua tangan atau sandarkan, lalu pakai Timer 3 detik."))
                add(ShootingAdvice(AdviceTopic.PRO, "Di mode Pro, Kecepatan 1/60 mengurangi goyangan. Naikkan ISO bila gambarnya jadi gelap."))
            }
            if (stats.whiteShare > 0.06f || scene.isVeryBright) {
                add(ShootingAdvice(AdviceTopic.BRIGHTNESS, "Sebagian gambar memutih: turunkan terang (EV) ke sekitar -0.7."))
            } else if (scene.faces.isNotEmpty() && (stats.skin?.brightness ?: 1f) < 0.3f && !scene.isDark) {
                add(ShootingAdvice(AdviceTopic.BRIGHTNESS, "Wajah lebih gelap dari latar: ketuk wajahnya di layar, atau naikkan terang (EV)."))
            }
            if (scene.faces.size >= 3) add(ShootingAdvice(AdviceTopic.TIMER, "Foto beramai-ramai: pakai Timer 10 detik supaya semua ikut."))
            when (main) {
                StyleGoal.PORTRAIT -> add(ShootingAdvice(AdviceTopic.ZOOM, "Mundur sedikit lalu zoom sekitar 2x agar bentuk wajah lebih alami."))
                StyleGoal.LANDSCAPE, StyleGoal.STREET, StyleGoal.MONOCHROME ->
                    add(ShootingAdvice(AdviceTopic.GRID, "Nyalakan Garis untuk meluruskan cakrawala dan bangunan."))
                StyleGoal.FOOD -> add(ShootingAdvice(AdviceTopic.BRIGHTNESS, "Potret dekat jendela dan matikan Flash agar makanan tidak silau."))
                StyleGoal.OBJECT -> add(
                    ShootingAdvice(
                        AdviceTopic.FOCUS,
                        if (scene.isClear(SubjectKind.TOY)) {
                            "Potret sejajar mata figurnya supaya terlihat hidup, lalu ketuk wajahnya untuk fokus."
                        } else {
                            "Ketuk bendanya untuk fokus, dan pakai latar yang polos supaya menonjol."
                        },
                    ),
                )
                StyleGoal.INDOOR -> add(ShootingAdvice(AdviceTopic.GRID, "Nyalakan Garis supaya dinding dan rak tetap lurus."))
                StyleGoal.PARTY, StyleGoal.RETRO ->
                    add(ShootingAdvice(AdviceTopic.TEMPLATE, "Beberapa momen sekaligus? Coba Susunan, misalnya Strip Foto."))
                StyleGoal.NIGHT -> if (!scene.isDark) {
                    add(ShootingAdvice(AdviceTopic.STEADY, "Untuk malam, tahan HP dengan stabil dan cari sumber cahaya."))
                }
            }
        }.distinctBy { it.topic }.take(4)
    }

    private fun purposeText(goal: StyleGoal): String = when (goal) {
        StyleGoal.PORTRAIT -> "wajah dan orang"
        StyleGoal.LANDSCAPE -> "pemandangan"
        StyleGoal.NIGHT -> "suasana malam"
        StyleGoal.FOOD -> "makanan dan minuman"
        StyleGoal.OBJECT -> "benda dan mainan"
        StyleGoal.INDOOR -> "ruangan dan kafe"
        StyleGoal.STREET -> "suasana jalan"
        StyleGoal.PARTY -> "acara dan foto bersama"
        StyleGoal.MONOCHROME -> "hitam putih"
        StyleGoal.RETRO -> "nuansa kenangan lama"
    }

    private fun lightFit(brightness: Float, range: LightRange): Float {
        val outside = maxOf(range.from - brightness, brightness - range.to, 0f)
        return (1f - outside / 0.25f).coerceAtLeast(0f)
    }

    private fun hueDistance(a: Float, b: Float): Float = abs((a - b + 540f).mod(360f) - 180f)
}
