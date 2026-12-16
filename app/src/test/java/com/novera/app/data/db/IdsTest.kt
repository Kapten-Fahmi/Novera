package com.novera.app.data.db

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test
import java.util.UUID

class IdsTest {

    @Test fun newId_isValidUuid() {
        val id = Ids.newId()
        assertEquals(id, UUID.fromString(id).toString())
    }

    @Test fun newId_isUniqueAcrossManyCalls() {
        val ids = (1..1_000).map { Ids.newId() }
        assertEquals(1_000, ids.toSet().size)
    }

    @Test fun newId_doesNotDependOnRowCount() {
        val first = Ids.newId()
        val second = Ids.newId()
        assertNotEquals(first, second)
    }
}
