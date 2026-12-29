package cl.finanzas.app.domain

import java.time.LocalDate

/** Una línea de texto que se reconoció en la foto, con su posición (en píxeles de la imagen). */
data class LineaLeida(val texto: String, val arriba: Float = 0f, val abajo: Float = 0f, val izquierda: Float = 0f) {
    val centro get() = (arriba + abajo) / 2
    val alto get() = abajo - arriba
}

/** Lo que se pudo sacar de una boleta. Lo que no se encontró queda en null. */
data class Boleta(val monto: Long?, val fecha: LocalDate?, val comercio: String?, val categoria: Categoria?) {
    val vacia get() = monto == null && fecha == null && comercio == null
}

private val RUT = Regex("""\b\d{1,2}\.?\d{3}\.?\d{3}\s*-\s*[\dkK]\b""")
private val HORA = Regex("""\b\d{1,2}:\d{2}(:\d{2})?\b""")
private val MONTO = Regex("""(\$\s*)?(\d{1,3}(?:[.,]\d{3})+|\d+)(?:,\d{2})?(?!\d)""")
private val PALABRA_TOTAL = Regex("""\bTOTAL\b""", RegexOption.IGNORE_CASE)
private val NO_ES_TOTAL = Regex(
    """SUB\s*-?\s*TOTAL|TOTAL\s+(IVA|NETO|EXENTO|DESC|AHORRO|ITEM|ART|PROD|UNID|PUNTOS|DCTO)""",
    RegexOption.IGNORE_CASE,
)
// Líneas con montos que no son lo que se gastó: lo que se pagó en efectivo, el vuelto, etc.
private val NO_ES_GASTO = Regex(
    """EFECTIVO|VUELTO|CAMBIO|RECIBIDO|PAGADO|PAGO\b|IVA|NETO|PROPINA\s+SUGERIDA|FOLIO|N[°º]|NRO|CAJA|BOLETA|RUT|FONO|TEL""",
    RegexOption.IGNORE_CASE,
)
private val FECHA_NUMEROS = Regex("""\b(\d{1,2})\s*[/.-]\s*(\d{1,2})\s*[/.-]\s*(\d{4}|\d{2})\b""")
private val FECHA_ISO = Regex("""\b(\d{4})-(\d{2})-(\d{2})\b""")
private val FECHA_TEXTO = Regex(
    """\b(\d{1,2})\s*(?:DE\s+)?(ENE|FEB|MAR|ABR|MAY|JUN|JUL|AGO|SEP|OCT|NOV|DIC)[A-Z]*\.?\s*(?:DE\s+)?(\d{4})\b""",
    RegexOption.IGNORE_CASE,
)
private val MESES = listOf("ENE", "FEB", "MAR", "ABR", "MAY", "JUN", "JUL", "AGO", "SEP", "OCT", "NOV", "DIC")

/** Encabezados que no son el nombre del comercio. */
private val NO_ES_COMERCIO = Regex(
    """BOLETA|ELECTR|FACTURA|R\.?U\.?T|S\.?I\.?I|GIRO|DIRECC|FONO|TEL[EÉ]F|FOLIO|N[°º]|CASA MATRIZ|SUCURSAL|LOCAL|CAJA|FECHA|""" +
        """HORA|COMUNA|AVDA|AVENIDA|CALLE|WWW|HTTP|@|BIENVENIDO|GRACIAS|DOCUMENTO|TIMBRE|VENTA|CLIENTE""",
    RegexOption.IGNORE_CASE,
)

private val PISTAS: List<Pair<Categoria, List<String>>> = listOf(
    Categoria.ALIMENTACION to listOf(
        "SUPERMERCADO", "LIDER", "JUMBO", "UNIMARC", "SANTA ISABEL", "TOTTUS", "ACUENTA", "EKONO", "MAYORISTA",
        "MINIMARKET", "OK MARKET", "OXXO", "PANADERIA", "AMASANDERIA", "CARNICERIA", "VERDULERIA", "FERIA",
        "RESTAURANT", "RESTORAN", "CAFE", "CAFETERIA", "STARBUCKS", "SUSHI", "PIZZA", "BURGER", "MCDONALD",
        "KFC", "DOGGIS", "JUAN MAESTRO", "TELEPIZZA", "PEDIDOSYA", "RAPPI", "UBER EATS", "COMIDA", "FUENTE DE SODA",
        "BOTILLERIA", "LACTEOS", "ABARROTES",
    ),
    Categoria.TRANSPORTE to listOf(
        "COPEC", "SHELL", "PETROBRAS", "ARAMCO", "ENEX", "COMBUSTIBLE", "BENCINA", "GASOLINA", "DIESEL", "PETROLEO",
        "UBER", "CABIFY", "DIDI", "TAXI", "METRO", "BIP", "TRANSANTIAGO", "RED MOVILIDAD", "PEAJE", "AUTOPISTA",
        "TAG", "ESTACIONAMIENTO", "PARKING", "TURBUS", "PULLMAN", "LATAM", "SKY AIRLINE", "JETSMART",
    ),
    Categoria.SALUD to listOf(
        "FARMACIA", "CRUZ VERDE", "SALCOBRAND", "AHUMADA", "DR SIMI", "CLINICA", "DENTAL", "MEDICO", "MEDICA",
        "LABORATORIO", "OPTICA", "ISAPRE", "FONASA", "CENTRO MEDICO", "INTEGRAMEDICA", "REDSALUD",
    ),
    Categoria.ROPA to listOf(
        "FALABELLA", "PARIS", "RIPLEY", "H&M", "ZARA", "FOREVER 21", "CORONA", "HITES", "LA POLAR", "ADIDAS", "NIKE",
        "BATA", "ZAPATERIA", "VESTUARIO", "TEXTIL", "PUMA", "SKECHERS",
    ),
    Categoria.OCIO to listOf(
        "CINE", "CINEMARK", "CINEPLANET", "CINE HOYTS", "TEATRO", "PUNTOTICKET", "TICKETMASTER", "BAR ", "PUB",
        "DISCOTHEQUE", "BOWLING", "JUEGOS", "STEAM", "PLAYSTATION", "NINTENDO",
    ),
    Categoria.CUENTAS to listOf(
        "ENEL", "CGE", "AGUAS ANDINAS", "ESSBIO", "ESVAL", "METROGAS", "LIPIGAS", "ABASTIBLE", "GASCO", "ENTEL",
        "MOVISTAR", "WOM", "CLARO", "VTR", "MUNDO PACIFICO", "GTD",
    ),
    Categoria.EDUCACION to listOf("LIBRERIA", "UNIVERSIDAD", "COLEGIO", "INSTITUTO", "DUOC", "INACAP", "MATRICULA", "ANTARTICA"),
    Categoria.SUSCRIPCIONES to listOf("NETFLIX", "SPOTIFY", "DISNEY", "HBO", "MAX ", "PRIME VIDEO", "YOUTUBE", "ICLOUD", "GOOGLE ONE"),
    Categoria.VIVIENDA to listOf("SODIMAC", "EASY", "CONSTRUMART", "FERRETERIA", "HOMECENTER", "IKEA", "MUEBLES", "ARRIENDO"),
)

/** Lee el total, la fecha y el comercio de una boleta o comprobante chileno. */
fun leerBoleta(lineas: List<LineaLeida>, hoy: LocalDate): Boleta {
    val limpias = lineas.map { it.copy(texto = it.texto.trim()) }.filter { it.texto.isNotEmpty() }
    val todo = limpias.joinToString("\n") { it.texto }
    return Boleta(
        monto = buscarTotal(limpias),
        fecha = buscarFecha(todo, hoy),
        comercio = buscarComercio(limpias),
        categoria = sugerirCategoria(todo),
    )
}

private fun montosEn(texto: String, exigirFormato: Boolean): List<Long> {
    val sinRuidos = texto.replace(RUT, " ").replace(HORA, " ").replace(FECHA_NUMEROS, " ").replace(FECHA_ISO, " ")
    return MONTO.findAll(sinRuidos).mapNotNull { m ->
        val conSigno = m.groupValues[1].isNotEmpty()
        val numero = m.groupValues[2]
        val conPuntos = numero.length > 3 && (numero.contains('.') || numero.contains(','))
        if (exigirFormato && !conSigno && !conPuntos) return@mapNotNull null
        numero.filter { it.isDigit() }.toLongOrNull()?.takeIf { it in 10..99_999_999 }
    }.toList()
}

private fun buscarTotal(lineas: List<LineaLeida>): Long? {
    val candidatos = lineas.withIndex().filter { (_, l) ->
        PALABRA_TOTAL.containsMatchIn(l.texto) && !NO_ES_TOTAL.containsMatchIn(l.texto)
    }.mapNotNull { (i, linea) ->
        val despues = linea.texto.substring(PALABRA_TOTAL.find(linea.texto)!!.range.last + 1)
        montosEn(despues, exigirFormato = false).lastOrNull()
            // El monto suele quedar en otra columna, a la misma altura y a la derecha.
            ?: lineas.filter {
                it !== linea && it.izquierda > linea.izquierda && linea.alto > 0 &&
                    kotlin.math.abs(it.centro - linea.centro) < linea.alto * 0.7f
            }.flatMap { montosEn(it.texto, exigirFormato = false) }.lastOrNull()
            // O en la línea siguiente.
            ?: lineas.getOrNull(i + 1)?.let { montosEn(it.texto, exigirFormato = true).lastOrNull() }
    }
    candidatos.maxOrNull()?.let { return it }
    // Sin la palabra TOTAL: el monto más alto que no sea efectivo entregado, vuelto o un número de documento.
    return lineas.filterNot { NO_ES_GASTO.containsMatchIn(it.texto) }
        .flatMap { montosEn(it.texto, exigirFormato = true) }
        .maxOrNull()
}

private fun buscarFecha(texto: String, hoy: LocalDate): LocalDate? {
    val encontradas = buildList {
        FECHA_NUMEROS.findAll(texto).forEach { m ->
            val (d, mes, a) = m.destructured
            val anio = if (a.length == 2) 2000 + a.toInt() else a.toInt()
            add(runCatching { LocalDate.of(anio, mes.toInt(), d.toInt()) }.getOrNull())
        }
        FECHA_ISO.findAll(texto).forEach { m ->
            val (a, mes, d) = m.destructured
            add(runCatching { LocalDate.of(a.toInt(), mes.toInt(), d.toInt()) }.getOrNull())
        }
        FECHA_TEXTO.findAll(texto).forEach { m ->
            val (d, mes, a) = m.destructured
            val numeroMes = MESES.indexOf(mes.uppercase().take(3)) + 1
            add(runCatching { LocalDate.of(a.toInt(), numeroMes, d.toInt()) }.getOrNull())
        }
    }
    // Una fecha futura o muy antigua es un vencimiento o un error de lectura.
    return encontradas.filterNotNull().firstOrNull { !it.isAfter(hoy) && it.isAfter(hoy.minusYears(1)) }
}

private fun buscarComercio(lineas: List<LineaLeida>): String? =
    lineas.take(6).firstOrNull { linea ->
        val letras = linea.texto.count { it.isLetter() }
        letras >= 3 && letras >= linea.texto.count { it.isDigit() } * 2 && !NO_ES_COMERCIO.containsMatchIn(linea.texto)
    }?.texto?.let(::nombrePropio)?.take(60)

/** "SUPERMERCADO LIDER S.A." → "Supermercado Lider S.A." */
private fun nombrePropio(texto: String): String = texto.lowercase(ESPANOL).split(Regex("\\s+")).joinToString(" ") { palabra ->
    when {
        palabra.matches(Regex("""([a-z]\.)+[a-z]?\.?""")) -> palabra.uppercase(ESPANOL) // S.A., SPA
        palabra in setOf("spa", "ltda", "ltda.", "eirl") -> palabra.uppercase(ESPANOL)
        palabra in setOf("de", "del", "la", "las", "los", "y") -> palabra
        else -> palabra.replaceFirstChar { it.titlecase(ESPANOL) }
    }
}.replaceFirstChar { it.titlecase(ESPANOL) }

fun sugerirCategoria(texto: String): Categoria? {
    val normal = " " + java.text.Normalizer.normalize(texto.uppercase(ESPANOL), java.text.Normalizer.Form.NFD)
        .replace(Regex("\\p{M}"), "").replace(Regex("\\s+"), " ") + " "
    return PISTAS.firstOrNull { (_, palabras) -> palabras.any { Regex("\\b" + Regex.escape(it.trim()) + "\\b").containsMatchIn(normal) } }?.first
}
