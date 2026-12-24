> 📌 **Regla fija de Jorge (24 dic 2026), para todas las aplicaciones:** estar siempre a la vanguardia.
> En cada cambio: hacer lluvia de ideas, buscar mejoras en cualquier aspecto (no solo las que pide Jorge), avisarle y proponerle innovaciones. Lo propuesto se anota en la lista de mejoras y lo hecho, aquí.

## 24 dic 2026 — 🌐 Traductor JAT: app Android sin internet (rama `traductor-android`, Releases `traductor-v…`)
**Pedido de Jorge:** que el Traductor funcione sin internet, con el modelo guardado en el celular. La página publicada no se tocó.

**Qué se eligió y por qué**
- Traducir: ML Kit de Google (gratis, unos 30 MB; los mismos modelos del modo sin internet de Google Traductor). Pide mostrar "Traducido por Google".
- Oír: Vosk pequeño (libre, Apache 2.0; español 39 MB, inglés 41 MB). No se usó el reconocedor de Android porque depende de lo que cada celular tenga instalado. Copia de los modelos en Releases `modelos-voz`.
- Leer en alto: la voz del celular, solo si está guardada. Si falta, la app lo dice.
- APK de 11 MB; ocupa unos 170 MB con todo guardado; unos 340 MB de memoria con los dos idiomas abiertos.

**Checklist**
- [x] Dos lados con letra y botones grandes; escribir como alternativa; traducción gigante al tocarla.
- [x] Modelos solo por WiFi: con datos móviles prendidos, 0 bytes en un minuto de uso. La descarga cortada sigue y la dañada se rechaza.
- [x] Probado en Android simulado 11 y 13, en modo avión: escribir, oír y traducir en los dos sentidos.
- [x] Respaldo en Descargas/Traductor JAT, sobrevive a desinstalar y se recupera.
- [x] Actualización, firma JanOceans, ícono de cera con dos globos cromados.
- [ ] Falta: que Jorge lo pruebe en su Redmi (micrófono real, voz en español, ruido de la calle).

**Encontrado y corregido en las pruebas**
- La app se cerraba al abrir: dos traductores de ML Kit arrancando a la vez. Ahora van en fila (`Traduccion.kt`). REGLA: nunca llamar a ML Kit fuera de esa fila.
- Buscar actualización podía salir por datos móviles, y ML Kit mandaba estadísticas a Google: las dos cosas cerradas.
- En Android 11 simulado, con toques al azar muy rápidos, el sistema avisó dos veces que la app no respondía. El registro mostró la app libre, no ocupada. Se quitó la segunda ventana de la traducción gigante y con 4200 toques no volvió a salir. La causa exacta no quedó confirmada: vigilar en el Redmi.
- Las voces se buscan en un hilo aparte y se vuelve a preguntar si el motor recién prendido dice que no hay.
- Un archivo de datos dañado podía pisar el respaldo sano: ahora se aparta.

**Se sabe:** es una traducción sencilla. "La cuenta, por favor" sale "The account, please" (lo correcto es "The bill").
La clave de firma está en el repositorio público, igual que en JAT 8D: conviene pasarla a un secreto de GitHub.

## 20 dic 2026 — 🔴 Ícono nuevo: sello de cera
- Ícono cambiado al sello de cera de JAT (dibujado por código, liviano): cera gruesa con relieve, brillo y burbujas; símbolo de la app en metal cromado. Colores por tipo: rojo = música, verde oscuro = estudio, azul = trabajo, negro = herramientas.
- Archivos: res/drawable/jat_sello_bg.xml, jat_sello_fg.xml, mipmap-anydpi-v26/jat_sello.xml y PNG por densidad (si es Android); .ico / favicon / sello.png según el programa. Los íconos viejos quedan sin usar.
