# Historial de cambios — AppShift

## [1.0.0] - 2026-12-26

### Agregado
- Gestión completa de inventarios de contenedores ULD para **Air Canada**, **KLM**, **Air France** y **Delta Airlines**.
- Registro en **modo manual** (con prefijos rápidos `AKE`, `AKY`, `AKX`, `DPE`, validación IATA, **alerta de duplicados** y **sugerencia de aerolínea por sufijo**).
- Registro en **modo escaneado** dual con **CameraX + ML Kit** (código de barras/QR y texto OCR pintado), incluyendo **modo Ráfaga (escaneo continuo)** con contador, cooldown anti-repetición y detección de duplicados.
- Registro de estado (**Buen estado** / **Mal estado**), tipo de vuelo (**Vlo. Llegada** / **Vlo. Salida**), observaciones y **captura fotográfica** desde cámara o galería con rotación EXIF.
- Fecha y hora automáticas del día en uso con selector editable (`Fecha` y `Hora` + botón *Usar ahora*).
- Persistencia local offline con **Room** (crear, visualizar, editar y eliminar inventarios y contenedores).
- Buscador global de contenedores con filtros por aerolínea, estado (`Mal estado`) y registros con foto.
- Exportación a **PDF A4 con sello Talma** (réplica fiel: logo Talma, título centrado, `FECHA:`, `AEROLÍNEA:`, tabla `CODIGO | ESTADO | FOTO` de 3 columnas con hasta 39 filas compactas en 1 página y fotos reales incrustadas) e **imagen PNG** de alta resolución.
- Vista previa integrada con zoom (pellizco y doble toque), guardado en `Descargas/TalmaInventario` y menú nativo de compartir.
- Pantalla de **Configuración** completa:
  - Idioma en vivo (**Español / English**).
  - Tema (**Sistema / Claro / Oscuro**).
  - **Pantalla y tamaño**: letras y números (`85%–130%`), escala de interfaz (`88%–112%`), **1 o 2 columnas** (en Inventarios, Contenedores y Reportes), densidad compacto/normal, vista previa en vivo y restablecimiento.
  - **Datos y respaldo**: exportación a **CSV (Excel UTF-8 BOM)**, respaldo y restauración **JSON**.
  - **Actualizaciones vía GitHub Releases** con **verificación SHA-256** del APK y **chequeo silencioso cada 24 h** configurable (banner discreto al abrir).
  - **Créditos**: *Creado por Dreftian*.
- Compilación **Release optimizada con R8 + `shrinkResources`** y firma persistente (**64.22 MB**, arranque frío **~0.7 s**).
- **Gradle Wrapper** (`gradlew` / `gradlew.bat`) y pipeline **GitHub Actions CI/CD** (`.github/workflows/android-ci.yml`).
