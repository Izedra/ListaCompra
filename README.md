# Listacompra

App Android de lista de la compra, escrita en Kotlin con Jetpack Compose. Los datos se guardan solo en el dispositivo (Room / SQLite); no hay cuentas ni conexión a internet.

## Funciones

- Añadir artículos con nombre y cantidad (botón **+**).
- Marcar y desmarcar como comprado (casilla). Los comprados bajan a su propia sección, tachados.
- Editar un artículo tocándolo.
- Borrar un artículo (papelera), con opción de **Deshacer**.
- Borrar de una vez todos los comprados (icono de la barra superior).

## Estructura

```
app/src/main/java/com/izedra/listacompra/
├── data/        Entidad, DAO, base de datos Room y repositorio
├── ui/          ViewModel y pantalla en Compose
├── ui/theme/    Tema Material 3 (colores dinámicos en Android 12+)
├── ListacompraApp.kt   Crea la base de datos y el repositorio
└── MainActivity.kt
```

## Requisitos y compilación

- Android Studio reciente (JDK 17), SDK de Android 36.
- `minSdk` 26 (Android 8.0).

Abre la carpeta en Android Studio y ejecuta la configuración `app`, o desde terminal:

```bash
./gradlew assembleDebug        # APK en app/build/outputs/apk/debug/
./gradlew testDebugUnitTest    # tests del ViewModel
```

Cada PR se compila en GitHub Actions, que deja el APK de depuración como artefacto descargable.
