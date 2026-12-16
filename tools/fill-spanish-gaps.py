#!/usr/bin/env python3
"""Spanish rows for the keys Arabic carries and Spanish does not, written from the English source.

The Arabic table is the reference: it is the owner's own language and the one kept complete. A key that exists there
and nowhere else in Spanish is a row the interface will fall back to English for, so each one is translated here in
the same register as the rest of the table - identifiers a person looks up (SPI_SETDESKWALLPAPER, WorkerW, OSHI,
JavaFX, DSX_PYTHON) stay as they are, and "supported" is "compatible" because that is the word this table already
uses for it.
"""
import os
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))

SPANISH = [
    " VRAM: la carga no la expone el controlador",
    "Un perfil fija la velocidad y el tono que se entregan a la voz del sistema. No se graba nada ni se sube nada.",
    "El adaptador no lo informa este escritorio",
    "Todos los skins",
    "Organiza los paneles en un lienzo, ajústalos a una cuadrícula, reordena las capas, deshaz y exporta la disposición como JSON. Esto edita las disposiciones de widgets del escritorio; no reordena las páginas de la propia aplicación.",
    "INTEGRADO",
    "TEMA INTEGRADO",
    "La escucha en segundo plano es opcional y está desactivada por defecto. Con el interruptor activado, el micrófono solo se usa para buscar estas frases; el audio se transcribe en esta máquina y el clip se borra de inmediato.",
    "TEMA PERSONALIZADO",
    "Cambia todas las partes de la interfaz.",
    "Cambia solo {0}; todas las demás partes mantienen el tema actual.",
    "Composición aplicada",
    "Composición guardada",
    "Personalizado",
    "Ayuda de diseño para esta aplicación. Las respuestas vienen de un endpoint de modelo que configuras con tu propia clave, o del asistente predefinido incluido en esta copia; la insignia siempre dice cuál.",
    "Efectos activados",
    "Efectos reducidos",
    "Todos los elementos",
    "Cada archivo se comprueba contra la suma de verificación del editor antes de instalar nada, y los archivos se guardan cifrados junto a la aplicación.",
    "Compatible del todo",
    "Ponle un nombre a la composición para encontrarla en tu lista.",
    "Valores del registro en HKCU DWM y Personalize; hace falta reiniciar Explorer para la barra de tareas.",
    "EN ESTA COMPILACIÓN",
    "INSTALADO",
    "Aplicación de escritorio Java (JavaFX). No es un binario nativo de Windows; consulta la matriz de compatibilidad.",
    "Ruta de Java",
    "Entorno de ejecución de Java",
    "LaunchAgent",
    "Lisa responde con el modelo de lenguaje instalado en esta máquina. La insignia sobre la conversación siempre nombra el motor que responde, y la tarjeta de acciones enumera lo que puede hacer dentro de RYXO.",
    "Lisa controla esta aplicación, no el sistema operativo. RYXO ejecuta estas acciones por sí mismo; ninguna es un comando de shell. Para la música, Lisa le dice al reproductor de música del escritorio qué hacer; esos son los controles del propio reproductor, no el control del sistema operativo. Una acción sensible muestra sus argumentos exactos y espera tu sí, y un rechazo se informa como rechazo.",
    "AÚN NO EMPAQUETADO",
    "Hace falta un nombre",
    "En esta máquina no hay ningún sensor de ventilador expuesto a la aplicación.",
    "No hay ningún lugar definido, así que no hay tiempo que mostrar. Define uno en los ajustes.",
    "No lo expone ninguna API portátil; esta compilación no se lo inventa",
    "El sistema operativo de esta máquina no lo informa",
    "No se está reproduciendo nada. Inicia una pista en Spotify o Música y aparecerá aquí.",
    "Los paneles son marcadores de posición de la disposición. Un panel se activa cuando se le vincula un widget de ese tipo en la página Escritorio.",
    "Compatible en parte",
    "No se encontró Python en esta máquina, así que el motor no puede arrancar ni con el modelo presente. Instala Python 3.10 o posterior, o define DSX_PYTHON.",
    "RYXO se instala pequeño y crece a petición. Cada parte de abajo dice de qué se encarga, ",
    "RYXO se instala pequeño y crece a petición. Cada parte de abajo dice de qué se encarga, qué tamaño tiene, bajo qué licencia está y si está en esta máquina. Lo que no está instalado sigue visible aquí como opción con la forma de conseguirlo, y sus archivos se guardan cifrados junto a la aplicación.",
    "Se leen del sistema operativo mediante OSHI. Todo lo que el sistema no expone se marca como no disponible.",
    "Contadores reales tomados de esta máquina cada {0} s mediante OSHI",
    "Reabre las aplicaciones que se cerraron solo si se lo pides; todo lo que no puede restaurar se informa.",
    "Según OSHI",
    "Las esquinas redondeadas, la sombra y la opacidad de la ventana las aplica la propia aplicación. Desenfocar lo que hay detrás de la ventana no es posible desde JavaFX, así que el archivo lo registra como no disponible en lugar de fingirlo.",
    "SIGTERM, con la lista de bloqueo aplicada",
    "Cambio de una parte aplicado",
    "Entrada en la carpeta de inicio",
    "Compatible",
    "Cambios de estado del sistema",
    "EDITOR DE TEMAS",
    "BIBLIOTECA DE TEMAS",
    "Esa no es una de las acciones propias de RYXO, así que no se ejecutó nada. Controlo esta aplicación, no el sistema operativo.",
    "Los archivos vienen de los dos repositorios indicados arriba, se comprueban contra las sumas de verificación del editor y se guardan en la carpeta de modelos de la aplicación. No se descarga nada más.",
    "La clave se escribe en ai.key en la carpeta de datos de esta aplicación, legible solo por tu cuenta de usuario. Nunca se registra, nunca se vuelve a mostrar en esta página y nunca se envía a ningún sitio salvo al endpoint de arriba. Déjala vacía para seguir usando el asistente predefinido.",
    "No hay endpoint, ni clave, ni ruta de red: el archivo del modelo está en esta máquina y cada respuesta se calcula aquí.",
    "Esta aplicación aún no tiene superficie de {0}, así que este cambio no se puede aplicar aquí.",
    "Este es el tema de escritorio en sí, no el skin de la aplicación: su fondo, su reloj, sus widgets, su dock y su reproductor. El reloj lee la hora del sistema, el calendario fechas reales, los medidores el mismo muestreador que el panel, el reproductor la sesión de medios que expone esta máquina y el visualizador una grabación real de la salida. Todo lo que el sistema no ofrece se muestra como no disponible.",
    "No disponible en esta máquina",
    "No compatible",
    "VRAM no informada / desconocida",
    "Solo Windows 10; Windows 11 ignora casi todo",
    "Interfaz COM IDesktopWallpaper de Windows 8 o posterior",
    "Windows bloquea que terceros sustituyan el menú Inicio sin modificar el shell; no se ha intentado a propósito",
    "host sin bordes y siempre visible, opcionalmente enlazado a WorkerW.",
    "reloj",
    "depende de que el firmware lo exponga mediante WMI",
    "solo cierre ordenado, con la lista de bloqueo aplicada",
    "instalado pero no en ejecución",
    "pantalla de bloqueo",
    "más hilos que procesadores: el trabajo hará cola",
    "necesita un proceso de renderizado aparte",
    "ninguna fuente de sensores de esta máquina lo expone",
    "no disponible como disparador; ninguna regla puede activarse con él",
    "no disponible en esta plataforma",
    "no implementado: ninguna regla se activa con él, y se indica aquí en lugar de ofrecerse en el editor",
    "un procesador",
    "aplicaciones abiertas",
    "una parte cambió",
    "varias partes cambiaron",
    "solo lectura en Windows 11",
    "requiere registrar una extensión del shell",
    "programada por la aplicación",
    "mostrando {0} de {1} skins coincidentes, {2} en la biblioteca",
    "barra de tareas",
    "la llamada al fondo de escritorio de Windows, SPI_SETDESKWALLPAPER",
    "la llamada a la ventana en primer plano de Windows comparada con el rectángulo del monitor",
    "la llamada a los atributos de ventana de Windows, atributos 20/34/35/36. Windows no ofrece lector, así que restaurar vuelve al valor por defecto del sistema.",
    "el límite es mayor que el heap que usará este entorno, así que nunca se alcanza",
    "este escritorio no expone ninguna API pública para ello",
    "desconocido",
    "no compatible en esta plataforma",
    "usuario",
    'palabra de activación "{0}" - voz {1} - {2}',
    "marco de la ventana",
    "dentro del heap que usará este entorno",
    "dentro de los procesadores de esta máquina",
    "{0} preferencia",
    "{0} preferencias",
    "{0} regla",
    "{0} reglas",
]


def table(code):
    out = {}
    path = os.path.join(ROOT, "app/resources/i18n/%s.tsv" % code)
    for line in open(path, encoding="utf-8"):
        if "\t" in line and not line.startswith("#"):
            key, value = line.rstrip("\n").split("\t", 1)
            out[key] = value
    return out


def main():
    ar = table("ar")
    es = table("es")
    missing = [k for k in ar if k not in es]
    if len(missing) != len(SPANISH):
        print("the list has %d translations and %d keys are missing" % (len(SPANISH), len(missing)))
        return 1
    path = os.path.join(ROOT, "app/resources/i18n/es.tsv")
    text = open(path, encoding="utf-8").read()
    if not text.endswith("\n"):
        text += "\n"
    for key, value in zip(missing, SPANISH):
        text += key + "\t" + value + "\n"
    open(path, "w", encoding="utf-8").write(text)
    print("added %d Spanish rows" % len(missing))
    return 0


if __name__ == "__main__":
    sys.exit(main())
