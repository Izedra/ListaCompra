# Listacompra

App Android de lista de la compra, escrita en Kotlin con Jetpack Compose. Los datos se guardan en el dispositivo (Room / SQLite) y, si se comparte la lista, se sincronizan entre dispositivos a través de Supabase. No hay cuentas de usuario.

## Funciones

- Varias listas, una por pestaña: se cambia tocando la pestaña o deslizando. La pestaña **+** crea una lista nueva (hasta 7 propias) o une una ajena con su código. Mantener pulsada una pestaña permite renombrarla y borrarla (o salir, si es ajena).
- Añadir artículos con nombre y cantidad (botón **+**).
- Marcar y desmarcar como comprado (casilla). Los comprados bajan a su propia sección, tachados.
- Editar un artículo tocándolo.
- Borrar un artículo (papelera), con opción de **Deshacer**.
- Borrar de una vez todos los comprados (botón junto a la cabecera «Comprado»).
- En una lista compartida, deslizar hacia abajo sincroniza.
- Compartir la lista abierta (icono de la barra superior): crea un código y envíalo. Las demás listas siguen siendo privadas. Quien lo introduzca verá y editará la misma lista, sincronizada cada pocos segundos mientras la app está abierta. Sin conexión se sigue usando y se sube al volver.

## Estructura

```
app/src/main/java/com/izedra/listacompra/
├── data/        Entidad, DAO, base de datos Room, repositorio y fusión de cambios
├── sync/        Cliente REST de Supabase y gestor de sincronización
├── ui/          ViewModel y pantalla en Compose
├── ui/theme/    Tema Material 3 (colores dinámicos en Android 12+)
├── ListacompraApp.kt   Crea la base de datos y el repositorio
└── MainActivity.kt
```

## Configurar la sincronización

1. Crea un proyecto gratuito en [Supabase](https://supabase.com).
2. En el editor SQL, ejecuta [`supabase/schema.sql`](supabase/schema.sql).
3. En *Project Settings → API* copia la URL y la clave publicable (o la `anon`) y añádelas a `local.properties`:

   ```properties
   supabase.url=https://xxxx.supabase.co
   supabase.key=sb_publishable_xxxx
   ```

   También se leen de las variables de entorno `SUPABASE_URL` y `SUPABASE_KEY`. Sin ellas la app funciona igual, pero sin el botón de compartir.

Cada lista se identifica por un código aleatorio de 10 caracteres que la app envía en una cabecera; las políticas RLS solo dan acceso a las filas de ese código. Si hay dos cambios del mismo artículo, gana el más reciente.

En el plan gratuito, Supabase pausa el proyecto tras una semana sin actividad; se reactiva desde su panel sin perder datos.

## Requisitos y compilación

- Android Studio reciente (JDK 17), SDK de Android 36.
- `minSdk` 26 (Android 8.0).

Abre la carpeta en Android Studio y ejecuta la configuración `app`, o desde terminal:

```bash
./gradlew assembleDebug        # APK en app/build/outputs/apk/debug/
./gradlew testDebugUnitTest    # tests del ViewModel
```

Cada PR se compila en GitHub Actions, que deja el APK de depuración como artefacto descargable.
