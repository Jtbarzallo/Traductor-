package ec.jat.traductor

import org.junit.Assert.assertEquals
import org.junit.Test

class TextoTest {
    private fun es(t: String) = Texto.arreglar(t, "es")
    private fun en(t: String) = Texto.arreglar(t, "en")

    @Test fun `pregunta en espanol lleva los dos signos`() = assertEquals("¿Dónde está el baño?", es("dónde está el baño"))
    @Test fun `pregunta en ingles lleva signo al final`() = assertEquals("Where is the bathroom?", en("where is the bathroom"))
    @Test fun `pregunta con verbo auxiliar`() = assertEquals("Can you help me?", en("can you help me"))
    @Test fun `una orden no es pregunta`() = assertEquals("Do not touch it.", en("do not touch it"))
    @Test fun `una frase normal termina en punto`() = assertEquals("Necesito un médico.", es("necesito un médico"))
    @Test fun `como sin tilde no es pregunta`() = assertEquals("Como arroz todos los días.", es("como arroz todos los días"))
    @Test fun `el yo en ingles va en mayuscula`() = assertEquals("Yes I think I can.", en("yes i think i can"))
    @Test fun `el ruido no cuenta como frase`() { assertEquals("", en("the")); assertEquals("", es("   ")) }
    @Test fun `quita espacios de sobra`() = assertEquals("Buenos días.", es("  buenos   días "))
}
