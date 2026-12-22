package cl.finanzas.app

import cl.finanzas.app.data.SupabaseFinanzasRepository
import cl.finanzas.app.data.mensajeDeError
import cl.finanzas.app.domain.*
import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.postgrest.Postgrest
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.toByteArray
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.LocalDate
import java.time.YearMonth

/** Comprueba las peticiones reales que salen hacia Supabase, con un servidor simulado. */
@RunWith(RobolectricTestRunner::class)
class SupabaseFinanzasRepositoryTest {
    private class Peticion(val metodo: String, val ruta: String, val consulta: String, val cuerpo: String)

    private val peticiones = mutableListOf<Peticion>()
    private var respuestas = ArrayDeque<Pair<HttpStatusCode, String>>()

    private val repo = SupabaseFinanzasRepository(
        createSupabaseClient("https://prueba.supabase.co", "llave") {
            httpEngine = MockEngine { peticion ->
                peticiones += Peticion(
                    peticion.method.value, peticion.url.encodedPath,
                    peticion.url.parameters.entries().joinToString("&") { "${it.key}=${it.value.joinToString()}" },
                    peticion.body.toByteArray().decodeToString(),
                )
                val (estado, cuerpo) = respuestas.removeFirstOrNull() ?: (HttpStatusCode.OK to "[]")
                respond(cuerpo, estado, headersOf(HttpHeaders.ContentType, "application/json"))
            }
            install(Postgrest)
        }
    )

    @Test fun `lee los movimientos entre dos fechas`() = runBlocking {
        respuestas += HttpStatusCode.OK to """[{"id":"a","user_id":"u","tipo":"gasto","monto":500,"categoria":"NUEVA",
            "descripcion":"","fecha":"2026-02-03","compromiso_id":"c","periodo":"2026-02-01","cuenta_id":null,"creado_en":"x"}]"""
        val leido = repo.movimientos(LocalDate.of(2026, 2, 1), LocalDate.of(2026, 2, 28)).single()
        assertEquals(Categoria.OTROS_GASTOS, leido.categoria)
        assertEquals(YearMonth.of(2026, 2), leido.periodo)
        val consulta = peticiones.single().consulta
        assertTrue(consulta, "and=(fecha.gte.2026-02-01,fecha.lte.2026-02-28)" in consulta)
    }

    @Test fun `pide mas paginas cuando una viene completa`() = runBlocking {
        val fila = """{"compromiso_id":"c","periodo":"2026-02-01"}"""
        respuestas += HttpStatusCode.OK to List(1000) { fila }.joinToString(",", "[", "]")
        respuestas += HttpStatusCode.OK to "[$fila]"
        assertEquals(1001, repo.pagos().size)
        assertTrue(peticiones[1].consulta, "offset=1000" in peticiones[1].consulta)
    }

    @Test fun `guardar envia los nulos para poder quitar una fecha`() = runBlocking {
        repo.guardarMeta(Meta("m", "Viaje", 1_000, 700, null))
        val cuerpo = peticiones.single().cuerpo
        assertTrue(cuerpo, "\"fecha_limite\":null" in cuerpo)
        assertFalse("no debe pisar lo ahorrado", "ahorrado" in cuerpo)
    }

    @Test fun `guardar presupuesto actualiza el de la misma categoria`() = runBlocking {
        repo.guardarPresupuesto(Presupuesto(Categoria.OCIO, 1_000))
        val consulta = peticiones.single().consulta
        assertTrue(consulta, "on_conflict=user_id,categoria" in consulta)
    }

    @Test fun `asignar cuenta solo toca los movimientos sin cuenta`() = runBlocking {
        repo.asignarSinCuenta("c")
        val peticion = peticiones.single()
        assertEquals("PATCH", peticion.metodo)
        assertTrue(peticion.consulta, "cuenta_id=is.null" in peticion.consulta)
        assertEquals("""{"cuenta_id":"c"}""", peticion.cuerpo)
    }

    @Test fun `guardar una cuenta no envia el saldo calculado`() = runBlocking {
        repo.guardarCuenta(Cuenta("c", "Banco", TipoCuenta.BANCO, 100, 900))
        assertTrue(peticiones.single().ruta.endsWith("/cuentas"))
        assertFalse("\"saldo\"" in peticiones.single().cuerpo)
    }

    @Test fun `borrar siempre lleva filtro`() = runBlocking {
        repo.borrarMovimiento("abc")
        assertEquals("DELETE", peticiones.single().metodo)
        assertTrue("id=eq.abc" in peticiones.single().consulta)
    }

    @Test fun `abonar llama a la funcion con sus parametros`() = runBlocking {
        repo.abonarMeta("m", -50)
        assertTrue(peticiones.single().ruta.endsWith("/rpc/abonar_meta"))
        assertEquals(Json.parseToJsonElement("""{"p_meta":"m","p_monto":-50}"""), Json.parseToJsonElement(peticiones.single().cuerpo))
    }

    @Test fun `un pago repetido se explica`() = runBlocking {
        respuestas += HttpStatusCode.Conflict to """{"code":"23505","message":"duplicate key","details":null,"hint":null}"""
        val pago = Movimiento("a", Tipo.GASTO, 1, Categoria.OCIO, "", LocalDate.of(2026, 2, 1), "c", YearMonth.of(2026, 2))
        val error = runCatching { repo.guardarMovimiento(pago) }.exceptionOrNull()!!
        assertEquals("Ese pago ya estaba registrado.", mensajeDeError(error))
    }
}
