package com.uwu.animex.ui.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VideoEffectsTest {
    @Test
    fun presetIdsAndNamesAreUnique() {
        val ids = VideoEffectPreset.entries.map { it.id }
        val names = VideoEffectPreset.entries.map { it.displayName }
        assertEquals(VideoEffectPreset.entries.size, ids.toSet().size)
        assertEquals(VideoEffectPreset.entries.size, names.toSet().size)
        assertEquals(36, VideoEffectPreset.entries.size)
        assertEquals(VideoEffectPreset.OFF, VideoEffectPreset.entries.first())
    }

    @Test
    fun fromIdResolvesAllPresetsAndDefaultsToOff() {
        assertEquals(VideoEffectPreset.OFF, VideoEffectPreset.fromId(null))
        assertEquals(VideoEffectPreset.OFF, VideoEffectPreset.fromId(""))
        assertEquals(VideoEffectPreset.OFF, VideoEffectPreset.fromId("unknown_preset"))
        VideoEffectPreset.entries.forEach { preset ->
            assertEquals(preset, VideoEffectPreset.fromId(preset.id))
        }
    }

    @Test
    fun agslShadersAreWellFormedForEveryPreset() {
        assertNull(VideoEffectShaders.buildAgslSource(VideoEffectPreset.OFF))

        val forbiddenGlsl = listOf("vec2(", "vec3(", "vec4(", "gl_FragCoord", "texture2D")
        VideoEffectPreset.entries.filter { it != VideoEffectPreset.OFF }.forEach { preset ->
            val src = VideoEffectShaders.buildAgslSource(preset)
            assertNotNull("Expected AGSL source for ${preset.name}", src)
            val code = src!!
            assertTrue("Missing uInput in ${preset.name}", "uniform shader uInput;" in code)
            assertTrue("Missing uResolution in ${preset.name}", "uniform float2 uResolution;" in code)
            assertTrue("Missing uTime in ${preset.name}", "uniform float uTime;" in code)
            assertTrue("Missing customEffect in ${preset.name}", "float3 customEffect(float2 uv)" in code)
            assertTrue("Missing main in ${preset.name}", "half4 main(float2 fragCoord)" in code)
            assertEquals("Unbalanced braces in ${preset.name}", code.count { it == '{' }, code.count { it == '}' })
            assertEquals("Unbalanced parens in ${preset.name}", code.count { it == '(' }, code.count { it == ')' })
            forbiddenGlsl.forEach { token ->
                assertFalse("Forbidden GLSL token '$token' in ${preset.name}", token in code)
            }
            val bodyStart = code.indexOf("float3 customEffect(float2 uv)")
            val usesTime = code.substring(bodyStart).contains("uTime")
            assertEquals("Animated flag mismatch for ${preset.name}", usesTime, preset.animated)
        }
    }
}
