# Política de seguridad

## Versiones soportadas

Solo la última release publicada recibe correcciones de seguridad.

## Reportar una vulnerabilidad

No abras un issue público. Usa el reporte privado de GitHub
("Security" → "Report a vulnerability") o escribe a sergiofalconp24@gmail.com.

Incluye versión de la app, versión de Android, los pasos para reproducir y el impacto que
esperas. Respondo en un plazo de 72 horas.

## Alcance

Interesan especialmente:

- Evasión del confinamiento de rutas en `WorkspaceManager`.
- Ejecución de comandos sin pasar por la tarjeta de aprobación.
- Inyección de shell a través de rutas, variables de entorno o salida del modelo.
- Debilidades en las reglas de Firestore (`firestore.rules`).

Quedan fuera de alcance los ataques que requieran un dispositivo rooteado por el propio atacante
o la instalación de un APK modificado.
