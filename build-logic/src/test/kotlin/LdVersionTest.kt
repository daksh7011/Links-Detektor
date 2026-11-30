import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class LdVersionTest {
    private val ordered = arrayOf(
        "3.0.0-alpha1", "3.0.0-alpha2", "3.0.0-beta1", "3.0.0-rc1", "3.0.0", "3.0.1-alpha1", "3.0.1", "3.1.0-alpha1", "4.0.0",
    )

    @Test
    fun `alpha1 of 3_0_0`() = LdVersion.parse("3.0.0-alpha1").let {
        assertEquals("3.0.0", it.marketing)
        assertEquals(3_000_001, it.code)
        assertEquals("3.0.1", it.build)
    }

    @Test
    fun `beta, rc and final stages`() {
        assertEquals(3_000_032, LdVersion.parse("3.0.0-beta2").code)
        assertEquals(3_000_061, LdVersion.parse("3.0.0-rc1").code)
        assertEquals(3_000_099, LdVersion.parse("3.0.0").code)
        assertEquals("3.0.99", LdVersion.parse("3.0.0").build)
        assertEquals("3.12.499", LdVersion.parse("3.12.4").build)
    }

    @Test
    fun `codes rise with every release in order`() {
        ordered.map { LdVersion.parse(it) }.zipWithNext().forEach { (a, b) ->
            assertTrue(a.code < b.code, "${a.code} should be below ${b.code}")
            if (a.major == b.major && a.minor == b.minor) {
                assertTrue(
                    a.build.substringAfterLast('.').toInt() < b.build.substringAfterLast('.').toInt(),
                    "${a.build} should be below ${b.build}",
                )
            }
        }
    }

    @Test
    fun `bad versions are rejected`() {
        arrayOf("", "3.0", "v3.0.0", "3.0.0-SNAPSHOT", "3.0.0-alpha0", "3.0.0-alpha30", "3.0.0-rc30", "0.1.0", "3.100.0", "3.0.100")
            .forEach { bad -> assertFailsWith<IllegalArgumentException>(bad) { LdVersion.parse(bad) } }
    }
}
