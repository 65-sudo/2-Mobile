COMPILAR DESDE EL MOVIL CON GITHUB ACTIONS

1. Entra a https://github.com y crea una cuenta/inicia sesión.
2. Pulsa + > New repository. Nombre: CSR2-Mobile. Selecciona Public o Private y crea el repositorio.
3. En el repositorio pulsa Add file > Upload files.
4. Extrae este ZIP en el teléfono y sube TODO el contenido de la carpeta CSR2_Mobile_Android (incluida .github). Si la web móvil no permite subir carpetas, activa "Sitio para ordenador" o usa la app/browser de escritorio.
5. Pulsa Commit changes.
6. Abre la pestaña Actions y espera el workflow "Build CSR2 Mobile APK".
7. Cuando termine en verde, abre la ejecución, baja a Artifacts y descarga CSR2-Mobile-debug-apk.
8. Extrae el ZIP descargado e instala app-debug.apk.

NOTAS
- El workflow compila el código fuente; no demuestra que CSR2 acepte los saves modificados.
- La lógica HMAC/NSB/SCB aún debe probarse con modificaciones controladas dentro del juego antes de usar la partida principal.
