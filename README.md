# Mis Préstamos (versión nativa Android)

Segunda versión de la app, hecha como app Android nativa (Kotlin + Jetpack Compose + Material 3).
Vive aparte de `../mis-prestamos` (la versión web/PWA) y no comparte código con ella.
Se puede tener las dos instaladas a la vez: esta usa el paquete `pe.reizo.prestamos`.

## Generar el APK

```bash
./gradlew assembleRelease
```

Sale en `app/build/outputs/apk/release/app-release.apk` (unos 2 MB), firmado con la llave de
`../firma-android` si esa carpeta existe. Si no existe, se firma con la llave de pruebas.

Otros comandos:

```bash
./gradlew testDebugUnitTest   # pruebas de las reglas de negocio (core)
./gradlew assembleDebug       # versión de pruebas, con el botón "Cargar datos de ejemplo" en Ajustes
```

Requisitos: JDK 17 o superior y el SDK de Android (plataforma 36). La ruta del SDK va en `local.properties`.

## Modo desarrollo (apagado desde la 1.0.8)

Desde la 1.0.8 `MODO_DESARROLLO` está en `false`: la app guarda en el celular y empieza vacía.
Si se vuelve a poner en `true` en `app/build.gradle.kts`:

- La app **no guarda nada**: la base vive en memoria, arranca con 12 clientes de ejemplo y se reinicia al cerrar la app.
- No se conecta a la nube aunque exista `nube.properties`.
- Ajustes muestra el aviso "Modo de prueba" y el botón "Volver a los datos de ejemplo".

Para pasar a producción: poner `MODO_DESARROLLO` en `false`, configurar la nube (más abajo) y generar el APK.
La base definitiva empieza vacía.

## Instalar en el celular

1. Pasar `app-release.apk` al celular (WhatsApp, Drive o cable).
2. Abrirlo y aceptar "Instalar apps de esta fuente" si lo pide.
3. La primera vez, activar en el celular el permiso "Instalar apps desconocidas" para Mis Préstamos
   (Android lo pide solo al tocar Actualizar por primera vez). Así las siguientes actualizaciones son un toque.

## Publicar una actualización

Desde la 1.0.9 las versiones nuevas van a la carpeta privada `actualizaciones` del Storage de Supabase,
no a GitHub (el APK lleva la cuenta de la nube y no debe quedar público). La app entra con su cuenta,
mira el archivo `MisPrestamos-X.Y.Z.apk` con la versión más alta y, si es más nueva que la instalada,
muestra "Hay una versión nueva" con el botón Actualizar.

1. Subir `versionCode` (de uno en uno) y `versionName` en `app/build.gradle.kts`.
2. Generar el APK: `./gradlew assembleRelease`
3. En Supabase > Storage > actualizaciones, subir el APK con el nombre `MisPrestamos-X.Y.Z.apk`.

Notas:
- Android solo instala la actualización si el APK está firmado con la misma llave de `../firma-android`. Guardar copia de esa carpeta.
- Play Protect puede mostrar "Analizar app" al instalar un APK que no viene de Play Store; es un toque más.
- Los datos se conservan al actualizar.
- La 1.0.8 y anteriores buscan en GitHub: a la 1.0.9 hay que pasar instalando el APK a mano.

## Qué cambia respecto a la especificación

La especificación se tomó como guía. Lo que se decidió distinto y por qué:

| Tema | Especificación | Aquí |
|---|---|---|
| Tecnología | PWA con React | App nativa: Kotlin, Compose, Material 3, Room (SQLite) |
| Bloqueo | PIN propio de 4 dígitos | El bloqueo del celular (huella, rostro, patrón o clave). No hay PIN que olvidar ni pantalla de "Olvidé mi PIN". Se puede apagar en Ajustes. |
| Navegación | Barra inferior siempre visible | Barra inferior en las tres pestañas; las pantallas internas la ocultan y usan flecha de volver y el gesto atrás de Android |
| Nuevo préstamo | Botón a lo ancho sobre la barra | Botón flotante "Nuevo préstamo" |
| Avisos | Arriba, 2.6 s | Abajo (snackbar de Android) |
| Periodos del resumen | Grilla de botones y dos campos de fecha | Botones segmentados y el calendario de rango de Android |
| Menú de un pago | Menú al tocar | Hoja inferior con "Corregir monto" y "Borrar pago" |
| Fuente | Atkinson Hyperlegible | Atkinson Hyperlegible, incluida en el APK |
| Tema | Claro | Se elige en Ajustes: Claro (de fábrica), Oscuro o Como el celular |
| Tamaño de letra | Fijo | Se elige en Ajustes: Normal, Grande o Muy grande, encima del tamaño del celular. Los botones crecen con la letra |
| "Sin pagar" | 15 días fijos | Se elige en Ajustes: 7, 15 o 30 días (de fábrica 15) |
| Montos | Número con decimales | Céntimos enteros en la base; se convierten a soles al exportar o sincronizar |
| Actualizaciones | Aviso "Hay una versión nueva" | Igual: la app revisa GitHub Releases, muestra el aviso y descarga el APK nuevo |
| Eliminar cliente | No existía | En el menú "Más" de la ficha, con confirmación y "Deshacer". Se recupera desde Ajustes > Clientes eliminados |
| Tarjeta de cobranza | No existía (la usuaria usaba una de papel) | "Ver tarjeta" en cada préstamo: calendario del mes, verde los días que pagó y rojo los que no, sin número fijo de días. El botón WhatsApp ofrece mandar el mensaje o la foto de la tarjeta |
| Respaldo | Solo guardar | Guardar y también **recuperar** un respaldo. El archivo tiene el mismo formato que el de la versión web, así que sirve para pasar los datos de una a otra. |
| Copia automática | No | Además, Android incluye los datos en la copia de seguridad de Google del celular |

Todo lo demás (reglas de cálculo, filtros, "sin pagar" a los 15 días, ganancia solo al terminar de pagar, textos) sigue la especificación.

## Nube (Supabase)

Proyecto `mis-prestamos` (sa-east-1). Las tablas son las de `../mis-prestamos/supabase/schema.sql` más la columna `nota`.

La app entra sola con **una cuenta incluida en el APK**: no hay pantalla de inicio de sesión. Así, en un celular
nuevo basta instalar la app y abrirla con internet para que baje todos los datos.

- `nube.properties` (no se sube a GitHub) lleva `SUPABASE_URL`, `SUPABASE_ANON_KEY`, `SUPABASE_CORREO` y `SUPABASE_CLAVE`.
- Quien tenga el APK puede sacar esa cuenta y ver los datos: entregar el APK solo a la usuaria y mantener el repositorio privado.
- Si se cambia la contraseña de esa cuenta, los APK ya instalados dejan de sincronizar y de recibir actualizaciones:
  hay que instalar a mano un APK con la contraseña nueva.

La sincronización sube los cambios pendientes y baja los de la nube al abrir, al volver el internet,
cada 2 minutos y después de cada cambio.

## Cambio en la nube desde la versión 1.0.1

Los préstamos ahora tienen una nota. Antes de activar la nube, ejecutar en el editor SQL de Supabase:

```sql
alter table public.prestamos add column if not exists nota text not null default '';
```

La tipografía es Atkinson Hyperlegible (Braille Institute, licencia SIL Open Font License), incluida en `app/src/main/res/font`.

## Estructura

```
app/src/main/java/pe/reizo/prestamos/
  core/   reglas de negocio puras (cálculos, filtros, periodos, validación, formato) + datos de ejemplo
  data/   Room (BaseDatos), Repo (todos los cambios), Json (respaldo y nube), Nube (Supabase)
  ui/     pantallas Compose: Listas, Ficha, NuevoPrestamo, Resumen, Ajustes, App (navegación), Tema
app/src/test/   pruebas de core
```

Las pantallas solo usan `core` y `Repo`. Para cambiar el esquema de la base: subir `version` en
`BaseDatos` y agregar una migración; nunca borrar la base.
