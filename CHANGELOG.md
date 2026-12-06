# Changelog

Todas las versiones notables de Gemi s3. El formato sigue
[Keep a Changelog](https://keepachangelog.com/es-ES/1.1.0/) y el versionado
[SemVer](https://semver.org/lang/es/).

## [4.0.1] - 2026-12-06

### Añadido
- El workflow publica dos APK por release: uno firmado en modo release y otro de debug.

### Corregido
- El build fallaba en cualquier clon sin `google-services.json` (ver 4.0).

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
