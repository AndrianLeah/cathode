import groovy.json.JsonSlurper

/** What a collection's numbers and texts mean. The export's own `$type` calls a spring's damping a dimension in px. */
private enum class Kind { COLOUR, DIMENSION, TYPE_STYLE, SPRING, MILLISECONDS, PERCENT }

/** The Kotlin object each collection of `design/tokens.json` goes into; two may share one. */
private val OBJECTS: Map<String, Pair<String, Kind>> = mapOf(
    "md_sys_color" to ("SysColor" to Kind.COLOUR),
    "cathode_color" to ("CathodeColor" to Kind.COLOUR),
    "cathode_light" to ("Light" to Kind.COLOUR),
    "md_sys_typescale" to ("Type" to Kind.TYPE_STYLE),
    "cathode_typescale" to ("Type" to Kind.TYPE_STYLE),
    "md_sys_shape_corner" to ("Corner" to Kind.DIMENSION),
    "cathode_shape" to ("Corner" to Kind.DIMENSION),
    "cathode_space" to ("Space" to Kind.DIMENSION),
    "cathode_size" to ("Size" to Kind.DIMENSION),
    "md_sys_motion_spring" to ("Springs" to Kind.SPRING),
    "cathode_motion" to ("Motion" to Kind.MILLISECONDS),
    "cathode_opacity" to ("Opacity" to Kind.PERCENT),
)

/**
 * Collections that make no code: the font files already have their round ends (design/fonts/trim.py), the key colour
 * only made the palette, and a card's tone comes from its picture.
 */
private val DRAWINGS_ONLY = setOf("cathode_font", "md_ref_palette", "cathode_color_card-tone")

/**
 * The Kotlin source of the design tokens, from FigCraft's export of its variables ([json], `design/tokens.json`): an
 * object per collection, a value per variable, named by the variable's path in camelCase. The drawings are 1920 × 1080
 * at density 2, so their px are halved into dp and sp. A collection this does not know fails the build.
 */
internal fun tokensToKotlin(json: String, packageName: String): String {
    val collections = (JsonSlurper().parseText(json) as Map<*, *>).entries.associate { (name, tokens) -> name as String to group(tokens) }
    val unknown = collections.keys - OBJECTS.keys - DRAWINGS_ONLY
    require(unknown.isEmpty()) { "design/tokens.json has collections with no Kotlin object: ${unknown.joinToString()}" }
    val lines = linkedMapOf<String, MutableList<String>>()
    collections.filterKeys { it in OBJECTS }.forEach { (collection, tokens) ->
        val (target, kind) = OBJECTS.getValue(collection)
        lines.getOrPut(target) { mutableListOf() } += declarations(kind, tokens)
    }
    return buildString {
        appendLine("// Generated from design/tokens.json by build-logic's TokensToKotlin.kt: change the token, not this.")
        appendLine("package $packageName")
        appendLine()
        IMPORTS.forEach { appendLine("import $it") }
        lines.forEach { (name, values) ->
            appendLine()
            appendLine("object $name {")
            values.forEach { appendLine("    $it") }
            appendLine("}")
        }
    }
}

private val IMPORTS = listOf(
    "androidx.compose.animation.core.SpringSpec",
    "androidx.compose.animation.core.spring",
    "androidx.compose.ui.graphics.Color",
    "androidx.compose.ui.text.TextStyle",
    "androidx.compose.ui.unit.Dp",
    "androidx.compose.ui.unit.dp",
)

private fun declarations(kind: Kind, tokens: Map<String, *>): List<String> = when (kind) {
    Kind.COLOUR -> values(tokens).map { (name, value) ->
        if (value is String) "val $name: Color get() = ${alias(value)}" else "val $name: Color = ${colour(group(value))}"
    }
    Kind.DIMENSION -> values(tokens).map { (name, value) -> "val $name: Dp = ${literal(number(value) / 2)}.dp" }
    Kind.MILLISECONDS -> values(tokens).map { (name, value) -> "const val $name: Int = ${literal(number(value))}" }
    Kind.PERCENT -> values(tokens).map { (name, value) -> "const val $name: Float = ${literal(number(value) / 100)}f" }
    Kind.SPRING -> tokens.keys.map { name ->
        val spring = values(group(tokens[name])).toMap()
        "fun <T> ${camelCase(name)}(): SpringSpec<T> = " +
            "spring(${literal(number(spring["damping"]))}f, ${literal(number(spring["stiffness"]))}f)"
    }
    Kind.TYPE_STYLE -> tokens.keys.flatMap { name -> typeStyles(camelCase(name), values(group(tokens[name])).toMap()) }
}

/** A role's pair of styles, as M3E's: the emphasized one differs only in its weight. */
private fun typeStyles(name: String, role: Map<String, *>): List<String> {
    fun sp(key: String) = "${literal(number(role[key]) / 2)}f"
    val typeface = (role["font"] as String).replace(" ", "")
    return listOf(name to "weight", "${name}Emphasized" to "weightEmphasized").map { (style, weight) ->
        "val $style: TextStyle = textStyle(Typeface.$typeface, ${literal(number(role[weight]))}, " +
            "${sp("size")}, ${sp("lineHeight")}, ${sp("tracking")})"
    }
}

/** The tokens in and under [tokens] by their camelCase names, with their values. */
private fun values(tokens: Map<String, *>, path: List<String> = emptyList()): List<Pair<String, Any?>> =
    tokens.flatMap { (key, token) ->
        val inside = group(token, keepValue = true)
        if (VALUE in inside) listOf(camelCase((path + key).joinToString("-")) to inside[VALUE]) else values(group(token), path + key)
    }

private const val VALUE = "\$value"

/** A JSON object without its `$` entries, which describe the group (or, with [keepValue], with a token's `$value`). */
private fun group(json: Any?, keepValue: Boolean = false): Map<String, Any?> =
    (json as Map<*, *>).entries.associate { (key, value) -> key as String to value }
        .filterKeys { !it.startsWith("$") || (keepValue && it == VALUE) }

/** A dimension's value stands beside its unit; a number stands alone. */
private fun number(value: Any?): Double = ((if (value is Map<*, *>) value["value"] else value) as Number).toDouble()

/** `{md_sys_color.inverse-surface}` → `SysColor.inverseSurface`. */
private fun alias(value: String): String {
    val (collection, path) = value.removeSurrounding("{", "}").split('.', limit = 2)
    val target = OBJECTS[collection]?.first ?: throw IllegalArgumentException("$value names a collection with no Kotlin object")
    return "$target.${camelCase(path.replace('.', '-'))}"
}

private fun colour(value: Map<String, *>): String {
    val alpha = Math.round((value["alpha"] as Number? ?: 1).toDouble() * 255)
    return "Color(0x%02X%s)".format(alpha, (value["hex"] as String).removePrefix("#").uppercase())
}

/** `width-focused` → `widthFocused`, `step/1` → `step1`. */
private fun camelCase(path: String): String =
    path.split('-', '/').mapIndexed { i, word -> if (i == 0) word else word.replaceFirstChar(Char::uppercase) }.joinToString("")

/** The shortest text of [value]: 292, not 292.0; the export's 32-bit numbers lose their tail (0.8, not 0.800000011). */
private fun literal(value: Double): String =
    value.toFloat().toBigDecimal().stripTrailingZeros().toPlainString().let { if (it == "-0") "0" else it }
