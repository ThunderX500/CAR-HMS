package seg3x02.carhms.infrastructure.web

import org.slf4j.LoggerFactory
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.RestControllerAdvice
import org.springframework.web.client.RestClientException

@RestControllerAdvice
class UpstreamFailureHandler {
    @ExceptionHandler(RestClientException::class)
    fun handleUpstreamFailure(failure: RestClientException): ResponseEntity<Void> {
        logger.error("Upstream service unavailable: {}", failure.message)
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).build()
    }

    companion object {
        private val logger = LoggerFactory.getLogger(UpstreamFailureHandler::class.java)
    }
}
