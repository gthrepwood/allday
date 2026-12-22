package com.gthrepwood.allday

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.gthrepwood.allday.data.AppDatabase
import com.gthrepwood.allday.data.Todo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TodoViewModelTest {

    private lateinit var app: Application
    private lateinit var viewModel: TodoViewModel

    @Before
    fun setup() = runBlocking {
        app = ApplicationProvider.getApplicationContext()
        withContext(Dispatchers.IO) {
            AppDatabase.get(app).todoDao().clear()
            app.getSharedPreferences("settings", Context.MODE_PRIVATE).edit().clear().commit()
        }
        viewModel = TodoViewModel(app)
    }

    @After
    fun teardown() = runBlocking {
        withContext(Dispatchers.IO) { AppDatabase.get(app).todoDao().clear() }
    }

    @Test
    fun add_appearsInState() = runBlocking {
        viewModel.add("Feladat")
        val state = viewModel.state.first { it.todos.isNotEmpty() }
        assertEquals("Feladat", state.todos.single().text)
    }

    @Test
    fun toggle_marksDone() = runBlocking {
        viewModel.add("Feladat")
        val added = viewModel.state.first { it.todos.isNotEmpty() }.todos.single()
        viewModel.toggle(added)
        assertTrue(viewModel.state.first { it.todos.single().done }.todos.single().done)
    }

    @Test
    fun delete_removesItem() = runBlocking {
        viewModel.add("Feladat")
        val added = viewModel.state.first { it.todos.isNotEmpty() }.todos.single()
        viewModel.delete(added.id)
        assertTrue(viewModel.state.first { it.todos.isEmpty() }.todos.isEmpty())
    }

    @Test
    fun edit_persistsNotesEmojiColor() = runBlocking {
        viewModel.add("Feladat")
        val added = viewModel.state.first { it.todos.isNotEmpty() }.todos.single()
        viewModel.edit(added, "Feladat2", notes = "jegy", emoji = "😀", color = 0xFFE57373.toInt())
        val edited = viewModel.state.first { it.todos.single().text == "Feladat2" }.todos.single()
        assertEquals("Feladat2", edited.text)
        assertEquals("jegy", edited.notes)
        assertEquals("😀", edited.emoji)
        assertEquals(0xFFE57373.toInt(), edited.color)
    }

    @Test
    fun edit_emptyText_isIgnored() = runBlocking {
        viewModel.add("Feladat")
        val added = viewModel.state.first { it.todos.isNotEmpty() }.todos.single()
        viewModel.edit(added, "")
        val unchanged = viewModel.state.first { it.todos.single().id == added.id }.todos.single()
        assertEquals("Feladat", unchanged.text)
    }

    @Test
    fun add_matchingCompleted_unchecksInsteadOfDuplicate() = runBlocking {
        withContext(Dispatchers.IO) {
            AppDatabase.get(app).todoDao().upsert(
                Todo("existing", text = "Feladat", done = true, notes = "jegy", emoji = "😀", color = 0xFFE57373.toInt())
            )
        }
        viewModel.add("Feladat", notes = "jegy", emoji = "😀", color = 0xFFE57373.toInt())
        val state = viewModel.state.first { it.todos.isNotEmpty() }
        assertEquals(1, state.todos.size)
        val todo = state.todos.single()
        assertEquals("Feladat", todo.text)
        assertFalse(todo.done)
    }

    @Test
    fun add_whenOffline_marksPending() = runBlocking {
        // No credentials configured -> apiTarget() is null -> add stays local, pending=true, no API call.
        viewModel.add("Offline item")
        val state = viewModel.state.first { it.todos.isNotEmpty() }
        val todo = state.todos.single()
        assertEquals("Offline item", todo.text)
        assertTrue(todo.pending)
        assertEquals(1, state.pendingCount)
    }
}