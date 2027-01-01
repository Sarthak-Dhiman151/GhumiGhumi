package org.ghumighumi.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RegionPackQueryTest {
    @Test fun searchesWordsAsLiteralsInsteadOfFtsOperators() {
        assertEquals("\"red\" AND \"OR\" AND \"blue\"", RegionPackQuery.literalMatch("red OR blue"))
        assertEquals("\"name\" AND \"admin\"", RegionPackQuery.literalMatch("name:admin*"))
        assertEquals("\"a\" AND \"OR\" AND \"b\"", RegionPackQuery.literalMatch("a\" OR* b"))
    }
    @Test fun preservesHindiAndHinglishWords() {
        assertEquals("\"कसोल\" AND \"मंदिर\"", RegionPackQuery.literalMatch("कसोल मंदिर"))
        assertEquals("\"kaise\" AND \"jaayein\"", RegionPackQuery.literalMatch("kaise jaayein?"))
    }
    @Test fun rejectsBlankUnsafeAndUnboundedInput() {
        assertNull(RegionPackQuery.literalMatch(""))
        assertNull(RegionPackQuery.literalMatch("* : ()"))
        assertNull(RegionPackQuery.literalMatch("a\u0000b"))
        assertNull(RegionPackQuery.literalMatch("a".repeat(129)))
        assertNull(RegionPackQuery.literalMatch((1..9).joinToString(" ") { "a$it" }))
        assertEquals(8, RegionPackQuery.literalMatch((1..8).joinToString(" ") { "a$it" })!!.split(" AND ").size)
    }
}
