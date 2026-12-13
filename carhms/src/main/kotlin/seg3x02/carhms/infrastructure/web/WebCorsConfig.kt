package seg3x02.carhms.infrastructure.web

import org.springframework.beans.factory.annotation.Value
import org.springframework.context.annotation.Configuration
import org.springframework.context.annotation.Profile
import org.springframework.web.servlet.config.annotation.CorsRegistry
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer

/**
 * Autorise le client Angular, servi depuis une autre origine en developpement,
 * a appeler l'adaptateur web. Aucune origine configuree signifie aucune
 * exception CORS.
 */
@Configuration
@Profile("web")
class WebCorsConfig(
    @Value("\${carhms.web.allowed-origins:}") private val allowedOrigins: String,
) : WebMvcConfigurer {

    override fun addCorsMappings(registry: CorsRegistry) {
        val origins = allowedOrigins.split(",").map(String::trim).filter(String::isNotEmpty)
        if (origins.isEmpty()) return
        registry.addMapping("/api/**")
            .allowedOrigins(*origins.toTypedArray())
            .allowedMethods("GET", "POST")
            .allowCredentials(true)
    }
}
