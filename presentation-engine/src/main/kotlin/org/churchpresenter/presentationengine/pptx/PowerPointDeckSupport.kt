package org.churchpresenter.presentationengine.pptx

import org.apache.poi.EncryptedDocumentException
import org.apache.poi.openxml4j.opc.PackagePart
import org.apache.poi.sl.usermodel.Placeholder
import org.apache.poi.sl.usermodel.Slide
import org.apache.poi.sl.usermodel.SlideShow
import org.apache.poi.sl.usermodel.SlideShowFactory
import org.apache.poi.sl.usermodel.TextShape
import org.apache.poi.xslf.usermodel.XMLSlideShow
import org.apache.poi.xslf.usermodel.XSLFGroupShape
import org.apache.poi.xslf.usermodel.XSLFShape
import org.apache.poi.xslf.usermodel.XSLFSlide
import org.churchpresenter.presentationengine.fonts.SlideFontRegistry
import org.churchpresenter.presentationengine.model.DeckLoadError
import org.churchpresenter.presentationengine.model.LayerSpec
import org.churchpresenter.presentationengine.model.SlideTransitionSpec
import org.churchpresenter.presentationengine.model.Timeline
import org.churchpresenter.presentationengine.timeline.TimelineCompiler
import java.io.File
import java.io.IOException

/** Per-slide parse results. */
internal data class PowerPointSlideMeta(
    val notes: String,
    /** Layer decomposition for animated playback; null = single static composite. */
    val layers: List<LayerSpec>?,
    val timeline: Timeline?,
    val transition: SlideTransitionSpec?,
)

/** Metadata read from a PPTX/PPT without rendering anything. */
internal data class PowerPointMetadata(
    val slideCount: Int,
    val pageWidthPt: Double,
    val pageHeightPt: Double,
    val slides: List<PowerPointSlideMeta>,
    val warnings: List<String>,
)

internal sealed interface PowerPointMetadataResult {
    data class Success(val metadata: PowerPointMetadata) : PowerPointMetadataResult
    data class Failure(val error: DeckLoadError, val detail: String?) : PowerPointMetadataResult
}

internal object PowerPointDeckSupport {

    /**
     * Opens a slide show with format auto-detection (works for both .pptx and .ppt).
     *
     * Every POI `SlideShow` in this module is created here, which is what makes it the place to
     * apply [PoiLimits] — the alternative, initialising from the app's startup thread, races the
     * first deck load.
     */
    fun open(file: File): SlideShow<*, *> {
        PoiLimits.apply()
        return SlideShowFactory.create(file, null, true)
            .also { registerEmbeddedFonts(it) }
            .also { show ->
                (show as? XMLSlideShow)?.let {
                    addMissingFillRects(it)
                }
            }
    }

    /**
     * Registers fonts embedded in the document (the fntdata parts under ppt/fonts — plain TTF
     * payloads) into the JVM so slides render with the deck's own typefaces even when they
     * aren't installed. Obfuscated or embed-restricted payloads simply fail registration and
     * fall back to the substitution table.
     */
    private fun registerEmbeddedFonts(show: SlideShow<*, *>) {
        val pkg = (show as? XMLSlideShow)?.`package` ?: return
        try {
            pkg.parts.asSequence()
                .filter { it.contentType.contains("font", ignoreCase = true) }
                .forEach { registerFontPart(it) }
        } catch (_: Exception) { /* Without its embedded fonts the deck is drawn with substitutes. */ }
    }

    /** One embedded font; a payload that cannot be read is skipped rather than failing the deck. */
    private fun registerFontPart(part: PackagePart) {
        try {
            SlideFontRegistry.registerFontStream(part.inputStream)
        } catch (_: Exception) { /* This font is substituted; the rest of the deck is unaffected. */ }
    }

    fun readMetadata(file: File): PowerPointMetadataResult {
        return try {
            open(file).use { show ->
                val slides = show.slides
                if (slides.isEmpty()) {
                    return PowerPointMetadataResult.Failure(DeckLoadError.EMPTY_DOCUMENT, null)
                }
                val pageSize = show.pageSize
                val warnings = mutableListOf<String>()
                PowerPointMetadataResult.Success(
                    PowerPointMetadata(
                        slideCount = slides.size,
                        pageWidthPt = pageSize.getWidth(),
                        pageHeightPt = pageSize.getHeight(),
                        slides = slides.mapIndexed { index, slide ->
                            slideMeta(slide, index, pageSize.getWidth(), pageSize.getHeight(), warnings)
                        },
                        warnings = warnings,
                    ),
                )
            }
        } catch (e: EncryptedDocumentException) {
            PowerPointMetadataResult.Failure(DeckLoadError.PASSWORD_PROTECTED, e.message)
        } catch (e: IOException) {
            PowerPointMetadataResult.Failure(DeckLoadError.PARSE_FAILED, e.message)
        }
    }

    private fun slideMeta(
        slide: Slide<*, *>,
        slideIndex: Int,
        pageWidthPt: Double,
        pageHeightPt: Double,
        warnings: MutableList<String>,
    ): PowerPointSlideMeta {
        val notes = extractNotes(slide)
        if (slide !is XSLFSlide) {
            // Legacy .ppt: static forever (the binary format exposes no usable animation data).
            return PowerPointSlideMeta(notes, layers = null, timeline = null, transition = null)
        }
        val (layers, timeline) = try {
            slideAnimation(slide, slideIndex, pageWidthPt, pageHeightPt, warnings)
        } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
            // One slide's animation is parsed by POI out of arbitrary XML, which throws whatever its
            // internals do; the slide drops to static rather than failing the deck.
            warnings.add("Slide ${slideIndex + 1}: animation parse failed (${e.message}) — static")
            null to null
        }
        return PowerPointSlideMeta(
            notes = notes,
            layers = layers,
            timeline = timeline,
            transition = TransitionParser.parse(slide),
        )
    }

    /**
     * The slide's layer decomposition and the timeline driving it; null layers mean a single
     * static composite. Throws whatever POI throws on malformed timing XML.
     */
    private fun slideAnimation(
        slide: XSLFSlide,
        slideIndex: Int,
        pageWidthPt: Double,
        pageHeightPt: Double,
        warnings: MutableList<String>,
    ): Pair<List<LayerSpec>?, Timeline?> {
        val layers = PptxLayerPlanner.plan(slide, AnimationTargetScanner.scan(slide)) ?: return null to null
        val compiled = TimelineCompiler(
            slideWidthPt = pageWidthPt,
            slideHeightPt = pageHeightPt,
            resolveLayers = layerResolver(slide, layers),
        ).compile(TimingParser.parse(slide))
        if (compiled == null) {
            // Nothing usable compiled. A video layer still needs its own identity even
            // with no animation driving it — the app finds it there to drive playback —
            // so only fall back to the flattened static composite when there isn't one.
            // (KeynoteDeckSupport's native path makes the same exception, for the same
            // reason; without this a slide holding only an unanimated video loses the
            // layer the planner deliberately created for it.)
            return layers.takeIf { it.any { spec -> spec is LayerSpec.Media } } to null
        }
        compiled.warnings.forEach { warnings.add("Slide ${slideIndex + 1}: $it") }
        val visible = layers.map { spec ->
            if (spec.id in compiled.initiallyHiddenLayerIds) spec.withInitiallyVisible(false) else spec
        }
        return visible to compiled.timeline
    }

    /**
     * Maps a behavior target (shape id + optional paragraph) to the planner's layer ids.
     * A target inside a group resolves to the enclosing top-level group layer; a whole-shape
     * target on a paragraph-built shape fans out to every paragraph layer.
     */
    private fun layerResolver(
        slide: XSLFSlide,
        layers: List<LayerSpec>,
    ): (Long, Int?) -> List<TimelineCompiler.LayerIdWithBounds> {
        val topIndexByShapeId = mutableMapOf<Long, Int>()
        slide.shapes.forEachIndexed { index, shape ->
            collectShapeIds(shape).forEach { id -> topIndexByShapeId.putIfAbsent(id, index) }
        }
        val shapeLayers = layers.filterIsInstance<LayerSpec.Shape>().associateBy { it.shapeIndex }
        val paragraphLayers = layers.filterIsInstance<LayerSpec.ParagraphText>().groupBy { it.shapeIndex }
        val mediaLayers = layers.filterIsInstance<LayerSpec.Media>().associateBy { it.shapeIndex }

        return fun(shapeId: Long, paragraphIndex: Int?): List<TimelineCompiler.LayerIdWithBounds> {
            val topIndex = topIndexByShapeId[shapeId] ?: return emptyList()
            val paras = paragraphLayers[topIndex]
            if (paras != null) {
                return paras.filter { paragraphIndex == null || it.paragraphIndex == paragraphIndex }
                    .map { TimelineCompiler.LayerIdWithBounds(it.id, it.boundsPt) }
            }
            val whole = shapeLayers[topIndex]?.let { TimelineCompiler.LayerIdWithBounds(it.id, it.boundsPt) }
                ?: mediaLayers[topIndex]?.let { TimelineCompiler.LayerIdWithBounds(it.id, it.boundsPt) }
            return listOfNotNull(whole)
        }
    }

    private fun collectShapeIds(shape: XSLFShape): List<Long> {
        val ids = mutableListOf(shape.shapeId.toLong())
        if (shape is XSLFGroupShape) {
            shape.shapes.forEach { ids.addAll(collectShapeIds(it)) }
        }
        return ids
    }

    private fun LayerSpec.withInitiallyVisible(visible: Boolean): LayerSpec = when (this) {
        is LayerSpec.Shape -> copy(initiallyVisible = visible)
        is LayerSpec.ParagraphText -> copy(initiallyVisible = visible)
        is LayerSpec.Background -> copy(initiallyVisible = visible)
        is LayerSpec.StaticComposite -> copy(initiallyVisible = visible)
        is LayerSpec.Media -> copy(initiallyVisible = visible)
    }

    private fun extractNotes(slide: Slide<*, *>): String {
        return try {
            val notesSheet = slide.notes ?: return ""
            // Speaker notes live in the BODY placeholder; the other text shapes on a notes
            // sheet are master boilerplate (date, slide number, header/footer).
            notesSheet.shapes
                .filterIsInstance<TextShape<*, *>>()
                .filter { it.placeholder == Placeholder.BODY }
                .mapNotNull { shape -> shape.text?.trim()?.takeIf { it.isNotBlank() } }
                .joinToString("\n")
        } catch (_: Exception) {
            ""
        }
    }
}
