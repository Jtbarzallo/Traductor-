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
    @Test fun `chino y japones van sin espacios`() { assertEquals("洗手间在哪里？", Texto.arreglar("洗手间 在 哪里", "zh")); assertEquals("トイレはどこですか？", Texto.arreglar("トイレ は どこ です か", "ja")) }
    @Test fun `pregunta en otros idiomas`() { assertEquals("Où est la gare?", Texto.arreglar("où est la gare", "fr")); assertEquals("Wo ist der bahnhof?", Texto.arreglar("wo ist der bahnhof", "de")) }
    @Test fun `un menu va plato por plato`() = assertEquals(listOf("Grilled chicken", "$12", "Fish soup", "8,50 €", "9.75"), Texto.pedazos(listOf("Grilled chicken", "$12", "Fish soup", "8,50 €", "9.75", "***", "7")))
    @Test fun `un parrafo se junta y une la palabra cortada`() = assertEquals(listOf("Please do not leave your lug- gage here at any time today".replace("- ", "")), Texto.pedazos(listOf("Please do not leave your lug-", "gage here at any time today")))
    @Test fun `un cartel en mayusculas pasa a minusculas`() = assertEquals(listOf("Wet floor"), Texto.pedazos(listOf("WET FLOOR")))
    @Test fun `sin letras no hay nada`() = assertEquals(emptyList<String>(), Texto.pedazos(listOf("12", "--")))
    @Test fun `que con tilde tambien pregunta`() = assertEquals("¿Qué hora es?", es("qué hora es"))
    @Test fun `quita espacios de sobra`() = assertEquals("Buenos días.", es("  buenos   días "))
}
