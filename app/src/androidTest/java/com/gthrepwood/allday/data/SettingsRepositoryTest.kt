package com.gthrepwood.allday.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class SettingsRepositoryTest {

    private lateinit var context: Context
    private lateinit var repo: SettingsRepository

    @Before
    fun setup() = runTest {
        context = ApplicationProvider.getApplicationContext<Context>()
        repo = SettingsRepository(context)
    }

    @After
    fun teardown() {
        context.getSharedPreferences("settings", Context.MODE_PRIVATE).edit().clear().commit()
        val file = java.io.File(context.filesDir, "settings.json")
        file.delete()
    }

    @Test
    fun update_todoCategory_persistsAndLoads() = runTest {
        val initialSettings = repo.settings.first()
        assertEquals("", initialSettings.todoCategory)
        
        repo.update { it.copy(todoCategory = "Household and Cleaning") }
        
        val updatedSettings = repo.settings.first()
        assertEquals("Household and Cleaning", updatedSettings.todoCategory)
        
        // Verify the file was written with the correct value
        val file = java.io.File(context.filesDir, "settings.json")
        val content = file.readText()
        assertTrue(content.contains("todoCategory"))
        assertTrue(content.contains("Household and Cleaning"))
    }

    @Test
    fun update_multipleFields_includingTodoCategory() = runTest {
        repo.update { it.copy(
            wsUrl = "ws://test.example.com",
            loginName = "testuser",
            list = "mylist",
            todoCategory = "Work and Career"
        )}
        
        val settings = repo.settings.first()
        assertEquals("ws://test.example.com", settings.wsUrl)
        assertEquals("testuser", settings.loginName)
        assertEquals("mylist", settings.list)
        assertEquals("Work and Career", settings.todoCategory)
    }

    @Test
    fun load_defaultsFromAsset_todoCategoryEmpty() = runTest {
        // This tests that the default todoCategory is empty string
        val settings = repo.settings.first()
        assertEquals("", settings.todoCategory)
    }
}