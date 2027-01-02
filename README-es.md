# RAF Capsule OS

<p align="center">
  <strong>🌐 Idioma:</strong>
  <a href="README.md">English</a> •
  <a href="README-in.md">Bahasa Indonesia</a> •
  <a href="README-ja.md">日本語</a> •
  <a href="README-ko.md">한국어</a> •
  <a href="README-zh.md">简体中文</a> •
  <a href="README-es.md"><strong>Español</strong></a>
</p>

<p align="center">
  <strong>Cápsula Dinámica de Cámara Frontal y Superposición Interactiva para Android 13–17</strong><br/>
  Kotlin 2.x • Jetpack Compose • Material 3 Expressive • Navigation 3 • Shaders AGSL • Shizuku • Clean Architecture
</p>

<p align="center">
  <img src="https://img.shields.io/badge/Version-v1.10.0-1976D2" alt="Versión v1.10.0" />
  <img src="https://img.shields.io/badge/Min%20SDK-33%20(Android%2013)-3DDC84?logo=android&logoColor=white" alt="Min SDK 33" />
  <img src="https://img.shields.io/badge/Target%20SDK-37%20(Android%2017)-0078D7?logo=android&logoColor=white" alt="Target SDK 37" />
  <img src="https://img.shields.io/badge/Languages-14%20Idiomas-9C27B0" alt="14 Idiomas" />
</p>

**RAF Capsule OS** transforma el recorte de la cámara frontal en una cápsula interactiva alineada 1:1 en **modo Vertical y Horizontal**, impulsada por física de resortes sincronizada con VSYNC, shaders AGSL de brillo neuronal, háptica continua ultrasuave y un coordinador de estado en Kotlin puro.

---

## Galería Visual

<table>
  <tr>
    <td align="center" width="50%">
      <img src="docs/media/media-player.gif" alt="Reproductor Multimedia" width="100%" /><br/>
      <strong>Reproductor Multimedia y Reloj en Vivo</strong>
    </td>
    <td align="center" width="50%">
      <img src="docs/media/separated-bubble.gif" alt="Burbuja de Estado Separada" width="100%" /><br/>
      <strong>Burbuja de Estado Separada y Fusión Líquida</strong>
    </td>
  </tr>
  <tr>
    <td align="center" colspan="2">
      <img src="docs/media/volume-mixer.gif" alt="Mezclador de Volumen" width="50%" /><br/>
      <strong>Nuevo Mezclador de Volumen M3 Expressive</strong>
    </td>
  </tr>
</table>

### Funciones en Modo Horizontal

| Función | Comportamiento Horizontal |
|---|---|
| **Píldora Lateral Vertical** | Se ancla verticalmente junto a la cámara rotada con iconos y datos compactos |
| **Burbuja de Estado Vertical** | Sigue el lateral de la cámara con puntos verticales y deslizamiento vertical |
| **Tarjetas de Altura Completa** | Altura completa con margen simétrico, desenfoque horizontal y excepción cuadrada en Linterna |
| **Gestos Horizontales Naturales** | Desliza horizontalmente para expandir/contraer y verticalmente para cambiar de tarjeta o sesión |
| **Barra Lateral de Cámara** | Muestra icono/nombre de la app y reloj en vivo con segundos + fecha clicable al Calendario |

---

## Características Principales

- **Cápsula Dinámica de 3 Estados (Vertical y Horizontal)**: Anillo de batería 1:1, píldora compacta (horizontal en vertical / vertical en horizontal) y tarjeta expandida esmerilada con redondeo personalizable (`0–56 dp` o detección automática).
- **Modo Horizontal Completo**: Sigue la cámara rotada con píldora lateral vertical, burbuja de estado separada con puntos verticales, tarjetas de altura completa, gesto horizontal para expandir/contraer y gesto vertical para cambiar tarjetas.
- **Barra Lateral de Cámara**: Muestra el icono y nombre de la app junto a la cámara, más un reloj en vivo con segundos y la fecha completa con acceso directo al Calendario.
- **Burbuja de Estado Separada**: Hasta 9 indicadores del sistema (Linterna, Zona Wi-Fi, Actividad en vivo, Modo avión, No molestar, Ahorro de batería, VPN, Silencio/Vibración y Ahorro de datos).
- **Visualizador de Audio y Shaders AGSL Suaves (v1.8.0)**: `Visualizer` nativo (`audioSessionId = 0`), FFT de 3 bandas, neuronas de puntos en movimiento desde el fotograma 0, cintas de color fluidas, ondas de seda reactivas al ritmo y onda de choque radial en el reproductor expandido con tramado IGN.
- **Configuración Simplificada**: Se eliminaron el calibrador Tap-Sync, los estilos de brillo, la sensibilidad al ritmo, los perfiles Bluetooth por dispositivo y el Modo conducción (las copias JSON v1.6/v1.7 siguen siendo compatibles).
- **Media y Now Brief Mejorados**: **Barra de progreso más grande (`38 dp`)** con **Temporizador de sueño** activo (`Desactivado → 15m → 30m → 60m → Desactivado` con cuenta regresiva), botón de **Accesos rápidos** sobre el volumen y acceso directo al **Mezclador de volumen completo** en Now Brief, reglas por app y **Copia JSON** vía Android SAF.
- **Mercado en Vivo Multiactivo (Desactivado por Defecto, Máx. 10 Símbolos)**: Pestañas por categoría (`Todo`, `Metales`, `Cripto`, `Acciones EE. UU.`, `Índices y divisas`) con **Oro (`GC=F`)** y **Plata (`SI=F`)** predeterminados, verificación en vivo, píldora horizontal equilibrada, chips desplazables **de borde a borde** en State 3 y optimización de batería (comprobación `ConnectivityManager`, ping WS `45 s`, Yahoo `30 s`, flush `500 ms`, desconexión en QS/bloqueo/pantalla completa e inactividad de `30 s`).
- **Transiciones Compartidas, Sensación Táctil M3 y Ayuda `"?"`**: Transiciones `sharedBounds` en las pantallas Pro, diseño nativo Material 3 Expressive con háptica al pulsar/soltar (`ToggleOn`/`ToggleOff`, `VirtualKey`/`GestureEnd`) y guía **`?`** en cada menú.
- **Accesos Rápidos Deslizables**: Desliza la cápsula de la cámara (o pulsa el botón en Now Brief) para ver hasta **10 apps en máximo 2 filas**, totalmente personalizable.
- **Actualizador Integrado (GitHub Releases)**: Descarga en segundo plano dentro del servicio overlay como **Live Activity** con barra de progreso. Incluye lista blanca HTTPS, protección anti-downgrade, suma **SHA-256** y **fijación de firma APK** con `FileProvider` limitado.
- **Multimedia, Letras LRC y Nuevo Mezclador de Volumen**: Carrusel multisesión, letras sincronizadas, selector de salida de audio y tarjetas de volumen con silencio al tocar, porcentaje en vivo y barra segmentada Sonido/Vibración/Silencio.
- **Centro de Permisos + Shizuku + Compatibilidad Xiaomi HyperOS**: Concesión de `WRITE_SECURE_SETTINGS` en un toque con **Shizuku** (sin PC), guía **ADB** copiable y protecciones exclusivas para **Xiaomi / Redmi / POCO**.

- **Novedades v1.10.0 — Burbuja de Actualización, Iconos Temáticos, Sliders Sincronizados y Correcciones**: Muestra actualizaciones disponibles en la burbuja de estado separada con tarjeta **Descargar** / **Más tarde**; añade **Iconos temáticos** Material You (desactivado por defecto) para todos los iconos de apps en la cápsula sin teñir portadas de álbumes; corrige el retroceso/salto en todos los deslizadores del sistema (volumen, brillo, linterna, multimedia y Now Brief); corrige categorías que desaparecían, sombra de tarjetas arrastradas, iconos sin fondo extra, alineación superior y arrastre 1:1 en pestañas de categoría; añade botón de borrado (`X`) y corrige la reordenación al escribir en Vista Personalizada; sincroniza la fecha del calendario con el idioma de la app y añade relleno superior en pantallas Pro horizontales.
- **Novedades v1.9.0 — Háptica Única, Accesos Multicategoría, Historial 24 h, Vista Personalizada y Compatibilidad HyperOS/OEM**: Corrige la doble vibración táctil y el recorte del botón giratorio de reproducción; añade hasta **8 categorías × 10 apps** con reordenación *arrastrar y soltar* y barra de pestañas líquida estilo YouTube (`HorizontalPager`); **Historial de notificaciones de 24 h** local con búsqueda y filtro por app; **Vista personalizada** (píldora, banner, texto y hasta 3 botones de acción); host directo `WindowManager.addView` y validación en tiempo real para HyperOS/OEM chinos; **Frecuencia en píldora** del Mercado en Vivo (`Siempre`, `10s`, `15s`, `30s`, `1m`) desconectando el WebSocket al ocultarse; indicadores de carga, vistas previas más altas, diseño horizontal de 2 columnas en Pro, sombra superior al desplazar y tarjetas de inicio con flecha simple.

**Stack Actualizado (v1.9.0)**: Gradle `9.9.4` • AGP `9.5.3` • Kotlin `2.4.21` • KSP `2.3.16` • Compose BOM `2026.12.00` • Material 3 `1.5.0` • Hilt `2.61` • Navigation 3 `1.2.2` • OkHttp `5.5.1` • `kotlinx-serialization-json:1.13.0`

---

## Instalación y Permisos

1. Descarga el último `app-release.apk` desde [GitHub Releases](https://github.com/RidhwanAF/RAF-Capsule/releases/latest) e instálalo (`adb install -r app-release.apk` recomendado).
2. Abre **RAF Capsule OS → Configurar permisos** y concede Accesibilidad y Acceso a notificaciones.
3. Permiso opcional adicional: **`REQUEST_INSTALL_PACKAGES`** (solo necesario para el actualizador integrado vía instalador del sistema + `FileProvider`).
4. Para conceder `WRITE_SECURE_SETTINGS` (ocultar notificaciones emergentes duplicadas) y `RECORD_AUDIO` (visualizador reactivo al ritmo):
   - **Shizuku (Sin PC)**: Inicia [Shizuku](https://shizuku.rikka.app/) con Depuración inalámbrica y toca **Conceder con Shizuku**.
   - **ADB**:
     ```bash
     adb shell pm grant com.raf.capsuleos android.permission.WRITE_SECURE_SETTINGS
     adb shell pm grant com.raf.capsuleos android.permission.RECORD_AUDIO
     adb shell appops set com.raf.capsuleos RECORD_AUDIO allow
     adb shell appops set com.raf.capsuleos SYSTEM_ALERT_WINDOW allow
     ```

---

### Restablecer Ajustes de Android Antes de Desinstalar (ADB)

RAF Capsule OS puede ocultar las notificaciones emergentes flotantes del sistema (`heads_up_notifications_enabled = 0`) mientras está activo para mostrarlas dentro de la cápsula. Antes de desinstalar la app (o si las notificaciones flotantes no vuelven a aparecer después de desinstalarla), ejecuta estos comandos ADB para restaurar los valores predeterminados:

```bash
# Volver a habilitar las notificaciones emergentes flotantes del sistema
adb shell settings put global heads_up_notifications_enabled 1

# (Opcional) Restablecer la lista de iconos ocultos en la barra de estado
adb shell settings delete secure icon_blacklist
```

*(Consejo: Desactivar **Ocultar notificaciones emergentes del sistema** o pausar/desactivar el Servicio de Accesibilidad dentro de la app antes de desinstalar también restaura este ajuste automáticamente.)*
