package ec.jat.traductor

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FrasesTest {
    private val frases = Frases(File("src/main/assets/frases.tsv").readText())

    @Test fun `cada frase esta en todos los idiomas`() = frases.filas.forEach { f -> IDIOMAS.forEach { assertTrue("${f.en(ES)} en ${it.codigo}", f.en(it).isNotBlank()) } }
    @Test fun `todos los grupos tienen frases y ninguna queda suelta`() {
        Frases.GRUPOS.forEach { (id, _) -> assertTrue(id, frases.de(id).size >= 8) }
        assertEquals(frases.filas.size, Frases.GRUPOS.sumOf { frases.de(it.first).size })
    }
    @Test fun `la cuenta sale bien aunque falten tildes y signos`() = assertEquals("The bill, please.", frases.buscar("la cuenta por favor", ES, EN))
    @Test fun `tambien al reves`() = assertEquals("Estoy perdido.", frases.buscar("Je suis perdu", FR, ES))
    @Test fun `en japones y coreano tambien encuentra`() { assertEquals("¿Dónde está el baño?", frases.buscar("トイレはどこですか", JA, ES)); assertEquals("¿Dónde está el baño?", frases.buscar("화장실이 어디예요", KO, ES)) }
    @Test fun `una frase cualquiera no se confunde`() = assertNull(frases.buscar("La cuenta del banco", ES, EN))
    @Test fun `un idioma desconocido vuelve al ingles`() = assertEquals(EN, invitado("xx"))
}
