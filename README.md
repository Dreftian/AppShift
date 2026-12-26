# AppShift

[![Versión](https://img.shields.io/badge/versi%C3%B3n-1.0.0-19158E?style=flat-square)](https://github.com/Dreftian/AppShift/releases/latest)
[![Plataforma](https://img.shields.io/badge/Android-8.0%2B%20(API%2026%2B)-2E7D32?style=flat-square)](https://developer.android.com)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.3.20-7F52FF?style=flat-square)](https://kotlinlang.org)
[![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?style=flat-square)](https://developer.android.com/compose)
[![Licencia](https://img.shields.io/badge/licencia-MIT-6BB03A?style=flat-square)](LICENSE)

**AppShift** es una aplicación móvil Android diseñada para agilizar el **inventario de contenedores aeronáuticos (ULD)** de las aerolíneas **Air Canada**, **KLM**, **Air France** y **Delta Airlines**. Permite registrar contenedores de forma manual o escaneada, adjuntar fotografías de evidencia cuando se encuentran en mal estado, guardar/editar registros de forma local y generar reportes en **PDF con el sello oficial de Talma** o **imagen PNG** listos para compartir.

---

## Características principales

- **Cuatro aerolíneas soportadas**: Air Canada (`AC`), KLM (`KL`), Air France (`AF`) y Delta Airlines (`DL`).
- **Ingreso dual (Manual y Escaneado)**:
  - **Manual**: campo de código ULD en mayúsculas, validación automática de formato IATA y chips de prefijos rápidos (`AKE`, `AKY`, `AKX`, `DPE`).
  - **Escaneado (CameraX + ML Kit)**: modo `Auto`, `Barras/QR` y `Texto ULD (OCR)` con linterna integrada, además de **modo Ráfaga (escaneo continuo)** para registrar decenas de contenedores seguidos.
  - **Validación en rampa**: alerta automática de **código ULD duplicado** en el mismo inventario y **sugerencia de aerolínea** según el sufijo del código (`AC/R7`, `KL`, `AF`, `DL`).
- **Control de estado y evidencia fotográfica**:
  - Tipo de vuelo: `Vlo. Llegada` / `Vlo. Salida`.
  - Estado: `Buen estado` / `Mal estado` (alerta visual recomendada para adjuntar foto cuando está dañado).
  - Toma de foto con cámara o selección desde galería, almacenamiento comprimido con rotación EXIF automática y visor con zoom.
- **Fechas automáticas y editables**: al crear un inventario se asigna automáticamente la fecha y hora actuales, pero pueden editarse fácilmente desde el selector integrado.
- **Gestión completa offline (Room)**: guarda, visualiza, busca, filtra y edita inventarios y contenedores sin necesidad de conexión a internet.
- **Exportación fiel a PDF e Imagen PNG**:
  - Reporte **PDF A4** con el **sello oficial de Talma**, fecha, aerolínea y tabla limpia de 3 columnas (`CODIGO | ESTADO | FOTO`) con fotografías reales incrustadas.
  - Exportación a **imagen PNG** de alta resolución generada directamente desde el PDF para que ambos sean idénticos.
  - Vista previa integrada con zoom, guardado en `Descargas/TalmaInventario` y compartido directo (WhatsApp, correo, Drive, etc.).
- **Configuración personalizable**:
  - **Idioma en vivo**: Español / English.
  - **Tema**: Sistema / Claro / Oscuro.
  - **Pantalla y tamaño**: ajuste en vivo del tamaño de letras y números (`85%`–`130%`), escala de interfaz (`88%`–`112%`), columnas de listas (`1` o `2` columnas), densidad (`Compacto` / `Normal`), vista previa en vivo y restablecimiento.
  - **Datos y respaldo**: exporta a **CSV** (compatible con Excel, UTF-8 BOM) o respalda/restaura tus inventarios en **JSON**.
  - **Actualizaciones desde GitHub**: busca (manual o automáticamente cada 24 h), verifica **SHA-256**, descarga e instala nuevas versiones desde [Releases](https://github.com/Dreftian/AppShift/releases).
  - **Créditos**: *Creado por Dreftian*.

---

## Capturas de pantalla

| Lista de inventarios | Detalle y acciones | Formulario de contenedor | Escáner CameraX + ML Kit |
|:---:|:---:|:---:|:---:|
| ![Lista](docs/screenshots/01_lista.png) | ![Detalle](docs/screenshots/02_detalle.png) | ![Formulario](docs/screenshots/03_contenedor.png) | ![Escáner](docs/screenshots/04_escaner.png) |

| Configuración (ES/EN y Tema) | Reporte PDF (Sello Talma) |
|:---:|:---:|
| ![Configuración](docs/screenshots/05_configuracion.png) | ![Reporte PDF](docs/screenshots/06_pdf_talma.png) |

---

## Descarga e instalación (APK v1.0.0)

1. Ve a la sección de [**Releases**](https://github.com/Dreftian/AppShift/releases/latest).
2. Descarga **`AppShift-v1.0.0.apk`** en tu celular Android (Android 8.0 / API 26 o superior).
3. Abre el archivo e instala la aplicación (autoriza *Instalar apps desconocidas* si Android lo solicita).
4. Para futuras versiones, abre **Configuración → Actualizaciones → Buscar actualizaciones** dentro de la app.

---

## Cómo funciona el sistema de actualización

AppShift consulta la API pública de GitHub Releases:

```text
https://api.github.com/repos/Dreftian/AppShift/releases/latest
```

- Compara la versión SemVer remota (`tag_name`, por ejemplo `v1.1.0`) contra la versión instalada en el dispositivo.
- Si existe una versión más nueva con un archivo `.apk` adjunto, muestra las notas de la versión, descarga el APK con barra de progreso en caché y abre el instalador nativo de Android mediante `FileProvider`.

---

## Arquitectura del proyecto

El proyecto sigue una arquitectura modular limpia en **Kotlin + Jetpack Compose + MVVM**:

```text
app/src/main/java/com/talma/inventario/
├── TalmaApp.kt                    # Contenedor de dependencias (lazy)
├── MainActivity.kt                # Activity Edge-to-Edge, tema e idioma
├── domain/
│   ├── model/                     # Airline, FlightType, ContainerCondition, Inventory, ContainerItem
│   ├── repository/                # Interfaz InventoryRepository
│   └── util/                      # DateTimeUtils, UldCodeParser
├── data/
│   ├── local/                     # Room Database v1, Entities, Relations y DAO
│   ├── mapper/                    # Mappers Entity <-> Domain
│   ├── storage/                   # PhotoStorage (EXIF, compresión JPEG, limpieza)
│   └── repository/                # RoomInventoryRepository
├── pdf/
│   ├── PdfReportGenerator.kt      # Generador PDF A4 fiel con sello Talma
│   ├── ReportImageRenderer.kt     # Renderizador PDF -> PNG (PdfRenderer)
│   └── ReportExporter.kt          # MediaStore Downloads y FileProvider Share
├── update/
│   └── AppUpdater.kt              # Verificador y descargador de GitHub Releases
└── ui/
    ├── theme/                     # Paleta Claro / Oscuro y tipografía
    ├── settings/                  # AppPreferences y AppStrings (ES / EN)
    ├── components/                # Diálogos, selector aerolínea, fecha/hora, visor foto
    ├── scanner/                   # CodeScannerScreen (CameraX + ML Kit dual)
    ├── navigation/                # AppNavGraph y componentes compartidos
    └── screens/                   # list, form, container, detail, containers_all, reports, preview, settings
```

---

## Tecnologías utilizadas

- **Kotlin 2.3.20** · **Gradle 9.1.0** · **Android Gradle Plugin 9.0.1**
- **Jetpack Compose** (BOM `2025.12.01`) + **Material 3** (`1.4.0`)
- **Room 2.8.5** + **KSP** (persistencia SQLite offline)
- **Navigation Compose 2.9.0** + **Lifecycle ViewModel Compose 2.9.4**
- **CameraX 1.4.2** + **ML Kit Barcode Scanning 17.3.0** + **ML Kit Text Recognition 16.0.1**
- **Android `PdfDocument` & `PdfRenderer`** (generación PDF/PNG nativa sin librerías pesadas)
- **GitHub Releases API** (`HttpURLConnection` + `FileProvider` para actualizaciones)

---

## Compilar desde código fuente

### Requisitos
- Android Studio (con JDK 17+) y Android SDK **API 35**
- Dispositivo o emulador Android 8.0+ (API 26+)

### Pasos
```bash
git clone https://github.com/Dreftian/AppShift.git
cd AppShift
```
1. Abre la carpeta en **Android Studio** y deja que sincronice Gradle.
2. Para ejecutar pruebas unitarias y compilar el APK debug desde terminal:
   ```bash
   ./gradlew :app:testDebugUnitTest :app:assembleRelease
   ```
3. El APK optimizado con R8 se genera en `app/build/outputs/apk/release/app-release.apk` (también incluye CI/CD en `.github/workflows/android-ci.yml`).

---

## Créditos

**Creado por [Dreftian](https://github.com/Dreftian)**.

Distribuido bajo licencia [MIT](LICENSE).
