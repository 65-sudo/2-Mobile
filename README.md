# CSR2 Mobile Packer — proyecto Android

Proyecto fuente Android (Kotlin). Permite seleccionar NSB/SCB, verificar la firma HMAC-SHA1, extraer JSON y empaquetar JSON editados.

## Criptografía implementada
- Clave: `4cPw3ZyC`
- HMAC-SHA1 sobre los bytes UTF-8 exactos del JSON.
- Contenedor: GZIP de `hex_hmac + LF + JSON`.

## Validación local
Consulta `VALIDATION.txt`. La prueba se ejecutó contra los NSB y SCB adjuntados en esta conversación. La coincidencia HMAC exacta se comprobó para ambos.

## Compilación
Abrir la carpeta en Android Studio con JDK 17 y Android SDK 35; ejecutar `Build > Build Bundle(s) / APK(s) > Build APK(s)`.

Este entorno de trabajo no tiene Gradle ni Android SDK instalados, por lo que no se pudo producir aquí un APK instalable. El ZIP contiene el código fuente, no un APK.
