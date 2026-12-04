# Bitácora de fallos

Falsos positivos y falsos negativos encontrados con capturas reales y corregidos en el código (`AGENTS.md` §7).

## Caso 1: luz con el piloto encendido marcada como apagada (falso negativo)

- **Captura:** `app/src/androidTest/assets/luz_piloto_encendido.jpg`, lámpara de emergencia del campus (03-12) con el piloto verde "NORMAL" encendido.
- **Qué pasó:** la regla del piloto la daba por apagada y generaba el hallazgo `LUZ_PILOTO_APAGADO`.
- **Causa raíz:** `PILOTO_FRACCION_MIN` valía 0.05 (5 % del recuadro de la luz) sin haberse medido. El piloto es un LED de unos milímetros: con su halo ocupa 0.006 del recuadro. Simulando un LED sobre las 117 luces del dataset, ni uno exagerado (6 % del ancho) pasaba de 0.016, así que **ninguna luz encendida podía pasar el umbral**.
- **Qué se cambió:** `PILOTO_FRACCION_MIN` a 0.001 (`procesamiento/Umbrales.kt`), con la medición en `docs/matriz-umbrales.md`. Test con la foto: `DeteccionTest.luzConPilotoVerdeQuedaEncendida`.
- **Hallazgo aparte:** de cerca (la luz ocupa toda la foto) el modelo V4 no detecta la luz (confianza 0.000); con la luz al 35 % de la foto la detecta con 0.90. El dataset solo tiene luces vistas de lejos. En la demo hay que encuadrar la luz a 2–3 m.
