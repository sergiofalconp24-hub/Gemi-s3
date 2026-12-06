# Lanzamiento y promoción

Todo lo que hace falta para que el proyecto se pueda enseñar, con el material listo para copiar.

## Antes de publicar

- [ ] Merge del PR pendiente: sin él, `main` sigue sin compilar.
- [ ] Subir `docs/media/social-preview.png` en Settings → General → Social preview.
- [ ] Configurar los secretos de firma (`RELEASE_KEYSTORE_BASE64`, `RELEASE_STORE_PASSWORD`,
      `RELEASE_KEY_PASSWORD`) y publicar un tag `v4.0.1` para reemplazar el APK de debug.
- [ ] Añadir capturas reales en `docs/media/` y una sección `## Capturas` en el README. Una captura
      de la tarjeta de aprobación vale más que diez párrafos.
- [ ] Grabar un GIF de 30-40 segundos: pedir un script, ver la tarjeta, aprobar, ver la terminal.
- [ ] Renombrar el namespace `com.example` antes de hablar de Play Store.

## El gancho

No vendas "asistente de IA para Android", porque hay cientos. Vende el límite de confianza:

> Un LLM con shell en tu móvil, donde cada comando necesita tu aprobación.

Ese es el detalle que hace que alguien se detenga: la tarjeta. El resto es contexto.

## Show HN

Título (elige uno, no los mezcles):

- `Show HN: An Android assistant that can run shell commands, but only after you approve them`
- `Show HN: I gave an LLM a shell on my phone and gated every command behind approval`

Cuerpo:

```
I kept wanting to use an LLM for real work on my phone — write a script, run it, see the output —
and every tool I tried either couldn't execute anything or executed everything without asking.

Gemi s3 is an Android app that gives the model a workspace and a shell, but nothing touches disk
or runs until you tap approve. The model emits structured blocks; the app renders them as cards;
only the approve button reaches the filesystem or the process runner.

Execution goes through Termux RUN_COMMAND, the Shizuku binder, or su, with an internal sandbox as
the fallback. File paths are canonicalised and confined to the app's workspace directory.

It's Kotlin + Compose, MIT, ~6.7k lines. The interesting parts are the approval gate and the path
confinement, not the chat UI.

Feedback welcome, especially on the shell escaping and on where the approval model breaks down.
```

## r/androiddev

```
Título: Le di a un LLM un shell en Android, pero cada comando necesita aprobación

[texto]

Lo que me interesa discutir: el modelo de confianza. El modelo nunca escribe en disco: emite
bloques <gemi_action> que la app convierte en tarjetas. Solo el botón de aprobar llama al
WorkspaceManager o al CommandRunner.

Tres puentes: Termux (RUN_COMMAND), Shizuku y root, con sandbox interno de respaldo.

Repo: [enlace]. MIT, APK en Releases.
```

## r/termux y Discord de Shizuku

Enfoca el post al puente, no a la IA. A esa comunidad le interesa cómo lanzas procesos, cómo
manejas el timeout y qué pasa con `allow-external-apps`. Muestra el fragmento del intent de
`com.termux.RUN_COMMAND` y el diagnóstico de permisos.

## X / LinkedIn (español)

```
Le di a un LLM un shell en mi Android. La diferencia: nada se ejecuta hasta que apruebo cada
comando, uno por uno.

Workspace aislado, rutas confinadas, tres puentes (Termux, Shizuku, Root) y un sandbox interno
cuando no hay ninguno.

Kotlin + Compose, MIT, APK abierto:
github.com/sergiofalconp24-hub/Gemi-s3
```

## Cuándo y dónde

- Show HN: martes o miércoles, 8-10 a.m. hora del Este. Responde a todos los comentarios las
  primeras dos horas, incluidos los críticos.
- r/androiddev: mismo día, un par de horas después, con un texto distinto (no copies el de HN).
- Termux/Shizuku: cuando el post de HN ya tenga tracción, para no diluir el esfuerzo.
- Nada de pedir estrellas en comentarios ajenos ni comprar seguidores: cierra la cuenta y el repo.

## Métricas que importan

Instalaciones del APK, issues abiertos por usuarios reales y estrellas de gente que además
escribió algo. Una estrella con un issue vale más que veinte anónimas.

## Después del lanzamiento

- Responder issues en menos de 48 horas durante la primera semana.
- Etiquetar `good first issue` los cambios pequeños y dejar el contexto en el issue.
- Publicar un `CHANGELOG` en cada release; cuesta cinco minutos y da señal de mantenimiento.
