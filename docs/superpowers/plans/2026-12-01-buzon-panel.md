# Plan y registro por el buzón del Panel (sin pasar archivos a mano)

Rama: `feature/buzon-panel`, sale de `feature/celular-al-panel`.

## Para qué

Hoy el plan viaja de la PC al celular y el registro del celular a la PC como archivos que Franco pasa a mano (WhatsApp, Drive, cable). Lo que más le molesta es pasar el registro. El Panel ya tiene un **buzón de archivos** (`PUT/GET /api/archivos/{nombre}`, nombre `[a-z0-9-]{1,64}`, hasta 2 MB, guarda la última copia), y la PC ya tiene `ConexionPanel.subirArchivo/bajarArchivo` en sync-core. El celular ya habla con el Panel desde esta rama. Este plan usa ese buzón para las dos direcciones.

## Lo que decidió Franco

- Usar el Panel como buzón: ni receptor en la PC ni `adb`.
- Sumar también el plan, no solo el registro.
- En la PC el registro se trae con un **botón** (**Traer del Panel**), no de forma automática.
- **Plan al celular** con el Panel configurado: **solo sube al Panel**, sin el diálogo de guardar archivo.
- Lo que viaja entre el celular, el Panel y la PC es el `.json`. El PDF queda como registro en la PC y se sigue exportando aparte con **Exportar PDF**: no cambia.

## Lo que decidí yo (revisalo)

- **Nombres en el buzón:** `peseitor-plan` (un solo plan, el último que subió la PC) y `peseitor-registro-<idMesociclo>`.
- **Solo el perfil del Panel** (el de menor id) usa el buzón, igual que el envío de sesiones. Con otro perfil, o sin conexión activa, **Plan al celular** guarda el archivo como hoy y **Traer del Panel** avisa por qué no anda.
- Si la subida del plan falla (Panel caído), se avisa y se ofrece guardar el archivo como antes.
- El celular sube el registro cuando manda las sesiones (al guardar una sesión, al volver a la app y al exportar), **solo si el plan trae datos del Panel** (`tieneDatosDelPanel()`) y **solo si cambió** desde la última subida exitosa: la huella SHA-256 del JSON se guarda en el mismo mapa de huellas, con la clave `buzon:<nombre>`.
- `bajarArchivo` de sync-core no distingue "no existe" de "no hay red": el aviso de la PC dice las dos cosas.
- Los archivos siguen funcionando como hoy: **Importar registro**, **Cargar archivo** y **Exportar** no cambian.
- No se toca el Panel ni sync-core.

## Fuera de alcance

Varios planes en el buzón, traer el plan automáticamente, traer el registro automáticamente, otros perfiles.

## Flujo

```mermaid
sequenceDiagram
    participant PC
    participant Panel as Panel (buzón)
    participant Cel as Celular
    PC->>Panel: PUT peseitor-plan (Plan al celular)
    Cel->>Panel: GET peseitor-plan (Planes → Traer del Panel)
    Cel->>Panel: PUT peseitor-registro-<id> (al guardar una sesión, si cambió)
    PC->>Panel: GET peseitor-registro-<id> (Mesociclo → Traer del Panel)
```

## Tareas

### T1 — Nombres compartidos (`com.rutina.registro.Buzon`)
Clase compartida con Android (entra sola por el `include "com/rutina/registro/**"` de `android/app/build.gradle`):
```java
public final class Buzon {
    public static final String PLAN = "peseitor-plan";
    public static String registro(long mesocicloId) { return "peseitor-registro-" + mesocicloId; }
}
```
Sin test propio: es una constante y una concatenación. El test de T2 cubre que el nombre cumple el patrón del servidor.

### T2 — PC: lógica del buzón (`com.rutina.panel.BuzonPanel`)
Mismo patrón que `EnvioRegistro`: un método público con `ConexionPanel` y una sobrecarga de paquete con funciones, para testear sin red.
- `boolean subirPlan(ConexionPanel c, PlanCelular plan)` → `c.subirArchivo(Buzon.PLAN, JsonRegistro.planAJson(plan))`.
- `Optional<RegistroCelular> traerRegistro(ConexionPanel c, long mesocicloId)` → `bajarArchivo(Buzon.registro(id))` y `JsonRegistro.registroDeJson`. Si el JSON es inválido, `registroDeJson` lanza `IllegalArgumentException` y la UI la muestra con `Contexto.error`.

Tests (`BuzonPanelTest`): sube el plan con el nombre y el JSON correctos; trae y parsea el registro del id pedido; vacío si no hay nada; un JSON inválido lanza; los nombres cumplen `^[a-z0-9-]{1,64}$`.

### T3 — PC: interfaz (`PanelMesociclo`)
- Separar `importarRegistro()` en "elegir archivo y leer" y `importar(RegistroCelular r)`, que hace el resto tal cual (control de mesociclo, pregunta antes de perder sesiones, guardar, `recalcular`, `enviarAlPanel`).
- Botón **Traer del Panel** al lado de **Importar registro**, con tooltip. Si no es el perfil del Panel o la conexión no está activa, avisa: "Traer del Panel funciona con el primer perfil y la conexión activa (menú Panel)". La descarga corre en un `SwingWorker` (hasta 10 s) y el resultado llama a `importar(r)` en el hilo de Swing. Si no hay nada: "No hay registro de este mesociclo en el Panel, o no se pudo conectar."
- `planAlCelular()`: con el perfil del Panel y la conexión activa, sube en un `SwingWorker`. Si sale bien: "Plan subido al Panel. En el celular: Planes → Traer del Panel." Si falla: "No se pudo subir al Panel. ¿Guardarlo como archivo?" y, con un sí, el camino del archivo de hoy. En cualquier otro caso, el archivo como hoy.

### T4 — Android: red (`DestinoPanel`, `PublicadorPanel`)
- `DestinoPanel` suma `boolean subirArchivo(String nombre, String contenido)` y `String bajarArchivo(String nombre)` (null si no existe o falla; nunca lanzan).
- `PublicadorPanel`: `PUT /api/archivos/<nombre>` con el texto como cuerpo, y `GET` que lee la respuesta y saca el campo `contenido`. `pedir` pasa a devolver el código y el cuerpo, y el token sigue sin registrarse. El parseo va en un `static String contenidoDe(String json)` testeable.
- El destino falso de `SincronizacionPanelTest` implementa los dos métodos nuevos.

### T5 — Android: subir el registro (`SincronizacionPanel.subirRegistro`)
`boolean subirRegistro(PlanCelular plan, RegistroCelular registro)`: no hace nada si el plan es viejo o el registro no tiene sesiones; arma `JsonRegistro.registroAJson(registro)`, calcula el SHA-256 y, si coincide con `huellas.get("buzon:" + nombre)`, no sube; si sube bien, guarda la huella. `SyncPanel` lo llama después de `publicarSesiones`.

Tests: sube con el nombre del mesociclo; no resube si no cambió; resube si cambió; no guarda la huella si falla (y reintenta la próxima vez); un plan viejo no sube; `contenidoDe` saca el texto y devuelve null ante una respuesta sin `contenido`.

### T6 — Android: traer el plan (`PlanesFragment`)
Botón **Traer del Panel** debajo de **Cargar archivo** (mismo estilo, en `fragment_planes.xml`). Sin URL o token: aviso "Configurá la conexión con el Panel en Exportar". Si no, un hilo de fondo llama a `bajarArchivo(Buzon.PLAN)` y, en el hilo de la UI, `((MainActivity) requireActivity()).cargarTexto(texto)`: el camino de siempre, que conserva lo anotado y pregunta antes de pisar sesiones. Si vuelve null: "No hay plan en el Panel, o no se pudo conectar." Se comprueba que el fragmento siga agregado antes de tocar la UI.

### T7 — Documentación y verificación
- README: en "Registro desde el celular" y en "Panel", el camino por el buzón (los archivos quedan como alternativa).
- `mvn test` y `cd android && ./gradlew test assembleDebug` en verde.
- Un commit por tarea (T1+T2 juntas), sin firma.

## Cómo probarlo a mano (después de implementar)

1. Panel de demostración: `cd ../PANEL && scripts/demo.sh` (puerto 8099, token `demo`). Para el celular, usá la IP de la PC en lugar de `localhost`.
2. PC: menú Panel → conexión `http://localhost:8099` y token `demo`. Mesociclo → **Plan al celular** → aviso "Plan subido al Panel".
3. Celular: Exportar → conexión con la IP de la PC. Planes → **Traer del Panel** → aparece el plan activo. Anotá una sesión con duración.
4. PC: Mesociclo → **Traer del Panel** → la pestaña Registro muestra la sesión. Repetir con otra sesión anotada; si una sesión del registro guardado falta en el que se trae, tiene que preguntar antes.
5. Con el Panel apagado: los dos botones avisan sin colgar la ventana, y **Plan al celular** ofrece guardar el archivo.
