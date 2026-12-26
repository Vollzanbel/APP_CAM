package com.retrocam.app.template

/** A layout, the photos in its places, and everything the user changed about it. [P] is a photo. */
data class LayoutWork<P : Any>(
    val template: PhotoTemplate,
    /** Photos by the number of their place. Those behind the last place of this layout wait for one with more. */
    val photos: Map<Int, P> = emptyMap(),
    val edits: TemplateEdits = TemplateEdits(),
) {
    /** The photos that can be seen. */
    val shown: Map<Int, P> get() = photos.filterKeys { it in template.slots.indices }

    val empty: List<Int> get() = template.slots.indices.filter { it !in photos }

    /** How many photos wait for a layout with more places. */
    val waiting: Int get() = photos.keys.count { it !in template.slots.indices }

    fun with(place: Int, photo: P): LayoutWork<P> = copy(photos = photos + (place to photo), edits = edits.withoutShift(place))

    /** Puts [more] photos into the empty places, the first one [at] a certain place. What finds none waits. */
    fun filled(more: List<P>, at: Int? = null): LayoutWork<P> {
        val places = ArrayDeque(listOfNotNull(at) + empty.filter { it != at })
        var behind = maxOf(template.slots.size, (photos.keys.maxOrNull() ?: -1) + 1)
        return more.fold(this) { work, photo -> work.with(places.removeFirstOrNull() ?: behind++, photo) }
    }

    /** The same photos and words on another layout. Photos without a place there move into the empty ones or wait. */
    fun on(next: PhotoTemplate): LayoutWork<P> {
        if (next.id == template.id) return this
        val free = ArrayDeque(next.slots.indices.filter { it !in photos })
        var waiting = next.slots.size
        val places = photos.keys.sorted().associateWith { place -> if (place in next.slots.indices) place else free.removeFirstOrNull() ?: waiting++ }
        val carried = edits.carried(template, next)
        return LayoutWork(
            template = next,
            photos = photos.mapKeys { (place, _) -> places.getValue(place) },
            // How a photo is printed goes along with it.
            edits = carried.copy(slots = carried.slots.filterKeys { it in places }.mapKeys { (place, _) -> places.getValue(place) }),
        )
    }

    /** Two photos change places and take the way they are printed with them; the frames stay where they are. */
    fun swapped(first: Int, second: Int): LayoutWork<P> {
        if (first == second || (first !in photos && second !in photos)) return this
        fun printed(place: Int, like: Int) = edits.of(like).let { SlotEdit(move = edits.of(place).move, tone = it.tone, light = it.light) }
        val others = photos - first - second
        return copy(
            photos = others + listOfNotNull(photos[second]?.let { first to it }, photos[first]?.let { second to it }),
            edits = edits.with(first, printed(first, like = second)).with(second, printed(second, like = first)),
        )
    }

    /** The same layout for the next photos. */
    fun forNext(): LayoutWork<P> = LayoutWork(template, edits = edits.forNext(template))
}
