package com.lernspace.app.data.local

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

class NoteStorageStatsTest {

    @Test
    fun listStoredNoteStats_countsUniqueNotesAcrossLegacyAndV2Paged() {
        val tempRoot = Files.createTempDirectory("learnspace_stats_test").toFile()
        try {
            // Legacy note 1
            val legacy1 = File(tempRoot, "note-legacy.json").apply { writeText("{}") }
            legacy1.setLastModified(1_000_000L)

            // Legacy + V2 overlapping note (same noteId during migration) should be counted once
            val legacyOverlap = File(tempRoot, "note-shared.json").apply { writeText("{}") }
            legacyOverlap.setLastModified(1_500_000L)

            val pagedRoot = File(tempRoot, "paged").apply { mkdirs() }
            val sharedDir = File(pagedRoot, "note-shared").apply { mkdirs() }
            File(sharedDir, "meta.json").apply {
                writeText("{}")
                setLastModified(2_000_000L)
            }

            // V2-only note with newer page file
            val v2Dir = File(pagedRoot, "note-v2").apply { mkdirs() }
            File(v2Dir, "meta.json").apply {
                writeText("{}")
                setLastModified(2_500_000L)
            }
            File(v2Dir, "page_p1.json").apply {
                writeText("{}")
                setLastModified(3_500_000L)
            }

            // Incomplete directory without meta.json should be ignored
            val brokenDir = File(pagedRoot, "note-incomplete").apply { mkdirs() }
            File(brokenDir, "page_p1.json").apply {
                writeText("{}")
                setLastModified(9_000_000L)
            }

            val (count, latestModified) = NoteStorageManager.listStoredNoteStats(tempRoot)
            assertEquals(3, count)
            assertTrue("Expected latestModified >= 3_500_000L, got $latestModified", latestModified >= 3_500_000L)
            assertTrue("Expected incomplete dir timestamp to be ignored", latestModified < 9_000_000L)
        } finally {
            tempRoot.deleteRecursively()
        }
    }
}
