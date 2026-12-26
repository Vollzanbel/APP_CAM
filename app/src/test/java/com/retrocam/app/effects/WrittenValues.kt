package com.retrocam.app.effects

/** Remembers what a shader is told instead of drawing with it. */
internal class WrittenValues : ShaderValues {
    val numbers = LinkedHashMap<String, List<Number>>()

    override fun number(name: String, value: Float) = put(name, value)
    override fun whole(name: String, value: Int) = put(name, value)
    override fun pair(name: String, x: Float, y: Float) = put(name, x, y)
    override fun triple(name: String, x: Float, y: Float, z: Float) = put(name, x, y, z)
    override fun wholes(name: String, x: Int, y: Int, z: Int) = put(name, x, y, z)
    override fun wholePairs(name: String, values: IntArray) = put(name, *values.toTypedArray())
    override fun triples(name: String, values: FloatArray) = put(name, *values.toTypedArray())

    private fun put(name: String, vararg values: Number) {
        numbers[name] = values.toList()
    }
}
