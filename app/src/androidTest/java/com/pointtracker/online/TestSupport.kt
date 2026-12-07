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
