package io.github.andrianleah.cathode.core.testing

import android.content.res.Resources
import android.content.res.XmlResourceParser

/** The app's resources, that count the texts and the pictures [read] from its file: on a TV that may wait for the disk. */
@Suppress("DEPRECATION") // Android's own way to make them leaves no place to count.
class CountedResources(of: Resources) : Resources(of.assets, of.displayMetrics, of.configuration) {
    var read = 0
        private set

    override fun getText(id: Int): CharSequence = super.getText(id).also { read++ }

    override fun getXml(id: Int): XmlResourceParser = super.getXml(id).also { read++ }
}
