# Gemi s3

[![Android CI](https://github.com/sergiofalconp24-hub/Gemi-s3/actions/workflows/ci.yml/badge.svg)](https://github.com/sergiofalconp24-hub/Gemi-s3/actions/workflows/ci.yml)
[![Release](https://img.shields.io/github/v/release/sergiofalconp24-hub/Gemi-s3?label=APK)](https://github.com/sergiofalconp24-hub/Gemi-s3/releases/latest)
[![License: MIT](https://img.shields.io/badge/license-MIT-blue.svg)](LICENSE)
![minSdk](https://img.shields.io/badge/minSdk-24-informational)
![Kotlin](https://img.shields.io/badge/Kotlin-2.4.21-7F52FF)

Asistente de desarrollo para Android que combina Gemini con un workspace de archivos aislado y
ejecución real de comandos en el dispositivo. Escribes lo que quieres construir, el modelo propone
archivos y comandos, y nada se ejecuta hasta que lo apruebas.

No es un chat con esteroides: es un entorno cerrado donde el modelo propone, tú apruebas y el
dispositivo ejecuta.

> **Descarga:** [última release](https://github.com/sergiofalconp24-hub/Gemi-s3/releases/latest)
> (APK firmado, Android 7.0 o superior). El APK de las releases automáticas se firma en modo
> debug hasta que configures tu keystore; sirve para instalar y probar, no para publicar en Play.

## Características

- **Chat con streaming multi-proveedor**: Gemini vía Firebase AI Logic, un endpoint gratuito que
  funciona sin cuenta ni API key, y OpenAI, DeepSeek, Grok, Perplexity, OpenRouter u Ollama con tu
  propia clave. Selector de modelo, nivel de razonamiento y modo búsqueda.
- **Workspace aislado por proyecto** con rutas confinadas al directorio de la app.
- **Acciones con aprobación obligatoria**: crear, editar, borrar archivos, exportar PDF y ejecutar
  comandos. Cada propuesta aparece como una tarjeta antes de tocar el disco.
- **Ejecución en el dispositivo** mediante tres puentes: Termux, Shizuku y Root, con sandbox
  interno como respaldo cuando ninguno está disponible.
- **Exportación a PDF** nativa y vista previa de apps web generadas.
- **Historial sincronizado** en Firestore por proyecto y sesión.
- **GitHub desde el chat**: leer archivos, explorar árboles, buscar código, ver y crear issues,
  comentar y escribir archivos con tu propio token, siempre con tarjeta de aprobación previa.
- **Modo pensar visible**: el panel de razonamiento muestra el resumen de pensamiento del modelo
  mientras genera la respuesta.
- **Markdown renderizado**: negritas, listas, código, tablas y enlaces en vez de asteriscos.
- **Voz, adjuntos de imagen, tema claro/oscuro y vidrio líquido**, con interfaz en español e inglés.

## Cómo funciona

```
UI (Compose) → ChatViewModel → GeminiAiRepository ─┐
                                                   ├→ ProposalParser → tarjetas de aprobación
                  FirestoreProjectRepository ──────┘
                                                   └→ WorkspaceManager / AndroidCommandRunner
```

El modelo nunca escribe en disco. Emite bloques estructurados:

```xml
<gemi_action>{"action":"CREATE","path":"index.html","content":"<!DOCTYPE html>..."}</gemi_action>
<gemi_action>{"action":"RUN_COMMAND","path":"main.py","command":"python3 main.py"}</gemi_action>
```

`ProposalParser` los extrae del texto, la UI los muestra como propuestas y solo el botón de
aprobar invoca `WorkspaceManager` o `AndroidCommandRunner`.

## Modo local sin Firebase

Si el APK se compila sin `google-services.json`, la app ya no se cierra: arranca en modo local, con
proyectos e historial guardados en el propio dispositivo y sin inicio de sesión.

Para activar la cuenta y el historial en la nube hay dos caminos:

1. **Sin recompilar**: Ajustes > Conectar Firebase, y elige tu `google-services.json`. Se valida
   contra el paquete instalado y se aplica en el siguiente arranque.
2. **En el build**: coloca el archivo en `app/google-services.json` o define el secreto
   `GOOGLE_SERVICES_JSON` en el repositorio antes de publicar.

## Requisitos

- JDK 21
- Android SDK 36 (compileSdk 36, minSdk 24, targetSdk 36)
- Un proyecto de Firebase con Authentication (Google), Firestore y App Check

## Compilación

```bash
git clone https://github.com/sergiofalconp24-hub/Gemi-s3.git
cd Gemi-s3
./gradlew assembleDebug
```

Antes de compilar necesitas tres cosas:

1. **`google-services.json`** en `app/`. Sin él, el build avisa pero compila; el inicio de sesión con
   Google no funcionará porque falta `default_web_client_id`.
2. **`debug.keystore`** en la raíz. El build de debug lo referencia desde `app/build.gradle.kts`.
   El workflow de CI lo genera automáticamente; en local puedes hacer lo mismo:

   ```bash
   keytool -genkeypair -v -keystore debug.keystore -alias androiddebugkey \
     -keyalg RSA -keysize 2048 -validity 10000 \
     -storepass android -keypass android -dname "CN=Android Debug,O=Android,C=US"
   ```

3. **`.env`** si necesitas el token de depuración de App Check
   (`FIREBASE_APPCHECK_DEBUG_TOKEN`). El archivo está en `.gitignore`; la plantilla es
   `.env.example`.

No hay API keys de Gemini en el cliente: las peticiones pasan por Firebase AI Logic y App Check.

## Puentes de ejecución

| Puente | Requisitos | Notas |
|---|---|---|
| `INTERNAL_SANDBOX` | Ninguno | Solo lectura de configuración y listado; sin shell real. |
| `TERMUX` | Termux instalado, permiso `RUN_COMMAND` y `allow-external-apps=true` | Se lanza vía `com.termux.RUN_COMMAND` con intent de resultado. |
| `SHIZUKU` | Shizuku activo con permiso concedido | Arranca el proceso mediante el binder de Shizuku. |
| `ROOT` | `su` disponible y autorizado | Ejecuta `su -c <comando>`. |

El puente `AUTO` elige el primero disponible en ese orden. El drawer muestra un diagnóstico con
qué falta en cada caso y permite ejecutar un script de aprovisionamiento
(`gemi_env_setup.sh`) que instala toolchains en Termux y prepara cachés de compilación
(`CARGO_TARGET_DIR`, `GOCACHE`, `npm_config_cache`, `ccache`).

## Seguridad

- **Aprobación explícita**: ninguna escritura, borrado, exportación o comando ocurre sin que el
  usuario pulse aprobar.
- **Confiamiento de rutas**: `WorkspaceManager` resuelve rutas canónicas y rechaza cualquier
  intento de salir del directorio del proyecto.
- **Reglas de Firestore** con denegación por defecto, validación de esquema, listas blancas de
  campos y `affectedKeys()` en cada actualización. Los tests de reglas viven en
  `firestore.test.js`.
- **Sin credenciales en el cliente**: App Check con reCAPTCHA y sin claves de API embebidas.
- **Claves de proveedor cifradas**: las API keys que pegas en Ajustes se guardan con AES-256-GCM
  usando una clave del Android Keystore, nunca en texto plano.
- **Informes de fallo redactados**: antes de escribir el diagnóstico se eliminan tokens y claves
  (`sk-`, `pplx-`, `ghp_`, `AIza`, `Bearer ...`) para que puedas pegarlo en un issue sin riesgo.

El límite de confianza está claro y conviene respetarlo: el texto que produce el modelo se
ejecuta tal cual tras la aprobación. Si copias archivos de terceros al workspace, revisa las
tarjetas de comando antes de aceptarlas.

## Estructura del proyecto

```
app/src/main/java/com/example/
├── ai/          GeminiAiRepository, ProposalParser, AppCheckInit
├── auth/        Google Sign-In con Credential Manager
├── bridge/      AndroidCommandRunner, servicios de Termux y foreground
├── contracts/   Interfaces de ejecución y diagnóstico
├── data/        Firestore, preferencias, manejo de errores
├── i18n/        Cadenas en inglés y español
├── model/       Modelos de dominio
├── permissions/ Inspección de permisos y puentes
├── ui/          Pantallas Compose, drawer, componentes
├── viewmodel/   ChatViewModel
├── voice/       Entrada por voz
└── workspace/   Gestión de archivos y exportación a PDF
```

## Tests

```bash
./gradlew testDebugUnitTest     # unitarios + Robolectric
./gradlew assembleDebug         # compilación del APK
```

Los tests de reglas de Firestore necesitan el emulador:

```bash
firebase emulators:exec --only firestore "node --test firestore.test.js"
```

## Estado y limitaciones conocidas

- El estado de aprobación de las propuestas vive en memoria: al reiniciar la app, las propuestas
  se reconstruyen desde el texto del mensaje y vuelven a aparecer pendientes.
- Los identificadores de modelo están definidos en varios sitios (`GeminiAiRepository`,
  `AppPreferences`, `GemiDrawerContent`); si Google renombra un modelo hay que actualizarlos a mano.
- El namespace sigue siendo `com.example`: hay que renombrarlo antes de publicar en Play Store.
- Los tests cubren el parser de propuestas y la internacionalización; el escapado de shell y el
  confinamiento de rutas todavía no tienen cobertura.

## Capturas

La imagen de presentación está en `docs/media/social-preview.png`. Las capturas de la app se
añadirán en `docs/media/` en cuanto haya una build publicada con historia de usuario estable.

## Contribuir

Los pull requests son bienvenidos. Antes de abrir uno:

1. Ejecuta `./gradlew testDebugUnitTest assembleDebug` y deja el build en verde.
2. Mantén la separación por paquetes y las interfaces de `contracts/`.
3. Añade tests cuando toques el parser, el workspace o el ejecutor de comandos.
4. Usa mensajes de commit en formato `tipo(alcance): descripción`.

Si vas a difundir el proyecto, `docs/LAUNCH.md` tiene el checklist y los textos de lanzamiento.

## Licencia

MIT. Consulta [LICENSE](LICENSE).
