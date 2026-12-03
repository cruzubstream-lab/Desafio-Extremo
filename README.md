# HyroMenus — NeoForge 1.21.1

Menú con la tecla **G** (cada jugador puede cambiarla por la que quiera: en el menú, clic en "Tecla del menú" arriba a la derecha y pulsar la nueva tecla, o en Opciones → Controles → HyroMenus), con el mismo marco que la tienda (cristales morados, luces cian):

- **Misiones**: craftear, minar, matar o conseguir un item. Al completarla, el jugador la reclama y recibe la recompensa.
- **Cambios**: 70 cambios de dificultad automáticos (máximo 10 por día real) que se van sumando.
- **Recetas**: crafteos especiales con un clic.

El mod va en el **servidor y en el cliente** (la tecla G y el menú son del cliente). Funciona en Youer 1.21.1.

## Compilar (sacar el .jar)

**Opción A: GitHub (sin instalar nada)**
1. Sube esta carpeta a un repositorio con GitHub Desktop (Publish / Push).
2. En GitHub, abre **Actions → Compilar mod**. Se compila solo en cada push.
3. Cuando termine (unos 5 min), descarga el artefacto `hyromenus-neoforge-1.21.1`. Dentro va el `.jar`.

**Opción B: en tu Mac**
Instala Java 21 (Temurin) y en la carpeta ejecuta `./gradlew build`. El jar sale en `build/libs/`.

Pon el `.jar` en la carpeta `mods/` del servidor y del launcher.

## Misiones (solo OP)

Pulsa G → Misiones → **"+ Crear nueva misión (OP)"** (arriba a la derecha).

Ejemplo, "hazte una pechera de diamante y gana 5 de hierro":
1. Pon la pechera de diamante en tu mano, elige **Craftear** y pulsa **Usar item de la mano**.
2. Pon 5 lingotes de hierro en tu mano y pulsa **+ Recompensa de la mano**. Puedes poner varias recompensas.
3. Pulsa **Guardar**.

Cuando el jugador craftee la pechera, recibirá un aviso en el chat y podrá reclamar la recompensa en el menú.

- **Minar**: con un bloque en la mano (ej. mena de diamante) cuenta los bloques rotos. Con un item que no es bloque (ej. diamante) cuenta lo que suelta.
- **Matar**: usa un huevo de spawn en la mano, o escribe el id (`minecraft:zombie`).
- **Conseguir**: el jugador tiene que tener los items; se le quitan al reclamar.
- Como OP, **clic derecho** sobre una misión para editarla o borrarla. Los jugadores normales no pueden editar nada.

También se puede editar `config/hyromenus.json` y aplicar los cambios con `/hyromenus reload`.

## Cambios de dificultad

Se guardan en `config/hyromenus-cambios.json`. Ahí puedes cambiar los nombres, efectos, tiempos (`min_minutos` / `max_minutos`, por defecto de 20 a 50) y el límite diario (`max_por_dia`: 10).

| Comando (OP) | Qué hace |
|---|---|
| `/cambios auto on` / `off` | Activa o desactiva los cambios automáticos (empieza **apagado**) |
| `/cambios estado` | Activos, cuántos hoy y cuándo sale el próximo |
| `/cambios siguiente` | Saca el siguiente cambio ya |
| `/cambios activar <n>` / `quitar <n>` | Activa o quita un cambio concreto a mano (también con clic derecho en el menú). Al activarlo a mano también sale el aviso en el chat y en pantalla |
| `/cambios reset` | Quita todos los cambios |
| `/hyromenus reload` | Recarga las dos configuraciones |
| `/hyromenus reset <jugador>` | Reinicia las misiones de un jugador |

Cada vez que sale un cambio aparece un aviso en el chat, un título en pantalla y un sonido. Los jugadores solo ven los cambios que ya están activos y cuántos hay activos (no ven el total). Los OP lo ven todo.

Si tu servidor ya tenía un `hyromenus-cambios.json` de una versión anterior, el mod lo cambia solo por los cambios nuevos (más difíciles) y guarda el viejo como `hyromenus-cambios.viejo.json`.
