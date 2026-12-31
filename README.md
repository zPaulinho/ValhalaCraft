# ValhalaCraft

Sistema de crafteos personalizados para servidores Paper de Minecraft. Crea, edita y gestiona tus propias recetas de crafteo desde una interfaz gráfica en el juego o mediante archivos YAML.

---

## Índice

- [Descripción](#descripción)
- [Características principales](#características-principales)
- [Tipos de receta soportados](#tipos-de-receta-soportados)
- [Requisitos y costes por craft](#requisitos-y-costes-por-craft)
- [Sistema de misiones](#sistema-de-misiones)
- [Economía](#economía)
- [Estadísticas y HUD](#estadísticas-y-hud)
- [Compatibilidad con ítems personalizados](#compatibilidad-con-ítems-personalizados)
- [PlaceholderAPI](#placeholderapi)
- [Versiones soportadas](#versiones-soportadas)
- [Instalación](#instalación)
- [Comandos](#comandos)
- [Permisos](#permisos)
- [Configuración](#configuración)
- [Construir desde el código fuente](#construir-desde-el-código-fuente)
- [Autor](#autor)

---

## Descripción

**ValhalaCraft** es un plugin para Paper que añade un sistema completo de crafteos personalizados al servidor. Permite a los jugadores y al staff crear recetas propias sin necesidad de modificar el código del servidor, usando una GUI intuitiva dentro del juego o editando directamente los archivos `.yml` de la carpeta `crafts/`.

Cada receta puede tener sus propios requisitos, costes, límites y restricciones, lo que lo hace ideal para servidores de supervivencia, redes económicas, servidores con progresión personalizada o minijuegos.

---

## Características principales

| Característica | Descripción |
|---|---|
| **GUI en el juego** | Crea y edita recetas con comandos como `/vc gui` y `/vc crear` sin salir del servidor. |
| **Archivos YAML** | Todas las recetas se guardan en `crafts/*.yml` para editar fácilmente fuera del juego. |
| **Varios tipos de receta** | Soporta shaped, shapeless, furnace, smoker, blast furnace, campfire, stonecutter, smithing, smithing trim, grindstone, brewing y crafter. |
| **Requisitos personalizables** | Dinero, nivel, ítems, permisos o misiones pueden exigirse para usar una receta. |
| **Coste opcional** | Modo `charge` para cobrar dinero al completar un craft (requiere Vault). |
| **Límites y stock** | Límites diarios por jugador y stock global del servidor. |
| **Restricciones por mundo** | Permite o bloquea crafts en mundos específicos. |
| **Sistema de misiones** | Misiones automáticas con seguimiento de progreso, HUD y recompensas. |
| **Estadísticas** | Registro de cuántas veces se ha usado cada receta y ranking de jugadores. |
| **Deshacer (undo)** | Sistema para revertir crafts dentro de un tiempo configurable. |
| **Sonidos y partículas** | Efectos visuales y de sonido al completar un craft. |
| **Multi-versión** | Builds separados para Paper 1.20.6, 1.21.1, 1.21.4, 1.21.10, 1.21.11, 26.2, 26.3 y 26.4. |

---

## Tipos de receta soportados

- Shaped
- Shapeless
- Furnace
- Smoker
- Blast Furnace
- Campfire
- Stonecutter
- Smithing
- Smithing Trim
- Grindstone
- Brewing
- Crafter (bloque de crafteo automático, Minecraft 1.21+)

---

## Requisitos y costes por craft

Cada archivo de craft puede definir:

- **Dinero**: cantidad requerida y opcionalmente cobrada al completar.
- **Nivel**: nivel mínimo de experiencia del jugador.
- **Ítems**: ítems específicos que el jugador debe tener en el inventario.
- **Permisos**: permisos que el jugador debe poseer.
- **Misiones**: progreso requerido en una misión de ValhalaCraft.

---

## Sistema de misiones

- Más de 55 tipos de acción rastreables (minar, colocar, matar, pescar, criar, comerciar, craftear, etc.).
- Misiones de tiempo de juego (playtime).
- Barra de HUD configurable que muestra el progreso en pantalla.
- Recompensas y anuncios opcionales.
- Guardado automático de progreso.

---

## Economía

Integración con **Vault** y plugins de economía como EssentialsX.

- Opción global de economía activada/desactivada.
- Modo `charge` por craft para cobrar al jugador al completar.
- Los requisitos de dinero nunca se consumen, solo se comprueban (excepto en modo charge).

---

## Estadísticas y HUD

- Contador de usos por receta.
- Ranking de jugadores por crafts realizados.
- Datos persistentes.
- HUD de misiones configurable en posición, tamaño y frecuencia de actualización.

---

## Compatibilidad con ítems personalizados

ValhalaCraft funciona solo con ítems de vanilla Minecraft, pero soporta opcionalmente plugins de ítems personalizados mediante reflexión:

- **ItemsAdder**
- **CraftEngine**
- **Oraxen**
- **Nexo**

Si ninguno está instalado, el plugin funciona normalmente sin afectar al rendimiento.

---

## PlaceholderAPI

Si tienes PlaceholderAPI instalado, ValhalaCraft registra placeholders como:

```
%valhalacraft_crafts_creados%
%valhalacraft_mision_progreso%
%valhalacraft_estadisticas%
```

Úsalos en chats, tablas de puntuación, hologramas o menús de otros plugins.

---

## Versiones soportadas

Cada versión de Paper requiere su propio `.jar` compilado contra su API. **No mezcles jars de versiones diferentes en el mismo servidor.**

| Servidor Paper | Archivo JAR | Java Release |
|---|---|---|
| 1.20.6 | `ValhalaCraft-1.1.1-paper-1.20.6.jar` | 21 |
| 1.21.1 | `ValhalaCraft-1.1.1-paper-1.21.1.jar` | 21 |
| 1.21.4 | `ValhalaCraft-1.1.1-paper-1.21.4.jar` | 21 |
| 1.21.10 | `ValhalaCraft-1.1.1-paper-1.21.10.jar` | 21 |
| 1.21.11 | `ValhalaCraft-1.1.1-paper-1.21.11.jar` | 21 |
| 26.2 | `ValhalaCraft-1.1.1-paper-26.2.jar` | 25 |
| 26.3 | `ValhalaCraft-1.1.1-paper-26.3.jar` | 25 |
| 26.4 | `ValhalaCraft-1.1.1-paper-26.4.jar` | 25 |

Todos los jars están disponibles en la carpeta `ValhalaCraftJars/` del proyecto.

---

## Instalación

1. Descarga el `.jar` correspondiente a la versión de Paper de tu servidor desde la carpeta `ValhalaCraftJars/`.
2. Colócalo en la carpeta `plugins/` de tu servidor.
3. Reinicia el servidor (o usa `/reload` si tu versión de Paper lo soporta).
4. Se generará automáticamente la carpeta `plugins/ValhalaCraft/` con los archivos de configuración por defecto.
5. Edita `config.yml`, `crafts/`, `messages.yml`, etc., según tus necesidades y usa `/vc recargar` para aplicar cambios sin reiniciar.

---

## Comandos

| Comando | Alias | Descripción |
|---|---|---|
| `/valhallacraft` | `/vc`, `/craft` | Muestra el menú principal de comandos |
| `/vc gui <nombre>` | — | Abre la GUI de un craft específico |
| `/vc crear` | — | Crea un nuevo craft personalizado |
| `/vc ver` | — | Ver detalles de un craft |
| `/vc menu` | — | Abre el menú de crafts |
| `/vc recargar` | — | Recarga configuración y crafts sin reiniciar |

---

## Permisos

| Permiso | Por defecto | Descripción |
|---|---|---|
| `valhallacraft.admin` | op | Acceso total al plugin (incluye todos los hijos) |
| `valhallacraft.use` | op | Ver crafts, abrir menú y buscar |
| `valhallacraft.create` | op | Crear, editar, renombrar y duplicar crafts |
| `valhallacraft.delete` | op | Eliminar y deshacer crafts |
| `valhallacraft.give` | op | Entregar resultado de un craft |
| `valhallacraft.missions` | op | Gestionar misiones de crafts |

---

## Configuración

Los archivos principales se encuentran en `plugins/ValhalaCraft/`:

- `config.yml` — Configuración general (economía, requisitos, misiones, GUI, prefijo, etc.).
- `crafts/` — Carpeta con los archivos YAML de cada craft personalizado.
- `messages.yml` — Textos y mensajes del plugin.
- `enchants.yml` — Encantamientos personalizados.
- `effects.yml` — Sonidos y partículas.
- `missions.yml` — Definición de misiones.

Usa `/vc recargar` tras editar cualquier archivo para aplicar los cambios al vuelo.

---

## Construir desde el código fuente

El proyecto usa Gradle. Puedes compilar tu propio `.jar` para una versión específica de Paper:

```bash
# Para Paper 1.20.6 (Java 21)
./gradlew clean build -PpaperVersion=1.20.6-R0.1-SNAPSHOT -PapiVersion=1.20 -PjavaRelease=21

# Para Paper 26.2 (Java 25)
./gradlew clean build -PpaperVersion=26.2.build.58-alpha -PapiVersion=26 -PjavaRelease=25

# Para Paper 26.3 (Java 25)
./gradlew clean build -PpaperVersion=26.3.build.278-stable -PapiVersion=26 -PjavaRelease=25

# Para Paper 26.4 (Java 25)
./gradlew clean build -PpaperVersion=26.4-rc-1.build.21-alpha -PapiVersion=26 -PjavaRelease=25
```

El `.jar` resultante aparecerá en `build/libs/`.

---

## Autor

**zPaulinho**

ValhalaCraft está diseñado para ser ligero, fácil de configurar y compatible con la mayoría de configuraciones basadas en Paper. Ideal para servidores de supervivencia, redes económicas y comunidades que quieran controlar completamente su sistema de crafteo.

---
