package org.churchpresenter.canvas

import org.churchpresenter.core.models.io.LatestWriteQueue

/** A queue that writes on the calling thread, so a test sees its file as soon as it has saved. */
internal val inlineWrites = LatestWriteQueue { task -> task.run() }
