package com.lernspace.app.core.handbook

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HandbookDataTest {

    @Test
    fun periodicTableHasAll118UniqueElementsAndValidGrid() {
        val elements = PeriodicTableData.elements
        assertEquals(118, elements.size)
        assertEquals((1..118).toList(), elements.map { it.atomicNumber })
        assertEquals(118, elements.map { it.symbol }.distinct().size)

        val validRows = setOf(1, 2, 3, 4, 5, 6, 7, 9, 10)
        val occupiedCoords = mutableSetOf<Pair<Int, Int>>()
        elements.forEach { el ->
            assertTrue("${el.symbol} invalid row ${el.gridRow}", el.gridRow in validRows)
            assertTrue("${el.symbol} invalid col ${el.gridCol}", el.gridCol in 1..18)
            assertTrue("Duplicate grid coord for ${el.symbol}", occupiedCoords.add(el.gridRow to el.gridCol))
        }
    }

    @Test
    fun periodicTableSearchFindsExpectedElements() {
        val fe = PeriodicTableData.search("Fe")
        assertTrue(fe.any { it.atomicNumber == 26 && it.name == "Iron" })

        val au = PeriodicTableData.search("79")
        assertEquals(listOf(79), au.map { it.atomicNumber })
        assertEquals("Au", au.first().symbol)

        val carbon = PeriodicTableData.search("Carbon")
        assertTrue(carbon.any { it.atomicNumber == 6 && it.symbol == "C" })
    }

    @Test
    fun repositoryCoversAllCategoriesWithConsistentTables() {
        val sections = HandbookRepository.sections
        HandbookCategory.entries.forEach { cat ->
            val catSections = sections.filter { it.category == cat }
            assertTrue("Missing sections for $cat", catSections.isNotEmpty())
        }

        sections.forEach { section ->
            section.blocks.forEach { block ->
                if (block is HandbookBlock.DataTable) {
                    assertTrue("Empty headers in ${section.id}", block.headers.isNotEmpty())
                    block.rows.forEachIndexed { idx, row ->
                        assertEquals(
                            "Column mismatch in ${section.id} row $idx",
                            block.headers.size,
                            row.size
                        )
                    }
                    block.columnWeights?.let { weights ->
                        assertEquals(
                            "Column weights mismatch in ${section.id}",
                            block.headers.size,
                            weights.size
                        )
                    }
                }
            }
        }
    }
}
