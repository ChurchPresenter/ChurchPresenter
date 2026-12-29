package org.churchpresenter.slides.presenter

import org.churchpresenter.settings.ColorKey

/** Whether [source] has been worked out with [key] taken out, so a test can wait for that picture. */
fun isKeyed(source: Any, key: ColorKey): Boolean = KeyedImages.shared.ready(source, key) != null
