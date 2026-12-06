# Contribuir

Gracias por el interés. Este documento explica cómo preparar el entorno y qué se espera de un
cambio.

## Preparar el entorno

1. JDK 21 y Android SDK 36.
2. `debug.keystore` en la raíz (instrucciones en el README).
3. `app/google-services.json` si vas a trabajar en el inicio de sesión.

## Flujo de trabajo

```bash
git checkout -b fix/descripcion-corta
./gradlew testDebugUnitTest assembleDebug
```

Antes de abrir el pull request:

- El build debe quedar en verde.
- Añade tests si tocas `ProposalParser`, `WorkspaceManager`, `AndroidCommandRunner` o
  `firestore.rules`.
- Mantén la separación por paquetes: la UI no habla con Firestore ni con el shell directamente.
- No incluyas credenciales, `google-services.json`, keystores ni tokens.
- Mensajes de commit en formato `tipo(alcance): descripción` (`feat`, `fix`, `refactor`, `docs`,
  `test`, `chore`).

## Áreas donde ayudar

- Cobertura de tests para el escapado de shell y el confinamiento de rutas.
- Detección de comandos peligrosos antes de mostrarlos en la tarjeta de aprobación.
- Persistencia del estado de las propuestas para que sobreviva al reinicio.
- Traducciones adicionales en `i18n/AppStrings.kt`.

## Código de conducta

Sé directo y respetuoso. Las revisiones se centran en el código, no en la persona.
