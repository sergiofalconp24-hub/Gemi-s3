# Changelog

Todas las versiones notables de Gemi s3. El formato sigue
[Keep a Changelog](https://keepachangelog.com/es-ES/1.1.0/) y el versionado
[SemVer](https://semver.org/lang/es/).

## [5.0.2] - 2026-12-06

### Cambiado
- El panel lateral funciona como acordeón: cuenta, proyectos, historial, apariencia, proveedor de IA,
  modelo, entorno y GitHub se despliegan con una pulsación. Solo proyectos arranca abierto, así el
  panel deja de ser una lista larga y cada bloque aparece cuando hace falta.
- El icono de cada sección gira al abrirse y se mantiene el botón de crear proyecto y las etiquetas
  de estado en la cabecera.

## [5.0.1] - 2026-12-06

### Añadido
- **Conectar Firebase sin recompilar**: en modo local, Ajustes ofrece importar el
  `google-services.json` del proyecto. Se valida contra el paquete instalado, se guarda en el
  almacenamiento privado y se aplica al arrancar, antes de cualquier llamada al SDK.
- La página web descarga el APK directamente con `Gemi-s3-latest.apk`, sin pasar por la página de
  la release.

### Corregido
- El botón de descarga ya no lleva a una lista de archivos: el navegador recibe el APK con
  `Content-Disposition: attachment`.

## [5.0.0] - 2026-12-06

### Añadido
- Selector de proveedor de IA con ocho backends: Gemini (Firebase), un endpoint gratuito que
  funciona sin cuenta ni API key, OpenAI, DeepSeek, Grok (xAI), Perplexity con fuentes web,
  OpenRouter y un Ollama local.
- Cliente propio del dialecto OpenAI `chat/completions` con streaming SSE, lectura del razonamiento
  (`reasoning_content` / `reasoning`) y anexado de citas de Perplexity al final de la respuesta.
- Instrucción de sistema única (`GemiPrompts`) compartida por todos los proveedores, para que las
  reglas de seguridad, el formato `<gemi_action>` y el modo pensar sean idénticos en cualquiera.
- Las API keys se cifran con AES-256-GCM y una clave del Android Keystore: nunca se guardan en claro.

### Seguridad
- Los informes de fallo se redactan antes de escribirse: claves `sk-`, `pplx-`, `xai-`, `AIza`,
  tokens `ghp_`/`github_pat_`, cabeceras `Bearer` y pares `token=...` quedan como `[redacted]`.

### Cambiado
- Los ajustes de IA muestran el proveedor activo, su modelo y un botón para configurar clave,
  modelo y URL base sin salir del panel.

### Corregido
- **La app ya no se cierra al abrir.** Las versiones 4.0.1 y 4.1.0 se publicaron sin
  `google-services.json`, así que `Firebase.auth` lanzaba una excepción en el primer fotograma y
  la app moría antes de mostrar nada. Ahora la configuración de Firebase se comprueba antes de
  usarla y, si falta, la app entra en modo local: workspace, proyectos, historial y chat funcionan
  sin cuenta, guardando todo en el almacenamiento privado del dispositivo.
- El cierre de sesión y la lectura del usuario actual nunca lanzan si Firebase no está disponible.

## [4.0.1] - 2026-12-06

### Añadido
- El workflow publica dos APK por release: uno firmado en modo release y otro de debug.

### Corregido
- El build fallaba en cualquier clon sin `google-services.json` (ver 4.0).

## [4.1.0] - 2026-12-06

### Añadido
- Renderizador Markdown propio para las respuestas: negritas, cursivas, tachado, listas,
  encabezados, citas, código en línea, bloques de código, tablas y enlaces. También limpia
  caracteres de escape de LaTeX y HTML que llegaban como texto raro.
- Registro de fallos (`CrashReporter`): si la app se cierra, el siguiente arranque muestra el
  informe y permite copiarlo.
- Conexión con GitHub desde la app: el asistente propone tarjetas de aprobación para leer
  archivos, listar árboles, buscar código, ver y crear issues, comentar y escribir archivos con
  el token del usuario (`op`: read, tree, search, issues, issue, comment, write, repo).
- Modo pensar visible: panel "Razonando…" que transmite el resumen de razonamiento del modelo
  mientras responde.
- Efecto de vidrio líquido real (`liquidGlass`): reflejo especular, contraluz frío, banda
  cáustica en movimiento y borde luminoso. Se aplica al panel de ajustes y a sus tarjetas.

### Cambiado
- Paleta clara más profunda y con más contraste para que el texto se lea bien.
- Panel de ajustes reorganizado en tarjetas compactas (cuenta, proyectos, historial,
  apariencia, modelo, entorno) para que no se vea saturado.

### Corregido
- La app se cerraba al ejecutar un script: el servicio en primer plano podía lanzar
  `startForeground` sin protección, la invocación a Termux usaba el contrato de
  `startForegroundService` sobre un servicio ajeno y la salida del script se acumulaba sin
  límite hasta agotar la memoria. Ahora todo se captura, se limita la salida y los errores se
  muestran en la consola.
- La consola del terminal conserva como máximo 2.000 líneas y avisa cuando recorta.

## [Unreleased]

### Añadido
- README con guía de instalación, puentes de ejecución y modelo de seguridad.
- Workflow de release que publica un APK firmado en cada tag `v*`.
- Plantillas de issue y de pull request, política de seguridad y guía de contribución.

### Corregido
- La compilación fallaba en cualquier clon sin `google-services.json` porque `AuthScreen`
  referenciaba `R.string.default_web_client_id` en tiempo de compilación. Ahora se resuelve por
  nombre en runtime.

## [4.0] - 2026-12-06

### Añadido
- Selector de modelo con fallback automático y clasificación de errores transitorios.
- Workspace aislado por proyecto con aprobación obligatoria de archivos y comandos.
- Puentes de ejecución Termux, Shizuku y Root con sandbox interno como respaldo.
- Exportación a PDF y vista previa de apps web generadas.
- Historial sincronizado en Firestore con reglas validadas y tests de emulador.
- Interfaz en español e inglés, tema claro/oscuro y efecto glass.
