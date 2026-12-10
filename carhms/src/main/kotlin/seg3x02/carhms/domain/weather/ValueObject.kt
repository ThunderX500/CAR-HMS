package seg3x02.carhms.domain.weather

enum class Forecast(val adverse: Boolean) {
    CLEAR(false), RAIN(true), SNOW(true)
}
