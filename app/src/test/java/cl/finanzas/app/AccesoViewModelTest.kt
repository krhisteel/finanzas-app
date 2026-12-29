package cl.finanzas.app

import cl.finanzas.app.ui.AccesoViewModel
import cl.finanzas.app.ui.ESPERA_REENVIO_MS
import cl.finanzas.app.ui.Paso
import io.github.jan.supabase.auth.Auth
import io.github.jan.supabase.auth.MemoryCodeVerifierCache
import io.github.jan.supabase.auth.MemorySessionManager
import io.github.jan.supabase.createSupabaseClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.toByteArray
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** El acceso con código: las peticiones que salen hacia Supabase y el paso en que queda la pantalla. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class AccesoViewModelTest {
    private class Peticion(val ruta: String, val consulta: String, val cuerpo: String)

    private val peticiones = mutableListOf<Peticion>()
    private val respuestas = ArrayDeque<Pair<HttpStatusCode, String>>()

    private val supabase = createSupabaseClient("https://prueba.supabase.co", "llave") {
        httpEngine = MockEngine { peticion ->
            peticiones += Peticion(
                peticion.url.encodedPath, peticion.url.encodedQuery, peticion.body.toByteArray().decodeToString(),
            )
            val (estado, cuerpo) = respuestas.removeFirstOrNull() ?: (HttpStatusCode.OK to "{}")
            respond(cuerpo, estado, headersOf(HttpHeaders.ContentType, "application/json"))
        }
        install(Auth) {
            sessionManager = MemorySessionManager()
            codeVerifierCache = MemoryCodeVerifierCache()
            autoLoadFromStorage = false
            alwaysAutoRefresh = false
        }
    }

    private val vm = AccesoViewModel(supabase, ahora = { 1_000L })

    @Before fun antes() = Dispatchers.setMain(UnconfinedTestDispatcher())
    @After fun despues() = Dispatchers.resetMain()

    /** Las peticiones del motor simulado corren en otro hilo: espera a que termine la acción. */
    private fun esperar() {
        val limite = System.currentTimeMillis() + 5_000
        while (vm.estado.value.ocupado && System.currentTimeMillis() < limite) Thread.sleep(10)
        assertTrue("la acción no terminó", !vm.estado.value.ocupado)
    }

    private fun usuario(identidades: String) = """{"id":"u1","aud":"authenticated","role":"authenticated",
        "email":"ana@correo.cl","created_at":"2026-12-29T00:00:00Z","updated_at":"2026-12-29T00:00:00Z",
        "app_metadata":{},"user_metadata":{},"identities":$identidades}"""

    private val identidad = """[{"id":"u1","identity_id":"i1","user_id":"u1","identity_data":{},"provider":"email",
        "created_at":"2026-12-29T00:00:00Z","updated_at":"2026-12-29T00:00:00Z"}]"""

    @Test fun `crear cuenta lleva a escribir el codigo`() {
        respuestas += HttpStatusCode.OK to usuario(identidad)
        vm.crearCuenta(" ana@correo.cl ", "clave-segura")
        esperar()
        with(vm.estado.value) {
            assertEquals(Paso.VERIFICAR, paso)
            assertEquals("ana@correo.cl", correo)
            assertEquals(1_000 + ESPERA_REENVIO_MS, reenviarDesde)
            assertNull(error)
        }
        assertEquals("/auth/v1/signup", peticiones.single().ruta)
    }

    @Test fun `un correo ya registrado no queda esperando un codigo que no llega`() {
        respuestas += HttpStatusCode.OK to usuario("[]")
        vm.crearCuenta("ana@correo.cl", "clave-segura")
        esperar()
        assertEquals(Paso.ENTRAR, vm.estado.value.paso)
        assertTrue(vm.estado.value.error!!.startsWith("Ya existe una cuenta"))
    }

    @Test fun `verificar envia el codigo de registro`() {
        respuestas += HttpStatusCode.OK to usuario(identidad)
        vm.crearCuenta("ana@correo.cl", "clave-segura")
        esperar()
        respuestas += HttpStatusCode.Forbidden to """{"code":403,"error_code":"otp_expired","msg":"Token has expired or is invalid"}"""
        vm.verificar("123456")
        esperar()
        val cuerpo = peticiones.last().cuerpo
        assertEquals("/auth/v1/verify", peticiones.last().ruta)
        assertTrue(cuerpo, "\"token\":\"123456\"" in cuerpo && "\"type\":\"email\"" in cuerpo && "ana@correo.cl" in cuerpo)
        assertEquals("El código no es correcto o ya venció. Revísalo o pide uno nuevo.", vm.estado.value.error)
        assertEquals(Paso.VERIFICAR, vm.estado.value.paso)
    }

    @Test fun `entrar sin haber confirmado manda un codigo nuevo`() {
        respuestas += HttpStatusCode.BadRequest to """{"code":400,"error_code":"email_not_confirmed","msg":"Email not confirmed"}"""
        vm.entrar("ana@correo.cl", "clave-segura")
        esperar()
        assertEquals("/auth/v1/resend", peticiones.last().ruta)
        assertTrue(peticiones.last().cuerpo, "\"type\":\"signup\"" in peticiones.last().cuerpo)
        assertEquals(Paso.VERIFICAR, vm.estado.value.paso)
        assertEquals("ana@correo.cl", vm.estado.value.correo)
    }

    @Test fun `recuperar la clave pide el codigo y luego la contrasena nueva`() {
        vm.irA(Paso.RECUPERAR)
        vm.pedirRecuperacion("ana@correo.cl")
        esperar()
        assertEquals("/auth/v1/recover", peticiones.single().ruta)
        assertEquals(Paso.NUEVA_CLAVE, vm.estado.value.paso)

        respuestas += HttpStatusCode.Forbidden to """{"code":403,"error_code":"otp_expired","msg":"Token has expired or is invalid"}"""
        vm.restablecer("654321", "otra-clave-segura")
        esperar()
        assertTrue(peticiones.last().cuerpo, "\"type\":\"recovery\"" in peticiones.last().cuerpo)
        assertEquals(Paso.NUEVA_CLAVE, vm.estado.value.paso) // con el código malo no sale de la pantalla
    }
}
