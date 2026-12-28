# Espectro

Juego de grupo en español para un solo celular. Sale una frase, cada persona arrastra o lanza su fantasma entre "Muy en desacuerdo" y "Muy de acuerdo", y el grupo discute.

- Tres modos: **Todos a la vez**, **Tapado** y **Te conozco**.
- 152 frases en nueve temas y tres niveles, más las que escriba el grupo.
- Fantasmas personalizables por piezas, con gestos según lo que pasa en la partida.
- Tema claro, oscuro o automático (el del celular).
- De 2 a 12 personas (Te conozco, desde 3).

## Instalar en Android
Descarga `espectro.apk` desde [Releases](../../releases/latest). Desde Android 8 y sin anuncios. Se juega sin internet; solo se usa al tocar **Buscar actualización**, que está arriba en el inicio.

## Publicar una versión
Sube `versionCode` y `versionName` en `app/build.gradle.kts`, escribe los cambios en `novedades.txt` y sube todo a `main`. Si las pruebas pasan, se publica sola y la app la ofrece.

## Archivos
- `index.html`: el juego completo. Se abre en el navegador y es el mismo que va dentro de la app.
- `app/`: app de Android que lo incluye con sus letras. GitHub Actions la compila, la prueba en Android 12 y 15, y publica cada versión de `main`.
- `PLAN.md`: reglas, interfaz, gráficos, código para Android y etapas.
