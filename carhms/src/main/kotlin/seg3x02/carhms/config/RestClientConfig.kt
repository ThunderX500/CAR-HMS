package seg3x02.carhms.config

import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.web.client.RestClient
import org.springframework.http.client.JdkClientHttpRequestFactory
import java.net.http.HttpClient
import java.time.Duration

@Configuration
class RestClientConfig {

    @Bean
    fun restClient(): RestClient = boundedRestClient()

    companion object {
        fun boundedRestClient(): RestClient {
            val client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build()
            val factory = JdkClientHttpRequestFactory(client)
            factory.setReadTimeout(Duration.ofSeconds(8))
            return RestClient.builder().requestFactory(factory).build()
        }
    }
}
