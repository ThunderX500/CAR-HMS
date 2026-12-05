package seg3x02.carhms.application.services

import seg3x02.carhms.domain.trails.TrailheadLocation
import java.time.LocalDate

// Ports extracted from the existing Cucumber test doubles.
interface InvitationService {
    fun isUsable(code: String, email: String): Boolean
    fun markUsed(code: String)
}

fun interface AdministratorService {
    fun isAdmin(email: String): Boolean
}

interface NotificationService {
    fun send(recipient: String, kind: String, body: String = "")
}

enum class Forecast(val adverse: Boolean) {
    CLEAR(false), RAIN(true), SNOW(true)
}

fun interface WeatherService {
    fun forecastAt(location: TrailheadLocation, date: LocalDate): Forecast
}
