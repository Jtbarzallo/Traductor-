package ec.jat.traductor

import kotlin.math.sqrt

/** Dice si en un pedacito de sonido hay voz, comparando con lo más fuerte que se ha oído en esta frase. */
class Volumen {
    private var maximo = 0.0

    fun hayVoz(b: ByteArray, n: Int): Boolean {
        var suma = 0.0
        for (i in 0 until n - 1 step 2) { val x = ((b[i + 1].toInt() shl 8) or (b[i].toInt() and 0xFF)).toDouble(); suma += x * x }
        val fuerza = sqrt(suma / maxOf(1, n / 2))
        maximo = maxOf(maximo * OLVIDO, fuerza)
        return fuerza > MINIMO && fuerza > maximo * PARTE
    }

    private companion object {
        const val OLVIDO = 0.99        // un golpe fuerte deja de contar en unos segundos
        const val PARTE = 0.15
        const val MINIMO = 20.0
    }
}
