"""Usa el Traductor como una persona, en un Android simulado (también en modo avión), y guarda capturas."""
import subprocess as sp, re, time, os, sys, json, unicodedata, atexit
import xml.etree.ElementTree as ET
API = int(sys.argv[1]); PARTE = sys.argv[2]; P = 'ec.jat.traductor'; DESC = '/sdcard/Download/Traductor JAT'
os.makedirs('capturas', exist_ok=True); R = open('capturas/resultado.txt', 'w'); mal = 0

def adb(*a, t=120): return sp.run(['adb', *a], capture_output=True, timeout=t).stdout.decode('utf8', 'replace')
def sh(c, t=120): return adb('shell', c, t=t)
def nota(s): print(s, flush=True); R.write(s + '\n'); R.flush()
def ok(b, t):
    global mal; mal += not b; nota(('OK  ' if b else 'MAL ') + t)
    if not b: foto(f'mal_{mal}')
    return bool(b)
def foto(n): open(f'capturas/{n}.png', 'wb').write(sp.run(['adb', 'exec-out', 'screencap', '-p'], capture_output=True).stdout)
def logs(t): return [l for l in adb('logcat', '-d', '-s', 'TRADUCTOR').splitlines() if t in l]
def espera(f, seg=20, cada=1):
    t = time.time()
    while time.time() - t < seg:
        x = f()
        if x: return x
        time.sleep(cada)
    return None

def guardar_diario():
    open('capturas/logcat.txt', 'w').write(adb('logcat', '-d', '-s', 'TRADUCTOR', 'translate', 'TextToSpeech'))
    c = adb('logcat', '-d', '-b', 'crash'); open('capturas/caidas.txt', 'w').write(c)
    for f in sh('ls /data/anr').split():
        x = sh(f'cat /data/anr/{f}'); i = x.find('"main"', x.find(P))
        if P in x[:3000]: open('capturas/trabada.txt', 'a').write(x[:1500] + '\n...\n' + x[i:i+5000] + '\n=====\n'); print(c[-5000:])
atexit.register(guardar_diario)
U = None
def pantalla():
    global U
    import uiautomator2
    for _ in range(4):
        try:
            U = U or uiautomator2.connect()
            ns = list(ET.fromstring(U.dump_hierarchy().encode()).iter('node'))
            trabada = next((n.get('text') for n in ns if "isn't responding" in n.get('text', '')), None)
            if not trabada: return ns
            # el lanzador del simulador a veces se traba al prender; si fuera nuestra app, cuenta como falla
            print('aviso del sistema:', trabada); 'Traductor' in trabada and ok(False, trabada); U(text='Close app').click(); time.sleep(2)
        except Exception as e: print('pantalla:', e); U = None; time.sleep(2)
    return []
def halla(t, cual=0):
    t = t.lower(); ns = [(n, n.get('text', '').lower(), n.get('content-desc', '').lower()) for n in pantalla()]
    b = [n for n, x, d in ns if t in (x, d)] or [n for n, x, d in ns if t in x or t in d]
    return list(map(int, re.findall(r'\d+', b[cual].get('bounds')))) if b else None
def pulsa(b): sh(f'input tap {(b[0]+b[2])//2} {(b[1]+b[3])//2}'); time.sleep(1)
def toca(t, cual=0, baja=3):
    for _ in range(baja + 1):
        b = halla(t, cual)
        if b and b[3] - b[1] > 30: pulsa(b); return True
        sh('input swipe 500 1500 500 900 300'); time.sleep(.7)
    return ok(False, 'no encontré el botón: ' + t)
def abrir(): sh(f'am start -W -n {P}/.MainActivity'); time.sleep(3)
def viva():
    if not sh(f'pidof {P}').strip(): ok(False, 'LA APP SE CAYÓ'); sys.exit(1)
def cerrar(): sh(f'am force-stop {P}')
def red(wifi, datos, avion=False):
    sh(f'cmd connectivity airplane-mode {"enable" if avion else "disable"}'); time.sleep(1)
    sh(f'svc wifi {"enable" if wifi else "disable"}; svc data {"enable" if datos else "disable"}'); time.sleep(6)
def hay_internet(): return ' 0% packet loss' in sh('ping -c 2 -W 3 8.8.8.8') or 'uid=' in sh('nc -w 4 github.com 443 </dev/null && id')
llano = lambda s: re.sub(r'[^a-z0-9 ]', '', ''.join(c for c in unicodedata.normalize('NFD', s.lower()) if unicodedata.category(c) != 'Mn'))
def escribe(texto, yo=True, escribir='Write', traducir='Translate'):
    """Escribe en un lado y devuelve la traducción que salió."""
    n = len(logs('traducido en'))
    if not toca('Escribir' if yo else escribir, baja=0): return ''
    for _ in range(3):
        U(className='android.widget.EditText').set_text(texto); time.sleep(.5)
        if halla(texto): break
    b = halla('Traducir' if yo else traducir); pulsa(b)
    x = espera(lambda: logs('traducido en')[n:], 25, .5)
    return x[-1].split('=> ')[-1].strip() if x else ''
def pon(archivo, nombre):
    F = f'/data/data/{P}/files/{nombre}'; adb('push', archivo, '/data/local/tmp/x'); sh(f'cp /data/local/tmp/x {F}; chown $(stat -c %u:%g /data/data/{P}) {F}; restorecon {F}')
PICO = {'es': 'es-ES', 'en': 'en-US', 'fr': 'fr-FR', 'it': 'it-IT', 'de': 'de-DE'}
FLEURS = {'es': 'es_419', 'en': 'en_us', 'pt': 'pt_br', 'fr': 'fr_fr', 'it': 'it_it', 'de': 'de_de', 'ru': 'ru_ru', 'zh': 'cmn_hans_cn', 'ja': 'ja_jp', 'ko': 'ko_kr'}
def humanas(idioma, cuantas=4):
    """Baja unas pocas grabaciones de personas reales (FLEURS de Google, licencia CC-BY) con lo que dice cada una."""
    U_ = f'https://huggingface.co/datasets/google/fleurs/resolve/main/data/{FLEURS[idioma]}'; d = f'/tmp/h_{idioma}'; os.makedirs(d, exist_ok=True)
    sp.run(f"curl -fsSL {U_}/dev.tsv -o {d}/t.tsv; curl -sL {U_}/audio/dev.tar.gz | head -c 12000000 | tar xz -C {d} 2>/dev/null", shell=True)
    t = {f[1]: f[2] for f in (l.split('\t') for l in open(f'{d}/t.tsv', encoding='utf8')) if len(f) > 2}
    w = sorted((os.path.getsize(os.path.join(r, f)), os.path.join(r, f), t[f]) for r, _, fs in os.walk(d) for f in fs if f in t)
    return [(a, x) for _, a, x in w[:-1]][:cuantas]          # las más cortas; la última puede estar cortada
def prueba_humana(idioma, boton):
    """Cuánto entiende de personas reales: parecido entre lo que dijeron y lo que oyó."""
    import difflib
    junto = lambda s: re.sub(r'[\W_]+', '', unicodedata.normalize('NFKC', s.lower())); pares = []
    for audio, dicho in humanas(idioma):
        sp.run(f'ffmpeg -v error -y -i {audio} -af apad=pad_dur=3 -ar 16000 -ac 1 -c:a pcm_s16le -map_metadata -1 -fflags +bitexact -flags:a +bitexact /tmp/v16.wav', shell=True, check=True)
        oyo, x = oir(idioma, boton); p_ = difflib.SequenceMatcher(None, junto(dicho), junto(oyo), autojunk=False).ratio(); pares.append(p_)
        largo = sp.run(f'ffprobe -v error -show_entries format=duration -of csv=p=0 {audio}', shell=True, capture_output=True, text=True).stdout.strip(); nota(f'      dura {largo} s; ' + logs('paró a los')[-1].split('TRADUCTOR: ')[-1])
        nota(f'   persona real, {p_:.0%}: «{dicho}» → oyó «{oyo}» → «{x}»')
    m = sum(pares) / len(pares) if pares else 0; ok(m > .5, f'entiende a personas reales en {idioma}: parecido {m:.0%} en {len(pares)} frases')
def voz(texto, idioma, boton='🎤 Speak'):
    """Crea una voz artificial, la pone como si llegara por el micrófono y toca Hablar."""
    if idioma in PICO: sp.run(['pico2wave', '-l', PICO[idioma], '-w', '/tmp/v.wav', texto], check=True)
    else: sp.run(['espeak-ng', '-v', {'zh': 'cmn', 'pt': 'pt-br'}.get(idioma, idioma), '-s', '130', '-w', '/tmp/v.wav', texto], check=True)
    sp.run('ffmpeg -v error -y -i /tmp/v.wav -af "adelay=500,apad=pad_dur=3" -ar 16000 -ac 1 -map_metadata -1 -fflags +bitexact -flags:a +bitexact /tmp/v16.wav', shell=True, check=True)
    return oir(idioma, boton)
def oir(idioma, boton):
    pon('/tmp/v16.wav', 'voz.wav'); n, m = len(logs('oído ' + idioma)), len(logs('traducido en'))
    toca('🎤 Hablar' if idioma == 'es' else boton, baja=0)
    espera(lambda: logs('oído ' + idioma)[n:], 40, .5); x = espera(lambda: logs('traducido en')[m:], 8, .5)
    return (logs('oído ' + idioma)[n:] or [': ?'])[-1].split(': ', 2)[-1], x[-1].split('=> ')[-1].strip() if x else ''

for _ in range(40):
    if 'listo' in sh('touch /sdcard/Download/x && rm /sdcard/Download/x && echo listo'): break
    time.sleep(2)
time.sleep(5); pantalla(); print(adb('root')); time.sleep(5); adb('wait-for-device')
sh('settings put global hide_error_dialogs 1')     # el lanzador del simulador se traba solo; nuestras caídas se buscan aparte
print('voces del celular simulado:', sh('pm list packages | grep -i tts'))
adb('install', '-r', 'prueba.apk', t=300); adb('logcat', '-c'); adb('logcat', '-G', '8M')

if PARTE == 'idiomas':       # ---------- los otros ocho idiomas, uno por uno: se bajan por WiFi y se usan en modo avión
    # idioma, nombre en la lista, botones del invitado (hablar, escribir, traducir), frase, palabra que debe salir en español, «Estoy perdido.»
    OTROS = [('fr', 'francés', 'Parler', 'Écrire', 'Traduire', 'Le train part demain matin.', ('tren', 'manana'), 'Je suis perdu.'),
             ('it', 'italiano', 'Parla', 'Scrivi', 'Traduci', 'Il treno parte domani mattina.', ('tren', 'manana'), 'Mi sono perso.'),
             ('de', 'alemán', 'Sprechen', 'Schreiben', 'Übersetzen', 'Der Zug fährt morgen früh ab.', ('tren', 'manana'), 'Ich habe mich verlaufen.'),
             ('pt', 'portugués', 'Falar', 'Escrever', 'Traduzir', 'O trem sai amanhã de manhã.', ('tren', 'manana'), 'Estou perdido.'),
             ('ru', 'ruso', 'Говорить', 'Писать', 'Перевести', 'Поезд отправляется завтра утром.', ('tren', 'manana'), 'Я заблудился.'),
             ('zh', 'chino', '说话', '写字', '翻译', '火车明天早上出发。', ('tren', 'manana'), '我迷路了。'),
             ('ja', 'japonés', '話す', '書く', '翻訳', '電車は明日の朝に出発します。', ('tren', 'manana'), '道に迷いました。'),
             ('ko', 'coreano', '말하기', '쓰기', '번역', '기차는 내일 아침에 출발합니다.', ('tren', 'manana'), '길을 잃었어요.')]
    red(True, False); abrir(); antes = None
    for cod, nombre, hablar, escribir, traducir, dicho, claves, perdido in OTROS:
        nota(f'--- {nombre}'); red(True, False); espera(lambda: halla('☰ Más') or halla('Lo guardado en tu celular'), 10)
        if halla('Lo guardado en tu celular'): sh('input keyevent 4'); time.sleep(1)
        toca('Cambiar idioma', baja=0); foto('i_lista'); toca(nombre); time.sleep(3)
        n = len(logs('MODELOS LISTOS')); toca('Bajar por WiFi'); t = time.time()
        ok(espera(lambda: len(logs('MODELOS LISTOS')) > n, 300, 2), f'{nombre}: baja por WiFi ({time.time()-t:.0f} s)'); time.sleep(3)
        if cod == 'fr': foto('i_guardado')
        toca('Empezar a conversar'); red(False, False, True); cerrar(); abrir()
        x = escribe('El hospital está cerca de la estación.'); ok(x and x != 'El hospital está cerca de la estación.', f'español → {nombre}: {x}')
        x = escribe(dicho, False, escribir, traducir); ok(all(c in llano(x) for c in claves), f'{nombre} → español: «{dicho}» → «{x}»')
        x = escribe('estoy perdido'); ok(x == perdido, f'usa la frase revisada: {x}'); foto('i_' + cod)
        sh(f'pm grant {P} android.permission.RECORD_AUDIO'); prueba_humana(cod, '🎤 ' + hablar)
        viva(); nota('ocupa todo: ' + sh(f'du -sm /data/data/{P} | cut -f1').strip() + ' MB')
        if cod == 'it':
            toca('Cambiar idioma', baja=0); toca('Quitar francés', baja=1); foto('i_quitar'); toca('Quitar', baja=0); time.sleep(4)
            ok('fr-0.22' not in sh(f'ls /data/data/{P}/no_backup') and halla('francés · baja'), 'quitar un idioma libera su espacio'); toca('Volver')
        if antes: sh(f'rm -rf /data/data/{P}/no_backup/vosk-model-small-{antes}-*')
        antes = {'zh': 'cn'}.get(cod, cod)
    toca('📷 Leer', baja=0); ok(halla('todavía no lee letras de coreano'), 'la cámara dice claro que no lee coreano'); foto('i_camara_no'); toca('Volver')
    m = sh(f'dumpsys meminfo {P}'); nota('memoria: ' + str(int(re.search(r'TOTAL PSS:\s+(\d+)', m).group(1)) // 1024) + ' MB')
    nota(f'\nIdiomas: {"TODO BIEN" if not mal else str(mal) + " FALLAS"}'); sys.exit(1 if mal else 0)

# ---------- 1. nunca datos móviles
red(False, True); abrir(); espera(lambda: halla('✅ Leer en alto en inglés'), 25); foto('01_primera_vez')
ok(halla('Lo guardado en tu celular') and halla('Bajar por WiFi (110 MB)'), 'la primera vez enseña qué falta y cuánto pesa')
toca('Bajar por WiFi'); foto('02_sin_wifi')
ok(halla('Conéctate a WiFi'), f'solo con datos móviles (internet por datos: {hay_internet()}) no baja nada y pide WiFi')
ok('zip' not in sh(f'ls /data/data/{P}/no_backup'), 'no quedó nada bajado con datos móviles'); toca('Después')

# ---------- 2. bajar por WiFi; una descarga cortada sigue; una dañada se rechaza
red(True, False); C = f'/data/data/{P}/no_backup/vosk-model-small-es-0.42'
sh(f'head -c 39817833 /dev/zero > {C}.zip.parte; chown $(stat -c %u:%g /data/data/{P}) {C}.zip.parte; chmod 600 {C}.zip.parte; restorecon {C}.zip.parte')
toca('Bajar por WiFi'); time.sleep(2); foto('03_bajando')
ok(espera(lambda: halla('llegó dañado'), 240, 2), 'un archivo dañado se rechaza y lo dice'); foto('04_danado')
sp.run('head -c 20000000 /tmp/es.zip > /tmp/es.parte', shell=True); adb('push', '/tmp/es.parte', '/data/local/tmp/es.parte')
sh(f'cp /data/local/tmp/es.parte {C}.zip.parte; chown $(stat -c %u:%g /data/data/{P}) {C}.zip.parte; chmod 600 {C}.zip.parte; restorecon {C}.zip.parte')
toca('Bajar por WiFi'); t = time.time()
ok(espera(lambda: logs('MODELOS LISTOS'), 300, 2), f'baja todo por WiFi ({time.time()-t:.0f} s)')
ok(logs('sigue desde 20000000'), 'una descarga cortada sigue desde donde quedó'); ok(espera(lambda: halla('✅ Leer en alto en inglés'), 25), 'encuentra la voz en inglés que ya trae el celular'); foto('05_guardado')
nota('ocupa guardado: ' + sh(f'du -sm /data/data/{P} | cut -f1').strip() + ' MB'); toca('Empezar a conversar')

# ---------- 3. MODO AVIÓN: todo lo de aquí abajo va sin internet
red(False, False, True); cerrar(); adb('logcat', '-c'); abrir()
ok(sh('settings get global airplane_mode_on').strip() == '1' and not hay_internet(), 'modo avión puesto, sin internet'); foto('06_modo_avion')
ok(not halla('Lo guardado en tu celular') and halla('🎤 Hablar') and halla('🎤 Speak'), 'en modo avión abre directo en la conversación'); viva()
r = escribe('¿Dónde está el baño?'); ok('bathroom' in r.lower() or 'restroom' in r.lower() or 'toilet' in r.lower(), f'escrito español → inglés: {r}')
r = escribe('I need a doctor, please.', False); ok('medico' in llano(r) or 'doctor' in llano(r), f'escrito inglés → español: {r}'); foto('07_conversacion')
ok(logs('voz ') and not logs('falla'), 'lee en voz alta sin internet: ' + ' | '.join(l.split('TRADUCTOR: ')[-1] for l in logs('voz ')))

# permiso del micrófono: primero que no, después que sí
toca('🎤 Hablar', baja=0); foto('08_permiso')
n = [x for x in pantalla() if x.get('resource-id', '').endswith('permission_deny_button')]
if ok(n, 'pide permiso del micrófono'):
    pulsa(list(map(int, re.findall(r'\d+', n[0].get('bounds'))))); ok(halla('Puedes escribir'), 'si dice que no, avisa y deja escribir')
toca('🎤 Hablar', baja=0)
for x in pantalla():
    if x.get('resource-id', '').endswith('permission_allow_foreground_only_button'): pulsa(list(map(int, re.findall(r'\d+', x.get('bounds'))))); break
time.sleep(2); foto('09_escuchando')
ok(halla('Te escucho'), 'con permiso abre el micrófono de verdad y escucha')
ok(espera(lambda: halla('No te oí'), 25), 'si nadie habla, lo dice y se apaga solo')
toca('🎤 Hablar', baja=0); time.sleep(1); toca('🎤 Speak', baja=0); time.sleep(1); ok(halla('🎤 Hablar') and halla('Listening'), 'solo escucha un lado a la vez'); toca('Listening', baja=0); time.sleep(1)

# voz de principio a fin
for idioma, dicho, claves in [('es', 'Buenos días, necesito una habitación para dos personas', ('room', 'two')), ('en', 'How much does the ticket to the airport cost', ('aeropuerto',)),
                              ('es', 'dónde queda el hospital más cercano', ('hospital',)), ('en', 'the bus leaves tomorrow at seven in the morning', ('autobus', 'manana')), ('es', 'mi hermano está enfermo y necesita un médico', ('brother', 'doctor'))]:
    t = time.time(); oyo, r = voz(dicho, idioma); ok(all(c in llano(r) for c in claves), f'voz {idioma} ({time.time()-t:.0f} s): «{dicho}» → oyó «{oyo}» → «{r}»')
time.sleep(1); foto('10_hablado'); viva()
prueba_humana('es', ''); prueba_humana('en', '🎤 Speak')
# calidad: frases de todos los días
for yo, l in ((True, ['Soy alérgico al maní.', '¿Me puede ayudar? Estoy perdido.', 'La cuenta, por favor.', '¿A qué hora sale el próximo bus a Quito?', 'Perdí mi pasaporte.', 'Me duele mucho la cabeza desde ayer.']),
              (False, ['Turn left at the corner and walk two blocks.', 'Do you accept credit cards?', 'It costs twenty dollars.', 'Nice to meet you!', 'Please wait here, I will be back in ten minutes.'])):
    for f in l: r = escribe(f, yo); ok(r and r != f, f'   {f} → {r}')
ok(escribe('la cuenta por favor') == 'The bill, please.', 'una frase conocida usa la traducción revisada')

# frases seguras
toca('🆘 Frases', baja=0); foto('20_frases'); toca('Médico', baja=0); time.sleep(1); foto('21_medico'); toca('Me duele el pecho.'); time.sleep(1); foto('22_frase')
ok(halla('My chest hurts.') and 'lee' in logs('voz ')[-1], 'frase segura: sale gigante y la lee'); toca('Cerrar', baja=0); ok(halla('Llame a una ambulancia'), 'al cerrar vuelve a la lista')
sh('input keyevent 4'); time.sleep(1)

# leer con la cámara
from PIL import Image, ImageDraw, ImageFont
L = lambda n: ImageFont.truetype('/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf', n)
im = Image.new('RGB', (3000, 4000), '#e9e2d0'); d = ImageDraw.Draw(im); y = 250
for t, n in (('TODAY SPECIALS', 200), ('Grilled chicken with rice', 130), ('$ 12.50', 110), ('Vegetable soup', 130), ('Fried fish with potatoes', 130), ('Chocolate cake', 130)): d.text((250, y), t, font=L(n), fill='#222'); y += 380
d.multiline_text((250, y + 200), 'Please tell your waiter if you have\nany food allergies before you order\nyour meal. We accept cash only.', font=L(100), fill='#222', spacing=30)
im.rotate(3, expand=True, fillcolor='#777').save('/tmp/menu.jpg', quality=85); pon('/tmp/menu.jpg', 'foto.jpg')
toca('📷 Leer', baja=0); foto('23_leer'); toca('Tomar foto'); w = espera(lambda: halla('Dice:'), 40); time.sleep(1); foto('24_menu')
c = [l.split('cartel: ')[-1] for l in logs('cartel: ')]; j = llano(' '.join(x.split('=> ')[-1] for x in c)); [nota('   ' + x) for x in c]
ok(w and all(k in j for k in ('pollo', 'arroz', '1250', 'sopa', 'pescado', 'alerg', 'efectivo')), 'lee un menú torcido y lo dice en español, en modo avión')
sh('input swipe 500 1500 500 700 300'); time.sleep(1); foto('25_menu_abajo'); toca('Otra foto'); sh(f'rm /data/data/{P}/files/foto.jpg')
sh('mkdir -p /sdcard/Pictures'); adb('push', '/tmp/menu.jpg', '/sdcard/Pictures/menu.jpg'); adb('push', '/tmp/menu.jpg', '/sdcard/Download/menu.jpg'); 
espera(lambda: sh('content call --uri content://media --method scan_volume --arg external_primary') and 'menu.jpg' in sh('content query --uri content://media/external/images/media --projection _display_name'), 40, 3); time.sleep(3)
n = len(logs('cartel: ')); toca('Elegir una foto guardada'); time.sleep(6); foto('26_elegir')
if not halla('menu.jpg'):
    for t in ('Show roots', 'Downloads'): b = halla(t, -1); b and pulsa(b); time.sleep(3)
    foto('26b_elegir')
b = halla('menu.jpg')
if b: U.click((b[0]+b[2])//2, max(b[1] - 150, (b[1]+b[3])//2 if b[3] - b[1] > 200 else b[1] - 150))
ok(espera(lambda: len(logs('cartel: ')) > n, 30), 'lee una foto elegida de la galería'); foto('27_elegida')
for _ in range(3):
    if halla('🎤 Hablar'): break
    sh('input keyevent 4'); time.sleep(1.5)
toca('📷 Leer', baja=0); toca('Tomar foto'); time.sleep(8); foto('28_camara')          # la cámara de verdad del simulador
for _ in range(4):
    x = [n for n in pantalla() if re.search('shutter|done|NEXT|Allow|using the app|confirm', n.get('resource-id', '') + n.get('text', '') + n.get('content-desc', '')) and n.get('clickable') == 'true']
    if P in ' '.join(n.get('package', '') for n in pantalla()) or not x: break
    pulsa(list(map(int, re.findall(r'\d+', x[-1].get('bounds'))))); time.sleep(4)
foto('29_camara'); ok(espera(lambda: halla('No encontré letras') or halla('Dice:'), 25), 'toma una foto con la cámara, vuelve y contesta')
ok('cartel_' not in sh('ls /sdcard/Pictures'), 'la foto tomada no queda llenando la galería')
for _ in range(4):
    if halla('🎤 Hablar'): break
    sh('input keyevent 4'); time.sleep(1.5)
for l in logs('modelo ') + logs('traducido en')[:3]: nota('tiempo: ' + l.split('TRADUCTOR: ')[-1][:80])
m = sh(f'dumpsys meminfo {P}'); pss = int((re.search(r'TOTAL PSS:\s+(\d+)', m) or re.search(r'TOTAL\s+(\d+)', m)).group(1)) // 1024
ok(pss < 700, f'memoria con los dos idiomas abiertos: {pss} MB')

# pantallas
b = [x for x in pantalla() if x.get('content-desc') and x.get('clickable') == 'true' and x.get('content-desc').startswith('Por favor')]
if ok(b, 'la traducción se puede tocar'): pulsa(list(map(int, re.findall(r'\d+', b[-1].get('bounds'))))); foto('11_en_grande'); ok(halla('Cerrar') and halla('Repetir'), 'al tocarla sale en toda la pantalla'); toca('Repetir'); toca('Cerrar')
toca('☰ Más', baja=0); toca('Lado de arriba girado'); sh('input keyevent 4'); time.sleep(1); foto('12_sin_girar'); toca('☰ Más', baja=0); toca('Lado de arriba girado'); sh('input keyevent 4'); time.sleep(1)
toca('☰ Más', baja=0); foto('13_menu'); toca('Letra:'); toca('Letra:'); toca('Lee despacio'); ok(halla('Lee despacio: SÍ'), 'ajustes: cambian')
toca('Buscar actualización'); ok(espera(lambda: halla('No se pudo buscar'), 20), 'sin internet, buscar actualización avisa y no se cae'); toca('OK')
for _ in range(3): sh('input swipe 500 1600 500 500 300')
time.sleep(1); foto('14_firma'); ok(halla('Oceans') and halla('Cuenca, Ecuador · Diciembre 2026'), 'firma JanOceans')
sh('input keyevent 4'); time.sleep(1)
sh('settings put system font_scale 1.3; cmd uimode night yes'); time.sleep(4); foto('15_oscuro_letra_grande'); ok(halla('🎤 Hablar') and halla('☰ Más'), 'modo oscuro y letra del celular agrandada')
sh('settings put system font_scale 1.0; cmd uimode night no'); time.sleep(3)

# solo con datos móviles prendidos: la app no puede gastar ni un byte
cuenta = lambda: int(logs('bytes de internet')[-1].split(': ')[-1])
red(False, True); cerrar(); abrir(); toca('☰ Más', baja=0); a = cuenta(); toca('Buscar actualización'); time.sleep(2); w = halla('Conéctate a WiFi'); toca('OK'); sh('input keyevent 4'); time.sleep(1)
r = escribe('Muchas gracias por su ayuda.'); time.sleep(45); toca('☰ Más', baja=0); b = cuenta(); sh('input keyevent 4')
ok(w and hay_internet() and a == b, f'con datos móviles prendidos no gastó nada: {b - a} bytes en un minuto de uso'); red(False, False, True)

# ---------- 4. respaldo que sobrevive a desinstalar
r = json.loads(sh(f'cat "{DESC}/respaldo_traductor.json"') or '{}'); n = len(r.get('frases', []))
ok(n >= 25 and r['lento'] is True, f'respaldo en Descargas: {n} frases y ajustes')
cerrar(); abrir(); ok(halla('Turn left at') or halla('Please wait here'), 'al cerrar y abrir sigue la conversación')
D = f'/data/data/{P}/files/datos.json'; sh(f'cp {D} /data/local/tmp/d.json'); cerrar(); sh(f'truncate -s 300 {D}'); abrir(); viva()
ok(halla('🎤 Hablar'), 'con los datos dañados abre igual'); escribe('Hola.'); time.sleep(1); f = sh(f'cat "{DESC}/respaldo_traductor.json"'); ok(f.count('"dicho"') >= n, 'y no pisa el respaldo sano')
cerrar(); sh(f'cat /data/local/tmp/d.json > {D}'); abrir()
for s in range(6): sh(f'monkey -p {P} -s {s} --pct-trackball 0 --pct-syskeys 0 --pct-appswitch 0 --throttle 40 700', t=200)
nota('golpes al azar: 4200 toques'); time.sleep(2)
caida = [l for l in adb('logcat', '-d', '-b', 'crash').splitlines() if P in l]; ok(not caida, 'no se cayó ninguna vez ' + ' '.join(caida[:3]))
x = adb('logcat', '-d').splitlines(); anr = [' '.join(x[i:i+4])[:600] for i, l in enumerate(x) if 'ActivityManager: ANR in ' + P in l]; ok(not anr, 'no se trabó ninguna vez ' + ' | '.join(anr))
sh('input keyevent HOME'); sh(f'cp "{DESC}/respaldo_traductor.json" /data/local/tmp/copia.json')
adb('uninstall', P); ok('respaldo_traductor.json' in sh(f'ls "{DESC}"'), 'el respaldo sobrevive a desinstalar')
sh(f'cp /data/local/tmp/copia.json "{DESC}/respaldo_traductor.json"')
adb('install', 'prueba.apk', t=300); abrir(); espera(lambda: halla('Lo guardado en tu celular'), 20); toca('Entrar sin bajar'); toca('🆘 Frases', baja=0); toca('Restaurante', baja=0); toca('La cuenta, por favor.'); ok(halla('The bill, please.'), 'las frases seguras sirven aunque no se haya bajado nada'); toca('Cerrar', baja=0); sh('input keyevent 4'); time.sleep(1); toca('☰ Más', baja=0); toca('Recuperar mi respaldo'); time.sleep(3); foto('16_elegir_respaldo')
if not halla('respaldo_traductor.json'):
    for t in ('Show roots', 'Downloads', 'Traductor JAT'):
        b = halla(t, -1); b and pulsa(b); time.sleep(2)
foto('17_elegir_respaldo'); toca('respaldo_traductor.json', baja=1); time.sleep(2)
if b := halla('respaldo_traductor.json'):       # en Android 11 "input tap" no cuenta como dedo y la lista de archivos lo ignora
    U.click((b[0]+b[2])//2, b[1] - 200); time.sleep(3)
foto('18_recuperado'); ok(halla('Respaldo recuperado'), 'recupera la conversación después de reinstalar')

# ---------- 5. aviso de versión nueva
adb('uninstall', P); red(True, False); adb('install', 'vieja.apk', t=300)
nota(f"WiFi con internet: {bool(espera(lambda: 'VALIDATED' in ' '.join(l for l in sh('dumpsys connectivity').splitlines() if 'NetworkAgentInfo' in l and 'WIFI' in l), 60, 2))}"); abrir()
for _ in range(3):       # GitHub a veces no contesta a las máquinas de prueba: se vuelve a abrir, como haría una persona
    if espera(lambda: halla('Hay una versión nueva'), 20): break
    print(logs('actualizar')); cerrar(); abrir()
ok(halla('Hay una versión nueva'), 'una versión vieja avisa sola que hay otra nueva'); foto('19_actualizar')
nota(f'\nAndroid API {API}: {"TODO BIEN" if not mal else str(mal) + " FALLAS"}')
sys.exit(1 if mal else 0)
