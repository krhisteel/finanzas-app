package cl.finanzas.app

import android.app.Application
import cl.finanzas.app.data.FinanzasRepository
import cl.finanzas.app.data.Preferencias
import cl.finanzas.app.data.SupabaseFinanzasRepository
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.Auth
import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.postgrest.Postgrest

class FinanzasApp : Application() {

    val configurada = BuildConfig.SUPABASE_URL.isNotBlank() && BuildConfig.SUPABASE_PUBLISHABLE_KEY.isNotBlank()

    val preferencias by lazy { Preferencias(this) }

    val supabase: SupabaseClient by lazy {
        createSupabaseClient(BuildConfig.SUPABASE_URL, BuildConfig.SUPABASE_PUBLISHABLE_KEY) {
            install(Auth)
            install(Postgrest)
        }
    }

    val repositorio: FinanzasRepository by lazy { SupabaseFinanzasRepository(supabase) }
}
