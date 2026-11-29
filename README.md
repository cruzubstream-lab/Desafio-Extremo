# Desafío Extremo — HyroStudio

Evento de Minecraft con temática de leyenda japonesa apocalíptica.

| Carpeta | Qué es | Dónde va |
|---|---|---|
| `mod/` | Mod **NeoForge 1.21.1**: armas legendarias, materiales, yōkai y jefes con modelos propios, sonidos | Servidor Youer **y** launcher de los jugadores |
| `plugin/` | Plugin **Paper 1.21.1**: vidas, gulag, ruleta, horario, PvP automático, equipos, misiones, dificultad por día | Carpeta `plugins/` del servidor Youer |
| `herramientas/` | Scripts que generan los modelos 3D, texturas y sonidos | Solo desarrollo |

## Descargar los .jar
Cada vez que se sube un cambio, GitHub compila todo solo:
**Actions → "Compilar Desafío Extremo" → la ejecución más reciente → Artifacts → DesafioExtremo**.

## Compilar en tu Mac (opcional)
Necesitas Java 21: `./gradlew build` → los jar quedan en `mod/build/libs` y `plugin/build/libs`.
