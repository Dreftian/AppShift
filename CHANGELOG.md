# Historial de cambios — AppShift

## [1.0.0] - 2026-12-26

### Agregado
- Gestión completa de inventarios de contenedores ULD para **Air Canada**, **KLM**, **Air France** y **Delta Airlines**.
- Registro en **modo manual** (con prefijos rápidos `AKE`, `AKY`, `AKX`, `DPE` y validación de formato IATA) y **modo escaneado** dual con **CameraX + ML Kit** (código de barras/QR y texto OCR pintado en el contenedor).
- Registro de estado (**Buen estado** / **Mal estado**), tipo de vuelo (**Vlo. Llegada** / **Vlo. Salida**), observaciones y **captura fotográfica** desde cámara o galería con corrección EXIF.
- Fecha y hora automáticas del día en curso con selector editable (`Fecha` y `Hora` + botón *Usar ahora*).
- Persistencia local offline con **Room** (crear, visualizar, editar y eliminar inventarios y contenedores).
- Buscador global de contenedores con filtros por aerolínea, estado (`Mal estado`) y registros con foto.
- Exportación a **PDF A4 con sello Talma** (réplica fiel de formato operativo: logo Talma, título, fecha, aerolínea y tabla `CODIGO | ESTADO | FOTO` con fotos reales incrustadas) e **imagen PNG** de alta resolución.
- Vista previa integrada con zoom (pellizco y doble toque), guardado en `Descargas/TalmaInventario` y menú nativo de compartir.
- Pantalla de **Configuración** con idioma en vivo (**Español / English**), tema (**Sistema / Claro / Oscuro**), **Pantalla y tamaño** (letras/números `85%–130%`, escala de interfaz `88%–112%`, `1/2` columnas, densidad compacto/normal, vista previa y restablecer), **Actualizaciones vía GitHub Releases** y sección **Créditos** (*Creado por Dreftian*).
- Interfaz responsiva, compacta y simétrica adaptada a celulares pequeños, medianos y grandes.
