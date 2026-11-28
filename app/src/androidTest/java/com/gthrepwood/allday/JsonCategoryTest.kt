package com.gthrepwood.allday

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.gthrepwood.allday.data.Json
import com.gthrepwood.allday.data.TodoCategory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class JsonCategoryTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test
    fun loadCategories_english_returnsExpectedCategories() {
        val categories = Json.loadCategories(context, "en")
        
        assertNotNull(categories)
        assertTrue(categories.isNotEmpty())
        
        // Check first category is "None"
        assertEquals("None", categories.first().name)
        assertTrue(categories.first().items.isEmpty())
        
        // Check some expected categories exist
        val categoryNames = categories.map { it.name }.toSet()
        assertTrue(categoryNames.contains("Household and Cleaning"))
        assertTrue(categoryNames.contains("Shopping and Meals"))
        assertTrue(categoryNames.contains("Work and Career"))
        assertTrue(categoryNames.contains("Finance and Official Matters"))
        assertTrue(categoryNames.contains("Health and Personal Growth"))
        assertTrue(categoryNames.contains("Family, Kids and Social Life"))
        assertTrue(categoryNames.contains("Home Maintenance and Car"))
        assertTrue(categoryNames.contains("Leisure and Travel"))
        
        // Check items in a specific category
        val household = categories.find { it.name == "Household and Cleaning" }
        assertNotNull(household)
        assertTrue(household!!.items.contains("Vacuuming"))
        assertTrue(household.items.contains("Mopping"))
        assertEquals(12, household.items.size)
    }

    @Test
    fun loadCategories_hungarian_returnsExpectedCategories() {
        val categories = Json.loadCategories(context, "hu")
        
        assertNotNull(categories)
        assertTrue(categories.isNotEmpty())
        
        // Check first category is "Semmi" (None in Hungarian)
        assertEquals("Semmi", categories.first().name)
        assertTrue(categories.first().items.isEmpty())
        
        // Check some expected Hungarian categories exist
        val categoryNames = categories.map { it.name }.toSet()
        assertTrue(categoryNames.contains("Háztartás és takarítás"))
        assertTrue(categoryNames.contains("Bevásárlás és étkezés"))
        assertTrue(categoryNames.contains("Munka és karrier"))
        assertTrue(categoryNames.contains("Pénzügyek és hivatalos ügyintézés"))
        assertTrue(categoryNames.contains("Egészség és önfejlesztés"))
        assertTrue(categoryNames.contains("Család, gyerekek és társas élet"))
        assertTrue(categoryNames.contains("Otthoni karbantartás és autó"))
        assertTrue(categoryNames.contains("Szabadidő és utazás"))
        
        // Check items in a specific category
        val household = categories.find { it.name == "Háztartás és takarítás" }
        assertNotNull(household)
        assertTrue(household!!.items.contains("Porszívózás"))
        assertTrue(household.items.contains("Felmosás"))
        assertEquals(12, household.items.size)
    }

    @Test
    fun loadCategories_invalidLocale_returnsEmpty() {
        val categories = Json.loadCategories(context, "invalid")
        assertTrue(categories.isEmpty())
    }
}