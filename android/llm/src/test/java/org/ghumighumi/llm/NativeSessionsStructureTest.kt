package org.ghumighumi.llm

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.lang.reflect.Modifier

/** Confirms JVM names match the C++ JNI entry points without loading the Android library. */
class NativeSessionsStructureTest {
    @Test fun nativeEntrypointsHaveUnmangledNames() {
        val methods = NativeSessions::class.java.declaredMethods.filter { Modifier.isNative(it.modifiers) }
        assertEquals(setOf("nativeOpen", "nativeGenerate", "nativeCancel", "nativeClose"), methods.map { it.name }.toSet())
        val open = methods.single { it.name == "nativeOpen" }
        assertTrue(open.parameterTypes.contentEquals(arrayOf(String::class.java, Int::class.javaPrimitiveType)))
        assertEquals(listOf(0, 1, 2), InferenceProfile.entries.map { it.ordinal })
        assertTrue(TokenCallback::class.java.methods.any { it.name == "onText" && it.parameterTypes.contentEquals(arrayOf(ByteArray::class.java)) })
    }
}
