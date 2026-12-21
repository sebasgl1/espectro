# Espectro: plan de la app

Juego de grupo para un solo celular. Sale una frase, cada persona arrastra su fantasma entre "Muy en desacuerdo" y "Muy de acuerdo", y el grupo discute. El prototipo web (`index.html`) ya implementa lo marcado como **hecho**.

## 1. Principios
- **La discusión es el juego.** Los puntos son un extra.
- **Todos juegan en cada ronda.** Nadie espera más de unos segundos.
- **Se entiende sin leer reglas.** Agarras tu nombre y lo mueves.
- **La frase manda.** Si no divide al grupo, no sirve.

## 2. Reglas de una ronda (hecho)
| Paso | Qué pasa | Duración |
|---|---|---|
| Pensar | Se lee la frase, nadie habla, los fantasmas están bloqueados | 3, 6 o 10 s |
| Ubicarse | "¡Ya!": todos arrastran o lanzan. Pueden corregir hasta cerrar | libre |
| Discutir | Hablan los dos más alejados, por turnos | 20, 30 o 60 s cada uno |
| Moverse | Quien cambie de opinión mueve su fantasma y queda la huella | libre |

- **Sin punto neutro.** Son seis franjas con una raya en el medio: hay que escoger lado.
- **Si todos piensan parecido** (menos del 25 % de la línea entre las puntas), a alguien le toca defender lo contrario.
- **La partida va subiendo de nivel**: Para calentar, Polémicas, Sin filtro.
- **Las frases no se repiten** hasta gastar las que no han salido.

## 3. Modos
**Hechos**
1. **Todos a la vez.** El principal, para 3 a 6 personas.
2. **Tapado.** Uno por uno y en secreto; se revelan juntos. Evita que se copien y sirve hasta para 12.
3. **Te conozco.** Uno responde en secreto sobre sí mismo y los demás adivinan. 3, 2 o 1 puntos según la distancia (8, 17 y 27 % de la línea).

**Siguientes, en este orden**
4. **Convénceme.** El que habla gana un punto por cada persona que se mueva hacia su lado.
5. **Abogado del diablo.** La app te asigna en secreto una posición que no es la tuya. Al final adivinan quién mentía.
6. **Dos bandos.** Al cerrar, la raya del medio parte al grupo en equipos y cada uno tiene un minuto.
7. **Pareja.** Solo dos personas, con frases de convivencia y un porcentaje final.

No los haría todos de una vez: primero hay que ver cuál piden tus amigos.

## 4. Interfaz
- **La pantalla es el espectro.** Franjas de borde a borde: rojo `#FF5B45`, naranja `#FF9548`, amarillo `#FFCF4D`, agua `#8FE0D8`, celeste `#4DBBEA`, azul `#6A92FF`. Tinta `#21133A` sobre blanco. Se evita verde y rojo para no sugerir "bien" y "mal".
- **Letras.** Lilita One para frases y títulos; Nunito para lo demás. Ambas son libres y se incluyen en la app.
- **Tres zonas.** Frase arriba, franjas en el centro, bandeja abajo. La bandeja cambia: primero tiene los fantasmas, luego los botones.
- **Acostado** es la posición recomendada; en vertical también funciona.

## 5. Gráficos
- **Un solo fantasma dibujado por código**, sin imágenes: cuerpo, sombra, ojos y boca.
- **Fantasma por piezas (hecho).** Seis capas que se combinan: color (10), cabeza (15), ojos (10), boca (8), cara (9) y cuello (8). Quien no escoge recibe un look distinto a los demás.
- **Editor (hecho).** Se toca el fantasma en el inicio. Muestra cada pieza puesta en tu propio fantasma, tiene "Al azar", avisa si dos quedaron iguales y recuerda el look de cada nombre en ese celular.
- **Se guarda solo el número de cada pieza**, así que en Android sirve el mismo formato. Las piezas nuevas van al final de cada lista para no cambiar los looks guardados.
- **Movimiento.** Se inclina al arrastrarlo, se desliza al lanzarlo, salta cuando le toca hablar y aparece de golpe al revelarse.
- **Huella.** El mismo fantasma, transparente, con una línea de puntos hasta el nuevo lugar.
- **Gestos (hecho).** Cambian solo ojos y boca, por momentos: dudoso al pensar, asustado al arrastrarlo o revelarse, bravo al defenderse, feliz si convence a alguien y mareado si no adivinó nada. En "Más opciones" se pueden dejar fijos.
- **Convencer.** Cuenta cuando alguien se acerca al menos 5 % de la línea a uno de los que defienden su posición.
- **Pendiente:** ícono de la app y tarjeta para compartir.

## 6. Contenido
El mazo tiene 152 frases originales al estilo de los debates de Jubilee: 39 para calentar, 62 polémicas y 51 sin filtro, en nueve temas (Amor, Hombres y mujeres, Plata y trabajo, Sociedad, Fe y moral, Familia, Colombia, El parche y Sobre mí). También se pueden escribir propias. En temas políticos o religiosos hay frases hacia los dos lados, y ninguna ataca a un grupo ni nombra políticos.

**Una buena frase** es corta (menos de 80 letras), toma partido, no tiene respuesta correcta y trae una historia detrás.

**Cómo escogerlas con datos.** En la discusión hay botones "Buena" y "Floja". "Copiar resultados" incluye, por cada frase, el voto, qué tanto dividió y cuántos se movieron. Con dos o tres noches de juego se sabe cuáles quitar.

## 7. Código para Android
**Versión 0.1 (hecha):** la app lleva `index.html` adentro y lo muestra a pantalla completa. Así el juego se corrige una sola vez y sirve para la web y para Android. Lo que sigue es el plan de una versión nativa, que solo vale la pena si la 0.1 se queda corta.

Kotlin y Jetpack Compose, como Sintonía. Sin internet para jugar, sin cuentas y sin anuncios.

| Archivo | Responsabilidad |
|---|---|
| `Reglas.kt` | Partida, fases, puntos y estadísticas. Sin nada de Android, con pruebas JUnit |
| `Frases.kt` y `assets/frases.json` | Cargar, filtrar y barajar |
| `Partida.kt` | Estado observable y guardado |
| `Espectro.kt` | Franjas, posiciones, gestos y choques |
| `Fantasma.kt` | Dibujo en `Canvas` y accesorios |
| `Pantallas.kt` | Inicio, juego y resultados |

**Se reutiliza de Sintonía:** `Updater.kt`, `SoundFx.kt`, la base de `ShareCard.kt` y la compilación en GitHub Actions.

**Decisiones técnicas**
- **Posición relativa.** Se guarda de 0 a 1, no en píxeles: así se puede girar el celular sin que nadie cambie de opinión.
- **Fases explícitas:** `piensa → pon → debate`; `turno × n → debate`; `hero → pon → revela`. Cada fase define quién se puede mover.
- **Varios dedos.** Cada fantasma lleva su propio `pointerInput` y sigue solo al dedo que lo agarró. Es lo primero que hay que probar en un celular real, porque el límite de dedos depende de la pantalla.
- **Lanzar.** Velocidad de los últimos 90 ms; por encima de 0,45 px/ms el fantasma se desliza 170 ms más.
- **Choques.** Se mueve solo la altura, nunca la posición horizontal, que es la opinión.
- **Secreto.** En Tapado los choques se resuelven al revelar, para no delatar que hay alguien escondido.
- **Guardado en cada cambio**, para seguir después de una llamada.

## 8. Riesgos
| Riesgo | Respuesta |
|---|---|
| Se copian al ubicarse | "¡Ya!" simultáneo, o modo Tapado |
| Las manos se estorban | Aviso con más de 6 personas |
| Una frase incomoda de verdad | "Otra frase", y Sin filtro se puede apagar |
| Discusión eterna | Cronómetro por persona |
| Todos opinan igual | Defender el lado contrario |

## 9. Etapas
1. **Prueba con amigos** usando el prototipo. Anotar qué modo piden repetir y si alguien se queda sin jugar.
2. **Ajuste** de frases, tiempos y modos según los resultados.
3. **Android 0.1**: los tres modos, igual que el prototipo.
4. **Android 0.2**: Convénceme y tarjeta para compartir.
5. **Android 0.3**: el modo que haya ganado entre los demás.

**Señal para seguir:** que pidan otra partida sin que tú la propongas.
