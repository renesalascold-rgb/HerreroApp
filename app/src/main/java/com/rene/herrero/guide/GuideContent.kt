package com.rene.herrero.guide

sealed class Block {
    class Heading(val text: String) : Block()
    class Para(val text: String) : Block()
    class Bullets(val items: List<String>) : Block()
    class Steps(val items: List<String>) : Block()
    class Table(val headers: List<String>, val rows: List<List<String>>) : Block()
    class Tip(val text: String) : Block()
    class Warning(val text: String) : Block()
}

class GuideSection(
    val id: String,
    val emoji: String,
    val title: String,
    val summary: String,
    val blocks: List<Block>,
)

/** Contenido de la guía de soldadura y herrería para muebles. Todo offline. */
object GuideContent {
    val sections: List<GuideSection> = listOf(
        GuideSection(
            "seguridad", "🛡️", "Seguridad primero",
            "Equipo de protección, ventilación y riesgos que no se ven.",
            listOf(
                Block.Warning("El arco de soldadura quema los ojos y la piel en segundos, aunque solo lo veas de reojo. Nunca mires el arco sin careta."),
                Block.Heading("Equipo mínimo"),
                Block.Bullets(
                    listOf(
                        "Careta fotosensible (auto-oscurecible) con sombra 9–13. Para electrodo y microalambre de taller casero, sombra 10–11 va bien.",
                        "Guantes de carnaza largos para soldar; guantes más delgados de piel para MIG si necesitas precisión.",
                        "Ropa de algodón o mezclilla, manga larga y sin rotos. Nada de poliéster o licra: se derrite y se pega a la piel.",
                        "Botas cerradas (de preferencia de piel) y pantalón por encima de la bota para que no entren chispas.",
                        "Lentes de seguridad debajo de la careta y siempre que uses esmeril o cortadora.",
                        "Tapones u orejeras al esmerilar o cortar con disco.",
                        "Cubrebocas para humos (tipo N95 o mejor) si soldarás seguido o en lugar poco ventilado.",
                    )
                ),
                Block.Heading("Lugar de trabajo"),
                Block.Bullets(
                    listOf(
                        "Ventila: trabaja al aire libre o con puerta abierta y un ventilador que aleje el humo de tu cara (no que te lo eche encima).",
                        "Quita todo lo que arda en 3 metros a la redonda: trapos, cartón, aserrín, gasolina, thinner, pintura en aerosol.",
                        "Ten a la mano un extintor tipo PQS (polvo químico seco) o, mínimo, una cubeta con agua o arena.",
                        "Revisa la zona 30 minutos después de terminar: una chispa puede quedar humeando dentro de un trapo.",
                        "No sueldes con los pies en charcos ni con ropa mojada.",
                    )
                ),
                Block.Warning("Metal galvanizado (gris brillante con manchas tipo cristal): sus humos de zinc causan \"fiebre de humos metálicos\" (escalofrío, náusea, dolor de cabeza). Quita el galvanizado con esmeril en la zona a soldar y suelda con buena ventilación."),
                Block.Heading("Electricidad"),
                Block.Bullets(
                    listOf(
                        "Conecta la soldadora a un contacto y cable del calibre que pide el manual; las extensiones delgadas se calientan y bajan el amperaje.",
                        "Pon la pinza de tierra lo más cerca posible de donde sueldas, sobre metal limpio (sin pintura ni óxido).",
                        "Si el portaelectrodo o la antorcha tienen el aislante roto, cámbialos antes de soldar.",
                    )
                ),
                Block.Tip("El metal recién soldado se ve igual frío que caliente. Escribe \"CALIENTE\" con gis o marca la pieza antes de soltarla."),
            ),
        ),
        GuideSection(
            "procesos", "⚡", "Electrodo vs microalambre",
            "Qué hace cada máquina y cuál conviene para muebles.",
            listOf(
                Block.Para("Para muebles con PTR y tubular delgado se usan sobre todo dos procesos. Los dos sirven; cambia la facilidad y el acabado."),
                Block.Table(
                    listOf("", "Electrodo (SMAW)", "Microalambre / MIG"),
                    listOf(
                        listOf("Cómo funciona", "Varilla con recubrimiento que se consume", "Alambre continuo que sale de la antorcha"),
                        listOf("Facilidad", "Cuesta más aprender, sobre todo en lámina delgada", "Más fácil: aprietas el gatillo y avanzas"),
                        listOf("Tubular cal 18", "Difícil: perforas fácil", "Bien, con voltaje bajo"),
                        listOf("PTR cal 14 y más grueso", "Muy bien", "Muy bien"),
                        listOf("Limpieza", "Deja escoria que hay que quitar", "Sin gas deja algo de escoria; con gas casi nada"),
                        listOf("Aire libre", "Sí, el viento no le afecta mucho", "Sin gas sí; con gas el viento se lleva la protección"),
                        listOf("Costo de consumibles", "Bajo", "Medio (alambre y, si aplica, gas)"),
                    )
                ),
                Block.Heading("Tipos de microalambre"),
                Block.Bullets(
                    listOf(
                        "Microalambre sin gas (flux core, p. ej. E71T-GS o E71T-11): el alambre es hueco y trae fundente dentro. Es lo que traen la mayoría de las máquinas chicas. Polaridad: antorcha en NEGATIVO (DCEN).",
                        "MIG con gas (alambre sólido ER70S-6 + gas CO₂ o mezcla argón/CO₂): cordones más limpios y bonitos. Polaridad: antorcha en POSITIVO (DCEP).",
                    )
                ),
                Block.Warning("Si tu microalambre chisporrotea mucho, salpica y el cordón queda poroso, revisa la polaridad: es el error más común al cambiar de alambre."),
                Block.Tip("Para un taller casero de muebles: microalambre sin gas de 0.030\" (0.8 mm) es el punto de partida más fácil. El electrodo E6013 de 3/32\" es tu mejor amigo si tienes máquina de electrodo."),
            ),
        ),
        GuideSection(
            "electrodos", "🔩", "Electrodos y amperaje",
            "E6013, E6011, E7018: para qué sirve cada uno y a cuántos amperes.",
            listOf(
                Block.Para("El número del electrodo dice su uso. Para muebles el más usado es el E6013: arco suave, poca salpicadura y cordón bonito."),
                Block.Table(
                    listOf("Electrodo", "Para qué", "Notas"),
                    listOf(
                        listOf("E6013", "Muebles, lámina y tubular, acabados", "El más fácil. Penetración baja–media. Escoria se quita sola o con un golpe"),
                        listOf("E6011", "Metal oxidado o sucio, penetración", "Arco agresivo, salpica más. Funciona en corriente alterna"),
                        listOf("E7018", "Estructural, piezas que cargan peso", "Cordón muy resistente. Debe estar seco (se guarda en horno o bolsa sellada)"),
                    )
                ),
                Block.Heading("Rangos típicos de amperaje"),
                Block.Table(
                    listOf("Diámetro", "E6013", "E6011", "E7018"),
                    listOf(
                        listOf("3/32\" (2.4 mm)", "40–90 A", "40–80 A", "70–110 A"),
                        listOf("1/8\" (3.2 mm)", "80–130 A", "75–125 A", "90–160 A"),
                        listOf("5/32\" (4.0 mm)", "105–180 A", "110–170 A", "130–200 A"),
                    )
                ),
                Block.Tip("Estos rangos son de referencia. La caja de cada marca trae su propia tabla: úsala. Empieza a la mitad del rango y ajusta con una pieza de prueba."),
                Block.Heading("Señales de amperaje mal ajustado"),
                Block.Bullets(
                    listOf(
                        "Muy bajo: el electrodo se pega, el arco se apaga y el cordón queda alto y encima del metal, sin fundirse.",
                        "Muy alto: salpica mucho, el electrodo se pone al rojo, perforas la pieza y el cordón queda con orillas comidas (socavado).",
                        "Correcto: suena como tocino friéndose, constante, y el cordón queda plano con ondas parejas.",
                    )
                ),
                Block.Para("Usa el Asistente de ajuste (arriba en la guía) para una recomendación según el grosor de tu perfil."),
            ),
        ),
        GuideSection(
            "tecnica", "🔥", "Técnica de soldadura",
            "Ángulos, velocidad, punteo y cómo no perforar el tubular.",
            listOf(
                Block.Heading("Electrodo"),
                Block.Steps(
                    listOf(
                        "Limpia la zona: quita óxido, pintura y grasa con cepillo de alambre o disco flap.",
                        "Enciende el arco raspando la punta como un cerillo y levántala.",
                        "Mantén un largo de arco igual al diámetro del electrodo (unos 2–3 mm).",
                        "Inclina el electrodo 10–15° hacia atrás (arrastrando) y avanza a velocidad constante.",
                        "Mira el charco de metal fundido, no el arco: debe ir mojando las dos piezas por igual.",
                        "Al terminar, regresa un poquito sobre el cordón para llenar el cráter.",
                        "Quita la escoria con piqueta y cepillo cuando se enfríe un poco.",
                    )
                ),
                Block.Heading("Microalambre"),
                Block.Bullets(
                    listOf(
                        "Deja salir el alambre 10–15 mm de la boquilla (sin gas puede ser un poco más).",
                        "Sin gas: arrastra (antorcha inclinada hacia atrás). Con gas: empuja (antorcha inclinada hacia adelante). Regla: \"si hace escoria, arrástralo\".",
                        "Haz movimientos cortos o pequeños círculos para repartir el calor.",
                        "Si el alambre golpetea contra la pieza: sube voltaje o baja velocidad de alambre. Si se quema hacia la boquilla: lo contrario.",
                    )
                ),
                Block.Heading("Tubular delgado (cal 18 y 16)"),
                Block.Bullets(
                    listOf(
                        "Suelda en puntos o cordones cortos (1–2 cm) y deja enfriar entre uno y otro.",
                        "Dirige más calor hacia la pieza más gruesa o hacia el borde que tiene más metal.",
                        "Si perforas, deja enfriar y rellena con puntos alrededor del hoyo, cerrándolo desde la orilla.",
                        "Baja el amperaje antes de subir la velocidad: ir muy rápido deja cordones sin fusión.",
                    )
                ),
                Block.Heading("Defectos comunes"),
                Block.Table(
                    listOf("Defecto", "Causa típica", "Solución"),
                    listOf(
                        listOf("Porosidad (hoyitos)", "Metal sucio, electrodo húmedo, viento, polaridad", "Limpia, seca electrodos, cubre del viento, revisa polaridad"),
                        listOf("Perforación", "Mucho amperaje o te quedaste quieto", "Baja amperaje, puntea, avanza más"),
                        listOf("Socavado", "Amperaje alto o ángulo malo", "Baja amperaje, ajusta ángulo, haz pausa en las orillas"),
                        listOf("Falta de fusión", "Poco amperaje o muy rápido", "Sube amperaje, avanza más lento"),
                        listOf("Escoria atrapada", "No limpiaste entre pasadas", "Limpia bien cada cordón"),
                    )
                ),
            ),
        ),
        GuideSection(
            "armado", "📐", "Corte y armado a escuadra",
            "Medir, cortar, puntear y que el mueble no quede chueco.",
            listOf(
                Block.Heading("Cortar"),
                Block.Bullets(
                    listOf(
                        "Tronzadora (cortadora de disco) para cortes rectos y repetibles; esmeriladora de 4½\" con disco delgado de 1 mm para cortes rápidos.",
                        "Marca con escuadra y punzón o marcador de punta fina. Corta del lado de afuera de la línea.",
                        "El disco se come material (2–3 mm). La app lo descuenta en la lista de cortes con el \"grosor de disco\".",
                        "Corta todas las piezas iguales juntas o con un tope para que salgan idénticas.",
                        "Quita la rebaba de cada corte con lima o disco flap: si no, la pieza no asienta a escuadra.",
                    )
                ),
                Block.Heading("Tipos de unión"),
                Block.Table(
                    listOf("Unión", "Cómo", "Cuándo"),
                    listOf(
                        listOf("A tope (90°)", "Una pieza llega de frente contra la otra", "La más fácil. Patas y marcos"),
                        listOf("Inglete (45°)", "Las dos puntas cortadas a 45°", "Marcos que se ven limpios, sin tubo abierto"),
                        listOf("En T", "Una pieza llega al centro de otra", "Travesaños y refuerzos"),
                    )
                ),
                Block.Heading("Armado paso a paso"),
                Block.Steps(
                    listOf(
                        "Trabaja sobre una superficie plana (mesa de trabajo, piso de concreto nivelado o una placa).",
                        "Arma primero los marcos planos (por ejemplo, los dos costados de la mesa).",
                        "Sujeta con prensas o escuadras magnéticas y da un punto en cada unión.",
                        "Mide las dos diagonales del marco: si son iguales, está a escuadra. Corrige con golpecitos o una prensa antes de seguir.",
                        "Une los marcos con los travesaños, solo con puntos, y vuelve a revisar escuadra y nivel.",
                        "Suelda definitivo alternando lados y esquinas (como al apretar los birlos de una llanta) para que el calor no jale el mueble.",
                        "Revisa otra vez diagonales y que asiente en el piso sin cojear.",
                    )
                ),
                Block.Tip("El calor contrae el cordón al enfriarse y jala las piezas hacia el lado soldado. Por eso se puntea todo primero y se suelda en secuencia alternada."),
            ),
        ),
        GuideSection(
            "minimalista", "🪑", "Diseño minimalista",
            "Medidas cómodas, proporciones y detalles que se ven bien.",
            listOf(
                Block.Heading("Medidas de referencia"),
                Block.Table(
                    listOf("Mueble", "Altura", "Notas"),
                    listOf(
                        listOf("Mesa de comedor", "74–77 cm", "60 cm de largo por persona"),
                        listOf("Escritorio", "72–76 cm", "Fondo 60–75 cm"),
                        listOf("Mesa de centro", "40–45 cm", "2/3 del largo del sillón"),
                        listOf("Banca / silla", "43–46 cm", "Asiento de 35–45 cm de fondo"),
                        listOf("Banco de barra", "60–65 cm", "Para barra de 90 cm"),
                        listOf("Buró", "50–60 cm", "A la altura del colchón"),
                        listOf("Librero", "hasta 2 m", "Niveles cada 28–35 cm; anclar a la pared"),
                    )
                ),
                Block.Heading("Claves del estilo"),
                Block.Bullets(
                    listOf(
                        "Pocas piezas y líneas rectas: cada barra debe tener una razón de estar.",
                        "Un solo perfil en todo el mueble se ve más limpio (p. ej. todo en PTR 1\").",
                        "Esmerila los cordones a ras en las uniones visibles para que parezca una sola pieza.",
                        "Tapa los extremos abiertos del PTR con tapones plásticos o soldando una placa delgada.",
                        "Negro mate o grafito con madera clara (pino, encino, parota) es la combinación clásica.",
                        "Deja la cubierta 1–4 cm volada sobre el marco para que se vea ligera.",
                    )
                ),
                Block.Heading("Cómo fijar la madera"),
                Block.Bullets(
                    listOf(
                        "Suelda pestañas de solera con un barreno por dentro del marco y atornilla la cubierta por abajo con pijas.",
                        "Haz los barrenos un poco ovalados: la madera se expande y contrae con la humedad.",
                        "Usa pijas que no atraviesen la cubierta: grosor de madera menos 5 mm.",
                    )
                ),
                Block.Heading("Patas niveladoras"),
                Block.Para("Suelda una tuerca de 5/16\" o 3/8\" dentro de una placa al final de cada pata y enrosca un regatón nivelador. Así el mueble nunca cojea aunque el piso esté disparejo."),
            ),
        ),
        GuideSection(
            "acabado", "🎨", "Acabado y pintura",
            "Esmerilar, desengrasar, primer y pintura que dure.",
            listOf(
                Block.Steps(
                    listOf(
                        "Quita escoria y salpicaduras con piqueta, cepillo de alambre o disco de desbaste.",
                        "Empareja los cordones visibles con disco de desbaste y luego disco flap grano 60 → 80 → 120.",
                        "Lija todo el mueble con fibra o lija 120–180 para quitar óxido y dar \"agarre\" a la pintura.",
                        "Desengrasa con thinner o desengrasante y un trapo limpio. Desde aquí no lo toques con las manos sin guantes.",
                        "Aplica primer anticorrosivo en capas delgadas. Deja secar lo que indique la lata.",
                        "Pinta con esmalte (aerosol o pistola) en 2–3 capas delgadas, mejor que una gruesa.",
                    )
                ),
                Block.Heading("Opciones de acabado"),
                Block.Table(
                    listOf("Acabado", "Look", "Notas"),
                    listOf(
                        listOf("Esmalte negro mate", "Minimalista clásico", "Fácil en aerosol; resalta poco los defectos"),
                        listOf("Pintura electrostática", "Profesional, muy durable", "Se manda a un taller de pintura en polvo"),
                        listOf("Barniz o cera transparente", "Industrial, acero crudo", "Hay que lijar muy parejo; se ve todo"),
                        listOf("Pavonado / oxidado controlado", "Rústico", "Siempre sellar al final"),
                    )
                ),
                Block.Warning("Pinta en lugar ventilado, con cubrebocas para vapores orgánicos y lejos de flamas o de donde acabas de soldar."),
            ),
        ),
        GuideSection(
            "mecanismos", "⚙️", "Mecanismos y herrajes",
            "Bisagras, correderas, rodajas, pistones y patas telescópicas.",
            listOf(
                Block.Para("Un mueble con mecanismo combina estructura soldada con herrajes que se compran hechos. La clave es dejar las holguras correctas y soldar las bases de los herrajes antes de pintar."),
                Block.Table(
                    listOf("Herraje", "Para qué", "Consejo"),
                    listOf(
                        listOf("Bisagra de libro o de barril", "Puertas y tapas de lámina", "Puntea primero, prueba que abra y luego suelda; no la calientes de más o se traba"),
                        listOf("Bisagra de cazoleta", "Puertas de MDF o madera", "Se atornilla; necesita broca de 35 mm en la puerta"),
                        listOf("Corredera telescópica", "Cajones", "Por par; holgura de 12.7 mm (1/2\") por lado"),
                        listOf("Rodaja", "Carritos y muebles móviles", "Placa soldada en la pata; al menos dos con freno"),
                        listOf("Pistón de gas", "Tapas, canapés, camas abatibles", "Se elige por fuerza en newtons según el peso"),
                        listOf("Ménsula abatible", "Mesas y repisas de pared", "Atorníllala a la estructura, no solo a la madera"),
                        listOf("Riel y ruedas", "Puertas corredizas y portones", "Riel nivelado y topes en los extremos"),
                        listOf("Base giratoria", "Bancos y charolas que giran", "Rodamiento de bolas \"lazy susan\""),
                    )
                ),
                Block.Heading("Patas telescópicas (altura ajustable)"),
                Block.Steps(
                    listOf(
                        "Usa un tubo interior que entre holgado: por ejemplo PTR 1½\" dentro de PTR 2\" cal 14.",
                        "Que el tubo interior quede metido al menos 1.5 veces su ancho aun en la altura máxima.",
                        "Barrena el tubo interior cada 5 cm para un pasador, o suelda una tuerca en el exterior para una perilla.",
                        "Pule las rebabas por dentro del tubo exterior para que deslice suave.",
                    )
                ),
                Block.Heading("Partes que giran (pernos)"),
                Block.Bullets(
                    listOf(
                        "Usa tornillo con tuerca de seguridad (con nylon) o perno con chaveta: no se afloja con el uso.",
                        "Pon una rondana entre las dos piezas de acero para que giren sin rozarse.",
                        "Deja 1–2 mm de juego: si queda apretado, la pintura lo traba.",
                    )
                ),
                Block.Warning("Camas abatibles, canapés y portones mueven mucho peso. Revisa que los pistones, bisagras y anclas a la pared sean de la carga correcta; si tienes dudas, consulta a alguien con experiencia antes de usarlos."),
                Block.Tip("En la app, los muebles con mecanismo traen un botón «Probar mecanismo» y la pestaña Cortes te da la lista de herrajes para comprar."),
            ),
        ),
        GuideSection(
            "herramientas", "🧰", "Herramientas básicas",
            "Lo mínimo para empezar y lo que conviene comprar después.",
            listOf(
                Block.Heading("Para empezar"),
                Block.Bullets(
                    listOf(
                        "Soldadora (electrodo o microalambre) con sus cables y pinza de tierra",
                        "Careta fotosensible, guantes, lentes y ropa de algodón",
                        "Esmeriladora angular de 4½\" con discos de corte de 1 mm, de desbaste y flap",
                        "Flexómetro, escuadra de herrero y marcador o rayador",
                        "2 escuadras magnéticas y 2–4 prensas tipo C o de sujeción rápida",
                        "Piqueta y cepillo de alambre",
                        "Extintor PQS",
                    )
                ),
                Block.Heading("Después"),
                Block.Bullets(
                    listOf(
                        "Tronzadora de disco de 14\" para cortes rectos y a 45°",
                        "Taladro y brocas para metal (HSS o cobalto)",
                        "Mesa de soldar plana (puede ser una placa sobre caballetes)",
                        "Prensas de esquina (para ingletes)",
                        "Nivel de burbuja y escuadra combinada",
                    )
                ),
            ),
        ),
        GuideSection(
            "glosario", "📖", "Glosario de herrería",
            "Palabras que vas a escuchar en la herrería y el acero.",
            listOf(
                Block.Table(
                    listOf("Término", "Significado"),
                    listOf(
                        listOf("PTR", "Perfil tubular rectangular o cuadrado, de pared gruesa (cal 14 o más)"),
                        listOf("Tubular", "Perfil hueco de pared delgada (cal 18–16), para muebles ligeros y herrería"),
                        listOf("Calibre (cal)", "Grosor de la lámina: número más alto = más delgado. Cal 18 ≈ 1.2 mm, cal 14 ≈ 1.9 mm"),
                        listOf("Tramo", "Barra comercial completa, normalmente de 6 m"),
                        listOf("Solera", "Barra plana y maciza (p. ej. 1\" × 1/8\")"),
                        listOf("Ángulo", "Perfil en forma de L"),
                        listOf("Cordón", "Línea de soldadura"),
                        listOf("Punteo / puntear", "Dar puntos de soldadura para fijar antes de soldar completo"),
                        listOf("Escoria", "Costra que deja el electrodo o el alambre con fundente sobre el cordón"),
                        listOf("Inglete", "Corte a 45° para unir dos piezas en esquina"),
                        listOf("Socavado", "Canal comido en la orilla del cordón por exceso de calor"),
                        listOf("Charco", "Metal fundido bajo el arco"),
                        listOf("Polaridad", "Hacia dónde va la corriente: DCEP (electrodo positivo) o DCEN (electrodo negativo)"),
                        listOf("Regatón", "Tapón o pata niveladora para el extremo de las patas"),
                        listOf("Tronzadora", "Cortadora de disco montada en base con pivote"),
                        listOf("Disco flap", "Disco de lijas en abanico para emparejar y pulir"),
                    )
                ),
            ),
        ),
    )

    fun byId(id: String): GuideSection? = sections.firstOrNull { it.id == id }
}
