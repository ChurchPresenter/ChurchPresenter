package org.churchpresenter.presentationengine

import org.apache.pdfbox.pdmodel.PDDocument
import org.apache.pdfbox.pdmodel.PDPage
import org.apache.pdfbox.pdmodel.PDPageContentStream
import org.apache.pdfbox.pdmodel.common.PDRectangle
import org.apache.pdfbox.pdmodel.font.PDType1Font
import org.apache.poi.openxml4j.opc.OPCPackage
import org.apache.poi.openxml4j.opc.PackagingURIHelper
import org.apache.poi.xslf.usermodel.XMLSlideShow
import org.apache.poi.xslf.usermodel.XSLFSlide
import org.apache.poi.xslf.usermodel.XSLFTextShape
import io.airlift.compress.snappy.SnappyCompressor
import org.apache.xmlbeans.XmlObject
import java.awt.Color
import java.awt.Rectangle
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import javax.imageio.ImageIO

/** Programmatic test fixtures — no binary files committed for these formats. */
object Fixtures {

    // ── Minimal protobuf writer, for hand-built Keynote IWA fixtures ──────────

    class ProtoWriter {
        val out = ByteArrayOutputStream()

        fun varintField(field: Int, value: Long) {
            writeVarint((field.toLong() shl 3) or 0L)
            writeVarint(value)
        }

        fun bytesField(field: Int, data: ByteArray) {
            writeVarint((field.toLong() shl 3) or 2L)
            writeVarint(data.size.toLong())
            out.write(data)
        }

        fun stringField(field: Int, value: String) = bytesField(field, value.toByteArray(Charsets.UTF_8))

        fun fixed32Field(field: Int, bits: Int) {
            writeVarint((field.toLong() shl 3) or 5L)
            for (i in 0 until 4) out.write((bits shr (8 * i)) and 0xFF)
        }

        fun floatField(field: Int, value: Float) = fixed32Field(field, java.lang.Float.floatToIntBits(value))

        fun fixed64Field(field: Int, bits: Long) {
            writeVarint((field.toLong() shl 3) or 1L)
            for (i in 0 until 8) out.write(((bits shr (8 * i)) and 0xFF).toInt())
        }

        fun doubleField(field: Int, value: Double) = fixed64Field(field, java.lang.Double.doubleToLongBits(value))

        fun writeVarint(value: Long) {
            var v = value
            while (true) {
                if (v and 0x7F.inv().toLong() == 0L) {
                    out.write(v.toInt())
                    return
                }
                out.write(((v and 0x7F) or 0x80).toInt())
                v = v ushr 7
            }
        }

        fun toByteArray(): ByteArray = out.toByteArray()
    }

    /** Encodes a whole `.iwa` chunk container (ArchiveInfo + MessageInfo framing) for [objects]. */
    fun buildIwa(objects: List<Triple<Long, Int, ByteArray>>, compressed: Boolean = false): ByteArray {
        val stream = ByteArrayOutputStream()
        for ((identifier, type, payload) in objects) {
            val messageInfo = ProtoWriter().apply {
                varintField(1, type.toLong())      // MessageInfo.type
                varintField(3, payload.size.toLong()) // MessageInfo.length
            }.toByteArray()
            val archiveInfo = ProtoWriter().apply {
                varintField(1, identifier)          // ArchiveInfo.identifier
                bytesField(2, messageInfo)          // ArchiveInfo.message_infos
            }.toByteArray()
            val lengthPrefix = ProtoWriter().apply { writeVarint(archiveInfo.size.toLong()) }.toByteArray()
            stream.write(lengthPrefix)
            stream.write(archiveInfo)
            stream.write(payload)
        }
        val raw = stream.toByteArray()
        val body: ByteArray
        val chunkType: Int
        if (compressed) {
            val compressor = SnappyCompressor()
            val buffer = ByteArray(compressor.maxCompressedLength(raw.size))
            val written = compressor.compress(raw, 0, raw.size, buffer, 0, buffer.size)
            body = buffer.copyOf(written)
            chunkType = 0
        } else {
            body = raw
            chunkType = 1
        }
        val file = ByteArrayOutputStream()
        file.write(chunkType)
        file.write(body.size and 0xFF)
        file.write((body.size shr 8) and 0xFF)
        file.write((body.size shr 16) and 0xFF)
        file.write(body)
        return file.toByteArray()
    }

    /** Writes [objects] as a directory-bundle `.key` (`ObjectIndex.load` accepts either a
     *  directory or a zip) — a single `Index/Test.iwa` chunk container holding all of them. */
    fun writeKeynoteDir(dir: File, objects: List<Triple<Long, Int, ByteArray>>): File {
        val bundle = File(dir, "fixture.key").apply { mkdirs() }
        File(bundle, "Index").mkdirs()
        File(bundle, "Index/Test.iwa").writeBytes(buildIwa(objects))
        return bundle
    }

    /** A .pptx with one slide per (bodyText, notesText) pair. */
    fun createPptx(dir: File, slides: List<Pair<String, String>>, name: String = "fixture.pptx"): File {
        val file = File(dir, name)
        XMLSlideShow().use { ppt ->
            for ((body, noteText) in slides) {
                val slide = ppt.createSlide()
                val box = slide.createTextBox()
                box.anchor = Rectangle(50, 50, 500, 120)
                box.text = body
                val shape = slide.createAutoShape()
                shape.anchor = Rectangle(80, 220, 240, 120)
                shape.fillColor = Color(0x33, 0x66, 0x99)
                if (noteText.isNotBlank()) {
                    val notes = ppt.getNotesSlide(slide)
                    val placeholder = notes.placeholders.filterIsInstance<XSLFTextShape>()
                        .firstOrNull { it.textType?.name?.contains("BODY") == true }
                        ?: notes.placeholders.getOrNull(1)
                    placeholder?.text = noteText
                }
            }
            file.outputStream().use { ppt.write(it) }
        }
        return file
    }

    /**
     * Adds a part to [pptx] under `ppt/fonts/` holding [bytes], with a font content type -- what a
     * deck saved with "embed fonts" carries, valid or not.
     */
    fun addEmbeddedFontPart(pptx: File, name: String, bytes: ByteArray) {
        OPCPackage.open(pptx).use { pkg ->
            val part = pkg.createPart(PackagingURIHelper.createPartName("/ppt/fonts/$name"), "application/x-fontdata")
            part.outputStream.use { it.write(bytes) }
        }
    }

    /** A PDF with [pages] pages, each labeled "Page N". */
    fun createPdf(dir: File, pages: Int, name: String = "fixture.pdf"): File {
        val file = File(dir, name)
        PDDocument().use { doc ->
            repeat(pages) { i ->
                val page = PDPage(PDRectangle(720f, 405f))
                doc.addPage(page)
                PDPageContentStream(doc, page).use { content ->
                    content.beginText()
                    content.setFont(PDType1Font.HELVETICA_BOLD, 36f)
                    content.newLineAtOffset(60f, 300f)
                    content.showText("Page ${i + 1}")
                    content.endText()
                    content.setNonStrokingColor(Color(200, 40, 40))
                    content.addRect(60f, 60f, 200f, 100f)
                    content.fill()
                }
            }
            doc.save(file)
        }
        return file
    }

    /** An animation target for [addTiming]. */
    data class TimingTarget(
        val shapeId: Long,
        /** Paragraph indices when the shape builds by paragraph; empty = whole-shape target. */
        val paragraphs: List<Int> = emptyList(),
    )

    /**
     * Injects a `<p:timing>` whose main sequence body is [mainSeqBody] verbatim, for tests that
     * need timing XML the [addTiming] shape does not produce (raw animate/scale/rotate behaviors,
     * keyframe lists, repeats, triggers). The wrapper — tmRoot, the sequence, the namespaces —
     * is the same one PowerPoint writes, so only the interesting part has to be spelled out.
     */
    fun addRawTiming(slide: XSLFSlide, mainSeqBody: String) {
        val pNs = "http://schemas.openxmlformats.org/presentationml/2006/main"
        val aNs = "http://schemas.openxmlformats.org/drawingml/2006/main"
        val timingXml = """
            <p:timing xmlns:p="$pNs" xmlns:a="$aNs">
              <p:tnLst><p:par>
                <p:cTn id="1" dur="indefinite" restart="never" nodeType="tmRoot">
                  <p:childTnLst><p:seq concurrent="1" nextAc="seek">
                    <p:cTn id="2" dur="indefinite" nodeType="mainSeq">
                      <p:childTnLst>$mainSeqBody</p:childTnLst>
                    </p:cTn>
                  </p:seq></p:childTnLst>
                </p:cTn>
              </p:par></p:tnLst>
            </p:timing>
        """.trimIndent()
        injectTiming(slide, timingXml)
    }

    /**
     * Injects a realistic `<p:timing>` main sequence into [slide]: one click step per target,
     * each with a `set style.visibility` + `animEffect fade` behavior — the same shape
     * PowerPoint itself writes for a Fade entrance.
     */
    fun addTiming(slide: XSLFSlide, targets: List<TimingTarget>) {
        val pNs = "http://schemas.openxmlformats.org/presentationml/2006/main"
        val aNs = "http://schemas.openxmlformats.org/drawingml/2006/main"
        var nextId = 10
        val steps = StringBuilder()
        for (target in targets) {
            val tgtElements = if (target.paragraphs.isEmpty()) {
                listOf("""<p:spTgt spid="${target.shapeId}"/>""")
            } else {
                target.paragraphs.map { p ->
                    """<p:spTgt spid="${target.shapeId}"><p:txEl><p:pRg st="$p" end="$p"/></p:txEl></p:spTgt>"""
                }
            }
            for (tgt in tgtElements) {
                val clickId = nextId++
                val innerId = nextId++
                val effectId = nextId++
                val setId = nextId++
                val fadeId = nextId++
                steps.append(
                    """
                    <p:par><p:cTn id="$clickId" fill="hold">
                      <p:stCondLst><p:cond delay="indefinite"/></p:stCondLst>
                      <p:childTnLst><p:par><p:cTn id="$innerId" fill="hold">
                        <p:stCondLst><p:cond delay="0"/></p:stCondLst>
                        <p:childTnLst><p:par>
                          <p:cTn id="$effectId" presetID="10" presetClass="entr" presetSubtype="0" fill="hold" grpId="0" nodeType="clickEffect">
                            <p:stCondLst><p:cond delay="0"/></p:stCondLst>
                            <p:childTnLst>
                              <p:set>
                                <p:cBhvr>
                                  <p:cTn id="$setId" dur="1" fill="hold"><p:stCondLst><p:cond delay="0"/></p:stCondLst></p:cTn>
                                  <p:tgtEl>$tgt</p:tgtEl>
                                  <p:attrNameLst><p:attrName>style.visibility</p:attrName></p:attrNameLst>
                                </p:cBhvr>
                                <p:to><p:strVal val="visible"/></p:to>
                              </p:set>
                              <p:animEffect transition="in" filter="fade">
                                <p:cBhvr>
                                  <p:cTn id="$fadeId" dur="500"/>
                                  <p:tgtEl>$tgt</p:tgtEl>
                                </p:cBhvr>
                              </p:animEffect>
                            </p:childTnLst>
                          </p:cTn>
                        </p:par></p:childTnLst>
                      </p:cTn></p:par></p:childTnLst>
                    </p:cTn></p:par>
                    """.trimIndent()
                )
            }
        }
        val timingXml = """
            <p:timing xmlns:p="$pNs" xmlns:a="$aNs">
              <p:tnLst><p:par>
                <p:cTn id="1" dur="indefinite" restart="never" nodeType="tmRoot">
                  <p:childTnLst><p:seq concurrent="1" nextAc="seek">
                    <p:cTn id="2" dur="indefinite" nodeType="mainSeq">
                      <p:childTnLst>$steps</p:childTnLst>
                    </p:cTn>
                  </p:seq></p:childTnLst>
                </p:cTn>
              </p:par></p:tnLst>
            </p:timing>
        """.trimIndent()

        injectTiming(slide, timingXml)
    }

    /** Copies a whole `<p:timing>` fragment onto the end of the slide's XML. */
    private fun injectTiming(slide: XSLFSlide, timingXml: String) {
        val fragment = XmlObject.Factory.parse(timingXml)
        val source = fragment.newCursor()
        source.toFirstChild()
        val target = slide.xmlObject.newCursor()
        target.toEndToken()
        source.copyXml(target)
        source.close()
        target.close()
    }

    fun jpegBytes(width: Int, height: Int, color: Color): ByteArray {
        val image = BufferedImage(width, height, BufferedImage.TYPE_INT_RGB)
        val g = image.createGraphics()
        g.color = color
        g.fillRect(0, 0, width, height)
        g.dispose()
        val baos = ByteArrayOutputStream()
        ImageIO.write(image, "jpg", baos)
        return baos.toByteArray()
    }

    /**
     * A synthetic .key zip. [previewPdf] lands at QuickLook/Preview.pdf when non-null;
     * [thumbnails] maps `st-` file names (placed under Data/) to JPEG bytes; [slideIwaIds]
     * produce empty Index/Slide-<id>.iwa entries in the given (presentation) order.
     */
    fun createKeynoteZip(
        dir: File,
        previewPdf: ByteArray?,
        thumbnails: Map<String, ByteArray>,
        slideIwaIds: List<Long>,
        name: String = "fixture.key",
    ): File {
        val file = File(dir, name)
        ZipOutputStream(file.outputStream()).use { zip ->
            if (previewPdf != null) {
                zip.putNextEntry(ZipEntry("QuickLook/Preview.pdf"))
                zip.write(previewPdf)
                zip.closeEntry()
            }
            for (id in slideIwaIds) {
                zip.putNextEntry(ZipEntry("Index/Slide-$id.iwa"))
                zip.write(ByteArray(4))
                zip.closeEntry()
            }
            for ((thumbName, bytes) in thumbnails) {
                zip.putNextEntry(ZipEntry("Data/$thumbName"))
                zip.write(bytes)
                zip.closeEntry()
            }
        }
        return file
    }
}
