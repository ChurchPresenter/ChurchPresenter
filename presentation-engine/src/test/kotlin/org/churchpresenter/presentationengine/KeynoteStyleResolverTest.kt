package org.churchpresenter.presentationengine

import org.churchpresenter.presentationengine.Fixtures.ProtoWriter
import org.churchpresenter.presentationengine.keynote.IwaMessage
import org.churchpresenter.presentationengine.keynote.KeynoteStyleResolver
import org.churchpresenter.presentationengine.keynote.KeynoteTextBoxStyle
import org.churchpresenter.presentationengine.keynote.KnPadding
import org.churchpresenter.presentationengine.keynote.ObjectIndex
import java.awt.Color
import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import org.churchpresenter.presentationengine.keynote.KnFields as F

class KeynoteStyleResolverTest {

    private val temp: File = Files.createTempDirectory("keynote-style-test").toFile()

    @AfterTest
    fun cleanUp() {
        temp.deleteRecursively()
    }

    private fun proto(block: ProtoWriter.() -> Unit): ByteArray = ProtoWriter().apply(block).toByteArray()

    private fun reference(id: Long) = proto { varintField(F.REFERENCE_IDENTIFIER, id) }

    private fun color(r: Float? = null, g: Float? = null, b: Float? = null, a: Float? = null) = proto {
        varintField(F.COLOR_MODEL, 1)
        r?.let { floatField(F.COLOR_R, it) }
        g?.let { floatField(F.COLOR_G, it) }
        b?.let { floatField(F.COLOR_B, it) }
        a?.let { floatField(F.COLOR_A, it) }
    }

    private fun message(bytes: ByteArray) = assertNotNull(IwaMessage.parse(bytes))

    private fun index(vararg objects: Triple<Long, Int, ByteArray>): ObjectIndex {
        val dir = Files.createTempDirectory(temp.toPath(), "deck").toFile()
        return assertNotNull(ObjectIndex.load(Fixtures.writeKeynoteDir(dir, objects.toList())))
    }

    private fun style(parent: Long?, props: ByteArray?) = proto {
        if (parent != null) {
            bytesField(F.STYLE_SUPER, proto { bytesField(F.TSS_STYLE_PARENT, reference(parent)) })
        }
        if (props != null) bytesField(F.SHAPE_STYLE_PROPERTIES, props)
    }

    private fun fillWithColor(c: ByteArray) = proto { bytesField(F.FILL_COLOR, c) }

    private val empty = index(Triple(1L, 1, proto { varintField(1, 1) }))

    @Test
    fun `a color with no channels is opaque black and out-of-range channels are clamped`() {
        assertEquals(Color(0f, 0f, 0f, 1f), KeynoteStyleResolver.parseColor(message(color())))
        assertEquals(Color(1f, 0f, 0.5f, 1f), KeynoteStyleResolver.parseColor(message(color(2f, -1f, 0.5f, 3f))))
    }

    @Test
    fun `a gradient fill degrades to its first stop`() {
        val stop = proto { bytesField(F.GRADIENT_STOP_COLOR, color(0f, 0f, 1f, 1f)) }
        val gradient = proto { bytesField(F.GRADIENT_STOPS, stop) }
        val fill = proto { bytesField(F.FILL_GRADIENT, gradient) }
        assertEquals(Color.BLUE, KeynoteStyleResolver.parseFill(empty, message(fill))?.color)

        val colorless = proto {
            bytesField(F.FILL_GRADIENT, proto { bytesField(F.GRADIENT_STOPS, proto { varintField(9, 1) }) })
        }
        assertNull(KeynoteStyleResolver.parseFill(empty, message(colorless)))
    }

    @Test
    fun `an image fill names its data file only when it can be drawn`() {
        val metadata = proto {
            bytesField(
                F.PACKAGE_METADATA_DATAS,
                proto {
                    varintField(F.DATA_INFO_IDENTIFIER, 7)
                    stringField(F.DATA_INFO_FILE_NAME, "bg.png")
                },
            )
            bytesField(
                F.PACKAGE_METADATA_DATAS,
                proto {
                    varintField(F.DATA_INFO_IDENTIFIER, 8)
                    stringField(F.DATA_INFO_PREFERRED_FILE_NAME, "clip.mov")
                },
            )
        }
        val index = index(Triple(1L, F.TYPE_TSP_PACKAGE_METADATA, metadata))

        fun imageFill(dataId: Long) = message(
            proto {
                bytesField(
                    F.FILL_IMAGE,
                    proto {
                        bytesField(F.IMAGE_FILL_DATA, proto { varintField(F.DATA_REFERENCE_IDENTIFIER, dataId) })
                    },
                )
            },
        )

        assertEquals("bg.png", KeynoteStyleResolver.parseFill(index, imageFill(7))?.imageFile)
        assertNull(KeynoteStyleResolver.parseFill(index, imageFill(8)), "a movie is not an image fill")
        assertNull(KeynoteStyleResolver.parseFill(index, imageFill(9)), "an unknown data id")
    }

    @Test
    fun `shape style values are inherited from the nearest style that sets them`() {
        val strokeNoColor = proto { floatField(F.STROKE_WIDTH, 4f) }
        val strokeColored = proto {
            bytesField(F.STROKE_COLOR, color(1f, 0f, 0f))
            floatField(F.STROKE_WIDTH, 2f)
        }
        val childProps = proto {
            floatField(F.SHAPE_PROPS_OPACITY, 0.5f)
            bytesField(F.SHAPE_PROPS_STROKE, strokeNoColor)
        }
        val parentProps = proto {
            bytesField(F.SHAPE_PROPS_FILL, fillWithColor(color(0f, 1f, 0f)))
            bytesField(F.SHAPE_PROPS_STROKE, strokeColored)
        }
        val index = index(
            Triple(10L, F.TYPE_TSD_SHAPE_STYLE, style(11L, childProps)),
            Triple(11L, F.TYPE_TSD_SHAPE_STYLE, style(null, parentProps)),
        )

        val resolved = assertNotNull(KeynoteStyleResolver.resolveShapeStyle(index, 10L))
        assertEquals(Color.GREEN, resolved.fill?.color)
        assertEquals(Color.RED, resolved.strokeColor)
        assertEquals(2.0, resolved.strokeWidthPt, 1e-6, "the width beside the colour taken")
        assertEquals(0.5, resolved.opacity, 1e-6)
    }

    @Test
    fun `with no stroke colour anywhere the farthest stroke width is used`() {
        val near = proto {
            bytesField(F.SHAPE_PROPS_STROKE, proto { floatField(F.STROKE_WIDTH, 1f) })
            floatField(F.SHAPE_PROPS_OPACITY, 1f)
        }
        val far = proto { bytesField(F.SHAPE_PROPS_STROKE, proto { floatField(F.STROKE_WIDTH, 6f) }) }
        val index = index(
            Triple(10L, F.TYPE_TSD_SHAPE_STYLE, style(11L, near)),
            Triple(11L, F.TYPE_TSD_SHAPE_STYLE, style(null, far)),
        )

        val resolved = assertNotNull(KeynoteStyleResolver.resolveShapeStyle(index, 10L))
        assertNull(resolved.strokeColor)
        assertNull(resolved.fill)
        assertEquals(6.0, resolved.strokeWidthPt, 1e-6)
    }

    @Test
    fun `a style chain that sets nothing resolves to nothing`() {
        val index = index(
            Triple(10L, F.TYPE_TSD_SHAPE_STYLE, style(null, proto { varintField(9, 1) })),
            Triple(12L, F.TYPE_TSWP_CHARACTER_STYLE, style(null, null)),
        )
        assertNull(KeynoteStyleResolver.resolveShapeStyle(index, 10L))
        assertNull(KeynoteStyleResolver.resolveShapeStyle(index, null))
        assertNull(KeynoteStyleResolver.resolveCharProps(index, 12L))
    }

    @Test
    fun `character properties merge up the chain and stop once complete`() {
        fun charStyle(parent: Long?, props: ProtoWriter.() -> Unit) = proto {
            if (parent != null) {
                bytesField(F.STYLE_SUPER, proto { bytesField(F.TSS_STYLE_PARENT, reference(parent)) })
            }
            bytesField(F.CHARACTER_STYLE_PROPERTIES, ProtoWriter().apply(props).toByteArray())
        }
        val index = index(
            Triple(
                20L,
                F.TYPE_TSWP_CHARACTER_STYLE,
                charStyle(21L) {
                    stringField(F.CHAR_PROPS_FONT_NAME, "Avenir")
                    varintField(F.CHAR_PROPS_ITALIC, 1)
                },
            ),
            Triple(
                21L,
                F.TYPE_TSWP_CHARACTER_STYLE,
                charStyle(22L) {
                    stringField(F.CHAR_PROPS_FONT_NAME, "Ignored")
                    floatField(F.CHAR_PROPS_FONT_SIZE, 36f)
                    varintField(F.CHAR_PROPS_BOLD, 1)
                    bytesField(F.CHAR_PROPS_FONT_COLOR, color(1f, 1f, 1f))
                },
            ),
            Triple(22L, F.TYPE_TSWP_CHARACTER_STYLE, charStyle(null) { varintField(F.CHAR_PROPS_BOLD, 0) }),
        )

        val props = assertNotNull(KeynoteStyleResolver.resolveCharProps(index, 20L))
        assertEquals("Avenir", props.fontName)
        assertEquals(36.0, props.fontSize)
        assertEquals(true, props.bold)
        assertEquals(true, props.italic)
        assertEquals(Color.WHITE, props.color)
    }

    // ── Text boxes ────────────────────────────────────────────────────────────

    private val textBoxStyleType = 2025

    /**
     * A text box style (TSWP), whose super is a shape style (TSD) whose own super is the TSS
     * style holding the parent — the parent sits one level deeper than in other styles.
     */
    private fun textBoxStyle(parent: Long?, props: ByteArray?) = proto {
        bytesField(
            F.STYLE_SUPER,
            proto {
                bytesField(
                    F.STYLE_SUPER,
                    proto { if (parent != null) bytesField(F.TSS_STYLE_PARENT, reference(parent)) },
                )
            },
        )
        if (props != null) bytesField(F.TSWP_SHAPE_STYLE_PROPERTIES, props)
    }

    @Test
    fun `a text box takes shrink, alignment and padding from the nearest style that sets each`() {
        val padding = proto {
            floatField(F.PADDING_LEFT, 4f)
            floatField(F.PADDING_TOP, 5f)
            floatField(F.PADDING_RIGHT, 6f)
            floatField(F.PADDING_BOTTOM, 7f)
        }
        val parentProps = proto {
            varintField(F.TSWP_SHAPE_PROPS_SHRINK, 0)
            varintField(F.TSWP_SHAPE_PROPS_VALIGN, 1)
            bytesField(F.TSWP_SHAPE_PROPS_PADDING, padding)
        }
        val childProps = proto { varintField(F.TSWP_SHAPE_PROPS_SHRINK, 1) }
        val index = index(
            Triple(1L, textBoxStyleType, textBoxStyle(parent = null, props = parentProps)),
            Triple(2L, textBoxStyleType, textBoxStyle(parent = 1L, props = childProps)),
        )

        val layout = KeynoteTextBoxStyle.resolveTextBoxLayout(index, 2L)
        assertEquals(true, layout.shrinkToFit, "the child's own setting wins over its parent's")
        assertEquals(1, layout.verticalAlignment, "the parent supplies what the child leaves unset")
        assertEquals(KnPadding(4.0, 5.0, 6.0, 7.0), layout.padding)
    }

    @Test
    fun `a text box with no style is top aligned, unpadded and never shrinks`() {
        val layout = KeynoteTextBoxStyle.resolveTextBoxLayout(empty, null)
        assertEquals(false, layout.shrinkToFit)
        assertEquals(0, layout.verticalAlignment)
        assertEquals(KnPadding.NONE, layout.padding)
    }

    @Test
    fun `a paragraph inherits its alignment from a parent paragraph style`() {
        val centred = proto {
            bytesField(F.PARAGRAPH_STYLE_PARA_PROPERTIES, proto { varintField(F.PARA_PROPS_ALIGNMENT, 2) })
        }
        val index = index(
            Triple(1L, F.TYPE_TSWP_PARAGRAPH_STYLE, centred),
            Triple(2L, F.TYPE_TSWP_PARAGRAPH_STYLE, style(parent = 1L, props = null)),
        )
        assertEquals(2, KeynoteStyleResolver.resolveParagraphAlignment(index, 2L))
        assertNull(KeynoteStyleResolver.resolveParagraphAlignment(empty, null))
    }
}
