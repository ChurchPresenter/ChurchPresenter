package org.churchpresenter.presentationengine

import org.apache.poi.xslf.usermodel.XSLFTextShape

/** Leaves the shape with no paragraph at all; POI's `clearText` keeps an empty one, which draws as a line. */
fun XSLFTextShape.removeAllParagraphs() {
    textParagraphs.toList().forEach { removeTextParagraph(it) }
}
