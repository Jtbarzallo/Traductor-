package ec.jat.traductor

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VolumenTest {
    /** Una décima de segundo de sonido parejo de esa fuerza. */
    private fun sonido(fuerza: Int) = ByteArray(3200) { i -> (if ((i / 2) % 2 == 0) fuerza else -fuerza).let { if (i % 2 == 0) it.toByte() else (it shr 8).toByte() } }
    private fun Volumen.oye(fuerza: Int) = hayVoz(sonido(fuerza), 3200)

    @Test fun `la voz cuenta y el silencio no`() { val v = Volumen(); assertTrue(v.oye(4000)); assertFalse(v.oye(20)); assertFalse(v.oye(300)) }
    @Test fun `una voz bajita tambien cuenta`() = assertTrue(Volumen().oye(200))
    @Test fun `despues de un golpe vuelve a oir la voz`() { val v = Volumen(); v.oye(30000); assertFalse(v.oye(2000)); repeat(100) { v.oye(2000) }; assertTrue(v.oye(2000)) }
}
