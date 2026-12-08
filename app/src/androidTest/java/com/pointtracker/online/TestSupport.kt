package com.pointtracker.online

import android.content.Context
import android.graphics.Bitmap
import androidx.test.platform.app.InstrumentationRegistry
import com.pointtracker.online.data.db.AppDatabase
import com.pointtracker.online.data.db.SavedPlace
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import java.io.File
import java.io.FileOutputStream

/** Screenshots land in the app's files dir and are pulled off the emulator by CI. */
/**
 * True when the map band of a picture has real cartography on it: a blank map is one flat colour,
 * a drawn map is not.
 */
fun mapPainted(bitmap: Bitmap): Boolean {
    // Only the middle of the map band: the floating controls and the sheet have colours of their
    // own, and counting those would let a blank map pass as a drawn one.
    val seen = HashSet<Int>()
    var y = (bitmap.height * 0.24f).toInt()
    val bottom = (bitmap.height * 0.44f).toInt()
    val left = (bitmap.width * 0.30f).toInt()
    val right = (bitmap.width * 0.70f).toInt()
    while (y < bottom) {
        var x = left
        while (x < right) {
            seen.add(bitmap.getPixel(x, y))
            x += 4
        }
        y += 4
    }
    return seen.size > 40
}

object Shots {
    private val dir: File by lazy {
        File(InstrumentationRegistry.getInstrumentation().targetContext.filesDir, "shots").apply { mkdirs() }
    }

    fun capture(name: String): File {
        val bitmap: Bitmap = InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot()
        val file = File(dir, "$name.png")
        FileOutputStream(file).use { out -> bitmap.compress(Bitmap.CompressFormat.PNG, 100, out) }
        assertTrue("screenshot $name came out empty", file.length() > 5_000)
        return file
    }

    /**
     * A picture of the map is only worth sending when the map is on it. The map's GL surface can
     * come back empty for a frame, so this takes the shot again until cartography is there.
     */
    fun capturePainted(name: String, attempts: Int = 8): File {
        var last: Bitmap? = null
        repeat(attempts) {
            val bitmap = InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot()
            last = bitmap
            if (mapPainted(bitmap)) {
                return write(name, bitmap)
            }
            println("the map was not painted yet for $name, taking the picture again")
            Thread.sleep(1_500)
        }
        println("the map never painted for $name")
        return write(name, last!!)
    }

    /** A line of numbers from a test, kept next to the pictures so the run carries its own proof. */
    fun note(name: String, text: String) {
        File(dir, "$name.txt").writeText(text)
        println(text)
    }

    /**
     * The same picture, but the answer matters: true only when the frame really has cartography on
     * it. Used where a blank frame would be mistaken for the app failing to draw.
     */
    fun capturePaintedStrict(name: String, attempts: Int = 10): Boolean {
        var last: Bitmap? = null
        repeat(attempts) {
            val bitmap = InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot()
            last = bitmap
            if (mapPainted(bitmap)) {
                write(name, bitmap)
                return true
            }
            println("the map was not painted yet for $name, taking the picture again")
            Thread.sleep(1_500)
        }
        write(name, last!!)
        println("the map never painted for $name")
        return false
    }

    private fun write(name: String, bitmap: Bitmap): File {
        val file = File(dir, "$name.png")
        FileOutputStream(file).use { out -> bitmap.compress(Bitmap.CompressFormat.PNG, 100, out) }
        assertTrue("screenshot $name came out empty", file.length() > 5_000)
        return file
    }
}

object TestData {

    fun context(): Context = InstrumentationRegistry.getInstrumentation().targetContext

    /** Three places inside one compound, metres apart, with full precision coordinates. */
    fun compoundPlaces(): List<SavedPlace> = listOf(
        SavedPlace(
            name = "Compound gate",
            lat = 30.0444123,
            lon = 31.2357012,
            accuracyAtSaveM = 4.0f,
            category = "Gate"
        ),
        SavedPlace(
            name = "Building A entrance",
            lat = 30.0444390,
            lon = 31.2357045,
            accuracyAtSaveM = 4.5f,
            category = "Entrance",
            notes = "Two steps up from the gate"
        ),
        SavedPlace(
            name = "Parking entrance",
            lat = 30.0444211,
            lon = 31.2357333,
            accuracyAtSaveM = 5.0f,
            category = "Parking"
        )
    )

    fun seed(): List<SavedPlace> = runBlocking {
        val dao = AppDatabase.get(context()).placeDao()
        val ids = compoundPlaces().map { dao.insert(it) }
        dao.allOnce()
    }

    fun clear() = runBlocking {
        AppDatabase.get(context()).placeDao().clear()
    }

    fun placeCount(): Int = runBlocking { AppDatabase.get(context()).placeDao().count() }

    fun setLanguage(tag: String) = runBlocking {
        val dao = AppDatabase.get(context()).settingsDao()
        val current = dao.get() ?: com.pointtracker.online.data.db.UserSettings()
        dao.upsert(current.copy(language = tag))
    }

    fun setTheme(theme: String) = runBlocking {
        val dao = AppDatabase.get(context()).settingsDao()
        val current = dao.get() ?: com.pointtracker.online.data.db.UserSettings()
        dao.upsert(current.copy(theme = theme))
    }
}
