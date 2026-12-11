package com.sinreels.app

import kotlin.random.Random

/**
 * Lo que hay que escribir para pedir otra pausa durante la espera.
 * 0 palabras = la frase fija ("elijo distraerme" en español); si no, un texto al azar de N
 * palabras (más palabras = más difícil). Cada idioma tiene su frase y sus palabras.
 * Lógica pura, sin Android.
 */
object Phrase {
    /** Frase fija en español (idioma por defecto). */
    const val FIXED = "elijo distraerme"

    /** Opciones de Ajustes: 0 = frase fija. */
    val CHOICES = listOf(0, 5, 10, 20, 40)

    /** Idiomas con frase y palabras propias; cualquier otro usa el inglés. */
    val LANGS = listOf("es", "en", "de", "it", "fr", "pt")

    private val FIXED_BY_LANG = mapOf(
        "es" to FIXED,
        "en" to "i choose to get distracted",
        "de" to "ich will mich ablenken",
        "it" to "scelgo di distrarmi",
        "fr" to "je choisis de me distraire",
        "pt" to "eu escolho me distrair",
    )

    /**
     * Palabras comunes sin tildes, diéresis ni letras especiales, para que cueste por la
     * longitud y no por el teclado.
     */
    val WORDS = list(
        "casa perro gato mesa silla ventana puerta libro papel lapiz agua fuego tierra viento nube " +
            "lluvia sol luna estrella cielo rio mar playa arena piedra monte bosque arbol hoja flor " +
            "rojo verde azul blanco negro gris naranja morado dorado claro grande chico largo corto alto " +
            "bajo nuevo viejo lento rapido comer beber dormir correr saltar nadar leer escribir pensar mirar " +
            "tren barco coche avion camino puente ciudad pueblo calle plaza pan queso leche fruta manzana " +
            "pera uva limon sopa arroz lunes martes jueves viernes sabado domingo enero marzo abril mayo " +
            "reloj cama lampara espejo cuadro taza plato cuchara vaso botella amigo padre madre hermano " +
            "vecino maestro medico cocina jardin patio tiempo momento minuto tarde noche manana semana " +
            "verano invierno otono musica canto baile juego pelota carta regalo fiesta viaje mapa suave " +
            "duro frio calor dulce salado limpio sucio lleno vacio"
    )

    private val WORDS_BY_LANG = mapOf(
        "es" to WORDS,
        "en" to list(
            "house dog cat table chair window door book paper pencil water fire earth wind cloud rain " +
                "sun moon star sky river sea beach sand stone hill forest tree leaf flower red green blue " +
                "white black gray orange purple gold light big small long short tall low new old slow fast " +
                "eat drink sleep run jump swim read write think look train boat car plane road bridge city " +
                "town street square bread cheese milk fruit apple pear grape lemon soup rice monday tuesday " +
                "friday sunday january march april may clock bed lamp mirror picture cup plate spoon glass " +
                "bottle friend father mother brother neighbor teacher doctor kitchen garden yard time moment " +
                "minute evening night morning week summer winter autumn music song dance game ball letter " +
                "gift party trip map soft hard cold warm sweet salty clean dirty full empty"
        ),
        "de" to list(
            "haus hund katze tisch stuhl fenster buch papier stift wasser feuer erde wind wolke regen " +
                "sonne mond stern himmel fluss meer strand sand stein berg wald baum blatt blume rot blau " +
                "gelb schwarz grau rosa lila gold silber braun klein lang kurz hoch tief neu alt langsam " +
                "schnell essen trinken schlafen laufen springen schwimmen lesen schreiben denken sehen zug " +
                "boot auto flugzeug weg stadt dorf platz markt brot milch obst apfel birne traube zitrone " +
                "suppe reis nudel wurst montag dienstag mittwoch donnerstag freitag samstag sonntag januar " +
                "april mai uhr bett lampe spiegel bild tasse teller gabel messer glas flasche freund vater " +
                "mutter bruder schwester nachbar lehrer arzt zimmer garten hof zeit moment minute abend " +
                "nacht morgen woche sommer winter herbst musik lied tanz spiel ball brief geschenk feier " +
                "reise karte weich hart kalt warm salzig sauber voll leer bitter"
        ),
        "it" to list(
            "casa cane gatto tavolo sedia finestra porta libro carta matita acqua fuoco terra vento " +
                "nuvola pioggia sole luna stella cielo fiume mare spiaggia sabbia pietra monte bosco albero " +
                "foglia fiore rosso verde blu bianco nero grigio arancio viola oro chiaro grande piccolo " +
                "lungo corto alto basso nuovo vecchio lento veloce mangiare bere dormire correre saltare " +
                "nuotare leggere scrivere pensare guardare treno barca auto aereo strada ponte paese via " +
                "piazza pane formaggio latte frutta mela pera uva limone zuppa riso domenica sabato gennaio " +
                "marzo aprile maggio giugno luglio orologio letto lampada specchio quadro tazza piatto " +
                "cucchiaio bicchiere bottiglia amico padre madre fratello vicino maestro medico cucina " +
                "giardino cortile tempo momento minuto sera notte mattina settimana estate inverno autunno " +
                "musica canto ballo gioco palla lettera regalo festa viaggio mappa morbido duro freddo caldo " +
                "dolce salato pulito sporco pieno vuoto"
        ),
        "fr" to list(
            "maison chien chat table chaise porte livre papier crayon eau feu terre vent nuage pluie " +
                "soleil lune ciel mer plage sable pierre mont bois arbre feuille fleur rouge vert bleu blanc " +
                "noir gris orange violet jaune rose grand petit long court haut bas nouveau vieux lent rapide " +
                "manger boire dormir courir sauter nager lire penser regarder train bateau voiture avion " +
                "chemin pont ville village rue place pain fromage lait fruit pomme poire raisin citron soupe " +
                "riz lundi mardi jeudi vendredi samedi dimanche janvier mars avril mai horloge lit lampe " +
                "miroir tableau tasse assiette verre bouteille ami voisin docteur cuisine jardin cour temps " +
                "moment minute soir nuit matin semaine hiver automne musique chanson danse jeu balle lettre " +
                "cadeau voyage carte doux dur froid chaud propre sale plein vide"
        ),
        "pt" to list(
            "casa cachorro gato mesa cadeira janela porta livro papel lapis fogo terra vento nuvem chuva " +
                "sol lua estrela rio mar praia areia pedra monte floresta folha flor vermelho verde azul " +
                "branco preto cinza laranja roxo dourado claro grande pequeno longo curto alto baixo novo " +
                "velho lento comer beber dormir correr pular nadar ler escrever pensar olhar trem barco " +
                "carro caminho ponte cidade vila rua queijo leite fruta pera uva sopa arroz domingo janeiro " +
                "abril maio junho julho agosto cama espelho quadro prato colher copo garrafa amigo pai " +
                "vizinho professor cozinha jardim quintal tempo momento minuto tarde noite semana inverno " +
                "outono canto jogo bola carta presente festa viagem mapa macio duro frio quente doce salgado " +
                "limpo sujo cheio vazio"
        ),
    )

    private fun list(s: String) = s.split(" ")

    /** Idioma soportado para [lang] (código ISO, p. ej. "de"); si no hay, español (como la interfaz). */
    fun lang(lang: String): String = lang.lowercase().take(2).takeIf { it in LANGS } ?: "es"

    fun fixed(lang: String = "es"): String = FIXED_BY_LANG.getValue(lang(lang))

    fun wordsFor(lang: String = "es"): List<String> = WORDS_BY_LANG.getValue(lang(lang))

    /** Texto al azar de [words] palabras, sin repetir la misma palabra dos veces seguidas. */
    fun random(words: Int, rnd: Random = Random.Default, lang: String = "es"): String {
        val list = wordsFor(lang)
        val out = ArrayList<String>(words)
        while (out.size < words) {
            val w = list[rnd.nextInt(list.size)]
            if (out.lastOrNull() != w) out += w
        }
        return out.joinToString(" ")
    }

    /** Lo que hay que escribir con esta configuración (al azar cada vez que se pide). */
    fun target(words: Int, rnd: Random = Random.Default, lang: String = "es"): String =
        if (words <= 0) fixed(lang) else random(words, rnd, lang)

    /** Plus: largo mínimo de la frase propia (como la fija en español: no puede ser más fácil). */
    const val MIN_CUSTOM = 16
    const val MAX_CUSTOM = 300

    fun validCustom(s: String?): Boolean = s != null && s.trim().length in MIN_CUSTOM..MAX_CUSTOM

    /** Con frase fija (0 palabras) y una frase propia válida, se pide la propia. */
    fun targetFor(words: Int, custom: String?, rnd: Random = Random.Default, lang: String = "es"): String =
        if (words <= 0 && validCustom(custom)) custom!!.trim() else target(words, rnd, lang)

    /** Da igual mayúsculas, espacios de más o un punto final. */
    fun matches(expected: String, typed: String): Boolean = normalize(expected) == normalize(typed)

    private fun normalize(s: String) =
        s.lowercase().trim().trimEnd('.').trim().split(Regex("\\s+")).joinToString(" ")
}
