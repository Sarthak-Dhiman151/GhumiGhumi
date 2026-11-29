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
        assertTrue(TokenCallback::class.java.methods.any { it.name == "onText" && it.parameterTypes.contentEquals(arrayOf(ByteArray::class.java)) })
    }
}
