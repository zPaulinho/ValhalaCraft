# ValhalaCraft / ValhalaCraft

> **English** | **Español**

---

## English

### What is ValhalaCraft?

ValhalaCraft is a comprehensive **custom crafting system** for Paper Minecraft servers. It allows server owners and players to create, edit, manage, and delete custom crafting recipes directly from an in-game graphical user interface (GUI) or by manually editing YAML configuration files located in the `crafts/` folder.

Instead of being limited to vanilla Minecraft recipes, ValhalaCraft gives you full control over what players can craft, how much it costs, what requirements must be met, and what rewards they receive.

### Main Features

| Feature | Description |
|---|---|
| **GUI in-game** | Create and edit recipes with commands like `/vc gui` and `/vc crear` without leaving the server. |
| **YAML files** | All recipes are saved in `crafts/*.yml` for easy editing outside the game. |
| **Multiple recipe types** | Shaped, shapeless, furnace, smoker, blast furnace, campfire, stonecutter, smithing, smithing trim, grindstone, brewing, and crafter (1.21+). |
| **Customizable requirements** | Money, player level, items, permissions, or missions can be required to use a recipe. |
| **Optional cost** | `charge` mode to charge money when completing a craft (requires Vault). |
| **Limits and stock** | Daily limits per player and global server stock. |
| **World restrictions** | Allow or block crafts in specific worlds. |
| **Mission system** | Automatic missions with progress tracking, HUD, and rewards. |
| **Statistics** | Counter of how many times each recipe has been used and player ranking. |
| **Undo system** | System to revert crafts within a configurable time. |
| **Sounds and particles** | Visual and sound effects when completing a craft. |
| **Multi-language** | English and Spanish via `config.yml` (`lang: en` or `lang: es`). |
| **Multi-version** | Builds for Paper 1.20.6, 1.21.1, 1.21.4, 1.21.10, 1.21.11, 26.2, 26.3, and 26.4. |

### Supported Languages

ValhalaCraft includes two language files inside `plugins/ValhalaCraft/messages/`:

- `messages_en.yml` — English messages
- `messages_es.yml` — Spanish messages

To change the language, edit `config.yml`:

```yaml
lang: en   # or "es"
```

Then place the corresponding file in your server's `plugins/ValhalaCraft/messages/` folder:
- `messages/messages_en.yml` for English
- `messages/messages_es.yml` for Spanish

The plugin will copy the default files from the jar on first start if they are missing.

### Commands

| Command | Alias | Description |
|---|---|---|
| `/valhallacraft` | `/vc`, `/craft` | Shows the main command menu |
| `/vc gui <name>` | — | Opens the GUI for a specific craft |
| `/vc crear` / `/vc create` | — | Creates a new custom craft |
| `/vc ver` / `/vc view` | — | View craft details |
| `/vc menu` | — | Opens the crafts menu |
| `/vc recargar` / `/vc reload` | — | Reloads configuration and crafts without restarting |

### Requirements

- **Server Software:** PaperMC
- **Supported Versions:** Paper 1.20.6, 1.21.1, 1.21.4, 1.21.10, 1.21.11, 26.2, 26.3, 26.4
- **Java:** Java 21 (for 1.20.x and 1.21.x) or Java 25 (for 26.x)
- **Optional:** Vault + economy plugin (for money features), PlaceholderAPI (for placeholders), ItemsAdder/CraftEngine/Oraxen/Nexo (for custom items)

### Downloads

**Version 26.2** is installed directly in the Survival server (`plugins/ValhalaCraft-1.2.0.jar`).

All other versions (**1.20.6, 1.21.1, 1.21.4, 1.21.10, 1.21.11, 26.3, 26.4**) are available as **GitHub Releases** at:
https://github.com/zPaulinho/ValhalaCraft/releases

Each release includes the `.jar` file for that specific Paper version. Download the one that matches your server's Paper version.

### Author

**zPaulinho**

ValhalaCraft is designed to be lightweight, easy to configure, and compatible with most Paper-based server setups. Ideal for survival servers, economy networks, and communities that want full control over their crafting experience.

---

## Español

### ¿Qué es ValhalaCraft?

ValhalaCraft es un **sistema de crafteos personalizados** completo para servidores Paper de Minecraft. Permite a los dueños de servidores y jugadores crear, editar, gestionar y eliminar recetas de crafteo personalizadas directamente desde una interfaz gráfica en el juego (GUI) o editando manualmente archivos de configuración YAML ubicados en la carpeta `crafts/`.

En lugar de limitarse a las recetas de vanilla Minecraft, ValhalaCraft te da control total sobre lo que los jugadores pueden craftear, cuánto cuesta, qué requisitos deben cumplir y qué recompensas reciben.

### Características principales

| Característica | Descripción |
|---|---|
| **GUI en el juego** | Crea y edita recetas con comandos como `/vc gui` y `/vc crear` sin salir del servidor. |
| **Archivos YAML** | Todas las recetas se guardan en `crafts/*.yml` para editarlas fácilmente fuera del juego. |
| **Varios tipos de receta** | Shaped, shapeless, furnace, smoker, blast furnace, campfire, stonecutter, smithing, smithing trim, grindstone, brewing y crafter (1.21+). |
| **Requisitos personalizables** | Dinero, nivel, ítems, permisos o misiones pueden exigirse para usar una receta. |
| **Coste opcional** | Modo `charge` para cobrar dinero al completar un craft (requiere Vault). |
| **Límites y stock** | Límites diarios por jugador y stock global del servidor. |
| **Restricciones por mundo** | Permite o bloquea crafts en mundos específicos. |
| **Sistema de misiones** | Misiones automáticas con seguimiento de progreso, HUD y recompensas. |
| **Estadísticas** | Contador de cuántas veces se ha usado cada receta y ranking de jugadores. |
| **Deshacer (undo)** | Sistema para revertir crafts dentro de un tiempo configurable. |
| **Sonidos y partículas** | Efectos visuales y de sonido al completar un craft. |
| **Multidioma** | Inglés y español vía `config.yml` (`lang: en` o `lang: es`). |
| **Multi-versión** | Builds para Paper 1.20.6, 1.21.1, 1.21.4, 1.21.10, 1.21.11, 26.2, 26.3 y 26.4. |

### Idiomas soportados

ValhalaCraft incluye dos archivos de idioma dentro de `plugins/ValhalaCraft/messages/`:

- `messages_en.yml` — mensajes en inglés
- `messages_es.yml` — mensajes en español

Para cambiar el idioma, edita `config.yml`:

```yaml
lang: es   # o "en"
```

Luego coloca el archivo correspondiente en la carpeta `plugins/ValhalaCraft/messages/` de tu servidor:
- `messages/messages_en.yml` para inglés
- `messages/messages_es.yml` para español

El plugin copiará los archivos predeterminados desde el jar al iniciar por primera vez si no existen.

### Comandos

| Comando | Alias | Descripción |
|---|---|---|
| `/valhallacraft` | `/vc`, `/craft` | Muestra el menú principal de comandos |
| `/vc gui <nombre>` | — | Abre la GUI de un craft específico |
| `/vc crear` / `/vc create` | — | Crea un nuevo craft personalizado |
| `/vc ver` / `/vc view` | — | Ver detalles de un craft |
| `/vc menu` | — | Abre el menú de crafts |
| `/vc recargar` / `/vc reload` | — | Recarga configuración y crafts sin reiniciar |

### Requisitos

- **Software del servidor:** PaperMC
- **Versiones soportadas:** Paper 1.20.6, 1.21.1, 1.21.4, 1.21.10, 1.21.11, 26.2, 26.3, 26.4
- **Java:** Java 21 (para 1.20.x y 1.21.x) o Java 25 (para 26.x)
- **Opcional:** Vault + plugin de economía (para funciones de dinero), PlaceholderAPI (para placeholders), ItemsAdder/CraftEngine/Oraxen/Nexo (para ítems personalizados)

### Descargas

La versión **26.2** está instalada directamente en el servidor Survival (`plugins/ValhalaCraft-1.2.0.jar`).

Todas las demás versiones (**1.20.6, 1.21.1, 1.21.4, 1.21.10, 1.21.11, 26.3, 26.4**) están disponibles como **Releases de GitHub** en:
https://github.com/zPaulinho/ValhalaCraft/releases

Cada release incluye el archivo `.jar` para esa versión específica de Paper. Descarga el que coincida con la versión de Paper de tu servidor.

### Autor

**zPaulinho**

ValhalaCraft está diseñado para ser ligero, fácil de configurar y compatible con la mayoría de configuraciones basadas en Paper. Ideal para servidores de supervivencia, redes económicas y comunidades que quieran controlar completamente su sistema de crafteo.

---
