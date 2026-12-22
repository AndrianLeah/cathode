import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class TokensToKotlinTest {
    private fun px(value: Number) = """{"${'$'}type": "dimension", "${'$'}value": {"unit": "px", "value": $value}}"""
    private fun number(value: Number) = """{"${'$'}type": "number", "${'$'}value": $value}"""
    private fun text(value: String) = """{"${'$'}value": "$value"}"""
    private fun colour(hex: String, alpha: Double? = null) =
        """{"${'$'}type": "color", "${'$'}value": {${alpha?.let { "\"alpha\": $it, " }.orEmpty()}"hex": "$hex"}}"""
    private fun alias(name: String) = """{"${'$'}type": "color", "${'$'}value": "{$name}"}"""

    /** One token of each kind, shaped as FigCraft exports them. */
    private val export = """
        {
          "cathode_color": {"badge-scrim": ${colour("#000000", 0.7490196228027344)}, "page": ${alias("md_sys_color.surface")}},
          "cathode_color_card-tone": {"container": ${alias("md_sys_color.surface-container")}},
          "cathode_font": {"roundness": ${px(100.0)}},
          "cathode_light": {"accent": ${colour("#ff3046")}},
          "cathode_motion": {"opening": {"line": ${px(185.0)}}},
          "cathode_opacity": {"disabled": ${number(38.0)}},
          "cathode_shape": {"card-picture": ${px(44.0)}},
          "cathode_size": {
            "${'$'}extensions": {"ai.storyteller.figcraft": {"modes": ["Mode 1"]}},
            "card": {"width-focused": ${px(584.0)}, "thumbnail": ${px(279.0)}}
          },
          "cathode_space": {"step": {"1": ${px(4.0)}}, "page-start": ${px(176.0)}},
          "cathode_typescale": {"title-medium-increased": {
            "font": ${text("Google Sans Flex")}, "line-height": ${px(44.0)}, "size": ${px(36.0)}, "tracking": ${px(0.0)},
            "weight": ${number(500.0)}, "weight-emphasized": ${number(700.0)}
          }},
          "md_ref_palette": {"primary-key": ${colour("#ff3046")}},
          "md_sys_color": {
            "primary": ${colour("#e11937")}, "scrim": ${colour("#000000", 0.8784313797950745)},
            "secondary": ${alias("md_sys_color.inverse-surface")}
          },
          "md_sys_motion_spring": {"default-spatial": {"damping": ${px(0.8)}, "stiffness": ${px(380.0)}}},
          "md_sys_shape_corner": {"extra-large": ${px(56.0)}},
          "md_sys_typescale": {"display-small": {
            "font": ${text("Bricolage Grotesque")}, "line-height": ${px(88.0)}, "size": ${px(72.0)}, "tracking": ${px(-0.5)},
            "weight": ${number(600.0)}, "weight-emphasized": ${number(800.0)}
          }}
        }
    """

    private val kotlin = tokensToKotlin(export, packageName = "p")

    private fun assertHas(line: String) = assertTrue("$line\nis not in\n$kotlin", kotlin.lineSequence().any { it.trim() == line })

    @Test
    fun `colours keep their transparency`() {
        assertHas("val primary: Color = Color(0xFFE11937)")
        assertHas("val scrim: Color = Color(0xE0000000)")
        assertHas("val badgeScrim: Color = Color(0xBF000000)")
        assertHas("val accent: Color = Color(0xFFFF3046)")
    }

    @Test
    fun `an alias reads its target when asked, so their order never matters`() {
        assertHas("val secondary: Color get() = SysColor.inverseSurface")
        assertHas("val page: Color get() = SysColor.surface")
    }

    @Test
    fun `the drawings' pixels are halved into dp`() {
        assertHas("val cardWidthFocused: Dp = 292.dp")
        assertHas("val cardThumbnail: Dp = 139.5.dp")
        assertHas("val step1: Dp = 2.dp")
        assertHas("val pageStart: Dp = 88.dp")
    }

    @Test
    fun `both corner scales are one object`() {
        val corners = kotlin.substringAfter("object Corner {").substringBefore("}")
        assertTrue(corners, "val extraLarge: Dp = 28.dp" in corners && "val cardPicture: Dp = 22.dp" in corners)
        assertEquals(1, Regex("object Corner ").findAll(kotlin).count())
    }

    @Test
    fun `what the export calls a dimension keeps its real unit`() {
        assertHas("fun <T> defaultSpatial(): SpringSpec<T> = spring(0.8f, 380f)")
        assertHas("const val openingLine: Int = 185")
        assertHas("const val disabled: Float = 0.38f")
    }

    @Test
    fun `each type role is a pair of styles`() {
        assertHas("val displaySmall: TextStyle = textStyle(Typeface.BricolageGrotesque, 600, 36f, 44f, -0.25f)")
        assertHas("val displaySmallEmphasized: TextStyle = textStyle(Typeface.BricolageGrotesque, 800, 36f, 44f, -0.25f)")
        assertHas("val titleMediumIncreasedEmphasized: TextStyle = textStyle(Typeface.GoogleSansFlex, 700, 18f, 22f, 0f)")
    }

    @Test
    fun `what only the drawings use makes no code`() {
        assertFalse(kotlin, "roundness" in kotlin || "primaryKey" in kotlin || "container" in kotlin)
    }

    @Test
    fun `an unknown collection stops the build and is named`() {
        val error = assertThrows(IllegalArgumentException::class.java) { tokensToKotlin("""{"cathode_new": {}}""", "p") }

        assertTrue(error.message, "cathode_new" in error.message.orEmpty())
    }
}
