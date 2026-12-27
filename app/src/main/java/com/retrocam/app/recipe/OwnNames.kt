package com.retrocam.app.recipe

/**
 * Names in a list of things the user made. Every name is there once, whatever its capitals are. [word] and a
 * number name the next thing until the user finds something better.
 */
class OwnNames<T>(private val word: String, private val longest: Int, private val nameOf: (T) -> String, private val named: (T, String) -> T) {

    fun find(own: List<T>, name: String): T? = own.firstOrNull { nameOf(it).equals(name, ignoreCase = true) }

    /** A free name for the next one: "Paket 1", "Paket 2", and so on. */
    fun next(own: List<T>): String = generateSequence(1) { it + 1 }.map { "$word $it" }.first { find(own, it) == null }

    /** [name] as it would be written down, with a number behind it when it is taken. */
    fun free(own: List<T>, name: String): String {
        val wanted = tidy(name).ifEmpty { return next(own) }
        if (find(own, wanted) == null) return wanted
        return generateSequence(2) { it + 1 }
            .map { number -> " $number".let { wanted.take(longest - it.length).trimEnd() + it } }
            .first { find(own, it) == null }
    }

    /** [own] with [thing], which takes the place of one with the same name. */
    fun with(own: List<T>, thing: T): List<T> {
        val tidied = named(thing, tidy(nameOf(thing)).ifEmpty { next(own) })
        val former = find(own, nameOf(tidied)) ?: return own + tidied
        return own.map { if (it === former) tidied else it }
    }

    /** [thing] under another [name]. A name that is taken gets a number, so nothing is lost. */
    fun renamed(own: List<T>, thing: T, name: String): List<T> {
        val free = free(own - thing, tidy(name).ifEmpty { nameOf(thing) })
        return own.map { if (it == thing) named(thing, free) else it }
    }

    fun tidy(name: String): String = name.trim().replace(Regex("\\s+"), " ").take(longest).trimEnd()
}
