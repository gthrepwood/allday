package com.gthrepwood.allday.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TodoDaoTest {

    private lateinit var db: AppDatabase
    private lateinit var dao: TodoDao

    @Before
    fun setup() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        dao = db.todoDao()
    }

    @After
    fun teardown() = db.close()

    @Test
    fun upsert_and_observeAll_returnsInserted() = runTest {
        dao.upsert(Todo("1", "a"))
        dao.upsert(Todo("2", "b", done = true))
        val all = dao.observeAll().first()
        assertEquals(listOf("1", "2"), all.map { it.id })
    }

    @Test
    fun delete_removesItem() = runTest {
        dao.upsert(Todo("1", "a"))
        dao.delete("1")
        assertTrue(dao.observeAll().first().isEmpty())
    }

    @Test
    fun replaceAll_clearsAndInserts() = runTest {
        dao.upsert(Todo("old", "x"))
        dao.clear()
        dao.upsertAll(listOf(Todo("n1", "a"), Todo("n2", "b")))
        assertEquals(listOf("n1", "n2"), dao.observeAll().first().map { it.id })
    }
}